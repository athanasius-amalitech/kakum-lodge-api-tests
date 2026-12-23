package com.amalitech.kakumlodge.booking;

import static com.amalitech.kakumlodge.support.LodgeApi.BOOKING;
import static com.amalitech.kakumlodge.support.LodgeApi.BOOKINGS;
import static com.amalitech.kakumlodge.support.LodgeApi.CABIN_BOOKINGS;
import static com.amalitech.kakumlodge.support.LodgeApi.HISTORY;
import static com.amalitech.kakumlodge.support.LodgeApi.IDEMPOTENCY_KEY;
import static com.amalitech.kakumlodge.support.LodgeApi.givenApi;
import static com.amalitech.kakumlodge.support.LodgeApi.givenBody;
import static com.amalitech.kakumlodge.support.LodgeApi.newCabin;
import static com.amalitech.kakumlodge.support.LodgeApi.newKey;
import static com.amalitech.kakumlodge.support.RacingBookings.ROUNDS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;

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
import io.restassured.response.Response;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@Epic("Bookings")
@Feature("Retry safety: a repeated request never books twice")
@Severity(SeverityLevel.BLOCKER)
@DisplayName("Retry safety")
class RetrySafetyTest {

    private static final Stay STAY = Stay.of("2030-03-10", "2030-03-13");
    private static final Stay OTHER_STAY = Stay.of("2030-04-10", "2030-04-12");

    private Cabin cabin;

    @BeforeEach
    void addCabin() {
        cabin = newCabin();
    }

    @Test
    @DisplayName("a retry with the same key returns the original booking and creates no second one")
    void retryCreatesNoDuplicate() {
        String key = newKey();
        Response original = book(cabin, key, Payload.stay(STAY));
        original.then().statusCode(201);

        givenBody(Payload.stay(STAY)).header(IDEMPOTENCY_KEY, key)
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .header("Location", equalTo(original.header("Location")))
                .body("", equalTo(original.jsonPath().getMap("")));

        assertCabinHasBookings(1);
        givenApi()
                .when().get(HISTORY, original.jsonPath().getLong("id"))
                .then().statusCode(200)
                .body("type", equalTo(List.of("CREATED")));
    }

    @Test
    @DisplayName("ten retries at the same moment still create one booking")
    void simultaneousRetriesCreateOneBooking() {
        for (int round = 0; round < ROUNDS; round++) {
            Payload payload = Payload.stay(STAY.plusMonths(round));

            List<Answer> answers = RacingBookings.withTheSameKey(cabin, payload);

            assertThat("statuses in round " + round,
                    answers.stream().map(Answer::status).toList(), everyItem(equalTo(201)));
            assertThat("different bookings returned in round " + round,
                    answers.stream().map(Answer::body).distinct().toList(), hasSize(1));
        }

        assertCabinHasBookings(ROUNDS);
    }

    @Test
    @DisplayName("a retry still returns the original after the booking was changed")
    void retryReplaysOriginalAfterChange() {
        String key = newKey();
        long id = book(cabin, key, Payload.stay(STAY)).jsonPath().getLong("id");
        givenBody(Payload.booking(cabin, OTHER_STAY))
                .when().put(BOOKING, id)
                .then().statusCode(200);

        givenBody(Payload.stay(STAY)).header(IDEMPOTENCY_KEY, key)
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .spec(Expected.booking(cabin, Payload.stay(STAY)))
                .body("id", Expected.equalsId(id));

        assertCabinHasBookings(1);
    }

    @Test
    @DisplayName("reusing a key for different dates is refused with 422")
    void keyReusedForDifferentDatesIsRefused() {
        String key = newKey();
        book(cabin, key, Payload.stay(STAY)).then().statusCode(201);

        givenBody(Payload.stay(OTHER_STAY)).header(IDEMPOTENCY_KEY, key)
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.keyReused());

        assertCabinHasBookings(1);
    }

    @Test
    @DisplayName("reusing a key for another cabin is refused with 422")
    void keyReusedForAnotherCabinIsRefused() {
        String key = newKey();
        Cabin otherCabin = newCabin();
        book(otherCabin, key, Payload.stay(STAY)).then().statusCode(201);

        givenBody(Payload.stay(STAY)).header(IDEMPOTENCY_KEY, key)
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().spec(Expected.keyReused());

        assertCabinHasBookings(0);
    }

    @Test
    @DisplayName("a key refused with 409 can be used again for free dates")
    void conflictDoesNotUseUpTheKey() {
        book(cabin, newKey(), Payload.stay(STAY)).then().statusCode(201);
        String key = newKey();
        book(cabin, key, Payload.stay(STAY)).then().statusCode(409);

        givenBody(Payload.stay(OTHER_STAY)).header(IDEMPOTENCY_KEY, key)
                .when().post(CABIN_BOOKINGS, cabin.id())
                .then().statusCode(201)
                .spec(Expected.booking(cabin, Payload.stay(OTHER_STAY)));

        assertCabinHasBookings(2);
    }

    private static Response book(Cabin cabin, String key, Payload payload) {
        return givenBody(payload).header(IDEMPOTENCY_KEY, key)
                .when().post(CABIN_BOOKINGS, cabin.id());
    }

    private void assertCabinHasBookings(int count) {
        givenApi().queryParam("cabinId", cabin.id())
                .when().get(BOOKINGS)
                .then().statusCode(200)
                .body("", hasSize(count));
    }
}
