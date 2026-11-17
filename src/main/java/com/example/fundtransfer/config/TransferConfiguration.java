package com.example.fundtransfer.config;

import com.example.fundtransfer.adapter.out.system.ClockTimeSource;
import com.example.fundtransfer.adapter.out.system.UuidTransferIdGenerator;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.application.port.out.TimeSource;
import com.example.fundtransfer.application.port.out.TransferIdGenerator;
import com.example.fundtransfer.application.service.TransferFundsService;
import java.time.Clock;
import java.time.ZoneId;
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
        return Clock.system(ZoneId.of("Asia/Kolkata"));
    }

    @Bean
    TimeSource timeSource(Clock clock) {
        return new ClockTimeSource(clock);
    }

    @Bean
    TransferIdGenerator transferIdGenerator() {
        return new UuidTransferIdGenerator();
    }

    /** The only TransferFundsUseCase bean: the plain service wrapped in a transaction (D23). */
    @Bean
    TransferFundsUseCase transferFundsUseCase(AccountRepository accounts, TimeSource timeSource,
            TransferIdGenerator transferIdGenerator, PlatformTransactionManager transactionManager) {
        return new TransactionalTransferFundsUseCase(
                new TransferFundsService(accounts, timeSource, transferIdGenerator),
                new TransactionTemplate(transactionManager));
    }
}
