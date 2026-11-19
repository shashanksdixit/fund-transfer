package com.example.fundtransfer.domain;

/** R3: the source and destination are the same account. */
public class SameAccountException extends TransferRejectedException {

    public SameAccountException() {
        super(RejectionReason.SAME_ACCOUNT);
    }
}
