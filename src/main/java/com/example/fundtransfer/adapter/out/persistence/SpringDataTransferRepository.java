package com.example.fundtransfer.adapter.out.persistence;

import com.example.fundtransfer.domain.Currency;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SpringDataTransferRepository extends JpaRepository<TransferJpaEntity, UUID> {

    /** Sum of transfers sent from the source in [start, end); 0 when there are none. */
    @Query("""
            select coalesce(sum(t.amount), 0) from TransferJpaEntity t
            where t.sourceAccountId = :source and t.currency = :currency
              and t.executedAt >= :start and t.executedAt < :end""")
    BigDecimal sumSentBetween(@Param("source") String source, @Param("currency") Currency currency,
            @Param("start") Instant start, @Param("end") Instant end);

    Optional<TransferJpaEntity> findByRequestId(String requestId);
}
