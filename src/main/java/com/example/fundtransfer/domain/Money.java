package com.example.fundtransfer.domain;

import java.math.BigDecimal;

/**
 * An amount in a currency, always with exactly 2 decimal places (all supported currencies use 2).
 * Use {@link TransferAmount#of(BigDecimal, Currency)} to turn raw input into Money.
 */
public record Money(BigDecimal amount, Currency currency) {

    private static final int SCALE = 2;

    public Money {
        if (amount.scale() != SCALE) {
            throw new IllegalArgumentException("Money must have scale " + SCALE + ", was " + amount.toPlainString());
        }
    }

    public Money plus(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money minus(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    public boolean isAtLeast(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) >= 0;
    }

    /** Mixing currencies is a programming error, not a business rejection. */
    private void requireSameCurrency(Money other) {
        if (other.currency != currency) {
            throw new IllegalArgumentException("currency mismatch: " + currency + " and " + other.currency);
        }
    }
}
