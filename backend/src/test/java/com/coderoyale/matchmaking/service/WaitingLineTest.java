package com.coderoyale.matchmaking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.LongStream;

import com.coderoyale.TestRedis;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.matchmaking.service.WaitingLine.Matched;
import com.coderoyale.matchmaking.service.WaitingLine.Waiting;
import com.coderoyale.question.domain.Difficulty;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;

/** Only the line in Redis, without the database that would refuse a double match as well. */
@DataRedisTest
@Import(TestRedis.class)
class WaitingLineTest {

	private static final int PLAYERS = 40;

	@Autowired
	private StringRedisTemplate redis;

	@AfterEach
	void cleanUp() {
		this.redis.getRequiredConnectionFactory().getConnection().serverCommands().flushAll();
	}

	@RepeatedTest(5)
	void nobodyIsMatchedTwiceWhenAllSearchAtTheSameMoment() throws Exception {
		WaitingLine line = new WaitingLine(this.redis, Clock.systemUTC());
		LongStream.rangeClosed(1, PLAYERS).forEach((player) -> line.join(player, Difficulty.EASY, 1000));
		CyclicBarrier sameMoment = new CyclicBarrier(PLAYERS);

		List<Long> matched = new ArrayList<>();
		try (var threads = Executors.newFixedThreadPool(PLAYERS)) {
			List<Callable<List<Long>>> searches = new ArrayList<>();
			for (long player = 1; player <= PLAYERS; player++) {
				long me = player;
				searches.add(() -> {
					sameMoment.await();
					return (line.search(me) instanceof Matched match) ? List.of(me, match.opponent()) : List.of();
				});
			}
			for (Future<List<Long>> search : threads.invokeAll(searches)) {
				matched.addAll(search.get());
			}
		}

		assertThat(matched).hasSize(PLAYERS).doesNotHaveDuplicates();
		assertThat(this.redis.keys("matchmaking:line:*")).isEmpty();
		assertThat(this.redis.keys("matchmaking:player:*")).isEmpty();
	}

	@Test
	void whileTheBattleIsCreatedTheSearchIsNotOver() {
		WaitingLine line = new WaitingLine(this.redis, Clock.systemUTC());
		line.join(1L, Difficulty.EASY, 1000);
		line.join(2L, Difficulty.EASY, 1000);
		assertThat(line.search(2L)).isEqualTo(new Matched(Difficulty.EASY, 1L));

		assertThat(line.search(1L)).isInstanceOf(WaitingLine.Pairing.class);
		line.paired(1L);
		assertThat(line.search(1L)).isInstanceOf(WaitingLine.Gone.class);
	}

	@Test
	void comingBackNeedsAMatchBefore() {
		WaitingLine line = new WaitingLine(this.redis, Clock.systemUTC());
		line.comeBack(1L);
		assertThat(line.search(1L)).isInstanceOf(WaitingLine.Gone.class);

		line.join(1L, Difficulty.HARD, 1234);
		line.join(2L, Difficulty.HARD, 1234);
		line.search(2L);
		line.comeBack(1L);
		assertThat(line.search(1L)).isInstanceOfSatisfying(Waiting.class, (waiting) -> {
			assertThat(waiting.difficulty()).isEqualTo(Difficulty.HARD);
			assertThat(waiting.rating()).isEqualTo(1234);
		});
		// The line must not forget the player after a minute
		assertThat(this.redis.getExpire("matchmaking:player:1")).isEqualTo(-1);
	}

	@Test
	void withoutRedisOnlyRandomMatchesFail() {
		var client = LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(1)).build();
		var nowhere = new LettuceConnectionFactory(new RedisStandaloneConfiguration("127.0.0.1", 1), client);
		nowhere.afterPropertiesSet();
		nowhere.start();
		try {
			WaitingLine line = new WaitingLine(new StringRedisTemplate(nowhere), Clock.systemUTC());

			for (Runnable action : List.<Runnable>of(() -> line.join(1L, Difficulty.EASY, 1000), () -> line.search(1L))) {
				assertThatThrownBy(action::run).isInstanceOfSatisfying(ApiException.class, (ex) -> {
					assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
					assertThat(ex.getBody().getDetail()).contains("challenge a friend");
				});
			}
			assertThatCode(() -> line.leave(1L)).doesNotThrowAnyException();
			assertThatCode(() -> line.comeBack(1L)).doesNotThrowAnyException();
		}
		finally {
			nowhere.destroy();
		}
	}

}
