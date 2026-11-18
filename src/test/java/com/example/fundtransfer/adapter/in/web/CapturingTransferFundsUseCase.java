package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;

/**
 * Fake use case for web slice tests: remembers the last command and answers with a preset result or exception.
 */
class CapturingTransferFundsUseCase implements TransferFundsUseCase {

    private TransferFundsCommand lastCommand;
    private TransferResult result;
    private RuntimeException failure;

    /** The fake is a singleton bean of the slice context: forget everything between tests. */
    void reset() {
        lastCommand = null;
        result = null;
        failure = null;
    }

    void willReturn(TransferResult result) {
        this.result = result;
    }

    void willThrow(RuntimeException failure) {
        this.failure = failure;
    }

    TransferFundsCommand lastCommand() {
        return lastCommand;
    }

    @Override
    public TransferResult transfer(TransferFundsCommand command) {
        this.lastCommand = command;
        if (failure != null) {
            throw failure;
        }
        return result;
    }
}
