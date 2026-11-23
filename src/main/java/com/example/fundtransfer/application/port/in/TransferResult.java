package com.example.fundtransfer.application.port.in;

import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.Transfer;
import com.example.fundtransfer.domain.TransferId;
import java.time.Instant;

/**
 * The outcome of an accepted transfer. {@code replayed} is true when a resubmission (R8) returned the original
 * outcome without moving money again.
 */
public record TransferResult(TransferId transferId, RequestId requestId, AccountId sourceAccountId,
        AccountId destinationAccountId, Money amount, Instant executedAt, boolean replayed) {

    /** A transfer executed by this request. */
    public static TransferResult from(Transfer transfer) {
        return of(transfer, false);
    }

    /** R8: the original outcome of an earlier accepted transfer, returned to a resubmission. */
    public static TransferResult replayOf(Transfer original) {
        return of(original, true);
    }

    private static TransferResult of(Transfer transfer, boolean replayed) {
        return new TransferResult(transfer.id(), transfer.requestId(), transfer.source(), transfer.destination(),
                transfer.amount(), transfer.executedAt(), replayed);
    }
}
