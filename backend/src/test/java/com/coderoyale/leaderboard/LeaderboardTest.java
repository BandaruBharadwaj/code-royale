package com.coderoyale.leaderboard;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.TestClock;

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

@ApplicationTest
class LeaderboardTest {

	private static final String BOARDS = "/api/v1/leaderboards";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TestClock clock;

	private Browser asha;

	private YearMonth month;

	private Instant monthStart;

	@BeforeEach
	void signIn() {
		this.clock.stop();
		this.month = YearMonth.from(this.clock.instant().atOffset(ZoneOffset.UTC));
		this.monthStart = startOf(this.month);
		this.asha = new Browser(this.mvc);
		this.asha.register("Asha");
	}

	@AfterEach
	void cleanUp() {
		this.jdbc.sql("delete from users").update();
		this.clock.reset();
	}

	// ---- The month

	@Test
	void mostXpOfTheMonthWins() {
		addPlayers("Ben", "Chen", "Dev");
		earn("Asha", 100, this.monthStart);
		earn("Ben", 150, this.monthStart);
		earn("Ben", 60, this.monthStart.plusSeconds(1));
		earn("Chen", 5000, this.monthStart.minusNanos(1000));

		Map<String, Object> board = board("");

		assertThat(places(board)).containsExactly("1 Ben 210", "2 Asha 100");
		assertThat(board).containsEntry("board", "MONTH");
		assertThat(read(board, "season.month")).isEqualTo(this.month.toString());
		assertThat(read(board, "season.endsAt")).isEqualTo(startOf(this.month.plusMonths(1)).toString());
		assertThat(read(board, "season.isOver")).isEqualTo(false);
		assertThat(read(board, "you.place")).isEqualTo(2);
		Map<String, Object> best = JsonPath.read(board, "$.players[0]");
		assertThat(best).containsOnlyKeys("place", "username", "displayName", "avatarKey", "level", "rank", "points")
			.containsEntry("level", 2)
			.containsEntry("rank", "ROOKIE_CODER");
	}

	@Test
	void earlierMonthsStayAsTheyWere() {
		addPlayers("Ben");
		earn("Asha", 100, startOf(this.month.minusMonths(2)));
		earn("Ben", 90, this.monthStart.minusNanos(1000));
		earn("Ben", 500, this.monthStart);

		Map<String, Object> last = board("?month=" + this.month.minusMonths(1));

		assertThat(places(last)).containsExactly("1 Ben 90");
		assertThat(last).containsEntry("you", null);
		assertThat(read(last, "season.isOver")).isEqualTo(true);
		assertThat(read(last, "season.previous")).isEqualTo(this.month.minusMonths(2).toString());
		assertThat(read(last, "season.next")).isEqualTo(this.month.toString());
		Map<String, Object> first = board("?month=" + this.month.minusMonths(2));
		assertThat(places(first)).containsExactly("1 Asha 100");
		assertThat(read(first, "season.previous")).as("nobody had XP before").isNull();
		assertThat(read(board(""), "season.next")).isNull();
		assertThat(this.asha.get(BOARDS + "?month=" + this.month.minusMonths(3))).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void withoutAnyXpTheRankingIsEmpty() {
		Map<String, Object> board = board("");

		assertThat(places(board)).isEmpty();
		assertThat(board).containsEntry("you", null);
		assertThat(read(board, "season.previous")).isNull();
	}

	@Test
	void equalPointsShareAPlace() {
		addPlayers("Ben", "Chen", "Dev");
		earn("Asha", 100, this.monthStart.plusSeconds(20));
		earn("Ben", 100, this.monthStart.plusSeconds(10));
		earn("Chen", 200, this.monthStart);
		earn("Dev", 50, this.monthStart);

		assertThat(places(board(""))).as("Ben was there before Asha")
			.containsExactly("1 Chen 200", "2 Ben 100", "2 Asha 100", "4 Dev 50");
	}

	@Test
	void ownPlaceIsShownEvenIfItIsFarDown() {
		for (int i = 1; i <= 52; i++) {
			addPlayers("Bot" + i);
			earn("Bot" + i, 1000 + i, this.monthStart);
		}
		earn("Asha", 10, this.monthStart);

		for (String board : List.of("MONTH", "XP")) {
			Map<String, Object> answer = board("?board=" + board);
			assertThat(places(answer)).hasSize(50).startsWith("1 Bot52 1052").endsWith("50 Bot3 1003");
			assertThat(read(answer, "you.place")).isEqualTo(53);
			assertThat(read(answer, "you.points")).isEqualTo(10);
		}
	}

	@Test
	void blockedPlayersDisappear() {
		addPlayers("Ben", "Chen");
		for (String name : List.of("Asha", "Ben", "Chen")) {
			earn(name, name.length() * 100, this.monthStart);
			this.jdbc.sql("update user_statistics set wins = 1, rating = 1000 + xp_total").update();
		}
		this.jdbc.sql("update users set status = 'BLOCKED' where username = 'Chen'").update();

		assertThat(places(board("?board=MONTH"))).containsExactly("1 Asha 400", "2 Ben 300");
		assertThat(places(board("?board=XP"))).containsExactly("1 Asha 400", "2 Ben 300");
		assertThat(places(board("?board=RATING"))).containsExactly("1 Asha 1400", "2 Ben 1300");
	}

	// ---- The others

	@Test
	void ratingNeedsABattle() {
		addPlayers("Ben", "Chen", "Dev");
		this.jdbc.sql("""
				update user_statistics set rating = numbers.rating, wins = numbers.wins, losses = numbers.losses,
					draws = numbers.draws
				from users, (values ('Asha', 1100, 0, 0, 0), ('Ben', 1040, 1, 0, 0), ('Chen', 960, 0, 1, 0),
					('Dev', 1040, 0, 0, 1)) as numbers (name, rating, wins, losses, draws)
				where users.id = user_id and username = name""").update();

		Map<String, Object> board = board("?board=RATING");

		assertThat(places(board)).containsExactly("1 Ben 1040", "1 Dev 1040", "3 Chen 960");
		assertThat(board).containsEntry("season", null).containsEntry("you", null);
	}

	@Test
	void allXpOfAllTime() {
		addPlayers("Ben");
		earn("Asha", 900, startOf(this.month.minusMonths(1)));
		earn("Asha", 200, this.monthStart);
		earn("Ben", 1000, this.monthStart);

		Map<String, Object> board = board("?board=XP");

		assertThat(places(board)).containsExactly("1 Asha 1100", "2 Ben 1000");
		assertThat(read(board, "you.rank")).isEqualTo("APPRENTICE");
		assertThat(read(board, "you.level")).isEqualTo(5);
	}

	@ParameterizedTest
	@ValueSource(strings = { "?board=NOPE", "?board=1", "?month=abc", "?month=2026-13", "?month=2026-12-01" })
	void nonsenseIsRefused(String question) {
		assertThat(this.asha.get(BOARDS + question)).hasStatus(HttpStatus.BAD_REQUEST);
	}

	@ParameterizedTest
	@ValueSource(strings = { "0001-01", "2999-01", "-999999999-01", "9999-12" })
	void monthsWithoutARankingAreNotFound(String month) {
		assertThat(this.asha.get(BOARDS + "?month=" + month)).hasStatus(HttpStatus.NOT_FOUND);
	}

	// ---- Helpers

	private static Instant startOf(YearMonth month) {
		return month.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
	}

	private void addPlayers(String... names) {
		for (String name : names) {
			this.jdbc.sql("""
					with player as (insert into users (kind, email, username, password_hash, status, created_at)
							values ('PLAYER', :name || '@example.com', :name, 'hash', 'ACTIVE', now()) returning id),
						profile as (insert into user_profiles (user_id, display_name, avatar_key)
							select id, :name, 'bolt' from player)
					insert into user_statistics (user_id, rating) select id, 1000 from player""")
				.param("name", name)
				.update();
		}
	}

	private void earn(String username, int xp, Instant time) {
		this.jdbc.sql("""
				insert into xp_transactions (user_id, amount, source_type, source_id, event_id, created_at)
				select id, ?, 'BATTLE', ?, 'test', ? from users where username = ?""")
			.params(xp, UUID.randomUUID().toString(), Timestamp.from(time), username)
			.update();
		this.jdbc.sql("""
				update user_statistics set xp_total = xp_total + ? where user_id = (select id from users where username = ?)""")
			.params(xp, username)
			.update();
	}

	private Map<String, Object> board(String question) {
		return json(this.asha.get(BOARDS + question));
	}

	/** For example "1 Asha 100". */
	private static List<String> places(Map<String, Object> board) {
		return JsonPath.<List<Map<String, Object>>>read(board, "$.players")
			.stream()
			.map((line) -> line.get("place") + " " + line.get("username") + " " + line.get("points"))
			.toList();
	}

}
