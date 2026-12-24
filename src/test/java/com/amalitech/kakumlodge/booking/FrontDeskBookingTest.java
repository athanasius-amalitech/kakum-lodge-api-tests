package com.amalitech.kakumlodge.booking;

import static com.amalitech.kakumlodge.support.LodgeApi.BASE_URI;
import static com.amalitech.kakumlodge.support.LodgeApi.BOOKING;
import static com.amalitech.kakumlodge.support.LodgeApi.BOOKINGS;
import static com.amalitech.kakumlodge.support.LodgeApi.UNKNOWN_ID;
import static com.amalitech.kakumlodge.support.LodgeApi.givenApi;
import static com.amalitech.kakumlodge.support.LodgeApi.givenBody;
import static com.amalitech.kakumlodge.support.LodgeApi.newBooking;
import static com.amalitech.kakumlodge.support.LodgeApi.newCabin;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;

import com.amalitech.kakumlodge.support.Cabin;
import com.amalitech.kakumlodge.support.Expected;
import com.amalitech.kakumlodge.support.Payload;
import com.amalitech.kakumlodge.support.Stay;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@Epic("Bookings")
@DisplayName("Front desk bookings")
class FrontDeskBookingTest {

    private static final String MERGE_PATCH = "application/merge-patch+json";
    private static final Stay STAY = Stay.of("2030-08-01", "2030-08-04");
    private static final Stay LATER_STAY = Stay.of("2030-09-01", "2030-09-03");

    private Cabin cabin;

    @BeforeEach
    void addCabin() {
        cabin = newCabin();
    }

    @Nested
    @Feature("GET /api/bookings")
    @DisplayName("GET /api/bookings")
    class ListBookings {

        @Test
        @DisplayName("200 with every cabin's bookings")
        void listsAllBookings() {
            long first = newBooking(cabin, STAY);
            long second = newBooking(newCabin(), STAY);

            givenApi()
                    .when().get(BOOKINGS)
                    .then().statusCode(200)
                    .body("id", hasItems(Expected.jsonId(first), Expected.jsonId(second)));
        }

        @Test
        @DisplayName("200 with one cabin's bookings when cabinId is given")
        void filtersByCabin() {
            long id = newBooking(cabin, STAY);
            newBooking(newCabin(), STAY);

            givenApi().queryParam("cabinId", cabin.id())
                    .when().get(BOOKINGS)
                    .then().statusCode(200)
                    .body("id", contains(Expected.jsonId(id)));
        }

        @Test
        @DisplayName("400 when cabinId is not a number")
        void refusesInvalidCabinId() {
            givenApi().queryParam("cabinId", "abc")
                    .when().get(BOOKINGS)
                    .then().spec(Expected.badField(
                            "Invalid request", "cabinId", "has an invalid value"));
        }
    }

    @Nested
    @Feature("GET /api/bookings/{id}")
    @DisplayName("GET /api/bookings/{id}")
    class GetBooking {

        @Test
        @DisplayName("200 with the booking")
        void returnsBooking() {
            long id = newBooking(cabin, STAY);

            givenApi()
                    .when().get(BOOKING, id)
                    .then().statusCode(200)
                    .spec(Expected.booking(cabin, STAY))
                    .body("id", Expected.jsonId(id));
        }

        @Test
        @DisplayName("404 for an unknown booking")
        void refusesUnknownBooking() {
            givenApi()
                    .when().get(BOOKING, UNKNOWN_ID)
                    .then().spec(Expected.notFound("Booking", UNKNOWN_ID));
        }

        @Test
        @DisplayName("400 when the id is not a number")
        void refusesInvalidId() {
            givenApi()
                    .when().get(BOOKING, "abc")
                    .then().spec(Expected.badField(
                            "Invalid request", "id", "has an invalid value"));
        }
    }

    @Nested
    @Feature("POST /api/bookings")
    @DisplayName("POST /api/bookings")
    class CreateBooking {

        @Test
        @DisplayName("201 with the priced booking, and a Location that leads to it")
        void createsBooking() {
            Payload payload = Payload.booking(cabin, STAY);
            Response created = givenBody(payload).when().post(BOOKINGS);

            long id = created.then().statusCode(201)
                    .spec(Expected.booking(cabin, STAY, payload))
                    .extract().jsonPath().getLong("id");
            created.then().header("Location", equalTo(BASE_URI + "/api/bookings/" + id));
            givenApi()
                    .when().get(BOOKING, id)
                    .then().statusCode(200)
                    .body("", equalTo(created.jsonPath().getMap("")));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"cabinId", "checkIn", "checkOut"})
        @DisplayName("400 naming the field when it is missing")
        void refusesMissingField(String field) {
            givenBody(Payload.booking(cabin, STAY).without(field))
                    .when().post(BOOKINGS)
                    .then().spec(Expected.badField("Invalid request", field, "must not be null"));
        }

        @ParameterizedTest(name = "{0} = \"{1}\"")
        @CsvSource({
            "guests,    0,     must be greater than or equal to 1",
            "guestName, '   ', must not be blank",
            "phone,     '   ', must not be blank"
        })
        @DisplayName("400 naming the field when a value is not allowed")
        void refusesInvalidValue(String field, String value, String problem) {
            givenBody(Payload.booking(cabin, STAY).with(field, value))
                    .when().post(BOOKINGS)
                    .then().spec(Expected.badField("Invalid request", field, problem));
        }

        @Test
        @DisplayName("400 when check-out is not after check-in")
        void refusesStayWithoutNights() {
            givenBody(Payload.booking(cabin, Stay.of("2030-08-04", "2030-08-01")))
                    .when().post(BOOKINGS)
                    .then().spec(Expected.badRequest("Check-out must be after check-in"));
        }

        @Test
        @DisplayName("404 for an unknown cabin")
        void refusesUnknownCabin() {
            givenBody(Payload.booking(cabin, STAY).with("cabinId", UNKNOWN_ID))
                    .when().post(BOOKINGS)
                    .then().spec(Expected.notFound("Cabin", UNKNOWN_ID));
        }
    }

    @Nested
    @Feature("PUT /api/bookings/{id}")
    @DisplayName("PUT /api/bookings/{id}")
    class UpdateBooking {

        @Test
        @DisplayName("200 with every field changed, and the change is kept")
        void changesBooking() {
            long id = newBooking(cabin, STAY);
            Payload changed = Payload.booking(cabin, LATER_STAY)
                    .with("guests", 3).with("guestName", "Yaw Darko").with("phone", "0209998887");

            givenBody(changed)
                    .when().put(BOOKING, id)
                    .then().statusCode(200)
                    .spec(Expected.booking(cabin, LATER_STAY, changed))
                    .body("id", Expected.jsonId(id));

            givenApi()
                    .when().get(BOOKING, id)
                    .then().statusCode(200)
                    .spec(Expected.booking(cabin, LATER_STAY, changed));
        }

        @Test
        @DisplayName("400 naming the field when a value is not allowed")
        void refusesInvalidValue() {
            long id = newBooking(cabin, STAY);

            givenBody(Payload.booking(cabin, STAY).with("guests", 0))
                    .when().put(BOOKING, id)
                    .then().spec(Expected.badField("Invalid request", "guests",
                            "must be greater than or equal to 1"));
        }

        @Test
        @DisplayName("400 when check-out is not after check-in")
        void refusesStayWithoutNights() {
            long id = newBooking(cabin, STAY);

            givenBody(Payload.booking(cabin, Stay.of("2030-08-04", "2030-08-01")))
                    .when().put(BOOKING, id)
                    .then().spec(Expected.badRequest("Check-out must be after check-in"));
        }

        @Test
        @DisplayName("404 for an unknown booking")
        void refusesUnknownBooking() {
            givenBody(Payload.booking(cabin, STAY))
                    .when().put(BOOKING, UNKNOWN_ID)
                    .then().spec(Expected.notFound("Booking", UNKNOWN_ID));
        }

        @Test
        @DisplayName("404 for an unknown cabin")
        void refusesUnknownCabin() {
            long id = newBooking(cabin, STAY);

            givenBody(Payload.booking(cabin, STAY).with("cabinId", UNKNOWN_ID))
                    .when().put(BOOKING, id)
                    .then().spec(Expected.notFound("Cabin", UNKNOWN_ID));
        }
    }

    @Nested
    @Feature("PATCH /api/bookings/{id}")
    @DisplayName("PATCH /api/bookings/{id}")
    class PatchBooking {

        @Test
        @DisplayName("200 with only the sent field changed")
        void changesOnlyTheSentField() {
            long id = newBooking(cabin, STAY);

            givenApi().contentType(MERGE_PATCH).body("{\"guests\":3}")
                    .when().patch(BOOKING, id)
                    .then().statusCode(200)
                    .spec(Expected.booking(
                            cabin, STAY, Payload.stay(STAY).with("guests", 3)));
        }

        @Test
        @DisplayName("400 naming the field when a value is not allowed")
        void refusesInvalidValue() {
            long id = newBooking(cabin, STAY);

            givenApi().contentType(MERGE_PATCH).body("{\"guestName\":\" \"}")
                    .when().patch(BOOKING, id)
                    .then().spec(Expected.badField(
                            "Invalid request", "guestName", "must not be blank"));
        }

        @Test
        @DisplayName("404 for an unknown booking")
        void refusesUnknownBooking() {
            givenApi().contentType(MERGE_PATCH).body("{\"guests\":3}")
                    .when().patch(BOOKING, UNKNOWN_ID)
                    .then().spec(Expected.notFound("Booking", UNKNOWN_ID));
        }
    }

    @Nested
    @Feature("DELETE /api/bookings/{id}")
    @DisplayName("DELETE /api/bookings/{id}")
    class CancelBooking {

        @Test
        @DisplayName("204 with no body, and the booking is gone")
        void cancelsBooking() {
            long id = newBooking(cabin, STAY);

            givenApi()
                    .when().delete(BOOKING, id)
                    .then().statusCode(204)
                    .body(equalTo(""));

            givenApi()
                    .when().get(BOOKING, id)
                    .then().spec(Expected.notFound("Booking", id));
        }

        @Test
        @DisplayName("404 for an unknown booking")
        void refusesUnknownBooking() {
            givenApi()
                    .when().delete(BOOKING, UNKNOWN_ID)
                    .then().spec(Expected.notFound("Booking", UNKNOWN_ID));
        }

        @Test
        @DisplayName("404 when the booking was already cancelled")
        void refusesSecondCancel() {
            long id = newBooking(cabin, STAY);
            givenApi().when().delete(BOOKING, id).then().statusCode(204);

            givenApi()
                    .when().delete(BOOKING, id)
                    .then().spec(Expected.notFound("Booking", id));
        }

        @Test
        @DisplayName("400 when the id is not a number")
        void refusesInvalidId() {
            givenApi()
                    .when().delete(BOOKING, "abc")
                    .then().spec(Expected.badField(
                            "Invalid request", "id", "has an invalid value"));
        }
    }
}
