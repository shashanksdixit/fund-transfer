package com.example.fundtransfer.domain;

/** R6, D21: the day's total from the source would exceed its daily limit. The reason never states the remaining limit. */
public class DailyLimitExceededException extends TransferRejectedException {

    public DailyLimitExceededException() {
        super(RejectionReason.DAILY_LIMIT_EXCEEDED);
    }
}
