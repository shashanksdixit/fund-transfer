package com.example.fundtransfer.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.application.port.out.TransferRepository;
import com.example.fundtransfer.application.port.out.TransferRepositoryContract;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Transfer;
import java.math.BigDecimal;
import java.util.UUID;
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
     * An entity read from the database is not new, so Spring Data merges or deletes it (deleteAll above).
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

    /**
     * An entity that was just saved is not new any more: Spring Data skips delete for a new entity, so deleting the
     * same instance would otherwise silently do nothing. Without a test transaction, so save and delete commit.
     */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void entity_saved_then_deleted_as_the_same_instance_is_gone() {
        TransferJpaEntity entity = new TransferJpaEntity(UUID.randomUUID(), "REQ-0071", "ACC-1001", "ACC-2001",
                new BigDecimal("1000.00"), Currency.INR, DAY.start());
        springDataRepository.save(entity);

        springDataRepository.delete(entity);

        assertThat(springDataRepository.count()).isZero();
    }
}
