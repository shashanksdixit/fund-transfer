package com.example.fundtransfer.adapter.out.system;

import com.example.fundtransfer.application.port.out.TimeSource;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Implements the {@link TimeSource} out port with the {@link Clock} bean.
 */
public class ClockTimeSource implements TimeSource {

    private final Clock clock;

    public ClockTimeSource(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Instant now() {
        // T1 / A13: second precision, once at the source: stored, returned and replayed executedAt are identical
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
