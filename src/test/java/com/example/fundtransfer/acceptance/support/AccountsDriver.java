package com.example.fundtransfer.acceptance.support;

import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.AccountStatus;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import java.math.BigDecimal;

/**
 * Seeds the spec's reference accounts and reads balances through the {@link AccountRepository} out port.
 * The only acceptance-test class allowed to use production types.
 */
public class AccountsDriver {

    private final AccountRepository accounts;

    public AccountsDriver(AccountRepository accounts) {
        this.accounts = accounts;
    }

    /** Reference data "Accounts" table of doc/spec/transfer-funds.md. */
    public void givenReferenceAccounts() {
        givenAccount("ACC-1001", Currency.INR, "100000.00", AccountStatus.ACTIVE, "25000.00");
        givenAccount("ACC-1002", Currency.INR, "5000.00", AccountStatus.ACTIVE, "25000.00");
        givenAccount("ACC-2001", Currency.INR, "2000.00", AccountStatus.ACTIVE, "10000.00");
        givenAccount("ACC-3001", Currency.INR, "1000.00", AccountStatus.FROZEN, "25000.00");
        givenAccount("ACC-4001", Currency.USD, "1000.00", AccountStatus.ACTIVE, "1000.00");
    }

    /** Balance as "amount-with-2-decimals currency", e.g. "98765.44 INR". */
    public String balanceOf(String accountId) {
        Account account = accounts.findById(new AccountId(accountId))
                .orElseThrow(() -> new IllegalStateException("no account " + accountId));
        Money balance = account.balance();
        return balance.amount().toPlainString() + " " + balance.currency().name();
    }

    private void givenAccount(String id, Currency currency, String balance, AccountStatus status, String dailyLimit) {
        accounts.save(new Account(
                new AccountId(id),
                new Money(new BigDecimal(balance), currency),
                status,
                new Money(new BigDecimal(dailyLimit), currency)));
    }
}
