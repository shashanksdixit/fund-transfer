package com.example.fundtransfer.adapter.out.persistence;

import com.example.fundtransfer.domain.AccountStatus;
import com.example.fundtransfer.domain.Currency;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Persistence model of an account. Both amounts are in the account's single currency.
 */
@Entity
@Table(name = "account")
class AccountJpaEntity {

    @Id
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Currency currency;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus status;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal dailyTransferLimit;

    protected AccountJpaEntity() {
    }

    AccountJpaEntity(String id, Currency currency, BigDecimal balance, AccountStatus status,
            BigDecimal dailyTransferLimit) {
        this.id = id;
        this.currency = currency;
        this.balance = balance;
        this.status = status;
        this.dailyTransferLimit = dailyTransferLimit;
    }

    String getId() {
        return id;
    }

    Currency getCurrency() {
        return currency;
    }

    BigDecimal getBalance() {
        return balance;
    }

    AccountStatus getStatus() {
        return status;
    }

    BigDecimal getDailyTransferLimit() {
        return dailyTransferLimit;
    }
}
