package com.example.fundtransfer.domain;

/** R2: the source account is frozen. */
public class SourceAccountFrozenException extends TransferRejectedException {

    public SourceAccountFrozenException() {
        super(RejectionReason.SOURCE_ACCOUNT_FROZEN);
    }
}
