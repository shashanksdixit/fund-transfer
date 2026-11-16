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

    @Override
    public void save(Account account) {
        jpaRepository.save(toEntity(account));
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
