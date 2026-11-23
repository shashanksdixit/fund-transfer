package com.example.fundtransfer.domain;

/** R4, D19: the transfer currency does not match the source account's currency. */
public class SourceCurrencyMismatchException extends TransferRejectedException {

    public SourceCurrencyMismatchException() {
        super(RejectionReason.SOURCE_CURRENCY_MISMATCH);
    }
}
