package com.coderoyale;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * An empty PostgreSQL in Docker, created for one test run and removed afterwards. The tests
 * never touch the development database.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestDatabase {

	/** Shared by all test classes, because starting it takes a few seconds. */
	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgres() {
		return POSTGRES;
	}

}
