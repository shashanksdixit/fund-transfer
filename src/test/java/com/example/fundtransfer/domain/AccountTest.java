package com.example.fundtransfer.domain;

import static org.assertj.core.api.Assertions.assertThat;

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
}
