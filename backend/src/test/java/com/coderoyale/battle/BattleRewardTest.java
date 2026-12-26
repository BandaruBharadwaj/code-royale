package com.coderoyale.battle;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static com.coderoyale.submission.EchoQuestion.RIGHT;
import static com.coderoyale.submission.EchoQuestion.WRONG;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.coderoyale.Browser;
import com.coderoyale.Player;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;

/** What players get for a battle besides points and rating. */
class BattleRewardTest extends BattleTest {

	@BeforeEach
	void begin() {
		start();
	}

	// ---- The first battle

	@Test
	void firstVictoryBringsALot() {
		submit(this.asha, RIGHT);

		assertThat(reward(this.asha)).isEqualTo("310: BATTLE 100, DAILY 10, First light 25, Into the arena 25, "
				+ "First victory 50, Flawless 100, level 3");
		assertThat(reward(this.ben)).isEqualTo("25: Into the arena 25");
		assertThat(xp("Asha")).isEqualTo(310);
		assertThat(xp("Ben")).isEqualTo(25);
	}

	@Test
	void bothAreToldAboutIt() {
		submit(this.asha, RIGHT);

		Map<String, Object> news = news(this.asha).getFirst();

		assertThat(read(news, "payload.battleId")).isEqualTo(this.id);
		assertThat(read(news, "payload.reward")).isEqualTo(read(json(this.asha.battle(this.id)), "result.reward"));
		assertThat(news(this.ben)).hasSize(1);
	}

	/** The result page explains that already. */
	@Test
	void ordinaryXpNeedNoNotification() {
		submit(this.asha, RIGHT);
		again(this.asha, this.ben);

		submit(this.asha, RIGHT);

		assertThat(reward(this.asha)).isEqualTo("100: BATTLE 100");
		assertThat(reward(this.ben)).isEqualTo("0: ");
		assertThat(news(this.asha)).hasSize(1);
		assertThat(news(this.ben)).hasSize(1);
	}

	// ---- Special ones

	@Test
	void mistakeMeansNotFlawless() {
		submit(this.asha, WRONG);
		this.clock.advance(PAUSE);

		submit(this.asha, RIGHT);
		this.ben.surrender(this.id);

		assertThat(reward(this.asha)).contains("First light", "First victory").doesNotContain("Flawless");
	}

	@Test
	void winningWithoutASolutionIsNoSolvedDay() {
		this.ben.surrender(this.id);

		assertThat(reward(this.asha)).isEqualTo("175: BATTLE 100, Into the arena 25, First victory 50, level 2");
	}

	@Test
	void whoeverSolvesItCountsTheDayEvenAfterLosing() {
		solveTooSlowly(this.ben);
		submit(this.asha, RIGHT);

		assertThat(reward(this.ben)).isEqualTo("120: BATTLE 60, DAILY 10, First light 25, Into the arena 25, level 2");
	}

	@ParameterizedTest(name = "{0} wins against {1}: {2}")
	@CsvSource({ "Asha, 1100, true", "Asha, 1099, false", "Ben, 1100, true", "Ben, 1099, false" })
	void giantSlayer(String winner, int rating, boolean unlocked) {
		boolean ashaWins = winner.equals("Asha");
		this.jdbc.sql("""
				update user_statistics set rating = ? where user_id = (select id from users where username = ?)""")
			.param(rating)
			.param(ashaWins ? "Ben" : "Asha")
			.update();

		submit(ashaWins ? this.asha : this.ben, RIGHT);

		assertThat(reward(ashaWins ? this.asha : this.ben).contains("Giant slayer 150")).isEqualTo(unlocked);
		assertThat(reward(ashaWins ? this.ben : this.asha)).doesNotContain("Giant slayer");
	}

	@Test
	void losingAgainstAStrongerPlayerIsNoAchievement() {
		this.jdbc.sql("""
				update user_statistics set rating = 1500 where user_id = (select id from users where username = 'Ben')""")
			.update();

		this.asha.surrender(this.id);

		assertThat(reward(this.asha)).isEqualTo("25: Into the arena 25");
	}

	@Test
	void ratingAfterTheBattleCounts() {
		this.jdbc.sql("update user_statistics set rating = 1184").update();

		submit(this.asha, RIGHT);

		assertThat(reward(this.asha)).contains("Rising star 200");
	}

	@Test
	void afterFiveMistakesInTheBattle() {
		for (int i = 0; i < 5; i++) {
			submit(this.asha, WRONG + "// " + i);
			this.clock.advance(PAUSE);
		}

		submit(this.asha, RIGHT);
		this.ben.surrender(this.id);

		assertThat(reward(this.asha)).contains("Never give up 75");
	}

	@Test
	void tenthVictory() {
		this.jdbc.sql("update user_statistics set wins = 9").update();

		submit(this.asha, RIGHT);

		assertThat(reward(this.asha)).contains("Contender 200").doesNotContain("Champion");
	}

	// ---- Levels and ranks

	@Test
	void newRankIsPartOfTheResult() {
		this.jdbc.sql("""
				insert into xp_transactions (user_id, amount, source_type, source_id, event_id, created_at)
				select id, 900, 'BATTLE', 'earlier', 'earlier', now() from users""").update();
		this.jdbc.sql("update user_statistics set xp_total = 900").update();

		submit(this.asha, RIGHT);

		assertThat(reward(this.asha)).endsWith("Flawless 100, level 5, APPRENTICE");
		assertThat(reward(this.ben)).isEqualTo("25: Into the arena 25");
		// Later XP must not change what this battle has brought
		Object first = this.id;
		again(this.asha, this.ben);
		submit(this.asha, RIGHT);
		assertThat(reward(this.asha)).isEqualTo("100: BATTLE 100");
		this.id = first;
		assertThat(reward(this.asha)).endsWith("level 5, APPRENTICE");
		assertThat(Browser.text(this.ben.get("/api/v1/players/Asha"))).contains("\"xp\":1310", "\"level\":5",
				"\"rank\":\"APPRENTICE\"", "\"bestStreak\":1");
	}

	// ---- Battles that bring nothing or little

	@Test
	void nothingIsGivenBeforeTheBattleIsDecided() {
		solveTooSlowly(this.asha);

		assertThat(json(this.asha.battle(this.id))).containsEntry("status", "IN_PROGRESS");
		assertThat(count("select count(*) from xp_transactions")).isZero();
		assertThat(count("select count(*) from notifications")).isZero();
	}

	/** The day still counts, because the player has really solved something. */
	@Test
	void battleForFunOnlyCountsTheDay() {
		for (int i = 0; i < 3; i++) {
			this.ben.surrender(this.id);
			again(this.asha, this.ben);
		}
		int before = xp("Asha");

		submit(this.asha, RIGHT);

		assertThat(read(json(this.asha.battle(this.id)), "result.you.ratingBefore")).isNull();
		assertThat(reward(this.asha)).isEqualTo("35: DAILY 10, First light 25");
		assertThat(xp("Asha")).isEqualTo(before + 35);
		assertThat(reward(this.ben)).isEqualTo("0: ");
	}

	@Test
	void battleWithoutASandboxBringsNothing() {
		this.sandbox.setBroken(true);
		this.asha.submit(this.id, RIGHT);
		this.clock.advance(Duration.ofMinutes(13));
		this.timer.check();

		assertThat(status()).isEqualTo("VOID");
		assertThat(count("select count(*) from xp_transactions")).isZero();
		assertThat(count("select count(*) from notifications")).isZero();
	}

	// ---- Rematch

	@Test
	void opponentHearsAboutARematch() {
		this.ben.surrender(this.id);
		int before = news(this.asha).size();

		this.ben.rematch(this.id);

		assertThat(news(this.asha)).hasSize(before + 1);
		assertThat(news(this.asha).getFirst()).containsEntry("type", "REMATCH")
			.containsEntry("payload", Map.of("battleId", this.id, "name", "Ben"));
		assertThat(news(this.ben)).allSatisfy((one) -> assertThat(one).containsEntry("type", "REWARD"));
		this.ben.rematch(this.id);
		assertThat(news(this.asha)).as("a second click").hasSize(before + 1);

		assertThat(this.asha.rematch(this.id)).hasStatusOk();

		assertThat(news(this.asha)).as("accepted").hasSize(before);
	}

	@Test
	void closedOffersDisappear() {
		this.ben.surrender(this.id);
		for (int i = 0; i < 3; i++) {
			Map<String, Object> lobby = json(this.ben.rematch(this.id));
			assertThat(offers()).isEqualTo(1);
			this.ben.leave(lobby.get("id"));
			assertThat(offers()).isZero();
		}

		this.ben.rematch(this.id);
		this.clock.advance(Duration.ofMinutes(10));
		this.timer.check();

		assertThat(offers()).as("the time is over").isZero();
	}

	/** Then the lobby is full, and the offer would lead nowhere. */
	@Test
	void somebodyElseTakesThePlace() {
		this.ben.surrender(this.id);
		Map<String, Object> lobby = json(this.ben.rematch(this.id));

		assertThat(new Player(this.mvc, "Chen").join(lobby.get("inviteCode"))).hasStatus(HttpStatus.OK);

		assertThat(offers()).isZero();
		assertThat(json(this.asha.battle(this.id))).containsEntry("rematchOffered", false);
	}

	// ---- Helpers

	private long offers() {
		return count("select count(*) from notifications where type = 'REMATCH'");
	}

	private Map<String, Object> submit(Player player, String code) {
		int sent = (int) json(player.submit(this.id, code)).get("revision");
		return waitFor(player, (battle) -> isChecked(battle, "you") && (int) battle.get("revision") > sent);
	}

	/** Correct, but so slow that the opponent can still win. */
	private void solveTooSlowly(Player player) {
		this.sandbox.setTimes("slow", 300, 300, 300);
		submit(player, RIGHT + "// slow");
	}

	private void again(Player first, Player second) {
		this.id = countdown(first, second);
		start();
	}

	private int xp(String username) {
		return (int) count("select xp_total from user_statistics join users on users.id = user_id where username = '"
				+ username + "'");
	}

	private static List<Map<String, Object>> news(Player player) {
		return JsonPath.read(Browser.text(player.get("/api/v1/notifications")), "$.items");
	}

	/** For example "110: BATTLE 100, DAILY 10, level 2". */
	private String reward(Player player) {
		Map<String, Object> battle = json(player.battle(this.id));
		StringBuilder text = new StringBuilder(read(battle, "result.reward.xp") + ": ");
		List<Map<String, Object>> lines = JsonPath.read(battle, "$.result.reward.lines");
		text.append(String.join(", ",
				lines.stream()
					.map((line) -> (line.get("name") == null ? line.get("source") : line.get("name")) + " " + line.get("xp"))
					.toList()));
		if (read(battle, "result.reward.newLevel") != null) {
			text.append(", level ").append(read(battle, "result.reward.newLevel"));
		}
		if (read(battle, "result.reward.newRank") != null) {
			text.append(", ").append(read(battle, "result.reward.newRank"));
		}
		return text.toString();
	}

}
