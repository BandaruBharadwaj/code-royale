package com.coderoyale;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;

/** An empty Redis in Docker, created for one test run and removed afterwards. */
@TestConfiguration(proxyBeanMethods = false)
public class TestRedis {

	private static final int PORT = 6379;

	/** Shared by all test classes. */
	private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8-alpine").withExposedPorts(PORT);

	@Bean
	@ServiceConnection(name = "redis")
	GenericContainer<?> redis() {
		return REDIS;
	}

}
