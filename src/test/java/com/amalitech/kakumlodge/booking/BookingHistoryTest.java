package com.amalitech.kakumlodge.booking;

import static com.amalitech.kakumlodge.support.LodgeApi.BOOKING;
import static com.amalitech.kakumlodge.support.LodgeApi.HISTORY;
import static com.amalitech.kakumlodge.support.LodgeApi.UNKNOWN_ID;
import static com.amalitech.kakumlodge.support.LodgeApi.givenApi;
import static com.amalitech.kakumlodge.support.LodgeApi.givenBody;
import static com.amalitech.kakumlodge.support.LodgeApi.newBooking;
import static com.amalitech.kakumlodge.support.LodgeApi.newCabin;
import static org.hamcrest.Matchers.equalTo;

import com.amalitech.kakumlodge.support.Cabin;
import com.amalitech.kakumlodge.support.Expected;
import com.amalitech.kakumlodge.support.Payload;
import com.amalitech.kakumlodge.support.Stay;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@Epic("Bookings")
@Feature("GET /api/bookings/{id}/history")
@DisplayName("Booking history")
class BookingHistoryTest {

    private static final Stay FIRST_DATES = Stay.of("2030-10-01", "2030-10-03");
    private static final Stay NEW_DATES = Stay.of("2030-10-05", "2030-10-08");

    @Test
    @DisplayName("200 with every event in order, even after the booking is cancelled")
    void recordsEveryEvent() {
        Cabin cabin = newCabin();
        long id = newBooking(cabin, FIRST_DATES);
        givenBody(Payload.booking(cabin, NEW_DATES))
                .when().put(BOOKING, id).then().statusCode(200);
        givenApi().when().delete(BOOKING, id).then().statusCode(204);

        givenApi()
                .when().get(HISTORY, id)
                .then().statusCode(200)
                .body("type", equalTo(List.of("CREATED", "CHANGED", "CANCELLED")))
                .body("booking.checkIn",
                        equalTo(List.of("2030-10-01", "2030-10-05", "2030-10-05")));
    }

    @Test
    @DisplayName("404 for a booking that never existed")
    void refusesUnknownBooking() {
        givenApi()
                .when().get(HISTORY, UNKNOWN_ID)
                .then().spec(Expected.notFound("Booking", UNKNOWN_ID));
    }

    @Test
    @DisplayName("400 when the id is not a number")
    void refusesInvalidId() {
        givenApi()
                .when().get(HISTORY, "abc")
                .then().spec(Expected.badField("Invalid request", "id", "has an invalid value"));
    }
}
