package com.example.fundtransfer.adapter.out.persistence;

import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.application.port.out.AccountRepositoryContract;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(AccountPersistenceAdapter.class)
class AccountPersistenceAdapterTest extends AccountRepositoryContract {

    @Autowired
    private AccountPersistenceAdapter adapter;

    @Override
    protected AccountRepository repository() {
        return adapter;
    }
}
