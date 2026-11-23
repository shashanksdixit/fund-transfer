package com.example.fundtransfer.domain;

/**
 * Why a transfer is rejected, with the exact reason text of doc/spec/transfer-funds.md ("Rejection reasons").
 */
public enum RejectionReason {

    REQUEST_ID_ALREADY_USED("the request identifier has already been used for a different transfer"),
    AMOUNT_NOT_POSITIVE("the amount must be greater than zero"),
    AMOUNT_TOO_MANY_DECIMALS("the amount has more than 2 decimal places"),
    SOURCE_ACCOUNT_NOT_FOUND("the source account does not exist"),
    SOURCE_ACCOUNT_FROZEN("the source account is frozen"),
    DESTINATION_ACCOUNT_CANNOT_RECEIVE("the destination account cannot receive transfers"),
    SAME_ACCOUNT("the source and destination must be different accounts"),
    SOURCE_CURRENCY_MISMATCH("the currency does not match the source account"),
    INSUFFICIENT_FUNDS("insufficient funds in the source account"),
    DAILY_LIMIT_EXCEEDED("the daily transfer limit of the source account would be exceeded");

    private final String text;

    RejectionReason(String text) {
        this.text = text;
    }

    public String text() {
        return text;
    }
}
