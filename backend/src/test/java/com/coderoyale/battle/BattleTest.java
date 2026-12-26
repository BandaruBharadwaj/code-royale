package com.coderoyale.battle;

import static com.coderoyale.Player.json;
import static com.coderoyale.Player.read;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Predicate;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Player;
import com.coderoyale.TestClock;
import com.coderoyale.TestSandbox;
import com.coderoyale.battle.service.BattleTimer;
import com.coderoyale.submission.EchoQuestion;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Asha and Ben are in a battle of ten minutes with a question that the tests know. */
@ApplicationTest
abstract class BattleTest {

	static final Duration COUNTDOWN = Duration.ofSeconds(5);

	static final Duration PAUSE = Duration.ofSeconds(10);

	@Autowired
	MockMvcTester mvc;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	TestClock clock;

	@Autowired
	TestSandbox sandbox;

	@Autowired
	BattleTimer timer;

	Player asha;

	Player ben;

	Object id;

	@BeforeEach
	void startCountdown() {
		EchoQuestion.create(this.jdbc);
		this.asha = new Player(this.mvc, "Asha");
		this.ben = new Player(this.mvc, "Ben");
		this.id = countdown(this.asha, this.ben);
	}

	/** Ten minutes with the question that these tests know. */
	Object countdown(Player first, Player second) {
		Map<String, Object> lobby = first.challenge("EASY");
		second.join(lobby.get("inviteCode"));
		first.ready(lobby.get("id"));
		second.ready(lobby.get("id"));
		this.jdbc.sql("""
				update battles set deadline_at = starts_at + interval '10 minutes',
					question_id = (select id from coding_questions where slug = 'test-echo')
				where id = ?::uuid""").param(lobby.get("id")).update();
		return lobby.get("id");
	}

	@AfterEach
	void cleanUp() {
		this.sandbox.reset();
		try {
			Awaitility.await()
				.atMost(Duration.ofSeconds(20))
				.until(() -> count("select count(*) from submissions where status in ('QUEUED', 'RUNNING')") == 0);
		}
		finally {
			// Always, so that one failure does not make all other tests fail too
			this.jdbc.sql("delete from submissions").update();
			this.jdbc.sql("delete from battles").update();
			this.jdbc.sql("delete from users").update();
			EchoQuestion.remove(this.jdbc);
			this.clock.reset();
		}
	}

	void start() {
		this.clock.advance(COUNTDOWN);
		this.timer.check();
		assertThat(status()).isEqualTo("IN_PROGRESS");
		this.sandbox.getPrograms().clear();
	}

	String status() {
		return this.jdbc.sql("select status from battles where id = ?::uuid")
			.param(this.id)
			.query(String.class)
			.single();
	}

	int revision() {
		return (int) json(this.asha.battle(this.id)).get("revision");
	}

	long count(String sql) {
		return this.jdbc.sql(sql).query(Long.class).single();
	}

	Map<String, Object> waitFor(Player player, Predicate<Map<String, Object>> condition) {
		return Awaitility.await()
			.atMost(Duration.ofSeconds(20))
			.until(() -> json(player.battle(this.id)), condition);
	}

	/** Whether the last code of this player has a verdict. */
	static boolean isChecked(Map<String, Object> battle, String player) {
		List<Map<String, Object>> attempts = attempts(battle, player);
		return !attempts.isEmpty() && attempts.getLast().get("checked").equals(true);
	}

	@SuppressWarnings("unchecked")
	static List<Map<String, Object>> attempts(Map<String, Object> battle, String player) {
		return (List<Map<String, Object>>) read(battle, player + ".attempts");
	}

	static Instant time(Map<String, Object> battle, String name) {
		return Instant.parse((String) battle.get(name));
	}

	static <T> List<T> atTheSameMoment(List<Callable<T>> actions) throws Exception {
		CyclicBarrier sameMoment = new CyclicBarrier(actions.size());
		List<T> answers = new ArrayList<>();
		try (ExecutorService threads = Executors.newFixedThreadPool(actions.size())) {
			List<Future<T>> running = actions.stream().map((action) -> threads.submit(() -> {
				sameMoment.await();
				return action.call();
			})).toList();
			for (Future<T> answer : running) {
				answers.add(answer.get());
			}
		}
		return answers;
	}

}
