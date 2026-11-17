package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;

/**
 * Fake use case for web slice tests: remembers the last command and answers with a preset result.
 */
class CapturingTransferFundsUseCase implements TransferFundsUseCase {

    private TransferFundsCommand lastCommand;
    private TransferResult result;

    void willReturn(TransferResult result) {
        this.result = result;
    }

    TransferFundsCommand lastCommand() {
        return lastCommand;
    }

    @Override
    public TransferResult transfer(TransferFundsCommand command) {
        this.lastCommand = command;
        return result;
    }
}
