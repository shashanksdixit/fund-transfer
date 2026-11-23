package com.example.fundtransfer.domain;

/**
 * A transfer broke a business rule; exactly one {@link RejectionReason} is reported (D10).
 * Unchecked, so the transaction decorator rolls back.
 */
public abstract class TransferRejectedException extends RuntimeException {

    private final RejectionReason reason;

    protected TransferRejectedException(RejectionReason reason) {
        super(reason.text());
        this.reason = reason;
    }

    public RejectionReason reason() {
        return reason;
    }
}
