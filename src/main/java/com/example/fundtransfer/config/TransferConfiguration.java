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

    @Bean
    TransferFundsUseCase transferFundsUseCase(AccountRepository accounts, TimeSource timeSource,
            TransferIdGenerator transferIdGenerator) {
        return new TransferFundsService(accounts, timeSource, transferIdGenerator);
    }
}
