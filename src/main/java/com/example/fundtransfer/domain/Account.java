package com.example.fundtransfer.domain;

public record Account(AccountId id, Money balance, AccountStatus status, Money dailyTransferLimit) {

    public Account debit(Money amount) {
        return withBalance(balance.minus(amount));
    }

    public Account credit(Money amount) {
        return withBalance(balance.plus(amount));
    }

    private Account withBalance(Money newBalance) {
        return new Account(id, newBalance, status, dailyTransferLimit);
    }
}
