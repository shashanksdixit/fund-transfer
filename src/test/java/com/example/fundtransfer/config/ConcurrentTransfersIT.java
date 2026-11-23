package com.example.fundtransfer.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.adapter.out.persistence.AccountPersistenceAdapter;
import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.AccountStatus;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.InsufficientFundsException;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.support.DatabaseCleaner;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * No lost update (R5 under concurrency): two concurrent transfers from the same source must not overdraw it. Runs
 * the real wiring against H2. A barrier makes both transfers read the source before either saves, so the race is
 * deterministic.
 * No test transaction: every commit is real, so committed data is cleaned up here.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ConcurrentTransfersIT {

    private static final String SOURCE = "ACC-2001";

    @TestConfiguration(proxyBeanMethods = false)
    static class BothReadSourceBeforeEitherSaves {

        @Bean
        @Primary
        AccountRepository barrierOnFirstTwoSourceReads(AccountPersistenceAdapter real) {
            return new BarrierAccountRepository(real);
        }
    }

    /**
     * Delegates to the real adapter. The first two reads of the source wait for each other; later reads (a retry)
     * pass straight through, so a retry never waits for a partner that will not come.
     */
    static final class BarrierAccountRepository implements AccountRepository {

        private final AccountRepository delegate;
        private final CyclicBarrier barrier = new CyclicBarrier(2);
        private final AtomicInteger sourceReads = new AtomicInteger();

        BarrierAccountRepository(AccountRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public Optional<Account> findById(AccountId id) {
            Optional<Account> account = delegate.findById(id);
            if (id.value().equals(SOURCE) && sourceReads.incrementAndGet() <= 2) {
                awaitOtherTransfer();
            }
            return account;
        }

        @Override
        public void save(Account account) {
            delegate.save(account);
        }

        private void awaitOtherTransfer() {
            try {
                barrier.await(10, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new IllegalStateException("the other transfer did not read the source", e);
            }
        }
    }

    @Autowired
    private TransferFundsUseCase useCase;

    @Autowired
    private AccountPersistenceAdapter accounts;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void deleteCommittedData() {
        new DatabaseCleaner(dataSource).clean();
    }

    @Test
    @DisplayName("R5, no lost update: of two concurrent 1500.00 transfers from a 2000.00 balance, exactly one succeeds")
    void concurrent_transfers_from_the_same_source_do_not_overdraw_it() throws Exception {
        accounts.save(account("ACC-1001", "100000.00", "25000.00"));
        accounts.save(account("ACC-1002", "5000.00", "25000.00"));
        accounts.save(account(SOURCE, "2000.00", "10000.00"));
        Money totalBefore = totalBalance();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> transfer1500To("ACC-1001", "req-t8-1"));
            Future<?> second = executor.submit(() -> transfer1500To("ACC-1002", "req-t8-2"));
            List<Throwable> failures = Stream.of(first, second).map(ConcurrentTransfersIT::failureOf)
                    .flatMap(Optional::stream).toList();

            assertThat(failures).singleElement().isInstanceOf(InsufficientFundsException.class);
        } finally {
            executor.shutdownNow();
        }
        assertThat(balanceOf(SOURCE)).isEqualTo(inr("500.00"));
        assertThat(totalBalance()).isEqualTo(totalBefore);
    }

    private void transfer1500To(String destination, String requestId) {
        useCase.transfer(new TransferFundsCommand(
                new RequestId(requestId),
                new AccountId(SOURCE),
                new AccountId(destination),
                new BigDecimal("1500.00"), Currency.INR));
    }

    private static Optional<Throwable> failureOf(Future<?> transfer) {
        try {
            transfer.get(30, TimeUnit.SECONDS);
            return Optional.empty();
        } catch (ExecutionException e) {
            return Optional.of(e.getCause());
        } catch (Exception e) {
            throw new IllegalStateException("transfer did not finish", e);
        }
    }

    private Money totalBalance() {
        return Stream.of("ACC-1001", "ACC-1002", SOURCE).map(this::balanceOf).reduce(inr("0.00"), Money::plus);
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
}
