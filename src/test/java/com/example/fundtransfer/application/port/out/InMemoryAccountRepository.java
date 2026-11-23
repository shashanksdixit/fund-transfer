package com.example.fundtransfer.application.port.out;

import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * In-memory fake of {@link AccountRepository} for service tests; verified by {@link InMemoryAccountRepositoryTest}.
 */
public class InMemoryAccountRepository implements AccountRepository {

    private final Map<AccountId, Account> accounts = new HashMap<>();

    @Override
    public Optional<Account> findById(AccountId id) {
        return Optional.ofNullable(accounts.get(id));
    }

    @Override
    public void save(Account account) {
        accounts.put(account.id(), account);
    }
}
