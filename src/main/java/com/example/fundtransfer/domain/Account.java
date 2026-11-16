package com.example.fundtransfer.domain;

public record Account(AccountId id, Money balance, AccountStatus status, Money dailyTransferLimit) {
}
