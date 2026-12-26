package com.coderoyale.matchmaking;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.coderoyale.ApplicationTest;
import com.coderoyale.TestClock;
import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.service.AlreadyInBattleException;
import com.coderoyale.battle.service.BattleRoom;
import com.coderoyale.battle.service.BattleService;
import com.coderoyale.battle.service.BattleTimer;
import com.coderoyale.battle.service.BattleView;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.matchmaking.service.ChallengeService;
import com.coderoyale.matchmaking.service.MatchmakingService;
import com.coderoyale.matchmaking.service.SearchView.State;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.user.service.UserService;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The goal of Phase 7: many players at the same moment never lead to a double match. */
@ApplicationTest
class ManyPlayersTest {

	/** As many as there are database connections, and more. */
	private static final int THREADS = 24;

	@Autowired
	private MatchmakingService matchmaking;

	@Autowired
	private ChallengeService challenges;

	@Autowired
	private BattleService battles;

	@Autowired
	private BattleRoom room;

	@Autowired
	private BattleTimer timer;

	@Autowired
	private UserService users;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private RedisConnectionFactory redis;

	@Autowired
	private TestClock clock;

	@AfterEach
	void cleanUp() {
		try {
			waitForVerdicts();
		}
		finally {
			this.jdbc.sql("delete from submissions").update();
			this.jdbc.sql("delete from battles").update();
			this.jdbc.sql("delete from users").update();
			this.redis.getConnection().serverCommands().flushAll();
			this.clock.reset();
		}
	}

	@RepeatedTest(3)
	void everybodyGetsExactlyOneBattle() throws Exception {
		List<Long> players = createPlayers(60);
		atTheSameMoment(players.stream()
			.<Callable<Object>>map((player) -> () -> this.matchmaking.start(player, Difficulty.EASY))
			.toList());
		// Then every page asks again until it has a battle
		for (int round = 0; round < 10; round++) {
			atTheSameMoment(players.stream()
				.<Callable<Object>>map((player) -> () -> this.matchmaking.search(player))
				.toList());
		}

		assertThat(players).allSatisfy(
				(player) -> assertThat(this.matchmaking.search(player).state()).isEqualTo(State.IN_BATTLE));
		assertThat(count("select count(*) from battles")).isEqualTo(30);
		assertThat(count("select count(distinct user_id) from battle_participants")).isEqualTo(60);
		assertThat(count("select count(*) from battle_participants")).isEqualTo(60);
		assertThat(count("""
				select count(*) from (
					select battle_id from battle_participants group by battle_id having count(*) = 2) as pairs"""))
			.isEqualTo(30);
	}

	@RepeatedTest(3)
	void onlyOneFriendCanAcceptAChallenge() throws Exception {
		List<Long> players = createPlayers(12);
		String code = this.challenges.create(players.getFirst(), Difficulty.EASY).inviteCode();

		List<Object> answers = atTheSameMoment(players.stream()
			.skip(1)
			.<Callable<Object>>map((player) -> () -> this.challenges.join(player, code))
			.toList());

		assertThat(answers).filteredOn(BattleView.class::isInstance).hasSize(1);
		assertThat(answers).filteredOn(ApiException.class::isInstance).hasSize(10);
		assertThat(count("select count(*) from battle_participants")).isEqualTo(2);
	}

	@RepeatedTest(3)
	void onePlayerCannotEnterManyLobbiesAtOnce() throws Exception {
		List<Long> players = createPlayers(11);
		List<Callable<Object>> attempts = new ArrayList<>();
		for (Long host : players.subList(1, 11)) {
			String code = this.challenges.create(host, Difficulty.EASY).inviteCode();
			attempts.add(() -> this.challenges.join(players.getFirst(), code));
		}

		List<Object> answers = atTheSameMoment(attempts);

		assertThat(answers).filteredOn(BattleView.class::isInstance).hasSize(1);
		assertThat(count("select count(*) from battles where status = 'READY_CHECK'")).isEqualTo(1);
		assertThat(count("select count(*) from battles where status = 'LOBBY'")).isEqualTo(9);
		assertNoContradictions();
	}

	/** If Redis ever made a mistake, the database would still refuse it. */
	@RepeatedTest(3)
	void databaseRefusesDoubleMatchesByItself() throws Exception {
		List<Long> players = createPlayers(11);
		Long wanted = players.getFirst();

		List<Object> answers = atTheSameMoment(players.stream().skip(1).<Callable<Object>>map((player) -> () -> {
			this.battles.startRandomBattle(Difficulty.EASY, player, wanted);
			return "started";
		}).toList());

		assertThat(answers).filteredOn("started"::equals).hasSize(1);
		assertThat(answers).filteredOn(ApiException.class::isInstance).hasSize(9);
		assertThat(count("select count(*) from battles")).isEqualTo(1);
		assertThat(count("select count(*) from battle_participants")).isEqualTo(2);
	}

	/** Two transactions that wait for each other would end with an error of the server. */
	@RepeatedTest(5)
	void samePairFromBothSidesNeverBlocksItself() throws Exception {
		List<Long> players = createPlayers(2);
		List<Callable<Object>> matches = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			Long player = players.get(i % 2);
			Long opponent = players.get(1 - i % 2);
			matches.add(() -> {
				this.battles.startRandomBattle(Difficulty.EASY, player, opponent);
				return "started";
			});
		}

		List<Object> answers = atTheSameMoment(matches);

		assertThat(answers).filteredOn("started"::equals).hasSize(1);
		assertThat(answers).filteredOn(AlreadyInBattleException.class::isInstance).hasSize(9);
	}

	@RepeatedTest(10)
	void bothPressReadyAtTheSameMoment() throws Exception {
		UUID battle = readyCheck();
		List<Long> players = playersOf(battle);

		// Impatient players click twice
		List<Object> answers = atTheSameMoment(List.of(() -> this.battles.ready(players.get(0), battle),
				() -> this.battles.ready(players.get(1), battle), () -> this.battles.ready(players.get(0), battle),
				() -> this.battles.ready(players.get(1), battle)));

		assertThat(answers).allSatisfy((answer) -> assertThat(answer).isInstanceOf(BattleView.class));
		assertThat(this.room.get(players.get(0), battle).status()).isEqualTo(BattleStatus.COUNTDOWN);
		assertThat(answers.stream().map(BattleView.class::cast).map(BattleView::startsAt).distinct())
			.hasSizeLessThanOrEqualTo(2)
			.contains(this.room.get(players.get(1), battle).startsAt());
	}

	@RepeatedTest(10)
	void readyAndLeaveAtTheSameMoment() throws Exception {
		UUID battle = readyCheck();
		List<Long> players = playersOf(battle);
		this.battles.ready(players.get(0), battle);

		atTheSameMoment(List.of(() -> this.battles.ready(players.get(1), battle),
				() -> this.battles.leave(players.get(0), battle)));

		assertThat(this.room.get(players.get(0), battle).status()).isIn(BattleStatus.COUNTDOWN,
				BattleStatus.CANCELLED);
		assertNoContradictions();
	}

	/** Twenty players who click on everything at once, while time runs out for some of them. */
	@Test
	void chaosNeverLeadsToAContradiction() throws Exception {
		List<Long> players = createPlayers(20);
		Queue<String> codes = new ConcurrentLinkedQueue<>();
		List<Callable<Object>> clicks = new ArrayList<>();
		Random random = new Random(7);
		for (int i = 0; i < 1500; i++) {
			Long player = players.get(random.nextInt(players.size()));
			int action = random.nextInt(100);
			clicks.add(() -> click(player, action, codes));
		}

		List<Object> answers = atTheSameMoment(clicks);

		assertThat(answers).allSatisfy((answer) -> assertThat(answer).isNotInstanceOf(Exception.class));
		assertNoContradictions();
		// How many there are depends on the computer. Without any, this test would prove nothing
		assertThat(count("select count(*) from battles")).isGreaterThan(10);
		assertThat(count("select count(*) from battles where starts_at is not null")).isPositive();
		assertThat(count("select count(*) from submissions")).isPositive();
		waitForVerdicts();
		// In the end, everybody is free
		this.clock.advance(Duration.ofHours(1));
		this.timer.check();
		assertThat(count("select count(*) from battle_participants where active")).isZero();
		assertThat(count("select count(*) from battles where status not in ('CANCELLED', 'COMPLETED')")).isZero();
		assertThat(count("select count(*) from battles where status = 'COMPLETED'")).isPositive();
	}

	private void waitForVerdicts() {
		Awaitility.await()
			.atMost(Duration.ofSeconds(60))
			.until(() -> count("select count(*) from submissions where status in ('QUEUED', 'RUNNING')") == 0);
	}

	/** Refusals are fine here, but nothing else. */
	private Object click(Long player, int action, Queue<String> codes) {
		try {
			Optional<BattleView> current = this.battles.findCurrent(player);
			if (action < 10) {
				String code = this.challenges.create(player, Difficulty.EASY).inviteCode();
				codes.add(code);
				return code;
			}
			if (action < 25) {
				String code = codes.poll();
				return (code != null) ? this.challenges.join(player, code) : "no code";
			}
			if (action < 45) {
				return this.matchmaking.start(player, Difficulty.EASY);
			}
			if (action < 60) {
				return this.matchmaking.search(player);
			}
			if (action < 62) {
				this.clock.advance(Duration.ofSeconds(2));
				this.timer.check();
				return "time passed";
			}
			if (action < 65) {
				this.matchmaking.stop(player);
				return "stopped";
			}
			if (current.isEmpty()) {
				return "no battle";
			}
			UUID battle = current.get().id();
			if (current.get().status() == BattleStatus.IN_PROGRESS) {
				return (action < 90) ? this.room.submit(player, battle, UUID.randomUUID().toString(), "x" + action)
						: this.room.surrender(player, battle);
			}
			return (action < 95) ? this.battles.ready(player, battle) : this.battles.leave(player, battle);
		}
		catch (ApiException ex) {
			return "refused";
		}
	}

	private List<Long> createPlayers(int number) {
		List<Long> ids = new ArrayList<>();
		for (int i = 1; i <= number; i++) {
			ids.add(this.users.create("player" + i + "@example.com", "Player" + i, "no password"));
		}
		return ids;
	}

	private UUID readyCheck() {
		List<Long> players = createPlayers(2);
		this.battles.startRandomBattle(Difficulty.EASY, players.get(0), players.get(1));
		return this.battles.findCurrentId(players.get(0)).orElseThrow();
	}

	private List<Long> playersOf(UUID battle) {
		return this.jdbc.sql("select user_id from battle_participants where battle_id = ? order by id")
			.param(battle)
			.query(Long.class)
			.list();
	}

	/** Players are busy exactly as long as their battle is open, and a started battle has a question. */
	private void assertNoContradictions() {
		assertThat(count("""
				select count(*) from battle_participants player join battles battle on battle.id = player.battle_id
				where player.active = (battle.status in ('CANCELLED', 'COMPLETED', 'VOID'))""")).isZero();
		assertThat(count("""
				select count(*) from submissions submission join battle_participants player on player.id = participant_id
				join battles battle on battle.id = player.battle_id
				where submission.received_at not between battle.starts_at and battle.ended_at
					or submission.question_id <> battle.question_id""")).isZero();
		assertThat(count("""
				select count(*) from battles battle where status <> 'LOBBY' and match_type = 'RANDOM'
					and (select count(*) from battle_participants where battle_id = battle.id) <> 2""")).isZero();
		assertThat(count("""
				select count(*) from battles battle where status in ('READY_CHECK', 'COUNTDOWN')
					and (select count(*) from battle_participants where battle_id = battle.id) <> 2""")).isZero();
		assertThat(count("select count(*) from battles where (question_id is null) <> (starts_at is null)")).isZero();
	}

	private long count(String sql) {
		return this.jdbc.sql(sql).query(Long.class).single();
	}

	/** Runs all actions in parallel. The answers include the exceptions. */
	private static List<Object> atTheSameMoment(List<Callable<Object>> actions) throws Exception {
		int parallel = Math.min(THREADS, actions.size());
		CyclicBarrier sameMoment = new CyclicBarrier(parallel);
		List<Object> answers = Collections.synchronizedList(new ArrayList<>());
		try (var threads = Executors.newFixedThreadPool(parallel)) {
			List<Future<Object>> running = new ArrayList<>();
			for (int i = 0; i < actions.size(); i++) {
				Callable<Object> action = actions.get(i);
				boolean waits = i < parallel;
				running.add(threads.submit(() -> {
					if (waits) {
						sameMoment.await();
					}
					return action.call();
				}));
			}
			for (Future<Object> one : running) {
				try {
					answers.add(one.get());
				}
				catch (ExecutionException ex) {
					answers.add(ex.getCause());
				}
			}
		}
		return answers;
	}

}
