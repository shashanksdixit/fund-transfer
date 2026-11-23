package com.example.fundtransfer.domain;

import java.math.BigDecimal;

/**
 * The amount of a transfer: a {@link Money} that satisfies R1, normalised to 2 decimal places (D14).
 * {@link #of(BigDecimal, Currency)} is the only place where raw input becomes a checked Money.
 */
public record TransferAmount(Money value) {

    /** All supported currencies use 2 decimal places (R1 note). */
    private static final int DECIMAL_PLACES = 2;

    public TransferAmount {
        if (value.amount().signum() <= 0) {
            throw new AmountNotPositiveException();
        }
    }

    /** R1: checks the raw amount (not positive before too many decimals) and normalises it (D14). */
    public static TransferAmount of(BigDecimal amount, Currency currency) {
        if (amount.signum() <= 0) {
            throw new AmountNotPositiveException();
        }
        if (amount.stripTrailingZeros().scale() > DECIMAL_PLACES) {
            throw new AmountTooManyDecimalsException();
        }
        return new TransferAmount(new Money(amount.setScale(DECIMAL_PLACES), currency));
    }
}
