package com.example.fundtransfer.domain;

import java.time.Instant;

/** An accepted transfer (R7): the amount moved from source to destination at {@code executedAt}. */
public record Transfer(TransferId id, RequestId requestId, AccountId source, AccountId destination, Money amount,
        Instant executedAt) {
}
