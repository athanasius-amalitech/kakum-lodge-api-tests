package com.amalitech.kakumlodge.cabin;

import static com.amalitech.kakumlodge.support.LodgeApi.AVAILABILITY;
import static com.amalitech.kakumlodge.support.LodgeApi.UNKNOWN_ID;
import static com.amalitech.kakumlodge.support.LodgeApi.givenApi;
import static com.amalitech.kakumlodge.support.LodgeApi.newBooking;
import static com.amalitech.kakumlodge.support.LodgeApi.newCabin;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;

import com.amalitech.kakumlodge.support.Cabin;
import com.amalitech.kakumlodge.support.Expected;
import com.amalitech.kakumlodge.support.SampleData;
import com.amalitech.kakumlodge.support.Stay;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Epic("Cabins")
@Feature("GET /api/cabins/{cabinId}/availability")
@DisplayName("Cabin availability")
class CabinAvailabilityTest {

    @Test
    @DisplayName("200 with free and booked nights, and nothing about the guest")
    void showsFreeAndBookedNights() {
        Cabin cabin = newCabin();
        newBooking(cabin, Stay.of("2030-11-02", "2030-11-03"));

        givenApi().queryParam("from", "2030-11-01").queryParam("to", "2030-11-04")
                .when().get(AVAILABILITY, cabin.id())
                .then().statusCode(200)
                .body("cabinId", Expected.jsonId(cabin.id()))
                .body("nights.date", equalTo(List.of("2030-11-01", "2030-11-02", "2030-11-03")))
                .body("nights.available", equalTo(List.of(true, false, true)))
                .body("nights[0].rate", comparesEqualTo(cabin.nightlyRate()))
                .body("nights[2].rate", comparesEqualTo(cabin.nightlyRate()))
                .body(not(containsString(SampleData.GUEST_NAME)))
                .body(not(containsString(SampleData.PHONE)));
    }

    @Test
    @DisplayName("200 for the longest range, 90 nights")
    void acceptsLongestRange() {
        givenApi().queryParam("from", "2030-01-01").queryParam("to", "2030-04-01")
                .when().get(AVAILABILITY, newCabin().id())
                .then().statusCode(200)
                .body("nights", hasSize(90));
    }

    @ParameterizedTest(name = "{0} to {1}")
    @CsvSource({
        "2030-11-04, 2030-11-04, '''to'' must be after ''from'''",
        "2030-01-01, 2030-04-02, A range can cover at most 90 nights"
    })
    @DisplayName("400 for a range that is empty or too long")
    void refusesInvalidRange(String from, String to, String problem) {
        givenApi().queryParam("from", from).queryParam("to", to)
                .when().get(AVAILABILITY, newCabin().id())
                .then().spec(Expected.badRequest(problem));
    }

    @Test
    @DisplayName("400 naming the parameter when a date is missing")
    void refusesMissingDate() {
        givenApi().queryParam("from", "2030-11-01")
                .when().get(AVAILABILITY, newCabin().id())
                .then().spec(Expected.badField("Missing required parameter", "to", "is required"));
    }

    @Test
    @DisplayName("400 naming the parameter when a date is malformed")
    void refusesMalformedDate() {
        givenApi().queryParam("from", "soon").queryParam("to", "2030-11-04")
                .when().get(AVAILABILITY, newCabin().id())
                .then().spec(Expected.badField("Invalid request", "from", "has an invalid value"));
    }

    @Test
    @DisplayName("404 for an unknown cabin")
    void refusesUnknownCabin() {
        givenApi().queryParam("from", "2030-11-01").queryParam("to", "2030-11-04")
                .when().get(AVAILABILITY, UNKNOWN_ID)
                .then().spec(Expected.notFound("Cabin", UNKNOWN_ID));
    }
}
