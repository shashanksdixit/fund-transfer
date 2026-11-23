package com.example.fundtransfer.application.port.out;

class InMemoryTransferRepositoryTest extends TransferRepositoryContract {

    private final InMemoryTransferRepository repository = new InMemoryTransferRepository();

    @Override
    protected TransferRepository repository() {
        return repository;
    }
}
