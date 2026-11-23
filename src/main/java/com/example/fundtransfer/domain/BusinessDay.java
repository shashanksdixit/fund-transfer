package com.example.fundtransfer.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * A calendar day of the bank (D6): from {@code start} (inclusive) to {@code end} (exclusive),
 * midnight to midnight in the bank's time zone.
 */
public record BusinessDay(Instant start, Instant end) {

    /** The bank's one time zone (spec glossary "Day", D6). */
    public static final ZoneId BANK_ZONE = ZoneId.of("Asia/Kolkata");

    public static BusinessDay containing(Instant instant) {
        LocalDate date = LocalDate.ofInstant(instant, BANK_ZONE);
        return new BusinessDay(
                date.atStartOfDay(BANK_ZONE).toInstant(),
                date.plusDays(1).atStartOfDay(BANK_ZONE).toInstant());
    }

    /** Start inclusive, end exclusive: midnight belongs to the day it starts. */
    public boolean contains(Instant instant) {
        return !instant.isBefore(start) && instant.isBefore(end);
    }
}
