package com.amalitech.kakumlodge.support;

import java.time.LocalDate;
import java.util.List;

/** The dates of a stay. The guest leaves on the check-out date, so it is not a night. */
public record Stay(LocalDate checkIn, LocalDate checkOut) {

    public static Stay of(String checkIn, String checkOut) {
        return new Stay(LocalDate.parse(checkIn), LocalDate.parse(checkOut));
    }

    public Stay plusMonths(int months) {
        return new Stay(checkIn.plusMonths(months), checkOut.plusMonths(months));
    }

    public List<String> nights() {
        return checkIn.datesUntil(checkOut).map(LocalDate::toString).toList();
    }
}
