package com.example.fundtransfer.domain;

import java.math.BigDecimal;

public record Money(BigDecimal amount, Currency currency) {

    public Money plus(Money other) {
        return new Money(amount.add(other.amount), currency);
    }

    public Money minus(Money other) {
        return new Money(amount.subtract(other.amount), currency);
    }
}
