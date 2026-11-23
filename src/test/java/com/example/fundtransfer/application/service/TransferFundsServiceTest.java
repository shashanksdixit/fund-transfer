package com.example.fundtransfer.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.application.port.out.InMemoryAccountRepository;
import com.example.fundtransfer.application.port.out.InMemoryTransferRepository;
import com.example.fundtransfer.application.port.out.TimeSource;
import com.example.fundtransfer.application.port.out.TransferIdGenerator;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.AmountNotPositiveException;
import com.example.fundtransfer.domain.AccountStatus;
import com.example.fundtransfer.domain.BusinessDay;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.DailyLimitExceededException;
import com.example.fundtransfer.domain.DestinationAccountCannotReceiveException;
import com.example.fundtransfer.domain.InsufficientFundsException;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.RequestIdAlreadyUsedException;
import com.example.fundtransfer.domain.SameAccountException;
import com.example.fundtransfer.domain.SourceAccountFrozenException;
import com.example.fundtransfer.domain.SourceAccountNotFoundException;
import com.example.fundtransfer.domain.SourceCurrencyMismatchException;
import com.example.fundtransfer.domain.Transfer;
import com.example.fundtransfer.domain.TransferId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TransferFundsServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-15T04:30:00Z"); // 10:00 Asia/Kolkata
    private static final TransferId TRANSFER_ID = new TransferId(UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7"));
    private static final TransferId ORIGINAL_TRANSFER_ID =
            new TransferId(UUID.fromString("0b6f3c3e-5d1a-4a8e-9f3e-2c1d7a9b4e10"));

    private final InMemoryAccountRepository accounts = new InMemoryAccountRepository();
    private final InMemoryTransferRepository transfers = new InMemoryTransferRepository();
    private final TimeSource timeSource = () -> NOW;
    private final TransferIdGenerator transferIds = () -> TRANSFER_ID;
    private final TransferFundsService service = new TransferFundsService(accounts, transfers, timeSource, transferIds);

    @BeforeEach
    void givenAccounts() {
        accounts.save(account("ACC-1001", "100000.00", "25000.00"));
        accounts.save(account("ACC-2001", "2000.00", "10000.00"));
        accounts.save(new Account(new AccountId("ACC-3001"), inr("1000.00"), AccountStatus.FROZEN, inr("25000.00")));
        accounts.save(new Account(new AccountId("ACC-4001"), usd("1000.00"), AccountStatus.ACTIVE, usd("1000.00")));
    }

    @Test
    void r7_e1_debits_source_and_credits_destination() {
        service.transfer(r7e1Command());

        assertThat(balanceOf("ACC-1001")).isEqualTo(inr("98765.44"));
        assertThat(balanceOf("ACC-2001")).isEqualTo(inr("3234.56"));
    }

    @Test
    void r7_e1_returns_outcome_with_new_transfer_id_and_execution_time() {
        TransferResult result = service.transfer(r7e1Command());

        assertThat(result).isEqualTo(new TransferResult(TRANSFER_ID, new RequestId("REQ-0061"),
                new AccountId("ACC-1001"), new AccountId("ACC-2001"), inr("1234.56"), NOW, false));
    }

    @Test
    void r7_e1_accepted_transfer_is_recorded() {
        service.transfer(r7e1Command());

        assertThat(transfers.totalSentOn(new AccountId("ACC-1001"), BusinessDay.containing(NOW), Currency.INR))
                .isEqualTo(inr("1234.56"));
    }

    @Test
    void r1_e4_invalid_amount_is_rejected_and_no_balance_changes() {
        TransferFundsCommand negativeAmount = new TransferFundsCommand(new RequestId("REQ-0004"),
                new AccountId("ACC-1001"), new AccountId("ACC-2001"), new BigDecimal("-50.00"), Currency.INR);

        assertThatThrownBy(() -> service.transfer(negativeAmount)).isInstanceOf(AmountNotPositiveException.class);
        assertThat(balanceOf("ACC-1001")).isEqualTo(inr("100000.00"));
        assertThat(balanceOf("ACC-2001")).isEqualTo(inr("2000.00"));
    }

    @Test
    void r1_e6_normalised_amount_is_moved_and_returned() {
        TransferResult result = service.transfer(new TransferFundsCommand(new RequestId("REQ-0006"),
                new AccountId("ACC-1001"), new AccountId("ACC-2001"), new BigDecimal("10.000"), Currency.INR));

        assertThat(result.amount()).isEqualTo(inr("10.00"));
        assertThat(balanceOf("ACC-1001")).isEqualTo(inr("99990.00"));
        assertThat(balanceOf("ACC-2001")).isEqualTo(inr("2010.00"));
    }

    @Test
    void r2_e2_unknown_source_is_rejected_and_no_balance_changes() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0012", "ACC-9999", "ACC-2001")))
                .isInstanceOf(SourceAccountNotFoundException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r2_e3_unknown_destination_is_rejected_and_no_balance_changes() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0013", "ACC-1001", "ACC-9999")))
                .isInstanceOf(DestinationAccountCannotReceiveException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r2_e4_frozen_source_is_rejected_and_no_balance_changes() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0014", "ACC-3001", "ACC-2001")))
                .isInstanceOf(SourceAccountFrozenException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r2_e5_frozen_destination_is_rejected_and_no_balance_changes() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0015", "ACC-1001", "ACC-3001")))
                .isInstanceOf(DestinationAccountCannotReceiveException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r2_e6_unknown_source_is_reported_before_frozen_destination() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0016", "ACC-9999", "ACC-3001")))
                .isInstanceOf(SourceAccountNotFoundException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r3_e2_same_source_and_destination_is_rejected_and_no_balance_changes() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0022", "ACC-1001", "ACC-1001")))
                .isInstanceOf(SameAccountException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r3_e3_frozen_source_is_reported_before_same_account() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0023", "ACC-3001", "ACC-3001")))
                .isInstanceOf(SourceAccountFrozenException.class);
        assertNoBalanceChanged();
    }

    @Test
    void d10_invalid_amount_is_reported_before_unknown_source() {
        TransferFundsCommand zeroFromUnknownSource = new TransferFundsCommand(new RequestId("REQ-0017"),
                new AccountId("ACC-9999"), new AccountId("ACC-2001"), new BigDecimal("0.00"), Currency.INR);

        assertThatThrownBy(() -> service.transfer(zeroFromUnknownSource))
                .isInstanceOf(AmountNotPositiveException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r4_e2_currency_not_matching_source_is_rejected_and_no_balance_changes() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0032", "ACC-1001", "ACC-2001", Currency.USD)))
                .isInstanceOf(SourceCurrencyMismatchException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r4_e3_currency_not_matching_destination_is_rejected_and_no_balance_changes() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0033", "ACC-1001", "ACC-4001", Currency.INR)))
                .isInstanceOf(DestinationAccountCannotReceiveException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r4_e4_destination_currency_mismatch_is_rejected_although_source_matches() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0034", "ACC-4001", "ACC-1001", Currency.USD)))
                .isInstanceOf(DestinationAccountCannotReceiveException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r4_e5_currency_not_matching_source_is_rejected_although_destination_matches() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0035", "ACC-1001", "ACC-4001", Currency.USD)))
                .isInstanceOf(SourceCurrencyMismatchException.class);
        assertNoBalanceChanged();
    }

    @Test
    void d10_same_account_is_reported_before_currency_mismatch() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0036", "ACC-1001", "ACC-1001", Currency.USD)))
                .isInstanceOf(SameAccountException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r5_e3_amount_above_source_balance_is_rejected_and_no_balance_changes() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0043", "ACC-2001", "ACC-1001", "2000.01", Currency.INR)))
                .isInstanceOf(InsufficientFundsException.class);
        assertNoBalanceChanged();
    }

    @Test
    void d10_source_currency_mismatch_is_reported_before_insufficient_funds() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0043", "ACC-2001", "ACC-1001", "2000.01", Currency.USD)))
                .isInstanceOf(SourceCurrencyMismatchException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r6_e3_amount_above_daily_limit_is_rejected_and_no_balance_changes() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0053", "ACC-1001", "ACC-2001", "25000.01", Currency.INR)))
                .isInstanceOf(DailyLimitExceededException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r6_e2_day_total_above_limit_is_rejected_and_no_balance_changes() {
        transfers.save(new Transfer(new TransferId(UUID.randomUUID()), new RequestId("REQ-0050"),
                new AccountId("ACC-1001"), new AccountId("ACC-2001"), inr("20000.00"),
                Instant.parse("2026-11-15T03:30:00Z"))); // 09:00 Asia/Kolkata, same day as NOW

        assertThatThrownBy(() -> service.transfer(command("REQ-0052", "ACC-1001", "ACC-2001", "5000.01", Currency.INR)))
                .isInstanceOf(DailyLimitExceededException.class);
        assertNoBalanceChanged();
    }

    @Test
    void d10_insufficient_funds_is_reported_before_daily_limit() {
        assertThatThrownBy(() -> service.transfer(command("REQ-0044", "ACC-2001", "ACC-1001", "10000.01", Currency.INR)))
                .isInstanceOf(InsufficientFundsException.class);
        assertNoBalanceChanged();
    }

    @Test
    void r8_e1_resubmission_returns_original_outcome_and_moves_nothing() {
        Transfer original = givenAcceptedReq0071();

        TransferResult result = service.transfer(command("REQ-0071", "ACC-1001", "ACC-2001", "1000.00", Currency.INR));

        assertThat(result).isEqualTo(new TransferResult(ORIGINAL_TRANSFER_ID, new RequestId("REQ-0071"),
                new AccountId("ACC-1001"), new AccountId("ACC-2001"), inr("1000.00"), original.executedAt(), true));
        assertNoBalanceChanged();
        assertThat(transfers.totalSentOn(new AccountId("ACC-1001"), BusinessDay.containing(NOW), Currency.INR))
                .isEqualTo(inr("1000.00"));
    }

    @Test
    void r8_e3_reused_request_id_with_different_amount_is_rejected_and_moves_nothing() {
        givenAcceptedReq0071();

        assertThatThrownBy(() -> service.transfer(command("REQ-0071", "ACC-1001", "ACC-2001", "2000.00", Currency.INR)))
                .isInstanceOf(RequestIdAlreadyUsedException.class);
        assertNoBalanceChanged();
        assertThat(transfers.totalSentOn(new AccountId("ACC-1001"), BusinessDay.containing(NOW), Currency.INR))
                .isEqualTo(inr("1000.00"));
    }

    @Test
    void r8_e4_reused_request_id_from_another_source_is_rejected() {
        givenAcceptedReq0071();

        assertThatThrownBy(() -> service.transfer(command("REQ-0071", "ACC-2001", "ACC-1001", "1000.00", Currency.INR)))
                .isInstanceOf(RequestIdAlreadyUsedException.class);
        assertNoBalanceChanged();
    }

    @Test
    void d10_reused_request_id_is_reported_before_invalid_amount() {
        givenAcceptedReq0071();

        assertThatThrownBy(() -> service.transfer(command("REQ-0071", "ACC-1001", "ACC-2001", "0.00", Currency.INR)))
                .isInstanceOf(RequestIdAlreadyUsedException.class);
        assertNoBalanceChanged();
    }

    /**
     * R8-E1 Given: REQ-0071 was accepted at 09:55 (1,000.00 INR from ACC-1001 to ACC-2001). Only the transfer is
     * stored, so the balances stay at their reference values: any change shows that money moved again.
     */
    private Transfer givenAcceptedReq0071() {
        Transfer original = new Transfer(ORIGINAL_TRANSFER_ID, new RequestId("REQ-0071"), new AccountId("ACC-1001"),
                new AccountId("ACC-2001"), inr("1000.00"), NOW.minusSeconds(300));
        transfers.save(original);
        return original;
    }

    private static TransferFundsCommand command(String requestId, String source, String destination, String amount,
            Currency currency) {
        return new TransferFundsCommand(new RequestId(requestId), new AccountId(source),
                new AccountId(destination), new BigDecimal(amount), currency);
    }

    private static TransferFundsCommand command(String requestId, String source, String destination,
            Currency currency) {
        return new TransferFundsCommand(new RequestId(requestId), new AccountId(source),
                new AccountId(destination), new BigDecimal("100.00"), currency);
    }

    private static TransferFundsCommand command(String requestId, String source, String destination) {
        return new TransferFundsCommand(new RequestId(requestId), new AccountId(source),
                new AccountId(destination), new BigDecimal("100.00"), Currency.INR);
    }

    private void assertNoBalanceChanged() {
        assertThat(balanceOf("ACC-1001")).isEqualTo(inr("100000.00"));
        assertThat(balanceOf("ACC-2001")).isEqualTo(inr("2000.00"));
        assertThat(balanceOf("ACC-3001")).isEqualTo(inr("1000.00"));
        assertThat(balanceOf("ACC-4001")).isEqualTo(usd("1000.00"));
    }

    private static TransferFundsCommand r7e1Command() {
        return new TransferFundsCommand(new RequestId("REQ-0061"), new AccountId("ACC-1001"),
                new AccountId("ACC-2001"), new BigDecimal("1234.56"), Currency.INR);
    }

    private Money balanceOf(String accountId) {
        return accounts.findById(new AccountId(accountId)).orElseThrow().balance();
    }

    private static Account account(String id, String balance, String dailyLimit) {
        return new Account(new AccountId(id), inr(balance), AccountStatus.ACTIVE, inr(dailyLimit));
    }

    private static Money inr(String amount) {
        return new Money(new BigDecimal(amount), Currency.INR);
    }

    private static Money usd(String amount) {
        return new Money(new BigDecimal(amount), Currency.USD);
    }
}
