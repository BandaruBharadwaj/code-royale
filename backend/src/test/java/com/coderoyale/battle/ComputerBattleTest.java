package com.coderoyale.battle;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

import com.coderoyale.Browser;
import com.coderoyale.Player;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;

/** Chen plays against the computer, while Asha and Ben have a battle of their own. */
@ExtendWith(OutputCaptureExtension.class)
class ComputerBattleTest extends BattleTest {

	private static final Path PROGRAMS = Path.of("src/main/resources/computer");

	private Player chen;

	@BeforeEach
	void begin() {
		this.clock.stop();
		this.chen = new Player(this.mvc, "Chen");
	}

	// ---- The start

	@Test
	void nobodyHasToWait() {
		Map<String, Object> battle = json(this.chen.playComputer("EASY"));

		assertThat(battle).containsEntry("matchType", "COMPUTER")
			.containsEntry("status", "COUNTDOWN")
			.containsEntry("question", null)
			.containsEntry("inviteCode", null);
		assertThat(read(battle, "opponent.displayName")).isEqualTo("Royale Bot");
		assertThat(read(battle, "opponent.state")).isEqualTo("READY");
		assertThat(read(battle, "opponent.rating")).as("it has none").isNull();
		assertThat(json(this.chen.current())).containsEntry("id", battle.get("id"));
	}

	@Test
	void computerPlaysWithManyPeopleAtTheSameMoment() throws Exception {
		this.jdbc.sql("delete from users where kind = 'COMPUTER'").update();
		List<Callable<Integer>> people = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			Player player = new Player(this.mvc, "Player" + i);
			people.add(() -> player.playComputer("EASY").getResponse().getStatus());
		}

		assertThat(atTheSameMoment(people)).containsOnly(201);
		assertThat(count("select count(*) from users where kind = 'COMPUTER'")).isOne();
		assertThat(count("select count(*) from battles where match_type = 'COMPUTER' and status = 'COUNTDOWN'")).isEqualTo(4);
	}

	@Test
	void oneBattleAtATime() {
		assertThat(this.asha.playComputer("EASY")).as("Asha plays with Ben").hasStatus(HttpStatus.CONFLICT);
		assertThat(this.chen.playComputer("EASY")).hasStatus(HttpStatus.CREATED);
		assertThat(this.chen.playComputer("EASY")).hasStatus(HttpStatus.CONFLICT);
		assertThat(this.chen.tryToSearch("EASY")).hasStatus(HttpStatus.CONFLICT);
	}

	/** Otherwise, Dana would find Chen, who has not looked for anybody since then. */
	@Test
	void searchForAnOpponentEnds() {
		this.chen.search("HARD");

		play();
		assertThat(json(this.chen.surrender(this.id))).containsEntry("status", "COMPLETED");

		Player dana = new Player(this.mvc, "Dana");
		assertThat(dana.search("HARD")).containsEntry("state", "WAITING");
		assertThat(dana.ask()).containsEntry("state", "WAITING");
	}

	@Test
	void questionsWithoutAProgramAreLeftOut() {
		String others = " where difficulty = 'EASY' and slug <> 'test-echo'";
		this.jdbc.sql("update coding_questions set status = 'ARCHIVED'" + others).update();
		try {
			assertThat(this.chen.playComputer("EASY")).as("only the question of the tests is left")
				.hasStatus(HttpStatus.CONFLICT);
			assertThat(this.chen.current()).hasStatus(HttpStatus.NO_CONTENT);
		}
		finally {
			this.jdbc.sql("update coding_questions set status = 'PUBLISHED'" + others).update();
		}
	}

	@Test
	void nobodyStartsBattlesWithoutEnd() {
		for (int i = 0; i < 10; i++) {
			assertThat(this.chen.playComputer("EASY")).hasStatus((i == 0) ? HttpStatus.CREATED : HttpStatus.CONFLICT);
		}
		assertThat(this.chen.playComputer("EASY")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
	}

	@Test
	void difficultyIsNeeded() {
		assertThat(this.chen.post("/api/v1/battles/computer", Map.of())).hasStatus(HttpStatus.BAD_REQUEST);
	}

	// ---- What the computer does

	@Test
	void failsAtFirstAndSolvesItLater() {
		play();
		this.clock.advance(Duration.ofSeconds(47));
		this.timer.check();
		assertThat(attempts(look(), "opponent")).as("before 8 % of ten minutes").isEmpty();

		this.clock.advance(Duration.ofSeconds(43));
		this.timer.check();
		this.timer.check();
		Map<String, Object> battle = waitFor(this.chen, (now) -> isChecked(now, "opponent"));
		assertThat(attempts(battle, "opponent")).singleElement()
			.satisfies((attempt) -> assertThat((int) attempt.get("testsPassed")).isBetween(1, 9));

		this.clock.advance(Duration.ofSeconds(180 - 1));
		this.timer.check();
		assertThat(attempts(look(), "opponent")).as("before 45 %").hasSize(1);

		this.clock.advance(Duration.ofSeconds(181));
		this.timer.check();
		battle = waitFor(this.chen, (now) -> attempts(now, "opponent").size() == 2 && isChecked(now, "opponent"));
		assertThat(attempts(battle, "opponent").getLast()).containsEntry("testsPassed", 10);
		assertThat(attempts(battle, "you")).isEmpty();
	}

	/** The server was off while the computer had to move. It still follows the pause between two programs. */
	@Test
	void catchesUpAfterARestart(CapturedOutput output) {
		play();
		this.clock.advance(Duration.ofMinutes(8));

		this.timer.check();
		waitFor(this.chen, (battle) -> isChecked(battle, "opponent"));
		this.timer.check();
		assertThat(attempts(look(), "opponent")).hasSize(1);
		assertThat(output).as("not even tried").doesNotContain("Could not change battle " + this.id);

		this.clock.advance(PAUSE);
		this.timer.check();
		assertThat(attempts(look(), "opponent")).hasSize(2);
	}

	@Test
	void codeOfTheComputerStaysSecretWhileItPlays() throws IOException {
		play();
		this.clock.advance(Duration.ofSeconds(90));
		this.timer.check();
		waitFor(this.chen, (battle) -> isChecked(battle, "opponent"));

		assertThat(Browser.text(this.chen.battle(this.id))).doesNotContain(line(program("first-try")), "WRONG_ANSWER");
		assertThat(this.chen.replay(this.id)).hasStatus(HttpStatus.CONFLICT);
	}

	@Test
	void otherBattlesAreNotTouched() {
		this.jdbc.sql("update battles set status = 'IN_PROGRESS', starts_at = ?, deadline_at = ? where id = ?::uuid")
			.params(Timestamp.from(this.clock.instant()),
					Timestamp.from(this.clock.instant().plus(Duration.ofMinutes(10))), this.id)
			.update();
		this.clock.advance(Duration.ofMinutes(9));

		this.timer.check();

		assertThat(count("select count(*) from submissions")).isZero();
	}

	// ---- The end

	@Test
	void winningIsPracticeWithoutRating() throws IOException {
		play();
		solve();
		finish();

		Map<String, Object> battle = look();

		assertThat(read(battle, "result.outcome")).isEqualTo("WIN");
		assertThat(read(battle, "result.you.ratingBefore")).isNull();
		assertThat(lines(battle)).containsExactly("PRACTICE 40", "DAILY 10", "ACHIEVEMENT 25");
		assertThat(statistics("Chen")).isEqualTo("1000 0 0 0 75");
		assertThat(statistics("Royale-Bot")).isEqualTo("1000 0 0 0 0");
		assertThat(this.chen.current()).as("free for the next one").hasStatus(HttpStatus.NO_CONTENT);
	}

	@Test
	void everyQuestionBringsItsXpOnce() throws IOException {
		play();
		solve();
		finish();
		String question = question();
		// The clock of this test is faster than a sign-in lasts
		this.chen.refresh();

		this.id = json(this.chen.rematch(this.id)).get("id");
		this.jdbc.sql("update battles set question_id = (select id from coding_questions where slug = ?) where id = ?::uuid")
			.params(question, this.id)
			.update();
		start();
		solve();
		finish();

		assertThat(read(look(), "result.outcome")).isEqualTo("WIN");
		assertThat(lines(look())).isEmpty();
		assertThat(statistics("Chen")).isEqualTo("1000 0 0 0 75");
	}

	@Test
	void losingCostsNothing() {
		play();

		this.chen.surrender(this.id);

		assertThat(read(look(), "result.outcome")).isEqualTo("LOSS");
		assertThat(read(look(), "result.endReason")).isEqualTo("SURRENDER");
		assertThat(lines(look())).isEmpty();
		assertThat(statistics("Chen")).isEqualTo("1000 0 0 0 0");
		assertThat(count("select count(*) from notifications")).isZero();
	}

	@Test
	void rematchStartsAtOnce() {
		play();
		assertThat(this.chen.rematch(this.id)).hasStatus(HttpStatus.CONFLICT);
		this.chen.surrender(this.id);
		assertThat(this.asha.rematch(this.id)).as("not Asha's battle").hasStatus(HttpStatus.NOT_FOUND);

		Map<String, Object> next = json(this.chen.rematch(this.id));

		assertThat(next).containsEntry("matchType", "COMPUTER")
			.containsEntry("status", "COUNTDOWN")
			.containsEntry("difficulty", "EASY");
		assertThat(next.get("id")).isNotEqualTo(this.id);
	}

	// ---- Helpers

	private void play() {
		this.id = json(this.chen.playComputer("EASY")).get("id");
		start();
	}

	private Map<String, Object> look() {
		return json(this.chen.battle(this.id));
	}

	private String question() {
		return (String) read(look(), "question.slug");
	}

	private String program(String name) throws IOException {
		return Files.readString(PROGRAMS.resolve(question()).resolve(name + ".java"));
	}

	/** A line that cannot be in the starter code. */
	private static String line(String program) {
		return JsonPath.parse(Map.of("line", program.lines().skip(5).findFirst().orElseThrow().strip())).read("$.line");
	}

	private void solve() throws IOException {
		assertThat(this.chen.submit(this.id, program("solution"))).hasStatus(HttpStatus.ACCEPTED);
		waitFor(this.chen, (battle) -> isChecked(battle, "you"));
	}

	private void finish() {
		this.clock.advance(Duration.ofMinutes(10));
		this.timer.check();
		assertThat(status()).isEqualTo("COMPLETED");
	}

	private static List<String> lines(Map<String, Object> battle) {
		List<Map<String, Object>> lines = JsonPath.read(battle, "$.result.reward.lines");
		return lines.stream().map((line) -> line.get("source") + " " + line.get("xp")).toList();
	}

	/** Rating, wins, losses, draws and XP. */
	private String statistics(String username) {
		return this.jdbc.sql("""
				select concat_ws(' ', rating, wins, losses, draws, xp_total) from user_statistics
				join users on users.id = user_id where username = ?""").param(username).query(String.class).single();
	}

}
