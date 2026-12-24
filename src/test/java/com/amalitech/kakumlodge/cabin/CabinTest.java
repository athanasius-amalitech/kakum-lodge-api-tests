package com.amalitech.kakumlodge.cabin;

import static com.amalitech.kakumlodge.support.LodgeApi.BASE_URI;
import static com.amalitech.kakumlodge.support.LodgeApi.CABIN;
import static com.amalitech.kakumlodge.support.LodgeApi.CABINS;
import static com.amalitech.kakumlodge.support.LodgeApi.UNKNOWN_ID;
import static com.amalitech.kakumlodge.support.LodgeApi.givenApi;
import static com.amalitech.kakumlodge.support.LodgeApi.givenBody;
import static com.amalitech.kakumlodge.support.LodgeApi.newCabin;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

import com.amalitech.kakumlodge.support.Expected;
import com.amalitech.kakumlodge.support.Payload;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.restassured.response.Response;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Epic("Cabins")
@Feature("Manage cabins")
@DisplayName("Cabins")
class CabinTest {

    @Test
    @DisplayName("GET list: 200 and includes a cabin just added")
    void listsCabins() {
        long id = newCabin().id();

        givenApi()
                .when().get(CABINS)
                .then().statusCode(200)
                .body("id", hasItem(Math.toIntExact(id)));
    }

    @Test
    @DisplayName("GET: 200 with the cabin")
    void returnsCabin() {
        long id = newCabin().id();

        givenApi()
                .when().get(CABIN, id)
                .then().statusCode(200)
                .spec(Expected.cabin(Payload.cabin()))
                .body("id", Expected.equalsId(id));
    }

    @Test
    @DisplayName("GET: 404 for an unknown cabin")
    void getRefusesUnknownCabin() {
        givenApi()
                .when().get(CABIN, UNKNOWN_ID)
                .then().spec(Expected.notFound("Cabin", UNKNOWN_ID));
    }

    @Test
    @DisplayName("GET: 400 when the id is not a number")
    void getRefusesInvalidId() {
        givenApi()
                .when().get(CABIN, "abc")
                .then().spec(Expected.badField("Invalid request", "id", "has an invalid value"));
    }

    @Test
    @DisplayName("POST: 201 with the cabin and its Location")
    void createsCabin() {
        Response created = givenBody(Payload.cabin()).when().post(CABINS);

        long id = created.then().statusCode(201)
                .spec(Expected.cabin(Payload.cabin()))
                .extract().jsonPath().getLong("id");
        created.then().header("Location", equalTo(BASE_URI + "/api/cabins/" + id));
    }

    @ParameterizedTest(name = "{0} = \"{1}\"")
    @CsvSource({
        "name,        '  ', must not be blank",
        "sleeps,      0,    must be greater than or equal to 1",
        "nightlyRate, -1,   must be greater than or equal to 0.00"
    })
    @DisplayName("POST: 400 naming the field when a value is not allowed")
    void createRefusesInvalidValue(String field, String value, String problem) {
        givenBody(Payload.cabin().with(field, value))
                .when().post(CABINS)
                .then().spec(Expected.badField("Invalid request", field, problem));
    }

    @Test
    @DisplayName("PUT: 200 with the change, and it is kept")
    void changesCabin() {
        long id = newCabin().id();
        Payload changed = Payload.cabin()
                .with("name", "Renamed").with("sleeps", 6)
                .with("nightlyRate", new BigDecimal("820.25"));

        givenBody(changed)
                .when().put(CABIN, id)
                .then().statusCode(200)
                .spec(Expected.cabin(changed))
                .body("id", Expected.equalsId(id));

        givenApi()
                .when().get(CABIN, id)
                .then().statusCode(200)
                .spec(Expected.cabin(changed));
    }

    @Test
    @DisplayName("PUT: 400 naming the field when a value is not allowed")
    void updateRefusesInvalidValue() {
        long id = newCabin().id();

        givenBody(Payload.cabin().with("sleeps", 0))
                .when().put(CABIN, id)
                .then().spec(Expected.badField("Invalid request", "sleeps",
                        "must be greater than or equal to 1"));
    }

    @Test
    @DisplayName("PUT: 404 for an unknown cabin")
    void updateRefusesUnknownCabin() {
        givenBody(Payload.cabin())
                .when().put(CABIN, UNKNOWN_ID)
                .then().spec(Expected.notFound("Cabin", UNKNOWN_ID));
    }

    @Test
    @DisplayName("DELETE: 204 with no body, and the cabin is gone")
    void removesCabin() {
        long id = newCabin().id();

        givenApi()
                .when().delete(CABIN, id)
                .then().statusCode(204)
                .body(equalTo(""));

        givenApi()
                .when().get(CABIN, id)
                .then().spec(Expected.notFound("Cabin", id));
    }

    @Test
    @DisplayName("DELETE: 404 for an unknown cabin")
    void deleteRefusesUnknownCabin() {
        givenApi()
                .when().delete(CABIN, UNKNOWN_ID)
                .then().spec(Expected.notFound("Cabin", UNKNOWN_ID));
    }

    @Test
    @DisplayName("DELETE: 400 when the id is not a number")
    void deleteRefusesInvalidId() {
        givenApi()
                .when().delete(CABIN, "abc")
                .then().spec(Expected.badField("Invalid request", "id", "has an invalid value"));
    }
}
