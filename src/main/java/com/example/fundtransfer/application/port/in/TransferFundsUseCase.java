package com.example.fundtransfer.application.port.in;

public interface TransferFundsUseCase {

    TransferResult transfer(TransferFundsCommand command);
}
