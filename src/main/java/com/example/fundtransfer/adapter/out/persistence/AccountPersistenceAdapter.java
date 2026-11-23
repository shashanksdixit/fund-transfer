package com.example.fundtransfer.adapter.out.persistence;

import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Money;
import java.util.Optional;

/**
 * Implements the {@link AccountRepository} out port with Spring Data JPA, mapping between domain and JPA entity.
 */
public class AccountPersistenceAdapter implements AccountRepository {

    private final SpringDataAccountRepository jpaRepository;

    AccountPersistenceAdapter(SpringDataAccountRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<Account> findById(AccountId id) {
        return jpaRepository.findById(id.value()).map(AccountPersistenceAdapter::toDomain);
    }

    /**
     * No lost update under concurrent transfers (R5): updates the entity loaded earlier in the same transaction (it
     * carries the version that was read), so a concurrent commit in between makes the flush fail with an
     * optimistic-locking failure. A new account is inserted.
     */
    @Override
    public void save(Account account) {
        AccountJpaEntity entity = jpaRepository.findById(account.id().value())
                .map(existing -> updated(existing, account))
                .orElseGet(() -> toEntity(account));
        jpaRepository.save(entity);
    }

    private static AccountJpaEntity updated(AccountJpaEntity entity, Account account) {
        entity.update(
                account.balance().currency(),
                account.balance().amount(),
                account.status(),
                account.dailyTransferLimit().amount());
        return entity;
    }

    private static AccountJpaEntity toEntity(Account account) {
        return new AccountJpaEntity(
                account.id().value(),
                account.balance().currency(),
                account.balance().amount(),
                account.status(),
                account.dailyTransferLimit().amount());
    }

    private static Account toDomain(AccountJpaEntity entity) {
        return new Account(
                new AccountId(entity.getId()),
                new Money(entity.getBalance(), entity.getCurrency()),
                entity.getStatus(),
                new Money(entity.getDailyTransferLimit(), entity.getCurrency()));
    }
}
