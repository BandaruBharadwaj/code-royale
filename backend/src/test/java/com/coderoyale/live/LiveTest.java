package com.coderoyale.live;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Player;
import com.coderoyale.TestClock;
import com.coderoyale.battle.service.BattleTimer;
import com.coderoyale.notification.domain.NotificationType;
import com.coderoyale.notification.service.NotificationService;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.support.TransactionTemplate;

/** Live connections over a real network port, and everything that must not be possible with them. */
@ApplicationTest
class LiveTest {

	@LocalServerPort
	private int port;

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestClock clock;

	@Autowired
	private BattleTimer timer;

	@Autowired
	private LiveConnections connections;

	@Autowired
	private NotificationService notifications;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private SimpUserRegistry listeners;

	private final List<LiveBrowser> browsers = new ArrayList<>();

	private Player asha;

	private Player ben;

	@BeforeEach
	void createPlayers() {
		this.asha = new Player(this.mvc, "Asha");
		this.ben = new Player(this.mvc, "Ben");
	}

	@AfterEach
	void cleanUp() {
		this.browsers.forEach(LiveBrowser::close);
		try {
			Awaitility.await().until(() -> this.connections.count() == 0);
		}
		finally {
			this.jdbc.sql("delete from battles").update();
			this.jdbc.sql("delete from users").update();
			this.clock.reset();
		}
	}

	// ---- What the website does

	@Test
	void bothPlayersSeeEveryChangeAtOnce() {
		LiveBrowser ashas = listening(this.asha);
		LiveBrowser bens = listening(this.ben);

		Map<String, Object> lobby = this.asha.challenge("EASY");
		this.ben.join(lobby.get("inviteCode"));
		Map<String, Object> joined = waitFor(ashas, "READY_CHECK");
		assertThat(joined).containsEntry("id", lobby.get("id"));
		assertThat(read(joined, "you.username")).isEqualTo("Asha");
		assertThat(read(joined, "opponent.username")).isEqualTo("Ben");
		assertThat(read(waitFor(bens, "READY_CHECK"), "you.username")).isEqualTo("Ben");

		this.asha.ready(lobby.get("id"));
		this.ben.ready(lobby.get("id"));
		assertThat(waitFor(ashas, "COUNTDOWN")).containsEntry("question", null).containsEntry("deadlineAt", null);

		this.clock.advance(Duration.ofSeconds(5));
		this.timer.check();
		assertThat(read(waitFor(ashas, "IN_PROGRESS"), "question.title")).isNotNull();
		assertThat(read(waitFor(bens, "IN_PROGRESS"), "question.title")).isNotNull();

		this.asha.surrender(lobby.get("id"));
		assertThat(read(waitFor(bens, "COMPLETED"), "opponent.state")).isEqualTo("SURRENDERED");
		assertThat(read(waitFor(bens, "COMPLETED"), "result.outcome")).isEqualTo("WIN");
		assertThat(read(waitFor(ashas, "COMPLETED"), "result.outcome")).isEqualTo("LOSS");
		assertThat(waitFor(bens, "COMPLETED")).containsOnlyKeys(json(this.ben.battle(lobby.get("id"))).keySet());
	}

	@Test
	void everyTabGetsTheNews() {
		LiveBrowser first = listening(this.asha);
		LiveBrowser second = listening(this.asha);

		this.ben.join(this.asha.challenge("EASY").get("inviteCode"));

		waitFor(first, "READY_CHECK");
		waitFor(second, "READY_CHECK");
	}

	@Test
	void battlesOfOthersStaySecret() {
		LiveBrowser chen = listening(new Player(this.mvc, "Chen"));
		LiveBrowser ashas = listening(this.asha);

		this.ben.join(this.asha.challenge("EASY").get("inviteCode"));

		waitFor(ashas, "READY_CHECK");
		assertThat(chen.battles()).isEmpty();
	}

	@Test
	void newsArriveInEveryTabOfThePlayerAndNowhereElse() {
		LiveBrowser first = listening(this.asha, LiveBrowser.NOTIFICATIONS);
		LiveBrowser second = listening(this.asha, LiveBrowser.NOTIFICATIONS);
		LiveBrowser bens = listening(this.ben, LiveBrowser.NOTIFICATIONS);
		send("Asha");

		List.of(first, second).forEach((tab) -> {
			Map<String, Object> news = waitForNews(tab, 1);
			assertThat(news).isEqualTo(news(this.asha, news.get("serverTime")));
		});
		this.asha.post("/api/v1/notifications/read", Map.of("upTo", Long.MAX_VALUE));
		waitForNews(first, 0);
		waitForNews(second, 0);
		assertThat(bens.messages(LiveBrowser.NOTIFICATIONS)).isEmpty();
	}

	private void send(String username) {
		Long userId = this.jdbc.sql("select id from users where username = ?")
			.param(username)
			.query(Long.class)
			.single();
		this.transaction.executeWithoutResult((status) -> this.notifications.send(userId, NotificationType.REMATCH,
				"battle", Map.of("name", "Ben")));
	}

	private static Map<String, Object> news(Player player, Object serverTime) {
		Map<String, Object> news = json(player.get("/api/v1/notifications"));
		news.put("serverTime", serverTime);
		return news;
	}

	private static Map<String, Object> waitForNews(LiveBrowser browser, int unread) {
		return Awaitility.await()
			.atMost(Duration.ofSeconds(20))
			.until(() -> browser.messages(LiveBrowser.NOTIFICATIONS)
				.stream()
				.filter((news) -> news.get("unread").equals(unread))
				.findFirst(), (news) -> news.isPresent())
			.orElseThrow();
	}

	// ---- What only an attacker does

	@ParameterizedTest
	@ValueSource(strings = { "", "Bearer ", "Bearer x.y.z", "Basic QXNoYTpzZWNyZXQ=",
			"Bearer eyJhbGciOiJub25lIn0.eyJpc3MiOiJjb2RlLXJveWFsZSIsInN1YiI6IjEiLCJleHAiOjk5OTk5OTk5OTl9." })
	void withoutAValidTokenNobodyGetsIn(String authorization) {
		LiveBrowser browser = open();
		browser.send("CONNECT", authorization.isEmpty() ? Map.of("accept-version", "1.2")
				: Map.of("accept-version", "1.2", "Authorization", authorization), "");

		assertRefused(browser, 4001);
	}

	@Test
	void expiredTokenIsRefused() {
		String token = this.asha.getAccessToken();
		this.clock.advance(Duration.ofMinutes(16));

		LiveBrowser browser = open();
		browser.signIn(token);

		assertRefused(browser, 4001);
	}

	@Test
	void listeningNeedsASignIn() {
		LiveBrowser browser = open();
		browser.subscribe(LiveBrowser.BATTLES);

		assertClosed(browser);
		assertThat(browser.frames()).allSatisfy((frame) -> assertThat(frame).startsWith("ERROR"));
	}

	/** The third one is the name behind Asha's own channel. With a foreign session it would be Ben's. */
	@ParameterizedTest
	@ValueSource(strings = { "/queue/battles", "/topic/battles", "/queue/battles-user123", "/user/2/queue/battles",
			"/user/queue/other", "/user/queue/battles/../x", "/**", "/user/**", "/queue/*", "" })
	void playersCanOnlyListenToTheirOwnNews(String channel) {
		LiveBrowser browser = open();
		browser.signIn(this.asha.getAccessToken());
		browser.waitForFrame("CONNECTED");
		browser.subscribe(channel);

		assertRefused(browser, 4003);
	}

	@ParameterizedTest
	@ValueSource(strings = { "/user/queue/battles", "/queue/battles", "/app/battles", "/topic/battles" })
	void nobodyCanSendFakeNews(String channel) {
		LiveBrowser bens = listening(this.ben);
		LiveBrowser browser = listening(this.asha);
		browser.send("SEND", Map.of("destination", channel, "content-type", "application/json"),
				"{\"status\":\"COMPLETED\"}");

		assertRefused(browser, 4003);
		assertThat(bens.battles()).isEmpty();
	}

	@Test
	void otherPagesCannotConnect() {
		assertThatThrownBy(() -> new LiveBrowser(this.port, "Origin", "https://evil.example"))
			.hasMessageContaining("WebSocketHandshakeException");
		this.browsers.add(new LiveBrowser(this.port, "Origin", "http://127.0.0.1:" + this.port));
	}

	@Test
	void hugeMessagesCloseTheConnection() {
		LiveBrowser browser = open();
		browser.send("CONNECT", Map.of("accept-version", "1.2", "Authorization", "x".repeat(20_000)), "");

		assertClosed(browser);
		assertThat(browser.closeCode()).as("too big, not just a wrong token").isEqualTo(1009);
	}

	/** Otherwise somebody without an account could fill the memory of the server. */
	@Test
	void hugeMessagesInSmallPiecesCloseTheConnection() {
		LiveBrowser browser = open();
		browser.sendPiece("CONNECT\naccept-version:1.2\nAuthorization:" + "x".repeat(5000));
		browser.sendPiece("x".repeat(5000));

		assertClosed(browser);
	}

	@Test
	void silentConnectionsAreClosedAfterTenSeconds() {
		this.clock.stop();
		LiveBrowser silent = open();
		LiveBrowser signedIn = listening(this.asha);

		this.clock.advance(Duration.ofSeconds(9));
		this.connections.closeOverdue();
		assertThat(this.connections.count()).isEqualTo(2);
		this.clock.advance(Duration.ofSeconds(1));
		this.connections.closeOverdue();

		assertClosed(silent);
		assertThat(silent.closeCode()).isEqualTo(4001);
		assertThat(signedIn.closeCode()).isNull();
	}

	@Test
	void connectionEndsTogetherWithItsToken() {
		LiveBrowser browser = listening(this.asha);

		this.clock.advance(Duration.ofMinutes(14));
		this.connections.closeOverdue();
		assertThat(this.connections.count()).isOne();
		this.clock.advance(Duration.ofMinutes(1));
		this.connections.closeOverdue();

		assertClosed(browser);
		assertThat(browser.closeCode()).isEqualTo(4001);
		this.asha.refresh();
		listening(this.asha);
	}

	@Test
	void tenConnectionsPerPlayer() {
		for (int i = 0; i < 10; i++) {
			listening(this.asha);
		}

		LiveBrowser oneTooMany = open();
		oneTooMany.signIn(this.asha.getAccessToken());
		assertRefused(oneTooMany, 4003);
		listening(this.ben);
		this.browsers.getFirst().close();
		Awaitility.await().until(() -> this.connections.count() == 10);
		listening(this.asha);
	}

	// ---- Helpers

	private LiveBrowser open() {
		LiveBrowser browser = new LiveBrowser(this.port);
		this.browsers.add(browser);
		return browser;
	}

	private LiveBrowser listening(Player player) {
		return listening(player, LiveBrowser.BATTLES);
	}

	private LiveBrowser listening(Player player, String channel) {
		int before = this.listeners.findSubscriptions((subscription) -> true).size();
		LiveBrowser browser = LiveBrowser.listening(this.port, player.getAccessToken(), channel);
		this.browsers.add(browser);
		Awaitility.await().until(() -> this.listeners.findSubscriptions((subscription) -> true).size() > before);
		return browser;
	}

	private static Map<String, Object> waitFor(LiveBrowser browser, String status) {
		return Awaitility.await()
			.atMost(Duration.ofSeconds(20))
			.until(() -> browser.battles().stream().filter((battle) -> battle.get("status").equals(status)).findFirst(),
					(battle) -> battle.isPresent())
			.orElseThrow();
	}

	/** The connection is closed without an explanation. */
	private static void assertRefused(LiveBrowser browser, int code) {
		assertClosed(browser);
		assertThat(browser.closeCode()).isEqualTo(code);
		assertThat(browser.frames()).allSatisfy((frame) -> assertThat(frame).startsWith("CONNECTED"));
	}

	private static void assertClosed(LiveBrowser browser) {
		Awaitility.await().atMost(Duration.ofSeconds(20)).until(() -> browser.closeCode() != null);
	}

}
