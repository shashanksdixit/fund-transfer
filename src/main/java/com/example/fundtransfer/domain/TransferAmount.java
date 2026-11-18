package com.example.fundtransfer.domain;

/**
 * The amount of a transfer: a {@link Money} that satisfies R1, normalised to 2 decimal places (D14).
 */
public record TransferAmount(Money value) {

    /** All supported currencies use 2 decimal places (R1 note). */
    private static final int DECIMAL_PLACES = 2;

    public TransferAmount {
        if (value.amount().signum() <= 0) {
            throw new AmountNotPositiveException();
        }
        if (value.amount().stripTrailingZeros().scale() > DECIMAL_PLACES) {
            throw new AmountTooManyDecimalsException();
        }
        value = new Money(value.amount().setScale(DECIMAL_PLACES), value.currency());
    }
}
