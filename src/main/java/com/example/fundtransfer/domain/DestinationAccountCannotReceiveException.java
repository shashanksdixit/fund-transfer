package com.example.fundtransfer.domain;

/** R2, R4: the destination account cannot receive transfers (one neutral reason for any destination problem, D17). */
public class DestinationAccountCannotReceiveException extends TransferRejectedException {

    public DestinationAccountCannotReceiveException() {
        super(RejectionReason.DESTINATION_ACCOUNT_CANNOT_RECEIVE);
    }
}
