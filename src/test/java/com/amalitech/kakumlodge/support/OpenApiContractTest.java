package com.amalitech.kakumlodge.support;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.not;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@Epic("Test suite self-checks")
@Feature("Contract checker")
@DisplayName("Contract checker")
class OpenApiContractTest {

    private static final String CABIN =
            "{\"id\":1,\"name\":\"Canopy\",\"sleeps\":2,\"nightlyRate\":650.00}";

    @Test
    @DisplayName("accepts a body that keeps to the contract")
    void acceptsValidBody() {
        assertThat(cabinViolations(CABIN), empty());
    }

    @Test
    @DisplayName("accepts a new field, so seasonal pricing will not break the suite")
    void acceptsAdditionalField() {
        String withNewField = CABIN.replace("}", ",\"season\":\"peak\"}");

        assertThat(cabinViolations(withNewField), empty());
    }

    @Test
    @DisplayName("rejects a body with a missing field")
    void rejectsMissingField() {
        String withoutName = CABIN.replace("\"name\":\"Canopy\",", "");

        assertThat(cabinViolations(withoutName), contains(containsString("name")));
    }

    @Test
    @DisplayName("rejects a field of the wrong type")
    void rejectsWrongType() {
        String sleepsAsText = CABIN.replace("\"sleeps\":2", "\"sleeps\":\"two\"");

        assertThat(cabinViolations(sleepsAsText), contains(containsString("sleeps")));
    }

    @Test
    @DisplayName("rejects a date that is not a date")
    void rejectsInvalidDate() {
        String nights = "{\"cabinId\":1,\"nights\":[{\"date\":\"soon\",\"available\":false}]}";

        List<String> violations = OpenApiContract.agreed()
                .violations("GET", "/api/cabins/{cabinId}/availability", 200, nights);

        assertThat(violations, contains(containsString("date")));
    }

    @Test
    @DisplayName("rejects a body where the contract promises none")
    void rejectsUnexpectedBody() {
        List<String> violations = OpenApiContract.agreed()
                .violations("DELETE", "/api/cabins/{id}", 204, CABIN);

        assertThat(violations, not(empty()));
    }

    @Test
    @DisplayName("shortens a long body in an error message, and says how long it was")
    void shortensLongBody() {
        String message = OpenApiContract.excerpt("x".repeat(5000));

        assertThat(message, endsWith("... (5000 characters)"));
        assertThat(message.length(), lessThan(400));
    }

    private static List<String> cabinViolations(String body) {
        return OpenApiContract.agreed().violations("GET", "/api/cabins/{id}", 200, body);
    }
}
