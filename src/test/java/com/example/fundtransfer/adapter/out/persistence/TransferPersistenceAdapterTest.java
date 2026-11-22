package com.example.fundtransfer.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.application.port.out.TransferRepository;
import com.example.fundtransfer.application.port.out.TransferRepositoryContract;
import com.example.fundtransfer.domain.Transfer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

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

    /**
     * T14: an entity read from the database is not new, so Spring Data merges or deletes it (deleteAll above).
     * Without a test transaction, so findById reads through a new EntityManager instead of returning the instance
     * that save just persisted.
     */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void entity_loaded_from_the_database_is_not_new() {
        Transfer transfer = transfer(ACC_1001, ACC_1002, "1000.00", DAY.start());
        adapter.save(transfer);

        assertThat(springDataRepository.findById(transfer.id().value()).orElseThrow().isNew()).isFalse();
    }
}
