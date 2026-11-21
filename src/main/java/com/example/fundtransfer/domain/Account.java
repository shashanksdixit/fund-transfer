package com.example.fundtransfer.domain;

public record Account(AccountId id, Money balance, AccountStatus status, Money dailyTransferLimit) {

    /** An account holds one currency: its daily limit is in the balance currency. A mismatch is a programming error. */
    public Account {
        if (dailyTransferLimit.currency() != balance.currency()) {
            throw new IllegalArgumentException("daily transfer limit currency " + dailyTransferLimit.currency()
                    + " differs from balance currency " + balance.currency());
        }
    }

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

    /** R5: the balance covers the amount when it is at least the amount (no overdraft). */
    public boolean covers(Money amount) {
        return balance.isAtLeast(amount);
    }

    /** R6: the day's total of accepted transfers from this account, including this one, may reach the limit. */
    public boolean allowsDailyTotal(Money total) {
        return dailyTransferLimit.isAtLeast(total);
    }

    private Account withBalance(Money newBalance) {
        return new Account(id, newBalance, status, dailyTransferLimit);
    }
}
