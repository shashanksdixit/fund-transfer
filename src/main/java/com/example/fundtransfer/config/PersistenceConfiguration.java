package com.example.fundtransfer.config;

import com.example.fundtransfer.adapter.out.persistence.AccountPersistenceAdapter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Wires the persistence adapters that implement the application's driven ports.
 */
@Configuration(proxyBeanMethods = false)
@Import(AccountPersistenceAdapter.class)
public class PersistenceConfiguration {
}
