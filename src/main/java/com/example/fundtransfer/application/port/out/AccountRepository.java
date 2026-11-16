package com.example.fundtransfer.application.port.out;

import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import java.util.Optional;

public interface AccountRepository {

    Optional<Account> findById(AccountId id);

    void save(Account account);
}
