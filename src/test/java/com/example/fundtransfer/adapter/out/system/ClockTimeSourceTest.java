package com.example.fundtransfer.adapter.out.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class ClockTimeSourceTest {

    @Test
    void now_reads_the_injected_clock() {
        Instant instant = Instant.parse("2026-11-15T04:30:00Z");
        ClockTimeSource timeSource = new ClockTimeSource(Clock.fixed(instant, ZoneId.of("Asia/Kolkata")));

        assertThat(timeSource.now()).isEqualTo(instant);
    }
}
