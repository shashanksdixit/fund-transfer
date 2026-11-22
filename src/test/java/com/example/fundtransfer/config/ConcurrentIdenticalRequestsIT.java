package com.example.fundtransfer.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.adapter.out.persistence.AccountPersistenceAdapter;
import com.example.fundtransfer.adapter.out.persistence.TransferPersistenceAdapter;
import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.application.port.out.TransferRepository;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.AccountStatus;
import com.example.fundtransfer.domain.BusinessDay;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.RequestIdAlreadyUsedException;
import com.example.fundtransfer.domain.Transfer;
import com.example.fundtransfer.support.DatabaseCleaner;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * D25 / T4: two requests with the same request id arriving at the same time are executed at most once (R8). Runs
 * the real wiring (retry, transaction, service, JPA adapters) against H2. A barrier makes both requests look up the
 * request id before either saves, so both see "not used yet" and the race is deterministic. No test transaction:
 * every commit is real, so committed data is cleaned up here.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ConcurrentIdenticalRequestsIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class BothLookUpRequestIdBeforeEitherSaves {

        @Bean
        @Primary
        BarrierTransferRepository barrierOnFirstTwoRequestIdLookups(TransferPersistenceAdapter real) {
            return new BarrierTransferRepository(real);
        }
    }

    /**
     * Delegates to the real adapter. The first two request-id lookups wait for each other; later lookups (a retry)
     * pass straight through, so a retry never waits for a partner that will not come.
     */
    static final class BarrierTransferRepository implements TransferRepository {

        private final TransferRepository delegate;
        private final CyclicBarrier barrier = new CyclicBarrier(2);
        private final AtomicInteger lookups = new AtomicInteger();

        BarrierTransferRepository(TransferRepository delegate) {
            this.delegate = delegate;
        }

        void reset() {
            lookups.set(0);
            barrier.reset();
        }

        @Override
        public void save(Transfer transfer) {
            delegate.save(transfer);
        }

        @Override
        public Money totalSentOn(AccountId source, BusinessDay day, Currency currency) {
            return delegate.totalSentOn(source, day, currency);
        }

        @Override
        public Optional<Transfer> findByRequestId(RequestId requestId) {
            Optional<Transfer> transfer = delegate.findByRequestId(requestId);
            if (lookups.incrementAndGet() <= 2) {
                awaitOtherRequest();
            }
            return transfer;
        }

        private void awaitOtherRequest() {
            try {
                barrier.await(10, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new IllegalStateException("the other request did not look up the request id", e);
            }
        }
    }

    /** The outcome of one request: its result, or the exception it ended with. */
    private record Outcome(TransferResult result, Throwable failure) {
    }

    @Autowired
    private TransferFundsUseCase useCase;

    @Autowired
    private AccountPersistenceAdapter accounts;

    @Autowired
    private BarrierTransferRepository barrierRepository;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void createAccountsAndResetBarrier() {
        accounts.save(account("ACC-1001", "100000.00"));
        accounts.save(account("ACC-2001", "2000.00"));
        accounts.save(account("ACC-1002", "5000.00"));
        accounts.save(account("ACC-3001", "1000.00"));
        barrierRepository.reset();
    }

    @AfterEach
    void deleteCommittedData() {
        new DatabaseCleaner(dataSource).clean();
    }

    @Test
    @DisplayName("D25: of two simultaneous identical requests, one executes (201) and one replays it (200)")
    void simultaneous_identical_requests_execute_once() throws Exception {
        TransferFundsCommand command = command("REQ-D25-1", "ACC-1001", "ACC-2001", "1000.00");

        List<Outcome> outcomes = runSimultaneously(command, command);

        assertThat(outcomes).extracting(Outcome::failure).containsOnlyNulls();
        assertThat(outcomes).extracting(outcome -> outcome.result().replayed()).containsExactlyInAnyOrder(false, true);
        assertThat(outcomes.get(0).result().transferId()).isEqualTo(outcomes.get(1).result().transferId());
        assertThat(balanceOf("ACC-1001")).isEqualTo(inr("99000.00"));
        assertThat(balanceOf("ACC-2001")).isEqualTo(inr("3000.00"));
        assertThat(storedTransfersWith("REQ-D25-1")).isEqualTo(1);
    }

    /**
     * The two requests share no account, so no account version conflict can stop the second one: only the request
     * id can. Which request wins is up to the scheduler; the loser is rejected as in R8-E3.
     */
    @Test
    @DisplayName("D25, R8-E3: of two simultaneous requests reusing one request id with other details, one executes")
    void simultaneous_requests_with_one_request_id_and_different_details_execute_once() throws Exception {
        TransferFundsCommand first = command("REQ-D25-2", "ACC-1001", "ACC-2001", "1000.00");
        TransferFundsCommand second = command("REQ-D25-2", "ACC-1002", "ACC-3001", "500.00");

        List<Outcome> outcomes = runSimultaneously(first, second);

        assertThat(outcomes).filteredOn(outcome -> outcome.failure() == null).singleElement()
                .satisfies(winner -> assertThat(winner.result().replayed()).isFalse());
        assertThat(outcomes).filteredOn(outcome -> outcome.failure() != null).singleElement()
                .satisfies(loser -> assertThat(loser.failure()).isInstanceOf(RequestIdAlreadyUsedException.class));
        boolean firstWon = outcomes.get(0).failure() == null;
        assertThat(balanceOf("ACC-1001")).isEqualTo(inr(firstWon ? "99000.00" : "100000.00"));
        assertThat(balanceOf("ACC-2001")).isEqualTo(inr(firstWon ? "3000.00" : "2000.00"));
        assertThat(balanceOf("ACC-1002")).isEqualTo(inr(firstWon ? "5000.00" : "4500.00"));
        assertThat(balanceOf("ACC-3001")).isEqualTo(inr(firstWon ? "1000.00" : "1500.00"));
        assertThat(storedTransfersWith("REQ-D25-2")).isEqualTo(1);
    }

    private List<Outcome> runSimultaneously(TransferFundsCommand first, TransferFundsCommand second) {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<TransferResult> one = executor.submit(() -> useCase.transfer(first));
            Future<TransferResult> other = executor.submit(() -> useCase.transfer(second));
            return List.of(outcomeOf(one), outcomeOf(other));
        } finally {
            executor.shutdownNow();
        }
    }

    private static Outcome outcomeOf(Future<TransferResult> request) {
        try {
            return new Outcome(request.get(30, TimeUnit.SECONDS), null);
        } catch (java.util.concurrent.ExecutionException e) {
            return new Outcome(null, e.getCause());
        } catch (Exception e) {
            throw new IllegalStateException("request did not finish", e);
        }
    }

    private static TransferFundsCommand command(String requestId, String source, String destination, String amount) {
        return new TransferFundsCommand(new RequestId(requestId), new AccountId(source), new AccountId(destination),
                new BigDecimal(amount), Currency.INR);
    }

    private int storedTransfersWith(String requestId) {
        return new JdbcTemplate(dataSource).queryForObject(
                "SELECT COUNT(*) FROM transfer WHERE request_id = ?", Integer.class, requestId);
    }

    private Money balanceOf(String accountId) {
        return accounts.findById(new AccountId(accountId)).orElseThrow().balance();
    }

    private static Account account(String id, String balance) {
        return new Account(new AccountId(id), inr(balance), AccountStatus.ACTIVE, inr("25000.00"));
    }

    private static Money inr(String amount) {
        return new Money(new BigDecimal(amount), Currency.INR);
    }
}
