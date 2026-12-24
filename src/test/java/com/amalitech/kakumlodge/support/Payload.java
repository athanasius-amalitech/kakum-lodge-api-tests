package com.amalitech.kakumlodge.support;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A JSON request body. It is a map, not a typed record, so a test can also send what a well-behaved
 * client never would: a missing field, or text where a number belongs.
 */
public record Payload(Map<String, Object> fields) {

    /** The body for POST /api/cabins/{cabinId}/bookings, where the cabin is in the path. */
    public static Payload stay(Stay stay) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("checkIn", stay.checkIn().toString());
        fields.put("checkOut", stay.checkOut().toString());
        fields.put("guests", SampleData.GUESTS);
        fields.put("guestName", SampleData.GUEST_NAME);
        fields.put("phone", SampleData.PHONE);
        return new Payload(fields);
    }

    /** The body for POST and PUT on /api/bookings, where the cabin is in the body. */
    public static Payload booking(Cabin cabin, Stay stay) {
        return stay(stay).with("cabinId", cabin.id());
    }

    public static Payload cabin() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("name", SampleData.CABIN_NAME);
        fields.put("sleeps", SampleData.CABIN_SLEEPS);
        fields.put("nightlyRate", SampleData.CABIN_NIGHTLY_RATE);
        return new Payload(fields);
    }

    public Payload with(String field, Object value) {
        Map<String, Object> changed = new LinkedHashMap<>(fields);
        changed.put(field, value);
        return new Payload(changed);
    }

    public Payload without(String field) {
        Map<String, Object> changed = new LinkedHashMap<>(fields);
        changed.remove(field);
        return new Payload(changed);
    }
}
