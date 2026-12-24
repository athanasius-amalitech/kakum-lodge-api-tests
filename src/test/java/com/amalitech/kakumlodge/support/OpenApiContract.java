package com.amalitech.kakumlodge.support;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The agreed OpenAPI contract, read from a copy committed with the tests. Checking against a copy,
 * not the running API's own spec, means a change to the API cannot quietly change the rules too.
 */
public final class OpenApiContract {

    private static final String CONTRACT_FILE = "/contract/openapi.json";
    private static final Set<String> OPTIONAL_FIELDS = Set.of("CalendarNight.rate");
    private static final Set<String> NULLABLE_FIELDS = Set.of("BookingResponse.price");
    private static final OpenApiContract AGREED = new OpenApiContract();

    private final ObjectNode document;
    private final SchemaRegistry schemas =
            SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

    private OpenApiContract() {
        document = readContract();
        requireEveryResponseField();
        allowNullWhereTheSpecOnlySaysSo();
    }

    public static OpenApiContract agreed() {
        return AGREED;
    }

    public JsonNode paths() {
        return document.path("paths");
    }

    public boolean documents(String method, String path, int status) {
        return !responseNode(method, path, status).isMissingNode();
    }

    /** Lists every way the body breaks the contract. An empty list means it keeps to it. */
    public List<String> violations(String method, String path, int status, String body) {
        JsonNode schema = responseNode(method, path, status)
                .path("content").path("application/json").path("schema");
        if (schema.isMissingNode()) {
            return body.isEmpty() ? List.of() : List.of("expected no body but got: " + body);
        }
        return violations(schema, body);
    }

    public List<String> errorBodyViolations(String body) {
        return violations(document.objectNode().put("$ref", "#/components/schemas/ApiError"), body);
    }

    private List<String> violations(JsonNode schema, String body) {
        if (body.isEmpty()) {
            return List.of("expected a JSON body but got none");
        }
        ObjectNode standalone = (ObjectNode) schema.deepCopy();
        standalone.set("components", document.path("components"));
        Schema compiled = schemas.getSchema(standalone);
        return compiled.validate(body, InputFormat.JSON, context -> context
                        .executionConfig(config -> config.formatAssertionsEnabled(true)))
                .stream().map(Error::toString).toList();
    }

    private JsonNode responseNode(String method, String path, int status) {
        return paths().path(path).path(method.toLowerCase(Locale.ROOT))
                .path("responses").path(String.valueOf(status));
    }

    // The spec marks no response field as required, so on its own it would accept "{}".
    private void requireEveryResponseField() {
        schemaNodes().properties().stream()
                .filter(schema -> !schema.getKey().endsWith("Request"))
                .forEach(schema -> requireFields(schema.getKey(), (ObjectNode) schema.getValue()));
    }

    private static void requireFields(String schemaName, ObjectNode schema) {
        ArrayNode required = schema.putArray("required");
        schema.path("properties").propertyNames().stream()
                .filter(field -> !OPTIONAL_FIELDS.contains(schemaName + "." + field))
                .forEach(required::add);
    }

    // The spec says a price can be null in its description, but not in its type.
    private void allowNullWhereTheSpecOnlySaysSo() {
        for (String nullable : NULLABLE_FIELDS) {
            String[] schemaAndField = nullable.split("\\.");
            ObjectNode properties =
                    (ObjectNode) schemaNodes().path(schemaAndField[0]).path("properties");
            JsonNode original = properties.path(schemaAndField[1]).deepCopy();
            ObjectNode widened = document.objectNode();
            widened.putArray("anyOf").add(original).addObject().put("type", "null");
            properties.set(schemaAndField[1], widened);
        }
    }

    private JsonNode schemaNodes() {
        return document.path("components").path("schemas");
    }

    private static ObjectNode readContract() {
        try (InputStream contract = OpenApiContract.class.getResourceAsStream(CONTRACT_FILE)) {
            if (contract == null) {
                throw new IllegalStateException("No contract on the classpath at " + CONTRACT_FILE);
            }
            return (ObjectNode) new ObjectMapper().readTree(contract);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the contract at " + CONTRACT_FILE, e);
        }
    }
}
