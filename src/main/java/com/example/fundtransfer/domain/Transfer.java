package com.example.fundtransfer.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** An accepted transfer (R7): the amount moved from source to destination at {@code executedAt}. */
public record Transfer(TransferId id, RequestId requestId, AccountId source, AccountId destination, Money amount,
        Instant executedAt) {

    /**
     * R8, D8: whether a resubmission with these raw request details (accounts, amount, currency) is this transfer.
     * The raw amount is compared by value (D14): 1000.0 matches 1000.00.
     */
    public boolean matches(AccountId source, AccountId destination, BigDecimal amount, Currency currency) {
        return this.source.equals(source)
                && this.destination.equals(destination)
                && this.amount.amount().compareTo(amount) == 0
                && this.amount.currency() == currency;
    }
}
