package com.example.fundtransfer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AccountTest {

    private static Money inr(String amount) {
        return new Money(new BigDecimal(amount), Currency.INR);
    }

    private static Account accountWithBalance(String balance) {
        return new Account(new AccountId("ACC-1001"), inr(balance), AccountStatus.ACTIVE, inr("25000.00"));
    }

    @Test
    void debit_reduces_balance_by_amount() {
        Account debited = accountWithBalance("100000.00").debit(inr("1234.56"));

        assertThat(debited).isEqualTo(accountWithBalance("98765.44"));
    }

    @Test
    void credit_increases_balance_by_amount() {
        Account credited = accountWithBalance("2000.00").credit(inr("1234.56"));

        assertThat(credited).isEqualTo(accountWithBalance("3234.56"));
    }

    @Test
    void balance_does_not_cover_amount_above_it() {
        assertThat(accountWithBalance("2000.00").covers(inr("2000.01"))).isFalse();
    }

    @Test
    void balance_covers_amount_equal_to_it() {
        assertThat(accountWithBalance("2000.00").covers(inr("2000.00"))).isTrue();
    }

    @Test
    void covers_amount_in_another_currency_throws_illegal_argument() {
        assertThatThrownBy(() -> accountWithBalance("2000.00").covers(new Money(new BigDecimal("1.00"), Currency.USD)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void daily_total_above_limit_is_not_allowed() {
        assertThat(accountWithBalance("100000.00").allowsDailyTotal(inr("25000.01"))).isFalse();
    }

    @Test
    void daily_total_equal_to_limit_is_allowed() {
        assertThat(accountWithBalance("100000.00").allowsDailyTotal(inr("25000.00"))).isTrue();
    }

    private static Account accountWithStatus(AccountStatus status) {
        return new Account(new AccountId("ACC-1001"), inr("100000.00"), status, inr("25000.00"));
    }

    @Test
    void active_account_can_send() {
        assertThat(accountWithStatus(AccountStatus.ACTIVE).canSend()).isTrue();
    }

    @Test
    void frozen_account_cannot_send() {
        assertThat(accountWithStatus(AccountStatus.FROZEN).canSend()).isFalse();
    }

    @Test
    void active_account_can_receive() {
        assertThat(accountWithStatus(AccountStatus.ACTIVE).canReceive()).isTrue();
    }

    @Test
    void frozen_account_cannot_receive() {
        assertThat(accountWithStatus(AccountStatus.FROZEN).canReceive()).isFalse();
    }

    @Test
    void daily_limit_currency_must_equal_balance_currency() {
        Money usdLimit = new Money(new BigDecimal("25000.00"), Currency.USD);

        assertThatThrownBy(() -> new Account(new AccountId("ACC-1001"), inr("100000.00"), AccountStatus.ACTIVE, usdLimit))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
