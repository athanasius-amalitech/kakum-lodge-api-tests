package com.amalitech.kakumlodge.support;

import java.math.BigDecimal;

/** The values a test sends when it does not care which valid value is used. */
public final class SampleData {

    public static final String GUEST_NAME = "Ama Mensah";
    public static final String PHONE = "+233 24 123 4567";
    public static final int GUESTS = 2;

    public static final String CABIN_NAME = "Test cabin";
    public static final int CABIN_SLEEPS = 4;
    public static final BigDecimal CABIN_NIGHTLY_RATE = new BigDecimal("750.50");

    private SampleData() {
    }
}
