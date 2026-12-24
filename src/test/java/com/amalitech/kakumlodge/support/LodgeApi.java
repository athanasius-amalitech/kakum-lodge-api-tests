package com.amalitech.kakumlodge.support;

import static org.hamcrest.Matchers.hasSize;

import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.common.config.NumberReturnType;
import io.restassured.config.JsonConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.math.BigDecimal;
import java.util.UUID;

/** The way every test reaches the API, and the steps that tests share. */
public final class LodgeApi {

    public static final String CABINS = "/api/cabins";
    public static final String CABIN = "/api/cabins/{id}";
    public static final String AVAILABILITY = "/api/cabins/{cabinId}/availability";
    public static final String CABIN_BOOKINGS = "/api/cabins/{cabinId}/bookings";
    public static final String BOOKINGS = "/api/bookings";
    public static final String BOOKING = "/api/bookings/{id}";
    public static final String HISTORY = "/api/bookings/{id}/history";
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    public static final String BASE_URI =
            System.getProperty("api.baseUri", "http://localhost:8080");
    public static final long UNKNOWN_ID = 999_999_999L;

    private LodgeApi() {
    }

    /** Starts a request whose response is checked against the contract and put in the report. */
    public static RequestSpecification givenApi() {
        return RestAssured.given().spec(new RequestSpecBuilder()
                .setBaseUri(BASE_URI)
                .setAccept(ContentType.JSON)
                .setConfig(RestAssuredConfig.config().jsonConfig(JsonConfig.jsonConfig()
                        .numberReturnType(NumberReturnType.BIG_DECIMAL)))
                .addFilter(new ContractFilter())
                .addFilter(new AllureRestAssured())
                .build());
    }

    public static RequestSpecification givenBody(Payload payload) {
        return givenApi().contentType(ContentType.JSON).body(payload.fields());
    }

    public static String newKey() {
        return UUID.randomUUID().toString();
    }

    /** Adds a cabin of the test's own, so no test depends on data another one left behind. */
    public static Cabin newCabin() {
        Payload payload = Payload.cabin();
        long id = givenBody(payload)
                .when().post(CABINS)
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
        return new Cabin(id, (int) payload.fields().get("sleeps"),
                BigDecimal.valueOf((double) payload.fields().get("nightlyRate")));
    }

    public static long newBooking(Cabin cabin, Stay stay) {
        return givenBody(Payload.stay(stay)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
    }

    public static void assertCabinHasBookings(Cabin cabin, int count) {
        givenApi().queryParam("cabinId", cabin.id())
                .when().get(BOOKINGS)
                .then().statusCode(200)
                .body("", hasSize(count));
    }
}
