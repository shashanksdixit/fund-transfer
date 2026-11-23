package com.example.fundtransfer.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fundtransfer.application.port.out.AccountRepository;
import com.example.fundtransfer.application.port.out.AccountRepositoryContract;
import com.example.fundtransfer.domain.Account;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.AccountStatus;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@DataJpaTest
@Import(AccountPersistenceAdapter.class)
class AccountPersistenceAdapterTest extends AccountRepositoryContract {

    @Autowired
    private AccountPersistenceAdapter adapter;

    @Autowired
    private SpringDataAccountRepository springDataRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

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

    /** No lost update (R5 under concurrency): an account read before another transaction committed a change to it
     * cannot be saved. */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void save_after_a_concurrent_commit_fails_with_optimistic_locking() {
        AccountId id = new AccountId("ACC-2001");
        adapter.save(account(id, "2000.00"));
        TransactionTemplate outer = new TransactionTemplate(transactionManager);
        TransactionTemplate concurrent = new TransactionTemplate(transactionManager);
        concurrent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> outer.executeWithoutResult(status -> {
            Account readBeforeConcurrentCommit = adapter.findById(id).orElseThrow();
            concurrent.executeWithoutResult(s -> adapter.save(adapter.findById(id).orElseThrow().debit(inr("1500.00"))));
            adapter.save(readBeforeConcurrentCommit.debit(inr("1500.00")));
        })).isInstanceOf(OptimisticLockingFailureException.class);
    }

    private static Account account(AccountId id, String balance) {
        return new Account(id, inr(balance), AccountStatus.ACTIVE, inr("10000.00"));
    }

    private static Money inr(String amount) {
        return new Money(new BigDecimal(amount), Currency.INR);
    }
}
