package com.example.fundtransfer.adapter.out.persistence;

import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.application.port.out.AccountRepositoryContract;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(AccountPersistenceAdapter.class)
class AccountPersistenceAdapterTest extends AccountRepositoryContract {

    @Autowired
    private AccountPersistenceAdapter adapter;

    @Autowired
    private SpringDataAccountRepository springDataRepository;

    @Override
    protected AccountRepository repository() {
        return adapter;
    }

    /**
     * The inherited contract tests run WITHOUT a test transaction (Spring looks for @Transactional on the class
     * that declares the test method, i.e. the Spring-free contract). Every call commits and findById reads through
     * a new EntityManager, so reads really hit the database; committed data must therefore be cleaned up here.
     * Do not "fix" this with @Transactional.
     */
    @AfterEach
    void deleteCommittedData() {
        springDataRepository.deleteAll();
    }
}
