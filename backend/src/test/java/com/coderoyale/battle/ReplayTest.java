package com.coderoyale.battle;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static com.coderoyale.submission.EchoQuestion.RIGHT;
import static com.coderoyale.submission.EchoQuestion.TELLTALE;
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
import org.springframework.http.HttpStatus;

/** What players learn about a battle when it is over, and what they must not learn before. */
class ReplayTest extends BattleTest {

	@BeforeEach
	void begin() {
		start();
	}

	// ---- The replay

	@Test
	void bothSeeEverythingThatHappened() {
		submit(this.ben, WRONG);
		this.clock.advance(PAUSE);
		submit(this.ben, WRONG + "// again");
		submit(this.asha, RIGHT);

		Map<String, Object> replay = json(this.asha.replay(this.id));

		assertThat(replay).containsEntry("questionTitle", "Echo")
			.containsEntry("question", "test-echo")
			.containsEntry("matchType", "FRIEND")
			.containsEntry("outcome", "WIN")
			.containsEntry("endReason", "CLINCHED");
		assertThat(read(replay, "you.username")).isEqualTo("Asha");
		assertThat(codes(replay, "you")).singleElement()
			.satisfies((code) -> assertThat(code).containsEntry("sourceCode", RIGHT)
				.containsEntry("status", "ACCEPTED")
				.containsEntry("testsPassed", 4)
				.containsEntry("testsTotal", 4));
		assertThat(codes(replay, "opponent")).extracting((code) -> code.get("sourceCode"))
			.containsExactly(WRONG, WRONG + "// again");
		assertThat(codes(replay, "opponent")).allSatisfy(
				(code) -> assertThat(code).containsEntry("status", "WRONG_ANSWER").containsEntry("points", 160));

		Map<String, Object> bens = json(this.ben.replay(this.id));
		assertThat(bens).containsEntry("outcome", "LOSS");
		assertThat(bens.get("you")).isEqualTo(replay.get("opponent"));
		assertThat(bens.get("opponent")).isEqualTo(replay.get("you"));
	}

	/** The chart must end where the result says. */
	@Test
	void pointsAgreeWithTheResult() {
		submit(this.asha, WRONG);
		this.clock.advance(PAUSE);
		submit(this.asha, "class Solution { int x = ; }");
		this.clock.advance(PAUSE);
		submit(this.asha, RIGHT);
		this.ben.surrender(this.id);

		Map<String, Object> replay = json(this.asha.replay(this.id));

		int total = (int) read(json(this.asha.battle(this.id)), "result.you.total");
		assertThat(read(replay, "you.points")).isEqualTo(total);
		assertThat(codes(replay, "you")).extracting((code) -> code.get("points")).containsExactly(160, 160, total);
		assertThat(codes(replay, "opponent")).isEmpty();
		assertThat(read(replay, "opponent.points")).isEqualTo(0);
	}

	@Test
	void codeIsSecretUntilTheResultIsCertain() {
		submit(this.asha, WRONG);
		assertThat(this.ben.replay(this.id)).as("running").hasStatus(HttpStatus.CONFLICT);

		this.sandbox.close();
		this.clock.advance(PAUSE);
		this.asha.submit(this.id, RIGHT);
		this.ben.surrender(this.id);

		assertThat(status()).isEqualTo("EVALUATING");
		assertThat(this.ben.replay(this.id)).as("being checked").hasStatus(HttpStatus.CONFLICT);
		assertThat(Browser.text(this.ben.replay(this.id))).doesNotContain("class Solution");
	}

	@Test
	void nobodyElseSeesIt() {
		this.ben.surrender(this.id);

		assertThat(new Player(this.mvc, "Chen").replay(this.id)).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(new Browser(this.mvc).get("/api/v1/battles/" + this.id + "/replay")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	/** Hidden tests stay hidden for ever, because the question will be used again. */
	@Test
	void hiddenTestsStayHidden() {
		submit(this.ben, TELLTALE);
		submit(this.asha, RIGHT);

		for (Player player : List.of(this.asha, this.ben)) {
			String text = Browser.text(player.replay(this.id)) + Browser.text(player.get("/api/v1/battles"));
			assertThat(text).contains("endsWith").doesNotContain("SECRET", "printed");
		}
	}

	@Test
	void battleWithoutAResultHasNoReplay() {
		this.sandbox.setBroken(true);
		this.asha.submit(this.id, RIGHT);
		this.clock.advance(Duration.ofMinutes(13));
		this.timer.check();

		assertThat(status()).isEqualTo("VOID");
		assertThat(this.asha.replay(this.id)).hasStatus(HttpStatus.CONFLICT);
		assertThat(this.asha.lastBattles()).isEmpty();
	}

	// ---- The last battles

	@Test
	void everybodySeesTheirOwnSide() {
		assertThat(this.asha.lastBattles()).as("still running").isEmpty();
		submit(this.asha, RIGHT);

		Map<String, Object> ashas = this.asha.lastBattles().getFirst();
		Map<String, Object> bens = this.ben.lastBattles().getFirst();

		assertThat(ashas).containsEntry("id", this.id)
			.containsEntry("outcome", "WIN")
			.containsEntry("questionTitle", "Echo")
			.containsEntry("opponentUsername", "Ben")
			.containsEntry("opponentPoints", 0)
			.containsEntry("ratingChange", 16);
		assertThat((int) ashas.get("points")).isGreaterThan(800);
		assertThat(bens).containsEntry("outcome", "LOSS")
			.containsEntry("opponentUsername", "Asha")
			.containsEntry("opponentPoints", ashas.get("points"))
			.containsEntry("ratingChange", -16);
		assertThat(new Player(this.mvc, "Chen").lastBattles()).isEmpty();
	}

	@Test
	void newestComesFirstAndTwentyAreEnough() {
		this.ben.surrender(this.id);
		Object first = this.id;
		this.jdbc.sql("""
				with battle as (
					insert into battles (id, mode, match_type, status, difficulty, question_id, created_at, starts_at,
						deadline_at, ended_at, completed_at)
					select gen_random_uuid(), 'ONE_VS_ONE', 'RANDOM', 'COMPLETED', 'EASY', question_id, now(), now(),
						now() + interval '1 hour', now(), now() + number * interval '1 minute'
					from battles, generate_series(1, 20) as number where id = ?::uuid returning id),
				player as (
					insert into battle_participants (battle_id, user_id, state, active, final_score, correctness_points,
						efficiency_points, time_points)
					select battle.id, users.id, 'READY', false, 0, 0, 0, 0 from battle, users returning id)
				insert into battle_results (battle_id, outcome, end_reason, decided_at)
				select id, 'DRAW', 'DEADLINE', now() from battle""").param(this.id).update();

		List<Map<String, Object>> last = this.asha.lastBattles();

		assertThat(last).hasSize(20).extracting((battle) -> battle.get("id")).doesNotContain(first);
		assertThat(last).extracting((battle) -> (String) battle.get("completedAt")).isSortedAccordingTo((a, b) -> b.compareTo(a));
		assertThat(last.getFirst()).containsEntry("outcome", "DRAW").containsEntry("ratingChange", null);
	}

	// ---- Helpers

	private void submit(Player player, String code) {
		int sent = (int) json(player.submit(this.id, code)).get("revision");
		waitFor(player, (battle) -> isChecked(battle, "you") && (int) battle.get("revision") > sent);
	}

	private static List<Map<String, Object>> codes(Map<String, Object> replay, String player) {
		return JsonPath.read(replay, "$." + player + ".codes");
	}

}
