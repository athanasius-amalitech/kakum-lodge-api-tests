package com.amalitech.kakumlodge.contract;

import static com.amalitech.kakumlodge.support.LodgeApi.BASE_URI;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;

import com.amalitech.kakumlodge.support.OpenApiContract;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.restassured.RestAssured;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Epic("Contract")
@Feature("Published OpenAPI spec")
@DisplayName("Published OpenAPI spec")
class PublishedContractTest {

    @Test
    @DisplayName("still lists every endpoint and status code in the agreed contract")
    void publishesEveryAgreedResponse() {
        String published = RestAssured.given().baseUri(BASE_URI)
                .when().get("/v3/api-docs")
                .then().statusCode(200)
                .extract().asString();

        Set<String> missing = responsesIn(OpenApiContract.agreed().paths());
        missing.removeAll(responsesIn(new ObjectMapper().readTree(published).path("paths")));

        assertThat("Agreed responses missing from the published spec", missing, empty());
    }

    private static Set<String> responsesIn(JsonNode paths) {
        Set<String> responses = new TreeSet<>();
        paths.properties().forEach(path -> path.getValue().properties()
                .forEach(operation -> operation.getValue().path("responses").propertyNames()
                        .forEach(status -> responses.add("%s %s %s".formatted(
                                operation.getKey().toUpperCase(Locale.ROOT), path.getKey(),
                                status)))));
        return responses;
    }
}
