package com.example.fundtransfer.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class BusinessDayTest {

    /** D6: the calendar day 00:00-24:00 in Asia/Kolkata (UTC+05:30). */
    @Test
    void day_containing_an_instant_runs_from_midnight_to_midnight_in_the_bank_zone() {
        Instant tenOClockKolkata = Instant.parse("2026-11-15T04:30:00Z");

        BusinessDay day = BusinessDay.containing(tenOClockKolkata);

        assertThat(day).isEqualTo(new BusinessDay(
                Instant.parse("2026-11-14T18:30:00Z"),
                Instant.parse("2026-11-15T18:30:00Z")));
    }

    @Test
    void contains_its_start_but_not_its_end() {
        BusinessDay day = new BusinessDay(Instant.parse("2026-11-14T18:30:00Z"), Instant.parse("2026-11-15T18:30:00Z"));

        assertThat(day.contains(Instant.parse("2026-11-14T18:30:00Z"))).as("start").isTrue();
        assertThat(day.contains(Instant.parse("2026-11-14T18:29:59.999Z"))).as("just before start").isFalse();
        assertThat(day.contains(Instant.parse("2026-11-15T18:29:59.999Z"))).as("just before end").isTrue();
        assertThat(day.contains(Instant.parse("2026-11-15T18:30:00Z"))).as("end").isFalse();
    }
}
