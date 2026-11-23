package com.example.fundtransfer.application.port.out;

/**
 * D25: thrown by {@link TransferRepository#save} when a transfer with the same request id is already stored, i.e.
 * a simultaneous request with this request id won the race. Not a business rejection: the use case is re-run in a
 * new transaction, which then finds the stored transfer (R8).
 */
public class DuplicateRequestIdException extends RuntimeException {

    public DuplicateRequestIdException() {
        super("a transfer with this request id is already stored");
    }

    public DuplicateRequestIdException(Throwable cause) {
        super("a transfer with this request id is already stored", cause);
    }
}
