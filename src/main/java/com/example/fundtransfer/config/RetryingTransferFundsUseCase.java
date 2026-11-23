package com.example.fundtransfer.config;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.application.port.out.DuplicateRequestIdException;
import org.springframework.dao.OptimisticLockingFailureException;

/**
 * No lost update (R5): re-runs the whole use case when a concurrent transfer changed an account it read
 * (optimistic locking).
 * Wraps the transactional use case, so every attempt runs in its own new transaction and re-reads the accounts.
 * D25: also re-runs it when a simultaneous request stored the same request id first; the new attempt finds that
 * transfer and replays it, or rejects a request with other details (R8). Only these two failures are retried.
 * After {@code maxAttempts} the last failure propagates.
 */
class RetryingTransferFundsUseCase implements TransferFundsUseCase {

    private final TransferFundsUseCase delegate;
    private final int maxAttempts;

    RetryingTransferFundsUseCase(TransferFundsUseCase delegate, int maxAttempts) {
        this.delegate = delegate;
        this.maxAttempts = maxAttempts;
    }

    @Override
    public TransferResult transfer(TransferFundsCommand command) {
        for (int attempt = 1; ; attempt++) {
            try {
                return delegate.transfer(command);
            } catch (OptimisticLockingFailureException | DuplicateRequestIdException e) {
                if (attempt == maxAttempts) {
                    throw e;
                }
            }
        }
    }
}
