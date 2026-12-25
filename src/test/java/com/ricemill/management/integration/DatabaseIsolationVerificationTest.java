package com.ricemill.management.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.EnabledIf;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("mysql-test")
@EnabledIf("#{systemProperties['mysql.test'] == 'true'}")
class DatabaseIsolationVerificationTest {

    @Autowired
    private DataSource dataSource;

    @Test
    void runtimeConnectionIsIsolatedMySQLTestDatabase() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();

            String productName = metaData.getDatabaseProductName();
            String url = metaData.getURL();
            String catalog = connection.getCatalog();

            // Actual database product must be MySQL
            assertTrue(productName.toLowerCase().contains("mysql"),
                    "Database product must be MySQL, but was: " + productName);

            // Active JDBC URL must target localhost:3306/ricemill_test
            assertTrue(url.contains("localhost:3306/ricemill_test"),
                    "JDBC URL must target localhost:3306/ricemill_test, but was: " + url);

            // Connected catalog/database must be ricemill_test
            assertEquals("ricemill_test", catalog,
                    "Connected catalog must be ricemill_test, but was: " + catalog);

            // Must NOT be the development database
            assertFalse("rice_mill_db".equalsIgnoreCase(catalog),
                    "Tests must not connect to rice_mill_db");
            assertFalse(url.contains("rice_mill_db"),
                    "JDBC URL must not reference rice_mill_db");
        }
    }
}