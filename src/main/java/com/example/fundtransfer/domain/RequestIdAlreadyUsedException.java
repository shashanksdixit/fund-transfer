package com.example.fundtransfer.domain;

/** R8, D8: the request identifier belongs to an accepted transfer with different details. */
public class RequestIdAlreadyUsedException extends TransferRejectedException {

    public RequestIdAlreadyUsedException() {
        super(RejectionReason.REQUEST_ID_ALREADY_USED);
    }
}
