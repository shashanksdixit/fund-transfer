package com.example.fundtransfer.adapter.out.system;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fundtransfer.domain.TransferId;
import org.junit.jupiter.api.Test;

class UuidTransferIdGeneratorTest {

    private final UuidTransferIdGenerator generator = new UuidTransferIdGenerator();

    @Test
    void generates_a_new_id_each_time() {
        TransferId first = generator.next();
        TransferId second = generator.next();

        assertThat(first.value()).isNotNull();
        assertThat(second).isNotEqualTo(first);
    }
}
