package com.example.fundtransfer.application.service;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.application.port.out.TimeSource;
import com.example.fundtransfer.application.port.out.TransferIdGenerator;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.DestinationAccountCannotReceiveException;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.SourceAccountFrozenException;
import com.example.fundtransfer.domain.SourceAccountNotFoundException;
import com.example.fundtransfer.domain.TransferAmount;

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
        Money amount = TransferAmount.of(command.amount(), command.currency()).value();
        Account source = sourceAccount(command.sourceAccountId());
        Account destination = destinationAccount(command.destinationAccountId());
        accounts.save(source.debit(amount));
        accounts.save(destination.credit(amount));
        return new TransferResult(transferIds.next(), command.requestId(), command.sourceAccountId(),
                command.destinationAccountId(), amount, timeSource.now());
    }

    /** R2, D16: the source gets specific reasons, "does not exist" before "frozen". */
    private Account sourceAccount(AccountId id) {
        Account source = accounts.findById(id).orElseThrow(SourceAccountNotFoundException::new);
        if (!source.canSend()) {
            throw new SourceAccountFrozenException();
        }
        return source;
    }

    /** R2, D17: any destination problem gives the one neutral reason. */
    private Account destinationAccount(AccountId id) {
        return accounts.findById(id)
                .filter(Account::canReceive)
                .orElseThrow(DestinationAccountCannotReceiveException::new);
    }
}
