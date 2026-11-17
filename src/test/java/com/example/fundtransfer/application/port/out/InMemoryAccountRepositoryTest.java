package com.example.fundtransfer.application.port.out;

class InMemoryAccountRepositoryTest extends AccountRepositoryContract {

    private final InMemoryAccountRepository repository = new InMemoryAccountRepository();

    @Override
    protected AccountRepository repository() {
        return repository;
    }
}
