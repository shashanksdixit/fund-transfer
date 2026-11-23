package com.example.fundtransfer.acceptance.support;

import com.example.fundtransfer.support.DatabaseCleaner;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

/**
 * Base for acceptance tests: the real application on a random port with H2.
 * Before each test the database is emptied and the clock is reset to the spec's "current date/time".
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(AcceptanceTestConfiguration.class)
public abstract class AcceptanceTestBase {

    @Autowired
    protected TransferApiDriver transferApi;

    @Autowired
    protected AccountsDriver accounts;

    @Autowired
    protected TestClock clock;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void resetState() {
        databaseCleaner.clean();
        clock.reset();
    }
}
