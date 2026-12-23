package com.amalitech.kakumlodge.support;

import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;

import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.ResponseSpecification;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.hamcrest.Matcher;

/**
 * The full bodies the tests expect. Each names every field the contract promises today and ignores
 * any other, so a field added later fails nothing.
 */
public final class Expected {

    private Expected() {
    }

    /** A booking made from this payload, with every night priced at the cabin's rate. */
    public static ResponseSpecification booking(Cabin cabin, Payload sent) {
        Map<String, Object> fields = sent.fields();
        List<String> nights = Stay.of((String) fields.get("checkIn"),
                (String) fields.get("checkOut")).nights();
        BigDecimal total = cabin.nightlyRate().multiply(BigDecimal.valueOf(nights.size()));
        return new ResponseSpecBuilder()
                .expectContentType(ContentType.JSON)
                .expectBody("cabinId", equalsId(cabin.id()))
                .expectBody("checkIn", equalTo(fields.get("checkIn")))
                .expectBody("checkOut", equalTo(fields.get("checkOut")))
                .expectBody("guests", equalTo(fields.get("guests")))
                .expectBody("guestName", equalTo(fields.get("guestName")))
                .expectBody("phone", equalTo(fields.get("phone")))
                .expectBody("price.nights.date", equalTo(nights))
                .expectBody("price.nights.rate", everyItem(comparesEqualTo(cabin.nightlyRate())))
                .expectBody("price.nights.rate", hasSize(nights.size()))
                .expectBody("price.total", comparesEqualTo(total))
                .build();
    }

    public static ResponseSpecification cabin(Payload sent) {
        Map<String, Object> fields = sent.fields();
        return new ResponseSpecBuilder()
                .expectContentType(ContentType.JSON)
                .expectBody("name", equalTo(fields.get("name")))
                .expectBody("sleeps", equalTo(fields.get("sleeps")))
                .expectBody("nightlyRate", comparesEqualTo(
                        BigDecimal.valueOf((double) fields.get("nightlyRate"))))
                .build();
    }

    public static ResponseSpecification badRequest(String message) {
        return error(400, "Bad Request", message, Map.of());
    }

    public static ResponseSpecification badField(String message, String field, String problem) {
        return error(400, "Bad Request", message, Map.of(field, problem));
    }

    public static ResponseSpecification notFound(String what, long id) {
        return error(404, "Not Found", what + " " + id + " not found", Map.of());
    }

    public static ResponseSpecification overlap(Cabin cabin, Stay refused) {
        String message = "Cabin %d is already booked for some nights between %s and %s. "
                + "Choose other dates.";
        return error(409, "Conflict",
                message.formatted(cabin.id(), refused.checkIn(), refused.checkOut()), Map.of());
    }

    public static ResponseSpecification keyReused() {
        return error(422, "Unprocessable Content",
                "Idempotency-Key was already used for a different booking request", Map.of());
    }

    /** JSON has one number type, so a small id arrives as an int and must be compared as one. */
    public static Matcher<Integer> equalsId(long id) {
        return equalTo(Math.toIntExact(id));
    }

    private static ResponseSpecification error(int status, String reason, String message,
            Map<String, String> fields) {
        return new ResponseSpecBuilder()
                .expectStatusCode(status)
                .expectContentType(ContentType.JSON)
                .expectBody("status", equalTo(status))
                .expectBody("error", equalTo(reason))
                .expectBody("message", equalTo(message))
                .expectBody("fields", equalTo(fields))
                .build();
    }
}
