package com.coderoyale.status;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Access rules are checked in AccessRulesTest, so the security filters are off here. */
@WebMvcTest(StatusController.class)
@AutoConfigureMockMvc(addFilters = false)
class StatusControllerTest {

	@Autowired
	private MockMvcTester mvc;

	@Test
	void reportsThatTheServerIsUpWithItsOwnTime() {
		assertThat(mvc.get().uri("/api/v1/status")).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{
				  "name": "code-royale",
				  "status": "UP",
				  "serverTime": "2027-01-10T12:00:00Z"
				}
				""");
	}

	@TestConfiguration
	static class FixedTime {

		@Bean
		Clock clock() {
			return Clock.fixed(Instant.parse("2027-01-10T12:00:00Z"), ZoneOffset.UTC);
		}

	}

}
