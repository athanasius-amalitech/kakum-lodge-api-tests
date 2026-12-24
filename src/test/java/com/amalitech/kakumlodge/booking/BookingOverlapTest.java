package com.amalitech.kakumlodge.booking;

import static com.amalitech.kakumlodge.support.LodgeApi.BOOKING;
import static com.amalitech.kakumlodge.support.LodgeApi.BOOKINGS;
import static com.amalitech.kakumlodge.support.LodgeApi.CABIN_BOOKINGS;
import static com.amalitech.kakumlodge.support.LodgeApi.IDEMPOTENCY_KEY;
import static com.amalitech.kakumlodge.support.LodgeApi.assertCabinHasBookings;
import static com.amalitech.kakumlodge.support.LodgeApi.givenApi;
import static com.amalitech.kakumlodge.support.LodgeApi.givenBody;
import static com.amalitech.kakumlodge.support.LodgeApi.newBooking;
import static com.amalitech.kakumlodge.support.LodgeApi.newCabin;
import static com.amalitech.kakumlodge.support.LodgeApi.newKey;
import static com.amalitech.kakumlodge.support.RacingBookings.ROUNDS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;

import com.amalitech.kakumlodge.support.Cabin;
import com.amalitech.kakumlodge.support.Expected;
import com.amalitech.kakumlodge.support.Payload;
import com.amalitech.kakumlodge.support.RacingBookings;
import com.amalitech.kakumlodge.support.RacingBookings.Answer;
import com.amalitech.kakumlodge.support.Stay;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Epic("Bookings")
@Feature("Conflict check: a cabin is never booked twice for one night")
@Severity(SeverityLevel.BLOCKER)
@DisplayName("Conflict check")
class BookingOverlapTest {

    private static final Stay TAKEN = Stay.of("2030-05-10", "2030-05-15");
    private static final Stay FREE = Stay.of("2030-06-10", "2030-06-15");

    private Cabin cabin;

    @BeforeEach
    void addCabin() {
        cabin = newCabin();
    }

    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource({
        "the same dates,              2030-05-10, 2030-05-15",
        "inside the taken stay,       2030-05-11, 2030-05-13",
        "around the taken stay,       2030-05-08, 2030-05-17",
        "over the first night only,   2030-05-08, 2030-05-11",
        "over the last night only,    2030-05-14, 2030-05-18"
    })
    @DisplayName("overlapping dates are refused with 409 and nothing is booked")
    void overlapIsRefused(String overlap, String checkIn, String checkOut) {
        newBooking(cabin, TAKEN);
        Stay wanted = Stay.of(checkIn, checkOut);

        givenBody(Payload.stay(wanted)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.overlap(cabin, wanted));

        assertCabinHasBookings(cabin, 1);
    }

    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource({
        "arriving on the check-out day, 2030-05-15, 2030-05-17",
        "leaving on the check-in day,   2030-05-08, 2030-05-10"
    })
    @DisplayName("back-to-back stays are both accepted")
    void backToBackStaysAreAccepted(String neighbour, String checkIn, String checkOut) {
        newBooking(cabin, TAKEN);
        Stay backToBack = Stay.of(checkIn, checkOut);

        givenBody(Payload.stay(backToBack)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .spec(Expected.booking(cabin, backToBack));

        assertCabinHasBookings(cabin, 2);
    }

    @Test
    @DisplayName("the same dates in another cabin are accepted")
    void anotherCabinIsNotAffected() {
        newBooking(newCabin(), TAKEN);

        givenBody(Payload.stay(TAKEN)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .spec(Expected.booking(cabin, TAKEN));
    }

    @Test
    @DisplayName("ten guests racing for the same dates: one gets them, nine get 409")
    void onlyOneRacingGuestGetsTheDates() {
        for (int round = 0; round < ROUNDS; round++) {
            Payload payload = Payload.stay(TAKEN.plusMonths(round));

            List<Answer> answers = RacingBookings.withDifferentKeys(cabin, payload);

            assertThat("statuses in round " + round,
                    answers.stream().map(Answer::status).sorted().toList(),
                    contains(201, 409, 409, 409, 409, 409, 409, 409, 409, 409));
        }

        assertCabinHasBookings(cabin, ROUNDS);
    }

    @Test
    @DisplayName("the front desk's POST /api/bookings refuses an overlap too")
    void frontDeskCreateRefusesOverlap() {
        newBooking(cabin, TAKEN);

        givenBody(Payload.booking(cabin, TAKEN))
                .when().post(BOOKINGS)
                .then().spec(Expected.overlap(cabin, TAKEN));

        assertCabinHasBookings(cabin, 1);
    }

    @Test
    @DisplayName("PUT cannot move a booking onto taken dates, and leaves it as it was")
    void updateRefusesOverlap() {
        newBooking(cabin, TAKEN);
        long id = newBooking(cabin, FREE);

        givenBody(Payload.booking(cabin, TAKEN))
                .when().put(BOOKING, id)
                .then().spec(Expected.overlap(cabin, TAKEN));

        assertBookingIsStillFor(id, FREE);
    }

    @Test
    @DisplayName("PATCH cannot move a booking onto taken dates, and leaves it as it was")
    void patchRefusesOverlap() {
        newBooking(cabin, TAKEN);
        long id = newBooking(cabin, FREE);
        Payload newDates = Payload.stay(TAKEN)
                .without("guests").without("guestName").without("phone");

        givenBody(newDates)
                .when().patch(BOOKING, id)
                .then().spec(Expected.overlap(cabin, TAKEN));

        assertBookingIsStillFor(id, FREE);
    }

    @Test
    @DisplayName("a booking can be moved to dates that overlap only itself")
    void bookingDoesNotClashWithItself() {
        long id = newBooking(cabin, TAKEN);
        Stay longer = Stay.of("2030-05-10", "2030-05-16");

        givenBody(Payload.booking(cabin, longer))
                .when().put(BOOKING, id)
                .then().statusCode(200)
                .spec(Expected.booking(cabin, longer));
    }

    @Test
    @DisplayName("cancelling a booking frees its dates")
    void cancellingFreesTheDates() {
        long id = newBooking(cabin, TAKEN);
        givenApi().when().delete(BOOKING, id).then().statusCode(204);

        givenBody(Payload.stay(TAKEN)).header(IDEMPOTENCY_KEY, newKey())
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .spec(Expected.booking(cabin, TAKEN));
    }

    private void assertBookingIsStillFor(long id, Stay stay) {
        givenApi()
                .when().get(BOOKING, id)
                .then().statusCode(200)
                .spec(Expected.booking(cabin, stay));
    }
}
