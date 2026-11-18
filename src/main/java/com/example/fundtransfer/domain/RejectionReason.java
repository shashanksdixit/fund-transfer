package com.example.fundtransfer.domain;

/**
 * Why a transfer is rejected, with the exact reason text of doc/spec/transfer-funds.md ("Rejection reasons").
 */
public enum RejectionReason {

    AMOUNT_NOT_POSITIVE("the amount must be greater than zero"),
    AMOUNT_TOO_MANY_DECIMALS("the amount has more than 2 decimal places");

    private final String text;

    RejectionReason(String text) {
        this.text = text;
    }

    public String text() {
        return text;
    }
}
