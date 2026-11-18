package com.example.fundtransfer.domain;

/** R2: the source account does not exist. */
public class SourceAccountNotFoundException extends TransferRejectedException {

    public SourceAccountNotFoundException() {
        super(RejectionReason.SOURCE_ACCOUNT_NOT_FOUND);
    }
}
