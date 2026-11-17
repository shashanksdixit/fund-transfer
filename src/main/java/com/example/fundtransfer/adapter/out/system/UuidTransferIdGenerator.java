package com.example.fundtransfer.adapter.out.system;

import com.example.fundtransfer.application.port.out.TransferIdGenerator;
import com.example.fundtransfer.domain.TransferId;
import java.util.UUID;

/**
 * Implements the {@link TransferIdGenerator} out port with random (version 4) UUIDs.
 */
public class UuidTransferIdGenerator implements TransferIdGenerator {

    @Override
    public TransferId next() {
        return new TransferId(UUID.randomUUID());
    }
}
