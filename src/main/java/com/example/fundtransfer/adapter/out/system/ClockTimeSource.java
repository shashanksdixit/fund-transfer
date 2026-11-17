package com.example.fundtransfer.adapter.out.system;

import com.example.fundtransfer.application.port.out.TimeSource;
import java.time.Clock;
import java.time.Instant;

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
        return clock.instant();
    }
}
