package com.example.fundtransfer.config;

import com.example.fundtransfer.adapter.out.system.ClockTimeSource;
import com.example.fundtransfer.adapter.out.system.UuidTransferIdGenerator;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.application.port.out.TimeSource;
import com.example.fundtransfer.application.port.out.TransferIdGenerator;
import com.example.fundtransfer.application.port.out.TransferRepository;
import com.example.fundtransfer.application.service.TransferFundsService;
import com.example.fundtransfer.domain.BusinessDay;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Wires the transfer-funds use case and the system adapters it needs (clock, transfer id generation).
 */
@Configuration(proxyBeanMethods = false)
public class TransferConfiguration {

    /** The bank's time zone (spec glossary "Day"); acceptance tests replace this bean with a @Primary TestClock. */
    @Bean
    Clock clock() {
        return Clock.system(BusinessDay.BANK_ZONE);
    }

    @Bean
    TimeSource timeSource(Clock clock) {
        return new ClockTimeSource(clock);
    }

    @Bean
    TransferIdGenerator transferIdGenerator() {
        return new UuidTransferIdGenerator();
    }

    /** Attempts per transfer when a concurrent transfer changed an account it read (T8). */
    private static final int MAX_ATTEMPTS = 3;

    /**
     * The only TransferFundsUseCase bean: the plain service wrapped in a transaction (D23), retried outside the
     * transaction on an optimistic-locking failure, so each attempt is a new transaction (T8).
     */
    @Bean
    TransferFundsUseCase transferFundsUseCase(AccountRepository accounts, TransferRepository transfers,
            TimeSource timeSource, TransferIdGenerator transferIdGenerator,
            PlatformTransactionManager transactionManager) {
        return new RetryingTransferFundsUseCase(
                new TransactionalTransferFundsUseCase(
                        new TransferFundsService(accounts, transfers, timeSource, transferIdGenerator),
                        new TransactionTemplate(transactionManager)),
                MAX_ATTEMPTS);
    }
}
