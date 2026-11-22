package com.example.fundtransfer.application.port.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.BusinessDay;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.Transfer;
import com.example.fundtransfer.domain.TransferId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Behaviour every {@link TransferRepository} implementation must have: the persistence adapter and the
 * in-memory fake used by service tests both extend this contract.
 */
public abstract class TransferRepositoryContract {

    /** 2026-11-15 in Asia/Kolkata. */
    protected static final BusinessDay DAY = new BusinessDay(
            Instant.parse("2026-11-14T18:30:00Z"), Instant.parse("2026-11-15T18:30:00Z"));

    protected static final AccountId ACC_1001 = new AccountId("ACC-1001");
    protected static final AccountId ACC_1002 = new AccountId("ACC-1002");

    protected abstract TransferRepository repository();

    @Test
    void empty_day_totals_zero() {
        assertThat(repository().totalSentOn(ACC_1001, DAY, Currency.INR)).isEqualTo(inr("0.00"));
    }

    @Test
    void transfer_at_start_of_day_counts() {
        repository().save(transfer(ACC_1001, ACC_1002, "20000.00", DAY.start()));

        assertThat(repository().totalSentOn(ACC_1001, DAY, Currency.INR)).isEqualTo(inr("20000.00"));
    }

    @Test
    void transfer_before_start_of_day_does_not_count() {
        repository().save(transfer(ACC_1001, ACC_1002, "25000.00", Instant.parse("2026-11-14T18:29:00Z")));

        assertThat(repository().totalSentOn(ACC_1001, DAY, Currency.INR)).isEqualTo(inr("0.00"));
    }

    @Test
    void incoming_transfers_do_not_count() {
        repository().save(transfer(ACC_1002, ACC_1001, "5000.00", DAY.start()));

        assertThat(repository().totalSentOn(ACC_1001, DAY, Currency.INR)).isEqualTo(inr("0.00"));
    }

    @Test
    void transfers_from_other_sources_do_not_count() {
        repository().save(transfer(new AccountId("ACC-2001"), ACC_1002, "1000.00", DAY.start()));

        assertThat(repository().totalSentOn(ACC_1001, DAY, Currency.INR)).isEqualTo(inr("0.00"));
    }

    @Test
    void unknown_request_id_is_not_found() {
        assertThat(repository().findByRequestId(new RequestId("REQ-0071"))).isEmpty();
    }

    @Test
    void saved_transfer_is_found_by_its_request_id() {
        repository().save(transfer(ACC_1002, ACC_1001, "5000.00", DAY.start()));
        Transfer req0071 = new Transfer(new TransferId(UUID.randomUUID()), new RequestId("REQ-0071"),
                ACC_1001, new AccountId("ACC-2001"), inr("1000.00"), Instant.parse("2026-11-15T04:30:00Z"));
        repository().save(req0071);

        assertThat(repository().findByRequestId(new RequestId("REQ-0071"))).contains(req0071);
    }

    /** D25: a request id is stored at most once, even when two requests both found it unused. */
    @Test
    void second_transfer_with_the_same_request_id_is_rejected() {
        Transfer original = new Transfer(new TransferId(UUID.randomUUID()), new RequestId("REQ-0071"),
                ACC_1001, new AccountId("ACC-2001"), inr("1000.00"), Instant.parse("2026-11-15T04:30:00Z"));
        Transfer duplicate = new Transfer(new TransferId(UUID.randomUUID()), new RequestId("REQ-0071"),
                ACC_1002, new AccountId("ACC-3001"), inr("500.00"), Instant.parse("2026-11-15T04:30:00Z"));
        repository().save(original);

        assertThatThrownBy(() -> repository().save(duplicate)).isInstanceOf(DuplicateRequestIdException.class);
        assertThat(repository().findByRequestId(new RequestId("REQ-0071"))).contains(original);
    }

    protected static Transfer transfer(AccountId source, AccountId destination, String amount, Instant executedAt) {
        return new Transfer(new TransferId(UUID.randomUUID()), new RequestId("REQ-" + UUID.randomUUID()),
                source, destination, inr(amount), executedAt);
    }

    protected static Money inr(String amount) {
        return new Money(new BigDecimal(amount), Currency.INR);
    }
}
