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

    /** Attempts per transfer before the last optimistic-locking failure or D25 duplicate request id propagates. */
    private static final int MAX_ATTEMPTS = 3;

    /** The bank's time zone (spec glossary "Day", D6). */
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

    /**
     * The only TransferFundsUseCase bean: the plain service wrapped in a transaction (D23), retried outside the
     * transaction on an optimistic-locking failure (no lost update, R5) or a D25 duplicate request id, so each
     * attempt is a new transaction.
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
