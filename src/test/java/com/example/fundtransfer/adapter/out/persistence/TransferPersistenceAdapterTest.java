package com.example.fundtransfer.adapter.out.persistence;

import com.example.fundtransfer.application.port.out.TransferRepository;
import com.example.fundtransfer.application.port.out.TransferRepositoryContract;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(TransferPersistenceAdapter.class)
class TransferPersistenceAdapterTest extends TransferRepositoryContract {

    @Autowired
    private TransferPersistenceAdapter adapter;

    @Autowired
    private SpringDataTransferRepository springDataRepository;

    @Override
    protected TransferRepository repository() {
        return adapter;
    }

    /**
     * As in AccountPersistenceAdapterTest: the inherited contract tests run WITHOUT a test transaction, so every
     * save commits and the queries really hit the database; committed data must therefore be cleaned up here.
     */
    @AfterEach
    void deleteCommittedData() {
        springDataRepository.deleteAll();
    }
}
