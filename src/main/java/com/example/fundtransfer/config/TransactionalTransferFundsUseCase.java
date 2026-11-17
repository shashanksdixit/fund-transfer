package com.example.fundtransfer.config;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Runs the transfer-funds use case in one transaction, so debit and credit happen together or not at all (D23).
 * The transaction boundary is the use-case boundary; it lives here because the application layer is Spring-free.
 */
class TransactionalTransferFundsUseCase implements TransferFundsUseCase {

    private final TransferFundsUseCase delegate;
    private final TransactionOperations transactions;

    TransactionalTransferFundsUseCase(TransferFundsUseCase delegate, TransactionOperations transactions) {
        this.delegate = delegate;
        this.transactions = transactions;
    }

    @Override
    public TransferResult transfer(TransferFundsCommand command) {
        return transactions.execute(status -> delegate.transfer(command));
    }
}
