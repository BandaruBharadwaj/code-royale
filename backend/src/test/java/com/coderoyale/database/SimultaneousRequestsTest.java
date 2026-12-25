package com.coderoyale.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Each request needs its own connection here, so changes are real and removed by hand. */
@DatabaseTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SimultaneousRequestsTest {

	private static final int REQUESTS = 8;

	private final UUID battleId = UUID.randomUUID();

	@Autowired
	private JdbcClient jdbc;

	@AfterEach
	void removeBattle() {
		this.jdbc.sql("delete from battles where id = ?").param(this.battleId).update();
	}

	@Test
	void onlyOneOfManySimultaneousRequestsDecidesTheBattle() throws Exception {
		this.jdbc.sql("""
				insert into battles (id, mode, match_type, status, difficulty, created_at, expires_at)
				values (?, 'ONE_VS_ONE', 'RANDOM', 'READY_CHECK', 'EASY', now(), now())""").param(this.battleId).update();
		CyclicBarrier sameMoment = new CyclicBarrier(REQUESTS);
		Callable<Boolean> decide = () -> {
			sameMoment.await();
			try {
				this.jdbc.sql("""
						insert into battle_results (battle_id, outcome, end_reason, decided_at)
						values (?, 'DRAW', 'DEADLINE', now())""").param(this.battleId).update();
				return true;
			}
			catch (DuplicateKeyException ex) {
				return false;
			}
		};

		List<Boolean> decided = new ArrayList<>();
		try (var threads = Executors.newFixedThreadPool(REQUESTS)) {
			List<Future<Boolean>> requests = new ArrayList<>();
			for (int i = 0; i < REQUESTS; i++) {
				requests.add(threads.submit(decide));
			}
			for (Future<Boolean> request : requests) {
				decided.add(request.get());
			}
		}

		assertThat(decided).hasSize(REQUESTS).containsOnlyOnce(true);
	}

}
