package com.coderoyale;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Starts the whole application and checks how it is configured. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDatabase.class)
class CodeRoyaleApplicationTests {

	@Autowired
	private MockMvcTester mvc;

	@Test
	void healthIsUp() {
		assertThat(mvc.get().uri("/actuator/health")).hasStatusOk()
			.bodyJson()
			.extractingPath("$.status")
			.isEqualTo("UP");
	}

	@ParameterizedTest
	@ValueSource(strings = { "env", "beans", "configprops", "heapdump", "loggers" })
	void sensitiveActuatorPagesAreNotReachable(String page) {
		assertThat(mvc.get().uri("/actuator/" + page)).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void statusEndpointAppearsInTheApiDocumentation() {
		assertThat(mvc.get().uri("/v3/api-docs")).hasStatusOk()
			.bodyJson()
			.extractingPath("$.paths['/api/v1/status'].get")
			.isNotNull();
	}

	@Test
	void unknownAddressReturnsProblemDetails() {
		assertThat(mvc.get().uri("/api/v1/does-not-exist")).hasStatus(HttpStatus.NOT_FOUND)
			.hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
			.bodyJson()
			.extractingPath("$.status")
			.isEqualTo(404);
	}

}
