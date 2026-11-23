package com.example.fundtransfer.application.port.out;

import com.example.fundtransfer.domain.TransferId;

public interface TransferIdGenerator {

    TransferId next();
}
