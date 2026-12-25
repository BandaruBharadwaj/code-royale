package com.coderoyale;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Starts the whole application and checks how it is configured. */
@ApplicationTest
class CodeRoyaleApplicationTests {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@AfterEach
	void cleanUp() {
		this.jdbc.sql("delete from users").update();
	}

	@Test
	void healthIsUp() {
		assertThat(mvc.get().uri("/actuator/health")).hasStatusOk()
			.bodyJson()
			.extractingPath("$.status")
			.isEqualTo("UP");
	}

	@ParameterizedTest
	@ValueSource(strings = { "env", "beans", "configprops", "heapdump", "loggers" })
	void sensitiveActuatorPagesDoNotExistEvenAfterSignIn(String page) {
		Browser browser = new Browser(this.mvc);
		browser.register("Asha");
		assertThat(browser.get("/actuator/" + page)).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void statusEndpointAppearsInTheApiDocumentation() {
		assertThat(mvc.get().uri("/v3/api-docs")).hasStatusOk()
			.bodyJson()
			.extractingPath("$.paths['/api/v1/status'].get")
			.isNotNull();
	}

}
