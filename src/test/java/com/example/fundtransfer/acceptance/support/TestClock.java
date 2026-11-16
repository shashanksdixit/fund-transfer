package com.example.fundtransfer.acceptance.support;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Mutable clock for acceptance tests, in the spec's time zone (Asia/Kolkata).
 * Exposed as the {@code @Primary} {@link Clock} bean; reset to the spec's "current date/time" before each test.
 */
public class TestClock extends Clock {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    /** Spec reference data: current date/time 2026-11-15 10:00 Asia/Kolkata. */
    public static final LocalDateTime SPEC_NOW = LocalDateTime.of(2026, 11, 15, 10, 0);

    private volatile Instant now = toInstant(SPEC_NOW);

    public void reset() {
        setTo(SPEC_NOW);
    }

    /** Moves the clock to the given wall-clock time in Asia/Kolkata. */
    public void setTo(LocalDateTime kolkataTime) {
        this.now = toInstant(kolkataTime);
    }

    @Override
    public Instant instant() {
        return now;
    }

    @Override
    public ZoneId getZone() {
        return ZONE;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(now, zone);
    }

    private static Instant toInstant(LocalDateTime kolkataTime) {
        return kolkataTime.atZone(ZONE).toInstant();
    }
}
