package com.example.fundtransfer.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.application.port.out.DuplicateRequestIdException;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.InsufficientFundsException;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.TransferId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

/**
 * No lost update (R5 under concurrency): an optimistic-locking failure re-runs the whole (transactional) use case, at
 * most 3 attempts.
 */
class RetryingTransferFundsUseCaseTest {

    private static final TransferFundsCommand COMMAND = new TransferFundsCommand(
            new RequestId("req-t8"), new AccountId("ACC-2001"), new AccountId("ACC-1001"),
            new BigDecimal("1500.00"), Currency.INR);

    private static final TransferResult RESULT = new TransferResult(
            new TransferId(UUID.fromString("00000000-0000-0000-0000-000000000001")), COMMAND.requestId(), COMMAND.sourceAccountId(), COMMAND.destinationAccountId(),
            new Money(new BigDecimal("1500.00"), Currency.INR), Instant.parse("2026-11-15T04:30:00Z"), false);

    /** Throws the scripted failures in order, then returns {@link #RESULT}; counts the attempts. */
    static final class ScriptedUseCase implements TransferFundsUseCase {

        private final Deque<RuntimeException> failures;
        private int attempts;

        ScriptedUseCase(RuntimeException... failures) {
            this.failures = new ArrayDeque<>(List.of(failures));
        }

        @Override
        public TransferResult transfer(TransferFundsCommand command) {
            attempts++;
            if (!failures.isEmpty()) {
                throw failures.pop();
            }
            return RESULT;
        }

        int attempts() {
            return attempts;
        }
    }

    @Test
    void retries_after_an_optimistic_locking_failure_and_returns_the_result() {
        ScriptedUseCase delegate = new ScriptedUseCase(new OptimisticLockingFailureException("stale"));

        TransferResult result = new RetryingTransferFundsUseCase(delegate, 3).transfer(COMMAND);

        assertThat(result).isEqualTo(RESULT);
        assertThat(delegate.attempts()).isEqualTo(2);
    }

    @Test
    void gives_up_after_3_attempts_and_propagates_the_last_failure() {
        OptimisticLockingFailureException last = new OptimisticLockingFailureException("stale 3");
        ScriptedUseCase delegate = new ScriptedUseCase(
                new OptimisticLockingFailureException("stale 1"),
                new OptimisticLockingFailureException("stale 2"),
                last,
                new OptimisticLockingFailureException("stale 4"));

        assertThatThrownBy(() -> new RetryingTransferFundsUseCase(delegate, 3).transfer(COMMAND)).isSameAs(last);
        assertThat(delegate.attempts()).isEqualTo(3);
    }

    /** D25: a simultaneous request stored this request id first; the retry finds it (R8). */
    @Test
    void retries_after_a_duplicate_request_id_and_returns_the_result() {
        ScriptedUseCase delegate = new ScriptedUseCase(new DuplicateRequestIdException());

        TransferResult result = new RetryingTransferFundsUseCase(delegate, 3).transfer(COMMAND);

        assertThat(result).isEqualTo(RESULT);
        assertThat(delegate.attempts()).isEqualTo(2);
    }

    @Test
    void does_not_retry_other_failures() {
        InsufficientFundsException rejection = new InsufficientFundsException();
        ScriptedUseCase delegate = new ScriptedUseCase(rejection);

        assertThatThrownBy(() -> new RetryingTransferFundsUseCase(delegate, 3).transfer(COMMAND)).isSameAs(rejection);
        assertThat(delegate.attempts()).isEqualTo(1);
    }
}
