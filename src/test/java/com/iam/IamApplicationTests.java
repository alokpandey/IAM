package com.iam;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * qcell
 * basic application context test
 * disabled because it requires fabric database connection
 * integration tests should be run separately with proper database setup
 */
@SpringBootTest
@Disabled("requires fabric database connection - run integration tests separately")
class IamApplicationTests {

    @Test
    void contextLoads() {
        // verifies that the spring application context loads successfully
        // this test is disabled - see class-level @Disabled annotation
    }
}

