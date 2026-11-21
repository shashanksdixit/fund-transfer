package com.example.fundtransfer.config;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import org.springframework.dao.OptimisticLockingFailureException;

/**
 * T8: re-runs the whole use case when a concurrent transfer changed an account it read (optimistic locking).
 * Wraps the transactional use case, so every attempt runs in its own new transaction and re-reads the accounts.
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
            } catch (OptimisticLockingFailureException e) {
                if (attempt == maxAttempts) {
                    throw e;
                }
            }
        }
    }
}
