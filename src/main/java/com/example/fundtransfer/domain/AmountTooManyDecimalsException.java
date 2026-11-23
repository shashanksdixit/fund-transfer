package com.example.fundtransfer.domain;

/** R1: the amount has more than 2 decimal places (counted on the value, D14). */
public class AmountTooManyDecimalsException extends TransferRejectedException {

    public AmountTooManyDecimalsException() {
        super(RejectionReason.AMOUNT_TOO_MANY_DECIMALS);
    }
}
