package com.example.fundtransfer.domain;

/** R1: the amount must be greater than zero. */
public class AmountNotPositiveException extends TransferRejectedException {

    public AmountNotPositiveException() {
        super(RejectionReason.AMOUNT_NOT_POSITIVE);
    }
}
