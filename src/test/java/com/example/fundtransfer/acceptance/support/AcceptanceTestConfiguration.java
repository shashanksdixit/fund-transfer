package com.example.fundtransfer.acceptance.support;

import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.support.DatabaseCleaner;
import javax.sql.DataSource;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

/**
 * Test-only beans for acceptance tests: the controllable clock and the drivers.
 */
@TestConfiguration(proxyBeanMethods = false)
public class AcceptanceTestConfiguration {

    @Bean
    @Primary
    TestClock testClock() {
        return new TestClock();
    }

    @Bean
    DatabaseCleaner databaseCleaner(DataSource dataSource) {
        return new DatabaseCleaner(dataSource);
    }

    @Bean
    TransferApiDriver transferApiDriver(Environment environment) {
        return new TransferApiDriver(environment);
    }

    @Bean
    AccountsDriver accountsDriver(AccountRepository accountRepository) {
        return new AccountsDriver(accountRepository);
    }
}
