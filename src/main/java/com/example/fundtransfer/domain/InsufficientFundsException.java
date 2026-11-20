package com.example.fundtransfer.domain;

/** R5, D13: the source balance does not cover the amount. The reason never states the balance. */
public class InsufficientFundsException extends TransferRejectedException {

    public InsufficientFundsException() {
        super(RejectionReason.INSUFFICIENT_FUNDS);
    }
}
