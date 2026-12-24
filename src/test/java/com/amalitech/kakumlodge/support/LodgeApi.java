package com.amalitech.kakumlodge.support;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;

import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.common.config.NumberReturnType;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.JsonConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import java.net.URI;
import java.time.Duration;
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

    /** The API numbers items from 1, so this can never be the id of a real one. */
    public static final long UNKNOWN_ID = -1;

    /** A request that takes longer than this fails, so a hung API cannot hang the suite. */
    static final Duration TIMEOUT = Duration.ofSeconds(
            Long.getLong("api.timeoutSeconds", 30));

    private static final RestAssuredConfig CONFIG = RestAssuredConfig.config()
            .jsonConfig(JsonConfig.jsonConfig().numberReturnType(NumberReturnType.BIG_DECIMAL))
            .httpClient(HttpClientConfig.httpClientConfig()
                    .connectTimeout(TIMEOUT).readTimeout(TIMEOUT));

    private LodgeApi() {
    }

    /** Starts a request whose response is checked against the contract and put in the report. */
    public static RequestSpecification givenApi() {
        return RestAssured.given().spec(new RequestSpecBuilder()
                .setBaseUri(BASE_URI)
                .setAccept(ContentType.JSON)
                .setConfig(CONFIG)
                .addFilter(new ContractFilter())
                .addFilter(new AllureRestAssured())
                .build());
    }

    /** For the published spec, which is a document and not an endpoint in the contract. */
    public static RequestSpecification givenApiWithoutContractCheck() {
        return RestAssured.given().baseUri(BASE_URI).config(CONFIG);
    }

    public static RequestSpecification givenBody(Payload payload) {
        return givenApi().contentType(ContentType.JSON).body(payload.fields());
    }

    /** The full address of a cabin's bookings, for a client that does not fill in templates. */
    static URI cabinBookingsUri(Cabin cabin) {
        String path = CABIN_BOOKINGS.replace("{cabinId}", String.valueOf(cabin.id()));
        return URI.create(BASE_URI + path);
    }

    public static String newKey() {
        return UUID.randomUUID().toString();
    }

    /** Adds a cabin of the test's own, so no test depends on data another one left behind. */
    public static Cabin newCabin() {
        long id = givenBody(Payload.cabin())
                .when().post(CABINS)
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");
        return new Cabin(id, SampleData.CABIN_SLEEPS, SampleData.CABIN_NIGHTLY_RATE);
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
                .body("", hasSize(count))
                .body("cabinId", everyItem(Expected.jsonId(cabin.id())));
    }
}
