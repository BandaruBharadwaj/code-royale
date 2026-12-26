package com.coderoyale.notification;

import static com.coderoyale.Player.json;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.TestClock;
import com.coderoyale.notification.domain.NotificationType;
import com.coderoyale.notification.service.NotificationService;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.support.TransactionTemplate;

@ApplicationTest
class NotificationTest {

	private static final String LIST = "/api/v1/notifications";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestClock clock;

	@Autowired
	private NotificationService notifications;

	@Autowired
	private TransactionTemplate transaction;

	private Browser asha;

	private Browser ben;

	@BeforeEach
	void signIn() {
		this.asha = new Browser(this.mvc);
		this.asha.register("Asha");
		this.ben = new Browser(this.mvc);
		this.ben.register("Ben");
	}

	@AfterEach
	void cleanUp() {
		this.jdbc.sql("delete from users").update();
		this.clock.reset();
	}

	@Test
	void newestComesFirst() {
		send("Asha", "a");
		send("Asha", "b");

		Map<String, Object> list = json(this.asha.get(LIST));

		assertThat(list).containsOnlyKeys("unread", "items", "serverTime").containsEntry("unread", 2);
		assertThat(sources(this.asha)).containsExactly("b", "a");
		assertThat(json(this.ben.get(LIST))).containsEntry("unread", 0);
	}

	@Test
	void newerNewsStayUnread() {
		send("Asha", "a");
		send("Asha", "b");
		send("Ben", "c");
		Object seen = JsonPath.read(json(this.asha.get(LIST)), "$.items[0].id");
		send("Asha", "d");

		Map<String, Object> list = json(this.asha.post(LIST + "/read", Map.of("upTo", seen)));

		assertThat(list).containsEntry("unread", 1);
		assertThat(JsonPath.<List<Boolean>>read(list, "$.items[*].read")).containsExactly(false, true, true);
		assertThat(json(this.ben.get(LIST))).as("not Ben's").containsEntry("unread", 1);
	}

	@Test
	void nobodyCanReadForSomebodyElse() {
		send("Asha", "a");

		this.ben.post(LIST + "/read", Map.of("upTo", Long.MAX_VALUE));

		assertThat(json(this.asha.get(LIST))).containsEntry("unread", 1);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"upTo\": null}", "{\"upTo\": \"x\"}", "" })
	void readingNeedsANumber(String body) {
		assertThat(this.asha.post(LIST + "/read", body)).hasStatus(HttpStatus.BAD_REQUEST);
	}

	@Test
	void sameSourceReplacesItsEarlierNews() {
		send("Asha", "a");
		send("Asha", "b");
		this.asha.post(LIST + "/read", Map.of("upTo", Long.MAX_VALUE));

		send("Asha", "a");

		assertThat(json(this.asha.get(LIST))).containsEntry("unread", 1);
		assertThat(sources(this.asha)).containsExactly("a", "b");
	}

	@Test
	void withdrawnNewsDisappearForEverybody() {
		send("Asha", "a");
		send("Ben", "a");
		send("Ben", "b");

		this.transaction.executeWithoutResult((status) -> this.notifications.withdraw(NotificationType.REMATCH, "a"));

		assertThat(sources(this.asha)).isEmpty();
		assertThat(sources(this.ben)).containsExactly("b");
	}

	@Test
	void listIsShortButNothingUnreadIsForgotten() {
		for (int i = 1; i <= 32; i++) {
			send("Asha", "n" + i);
		}

		assertThat(json(this.asha.get(LIST))).containsEntry("unread", 32);
		assertThat(sources(this.asha)).hasSize(30).startsWith("n32").endsWith("n3");
	}

	@Test
	void afterThirtyDaysNewsAreRemoved() {
		send("Asha", "old");
		send("Ben", "old");
		this.clock.advance(Duration.ofDays(29));
		send("Asha", "young");
		this.clock.advance(Duration.ofDays(1).plusSeconds(1));

		send("Asha", "new");

		assertThat(this.jdbc.sql("select source_id from notifications join users on users.id = user_id where username = 'Asha'")
			.query(String.class)
			.list()).containsExactlyInAnyOrder("young", "new");
		assertThat(this.jdbc.sql("select count(*) from notifications").query(Long.class).single()).isEqualTo(3);
	}

	private void send(String username, String source) {
		Long userId = this.jdbc.sql("select id from users where username = ?")
			.param(username)
			.query(Long.class)
			.single();
		this.transaction.executeWithoutResult((status) -> this.notifications.send(userId, NotificationType.REMATCH,
				source, Map.of("source", source)));
	}

	private static List<String> sources(Browser browser) {
		return JsonPath.read(json(browser.get(LIST)), "$.items[*].payload.source");
	}

}
