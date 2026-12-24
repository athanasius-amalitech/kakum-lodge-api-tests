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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The agreed OpenAPI contract, read from a copy committed with the tests. Checking against a copy,
 * not the running API's own spec, means a change to the API cannot quietly change the rules too.
 */
public final class OpenApiContract {

    private static final String CONTRACT_FILE = "/contract/openapi.json";
    private static final int LONGEST_EXCERPT = 300;
    private static final OpenApiContract AGREED = new OpenApiContract(readContract());

    private final JsonNode spec;
    private final ObjectNode strictComponents;
    private final SchemaRegistry schemas =
            SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

    private OpenApiContract(JsonNode spec) {
        this.spec = spec;
        this.strictComponents = SpecGaps.strictComponents(spec);
    }

    public static OpenApiContract agreed() {
        return AGREED;
    }

    public JsonNode paths() {
        return spec.path("paths");
    }

    boolean hasField(String schema, String field) {
        return spec.path("components").path("schemas").path(schema).path("properties").has(field);
    }

    boolean hasOperation(String method, String path) {
        return !operation(method, path).isMissingNode();
    }

    public boolean documents(String method, String path, int status) {
        return !responseNode(method, path, status).isMissingNode();
    }

    /** Lists every way the body breaks the contract. An empty list means it keeps to it. */
    public List<String> violations(String method, String path, int status, String body) {
        JsonNode schema = responseNode(method, path, status)
                .path("content").path("application/json").path("schema");
        if (schema.isMissingNode()) {
            return body.isEmpty() ? List.of() : List.of("expected no body but got: "
                    + excerpt(body));
        }
        return violations(schema, body);
    }

    public List<String> errorBodyViolations(String body) {
        return violations(strictComponents.objectNode()
                .put("$ref", "#/components/schemas/ApiError"), body);
    }

    /** Shortens a body for an error message. The report has the full body as an attachment. */
    static String excerpt(String body) {
        return body.length() <= LONGEST_EXCERPT ? body
                : body.substring(0, LONGEST_EXCERPT) + "... (" + body.length() + " characters)";
    }

    private List<String> violations(JsonNode schema, String body) {
        if (body.isEmpty()) {
            return List.of("expected a JSON body but got none");
        }
        ObjectNode standalone = (ObjectNode) schema.deepCopy();
        standalone.set("components", strictComponents);
        Schema compiled = schemas.getSchema(standalone);
        return compiled.validate(body, InputFormat.JSON, context -> context
                        .executionConfig(config -> config.formatAssertionsEnabled(true)))
                .stream().map(Error::toString).toList();
    }

    private JsonNode responseNode(String method, String path, int status) {
        return operation(method, path).path("responses").path(String.valueOf(status));
    }

    private JsonNode operation(String method, String path) {
        return paths().path(path).path(method.toLowerCase(Locale.ROOT));
    }

    private static JsonNode readContract() {
        try (InputStream contract = OpenApiContract.class.getResourceAsStream(CONTRACT_FILE)) {
            if (contract == null) {
                throw new IllegalStateException("No contract on the classpath at " + CONTRACT_FILE);
            }
            return new ObjectMapper().readTree(contract);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the contract at " + CONTRACT_FILE, e);
        }
    }
}
