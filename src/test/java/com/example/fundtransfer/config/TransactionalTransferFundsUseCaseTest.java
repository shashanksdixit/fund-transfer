package com.example.fundtransfer.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fundtransfer.support.DatabaseCleaner;
import com.example.fundtransfer.adapter.out.persistence.AccountPersistenceAdapter;
import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.AccountStatus;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import java.math.BigDecimal;
import java.util.Optional;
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
 * D23: debit and credit happen together or not at all. Runs the real wiring against H2 and simulates a crash
 * between debit and credit. No test transaction: every commit is real, so committed data is cleaned up here.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class TransactionalTransferFundsUseCaseTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class CrashBetweenDebitAndCredit {

        @Bean
        @Primary
        AccountRepository crashingOnSecondSave(AccountPersistenceAdapter real) {
            return new CrashOnSecondSaveAccountRepository(real);
        }
    }

    /** Delegates to the real adapter; the second save() throws (simulated crash between debit and credit). */
    static final class CrashOnSecondSaveAccountRepository implements AccountRepository {

        private final AccountRepository delegate;
        private int saves;

        CrashOnSecondSaveAccountRepository(AccountRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public Optional<Account> findById(AccountId id) {
            return delegate.findById(id);
        }

        @Override
        public void save(Account account) {
            if (++saves == 2) {
                throw new RuntimeException("simulated crash");
            }
            delegate.save(account);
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
    @DisplayName("D23: a crash between debit and credit leaves both balances unchanged")
    void crash_between_debit_and_credit_leaves_both_balances_unchanged() {
        accounts.save(account("ACC-1001", "100000.00", "25000.00"));
        accounts.save(account("ACC-2001", "2000.00", "10000.00"));

        assertThatThrownBy(() -> useCase.transfer(new TransferFundsCommand(
                new RequestId("req-d23"),
                new AccountId("ACC-1001"),
                new AccountId("ACC-2001"),
                new BigDecimal("1234.56"), Currency.INR)))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("simulated crash");

        assertThat(balanceOf("ACC-1001")).isEqualTo(inr("100000.00"));
        assertThat(balanceOf("ACC-2001")).isEqualTo(inr("2000.00"));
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
