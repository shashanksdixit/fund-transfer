package com.example.fundtransfer.application.port.out;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.AccountStatus;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Behaviour every {@link AccountRepository} implementation must have: the persistence adapter and the
 * in-memory fake used by service tests both extend this contract.
 */
public abstract class AccountRepositoryContract {

    protected abstract AccountRepository repository();

    @Test
    void saved_account_can_be_found_by_id() {
        Account account = new Account(
                new AccountId("ACC-1001"),
                new Money(new BigDecimal("100000.00"), Currency.INR),
                AccountStatus.ACTIVE,
                new Money(new BigDecimal("25000.00"), Currency.INR));

        repository().save(account);

        assertThat(repository().findById(new AccountId("ACC-1001"))).contains(account);
    }

    /** R2: an unknown id is not found, even when other accounts exist. */
    @Test
    void unknown_account_is_not_found() {
        repository().save(new Account(
                new AccountId("ACC-1001"),
                new Money(new BigDecimal("100000.00"), Currency.INR),
                AccountStatus.ACTIVE,
                new Money(new BigDecimal("25000.00"), Currency.INR)));

        assertThat(repository().findById(new AccountId("ACC-9999"))).isEmpty();
    }

    @Test
    void saving_an_existing_account_replaces_it() {
        Account account = new Account(
                new AccountId("ACC-1001"),
                new Money(new BigDecimal("100000.00"), Currency.INR),
                AccountStatus.ACTIVE,
                new Money(new BigDecimal("25000.00"), Currency.INR));
        repository().save(account);
        Account debited = account.debit(new Money(new BigDecimal("1234.56"), Currency.INR));

        repository().save(debited);

        assertThat(repository().findById(new AccountId("ACC-1001"))).contains(debited);
    }
}
