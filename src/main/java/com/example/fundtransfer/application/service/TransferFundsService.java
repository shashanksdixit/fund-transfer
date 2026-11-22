package com.example.fundtransfer.application.service;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.application.port.out.TimeSource;
import com.example.fundtransfer.application.port.out.TransferIdGenerator;
import com.example.fundtransfer.application.port.out.TransferRepository;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.BusinessDay;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.DailyLimitExceededException;
import com.example.fundtransfer.domain.DestinationAccountCannotReceiveException;
import com.example.fundtransfer.domain.InsufficientFundsException;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestIdAlreadyUsedException;
import com.example.fundtransfer.domain.SameAccountException;
import com.example.fundtransfer.domain.SourceAccountFrozenException;
import com.example.fundtransfer.domain.SourceAccountNotFoundException;
import com.example.fundtransfer.domain.SourceCurrencyMismatchException;
import com.example.fundtransfer.domain.Transfer;
import com.example.fundtransfer.domain.TransferAmount;
import java.time.Instant;
import java.util.Optional;

public class TransferFundsService implements TransferFundsUseCase {

    private final AccountRepository accounts;
    private final TransferRepository transfers;
    private final TimeSource timeSource;
    private final TransferIdGenerator transferIds;

    public TransferFundsService(AccountRepository accounts, TransferRepository transfers, TimeSource timeSource,
            TransferIdGenerator transferIds) {
        this.accounts = accounts;
        this.transfers = transfers;
        this.timeSource = timeSource;
        this.transferIds = transferIds;
    }

    @Override
    public TransferResult transfer(TransferFundsCommand command) {
        Optional<Transfer> original = originalOf(command);
        if (original.isPresent()) {
            return TransferResult.replayOf(original.get());
        }
        Instant now = timeSource.now();
        Money amount = TransferAmount.of(command.amount(), command.currency()).value();
        Account source = sourceAccount(command.sourceAccountId());
        Account destination = destinationAccount(command.destinationAccountId());
        requireDifferentAccounts(source, destination);
        requireSameCurrency(source, destination, command.currency());
        requireSufficientFunds(source, amount);
        requireWithinDailyLimit(source, amount, BusinessDay.containing(now));
        accounts.save(source.debit(amount));
        accounts.save(destination.credit(amount));
        Transfer transfer = new Transfer(transferIds.next(), command.requestId(), source.id(), destination.id(),
                amount, now);
        transfers.save(transfer);
        return TransferResult.from(transfer);
    }

    /**
     * R8, D10: checked first, on the raw request. The accepted transfer stored under this request id (bank-wide,
     * D12), if any; a stored transfer with different details rejects the request (D8). Only accepted transfers are
     * stored, so a rejected request id is evaluated again as new (D9).
     */
    private Optional<Transfer> originalOf(TransferFundsCommand command) {
        Optional<Transfer> original = transfers.findByRequestId(command.requestId());
        if (original.isPresent() && !original.get().matches(command.sourceAccountId(),
                command.destinationAccountId(), command.amount(), command.currency())) {
            throw new RequestIdAlreadyUsedException();
        }
        return original;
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
     * R6, D10: checked after R5. The day's total is what the source already sent today plus this amount; money
     * received does not count. The reason never states the remaining limit (D21).
     */
    private void requireWithinDailyLimit(Account source, Money amount, BusinessDay today) {
        Money sentToday = transfers.totalSentOn(source.id(), today, amount.currency());
        if (!source.allowsDailyTotal(sentToday.plus(amount))) {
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
