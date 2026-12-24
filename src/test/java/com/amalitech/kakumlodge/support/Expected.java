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

    /** A booking of the sample guest for this stay. */
    public static ResponseSpecification booking(Cabin cabin, Stay stay) {
        return booking(cabin, stay, Payload.stay(stay));
    }

    /** A booking for this stay by the guest in the payload, each night at the cabin's rate. */
    public static ResponseSpecification booking(Cabin cabin, Stay stay, Payload guest) {
        Map<String, Object> fields = guest.fields();
        List<String> nights = stay.nights();
        BigDecimal total = cabin.nightlyRate().multiply(BigDecimal.valueOf(nights.size()));
        return new ResponseSpecBuilder()
                .expectContentType(ContentType.JSON)
                .expectBody("cabinId", jsonId(cabin.id()))
                .expectBody("checkIn", equalTo(stay.checkIn().toString()))
                .expectBody("checkOut", equalTo(stay.checkOut().toString()))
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
                        new BigDecimal(fields.get("nightlyRate").toString())))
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

    /**
     * Matches an id in a JSON body. REST Assured reads a small JSON number as an Integer, never a
     * Long, so the id is compared as one. An id too big for that throws instead of being cut short.
     */
    public static Matcher<Integer> jsonId(long id) {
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
