package com.amalitech.kakumlodge.booking;

import static com.amalitech.kakumlodge.support.LodgeApi.BASE_URI;
import static com.amalitech.kakumlodge.support.LodgeApi.BOOKING;
import static com.amalitech.kakumlodge.support.LodgeApi.CABIN_BOOKINGS;
import static com.amalitech.kakumlodge.support.LodgeApi.IDEMPOTENCY_KEY;
import static com.amalitech.kakumlodge.support.LodgeApi.UNKNOWN_ID;
import static com.amalitech.kakumlodge.support.LodgeApi.givenApi;
import static com.amalitech.kakumlodge.support.LodgeApi.givenBody;
import static com.amalitech.kakumlodge.support.LodgeApi.newCabin;
import static com.amalitech.kakumlodge.support.LodgeApi.newKey;
import static org.hamcrest.Matchers.equalTo;

import com.amalitech.kakumlodge.support.Cabin;
import com.amalitech.kakumlodge.support.Expected;
import com.amalitech.kakumlodge.support.Payload;
import com.amalitech.kakumlodge.support.Stay;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@Epic("Bookings")
@Feature("POST /api/cabins/{cabinId}/bookings")
@DisplayName("Book a cabin")
class BookCabinTest {

    private static final int MAX_KEY_LENGTH = 64;
    private static final Stay STAY = Stay.of("2030-07-01", "2030-07-04");

    private Cabin cabin;

    @BeforeEach
    void addCabin() {
        cabin = newCabin();
    }

    @Test
    @DisplayName("201 with the priced booking, and a Location that leads to it")
    void booksCabin() {
        Response booked = givenBody(Payload.stay(STAY)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id());

        long id = booked.then().statusCode(201)
                .spec(Expected.booking(cabin, STAY))
                .extract().jsonPath().getLong("id");
        booked.then().header("Location", equalTo(BASE_URI + "/api/bookings/" + id));
        givenApi()
                .when().get(BOOKING, id)
                .then().statusCode(200)
                .body("", equalTo(booked.jsonPath().getMap("")));
    }

    @Test
    @DisplayName("a cabin can be booked for as many guests as it sleeps")
    void acceptsFullCabin() {
        Payload full = Payload.stay(STAY).with("guests", cabin.sleeps());

        givenBody(full).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .spec(Expected.booking(cabin, STAY, full));
    }

    @Test
    @DisplayName("400 for more guests than the cabin sleeps")
    void refusesTooManyGuests() {
        int tooMany = cabin.sleeps() + 1;

        givenBody(Payload.stay(STAY).with("guests", tooMany)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.badRequest("Cabin %d sleeps %d, not %d"
                        .formatted(cabin.id(), cabin.sleeps(), tooMany)));
    }

    @Test
    @DisplayName("400 when the Idempotency-Key is missing")
    void refusesMissingKey() {
        givenBody(Payload.stay(STAY))
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.badField(
                        "Missing required header", IDEMPOTENCY_KEY, "is required"));
    }

    @Test
    @DisplayName("400 when the Idempotency-Key is blank")
    void refusesBlankKey() {
        givenBody(Payload.stay(STAY)).header(IDEMPOTENCY_KEY, "")
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.badRequest("Idempotency-Key must not be blank"));
    }

    @Test
    @DisplayName("a 64 character Idempotency-Key is accepted")
    void acceptsLongestKey() {
        String longest = newKey().repeat(2).substring(0, MAX_KEY_LENGTH);

        givenBody(Payload.stay(STAY)).header(IDEMPOTENCY_KEY, longest)
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .spec(Expected.booking(cabin, STAY));
    }

    @Test
    @DisplayName("400 for a 65 character Idempotency-Key")
    void refusesTooLongKey() {
        givenBody(Payload.stay(STAY)).header(IDEMPOTENCY_KEY, "k".repeat(MAX_KEY_LENGTH + 1))
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.badRequest("Idempotency-Key must be at most 64 characters"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"checkIn", "checkOut"})
    @DisplayName("400 when a date is missing")
    void refusesMissingDate(String field) {
        givenBody(Payload.stay(STAY).without(field)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.badField("Invalid request", field, "must not be null"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"1234567", "12345678901234567890"})
    @DisplayName("the shortest and longest phone numbers, 7 and 20 digits, are accepted")
    void acceptsPhoneAtTheLimits(String phone) {
        Payload payload = Payload.stay(STAY).with("phone", phone);

        givenBody(payload).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .spec(Expected.booking(cabin, STAY, payload));
    }

    @ParameterizedTest(name = "{0} = \"{1}\"")
    @CsvSource({
        "guests,    0,           must be greater than or equal to 1",
        "guestName, '   ',       must not be blank",
        "phone,     call me,     'must be 7 to 20 digits or spaces, with an optional +'",
        "phone,     123456,      'must be 7 to 20 digits or spaces, with an optional +'",
        "phone,     123456789012345678901, 'must be 7 to 20 digits or spaces, with an optional +'"
    })
    @DisplayName("400 naming the field when a value is not allowed")
    void refusesInvalidValue(String field, String value, String problem) {
        givenBody(Payload.stay(STAY).with(field, value)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.badField("Invalid request", field, problem));
    }

    @ParameterizedTest(name = "{0} = \"{1}\"")
    @CsvSource({
        "checkIn, 2030-13-01",
        "checkOut, tomorrow",
        "guests, three"
    })
    @DisplayName("400 naming the field when a value has the wrong type")
    void refusesUnreadableValue(String field, String value) {
        givenBody(Payload.stay(STAY).with(field, value)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.badField(
                        "Malformed request body", field, "has an invalid value"));
    }

    @Test
    @DisplayName("400 when the body is not valid JSON")
    void refusesBrokenJson() {
        givenApi().contentType(ContentType.JSON).body("{\"checkIn\":")
                .header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.badRequest("Malformed request body"));
    }

    @ParameterizedTest(name = "{0} to {1}")
    @CsvSource({"2030-07-04, 2030-07-04", "2030-07-04, 2030-07-01"})
    @DisplayName("400 when check-out is not after check-in")
    void refusesStayWithoutNights(String checkIn, String checkOut) {
        givenBody(Payload.stay(Stay.of(checkIn, checkOut))).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.badRequest("Check-out must be after check-in"));
    }

    @Test
    @DisplayName("404 for an unknown cabin")
    void refusesUnknownCabin() {
        givenBody(Payload.stay(STAY)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, UNKNOWN_ID)
                .then().spec(Expected.notFound("Cabin", UNKNOWN_ID));
    }
}
