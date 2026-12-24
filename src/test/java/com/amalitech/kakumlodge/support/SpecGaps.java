package com.amalitech.kakumlodge.support;

import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Everything the published spec leaves out, in one place, and the stricter schemas that fill those
 * gaps. {@code SpecGapsTest} fails when an entry here no longer matches the committed contract.
 */
final class SpecGaps {

    record Field(String schema, String name) {
    }

    record UndocumentedResponse(String method, String path, int status) {
    }

    /** A booked night has no rate. The spec says so only in the field's description. */
    static final Set<Field> OPTIONAL_FIELDS = Set.of(new Field("CalendarNight", "rate"));

    /** A booking made before pricing has a null price. The spec says so only in a description. */
    static final Set<Field> NULLABLE_FIELDS = Set.of(new Field("BookingResponse", "price"));

    /** The API answers these with a correct ApiError, but its spec does not list them. */
    static final Set<UndocumentedResponse> UNDOCUMENTED_RESPONSES = Set.of(
            new UndocumentedResponse("DELETE", LodgeApi.BOOKING, 400),
            new UndocumentedResponse("DELETE", LodgeApi.CABIN, 400),
            new UndocumentedResponse("GET", LodgeApi.HISTORY, 400));

    private SpecGaps() {
    }

    /** Returns the spec's components with the gaps filled. The spec itself is not changed. */
    static ObjectNode strictComponents(JsonNode spec) {
        ObjectNode components = (ObjectNode) spec.path("components").deepCopy();
        JsonNode schemas = components.path("schemas");
        requireEveryResponseField(schemas);
        NULLABLE_FIELDS.forEach(field -> allowNull(schemas, field));
        return components;
    }

    // The spec marks no response field as required, so on its own it would accept "{}".
    private static void requireEveryResponseField(JsonNode schemas) {
        schemas.properties().stream()
                .filter(schema -> !schema.getKey().endsWith("Request"))
                .forEach(schema -> requireFields(schema.getKey(), (ObjectNode) schema.getValue()));
    }

    private static void requireFields(String schemaName, ObjectNode schema) {
        List<String> required = schema.path("properties").propertyNames().stream()
                .filter(name -> !OPTIONAL_FIELDS.contains(new Field(schemaName, name)))
                .toList();
        ArrayNode requiredNode = schema.putArray("required");
        required.forEach(requiredNode::add);
    }

    private static void allowNull(JsonNode schemas, Field field) {
        ObjectNode properties = (ObjectNode) schemas.path(field.schema()).path("properties");
        JsonNode original = properties.path(field.name());
        ObjectNode widened = properties.objectNode();
        widened.putArray("anyOf").add(original).addObject().put("type", "null");
        properties.set(field.name(), widened);
    }
}
