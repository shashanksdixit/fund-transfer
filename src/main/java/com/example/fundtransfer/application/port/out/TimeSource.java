package com.example.fundtransfer.application.port.out;

import java.time.Instant;

public interface TimeSource {

    Instant now();
}
