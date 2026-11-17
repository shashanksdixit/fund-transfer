package com.example.fundtransfer.application.service;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.application.port.out.TimeSource;
import com.example.fundtransfer.application.port.out.TransferIdGenerator;
import com.example.fundtransfer.domain.Account;

public class TransferFundsService implements TransferFundsUseCase {

    private final AccountRepository accounts;
    private final TimeSource timeSource;
    private final TransferIdGenerator transferIds;

    public TransferFundsService(AccountRepository accounts, TimeSource timeSource, TransferIdGenerator transferIds) {
        this.accounts = accounts;
        this.timeSource = timeSource;
        this.transferIds = transferIds;
    }

    @Override
    public TransferResult transfer(TransferFundsCommand command) {
        Account source = accounts.findById(command.sourceAccountId()).orElseThrow();
        Account destination = accounts.findById(command.destinationAccountId()).orElseThrow();
        accounts.save(source.debit(command.amount()));
        accounts.save(destination.credit(command.amount()));
        return new TransferResult(transferIds.next(), command.requestId(), command.sourceAccountId(),
                command.destinationAccountId(), command.amount(), timeSource.now());
    }
}
