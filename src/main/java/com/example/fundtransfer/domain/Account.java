package com.example.fundtransfer.domain;

public record Account(AccountId id, Money balance, AccountStatus status, Money dailyTransferLimit) {

    public Account debit(Money amount) {
        return withBalance(balance.minus(amount));
    }

    public Account credit(Money amount) {
        return withBalance(balance.plus(amount));
    }

    /** R2, D5: only an ACTIVE account can send; a FROZEN one cannot. */
    public boolean canSend() {
        return status == AccountStatus.ACTIVE;
    }

    /** R2, D5: only an ACTIVE account can receive; a FROZEN one cannot. */
    public boolean canReceive() {
        return status == AccountStatus.ACTIVE;
    }

    private Account withBalance(Money newBalance) {
        return new Account(id, newBalance, status, dailyTransferLimit);
    }
}
