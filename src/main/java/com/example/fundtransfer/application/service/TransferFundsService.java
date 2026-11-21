package com.example.fundtransfer.application.service;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.application.port.out.TimeSource;
import com.example.fundtransfer.application.port.out.TransferIdGenerator;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.DailyLimitExceededException;
import com.example.fundtransfer.domain.DestinationAccountCannotReceiveException;
import com.example.fundtransfer.domain.InsufficientFundsException;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.SameAccountException;
import com.example.fundtransfer.domain.SourceAccountFrozenException;
import com.example.fundtransfer.domain.SourceAccountNotFoundException;
import com.example.fundtransfer.domain.SourceCurrencyMismatchException;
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
        requireDifferentAccounts(source, destination);
        requireSameCurrency(source, destination, command.currency());
        requireSufficientFunds(source, amount);
        requireWithinDailyLimit(source, amount);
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

    /** R3, D10: checked after R2; identifiers are compared exactly as written (D18). */
    private static void requireDifferentAccounts(Account source, Account destination) {
        if (source.id().equals(destination.id())) {
            throw new SameAccountException();
        }
    }

    /**
     * R4, D19: checked after R3 and before any balance changes. The source is checked before the destination;
     * a destination mismatch gives the one neutral reason (D17).
     */
    private static void requireSameCurrency(Account source, Account destination, Currency currency) {
        if (source.balance().currency() != currency) {
            throw new SourceCurrencyMismatchException();
        }
        if (destination.balance().currency() != currency) {
            throw new DestinationAccountCannotReceiveException();
        }
    }

    /** R5, D10: checked after R4 (the amount is then in the source currency) and before any balance changes. */
    private static void requireSufficientFunds(Account source, Money amount) {
        if (!source.covers(amount)) {
            throw new InsufficientFundsException();
        }
    }

    /**
     * R6, D10: checked after R5. No transfers are stored yet (T4), so the day's total is this amount alone.
     * The reason never states the remaining limit (D21).
     */
    private static void requireWithinDailyLimit(Account source, Money amount) {
        if (!source.allowsDailyTotal(amount)) {
            throw new DailyLimitExceededException();
        }
    }

    /** R2, D17: any destination problem gives the one neutral reason. */
    private Account destinationAccount(AccountId id) {
        return accounts.findById(id)
                .filter(Account::canReceive)
                .orElseThrow(DestinationAccountCannotReceiveException::new);
    }
}
