package com.coderoyale.database;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Installs an older version with players in it and updates it, as it happens on a real server. */
@DatabaseTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class UpgradeTest {

	@Autowired
	private PostgreSQLContainer server;

	@Autowired
	private JdbcClient jdbc;

	private DataSource old;

	private JdbcClient players;

	@BeforeEach
	void createDatabase() {
		this.jdbc.sql("create database upgrade").update();
		this.old = new DriverManagerDataSource(this.server.getJdbcUrl().replace("/" + this.server.getDatabaseName(), "/upgrade"),
				this.server.getUsername(), this.server.getPassword());
		this.players = JdbcClient.create(this.old);
	}

	@AfterEach
	void dropDatabase() {
		this.jdbc.sql("drop database upgrade with (force)").update();
	}

	@Test
	void questionsSolvedBeforePhase10AreRewarded() {
		flyway().target("10").load().migrate();
		this.players.sql("""
				insert into users (id, email, username, password_hash, status, created_at) overriding system value values
					(-1, 'asha@example.com', 'Asha', 'hash', 'ACTIVE', now()),
					(-2, 'ben@example.com', 'Ben', 'hash', 'ACTIVE', now())""").update();
		this.players.sql("insert into user_statistics (user_id, rating, xp_total, wins) values (-1, 1016, 100, 1), (-2, 1000, 0, 0)")
			.update();
		this.players.sql("""
				insert into xp_transactions (user_id, amount, source_type, source_id, created_at)
				values (-1, 100, 'BATTLE', 'battle-1', '2026-12-20T10:00:00Z')""").update();
		for (String difficulty : new String[] { "EASY", "MEDIUM", "HARD" }) {
			this.players.sql("""
					insert into coding_questions (slug, title, statement, difficulty, topic, method_signature, starter_code,
						reference_solution, battle_seconds, time_limit_ms, status)
					values (lower(:level), 'Q', 'Q', :level, 'MATHS', '{}', 'code', 'ours', 600, 2000, 'PUBLISHED')""")
				.param("level", difficulty)
				.update();
		}
		solve("easy", 1, "ACCEPTED", "2026-12-21T10:00:00Z");
		solve("easy", 2, "ACCEPTED", "2026-12-19T10:00:00Z");
		solve("medium", 3, "WRONG_ANSWER", "2026-12-19T11:00:00Z");
		solve("medium", 4, "ACCEPTED", "2026-12-19T12:00:00Z");
		solve("hard", 5, "SYSTEM_ERROR", "2026-12-19T13:00:00Z");

		flyway().load().migrate();

		assertThat(this.players.sql("""
				select user_id || ' ' || source_type || ' ' || amount || ' ' || to_char(created_at at time zone 'UTC', 'DD HH24')
					|| ' ' || (event_id = coalesce((select id::text from submissions where id::text = event_id), source_id))
				from xp_transactions order by created_at""").query(String.class).list()).containsExactly(
				"-1 PRACTICE 40 19 10 true", "-1 PRACTICE 60 19 12 true", "-1 BATTLE 100 20 10 true");
		assertThat(this.players.sql("select xp_total from user_statistics order by user_id desc").query(Integer.class).list())
			.containsExactly(200, 0);
		assertThat(this.players.sql("select source_id = (select id::text from coding_questions where slug = 'easy') "
				+ "from xp_transactions where amount = 40").query(Boolean.class).single()).isTrue();
	}

	@Test
	void everybodyFromBeforePhase11IsAPlayer() {
		flyway().target("11").load().migrate();
		this.players.sql("""
				insert into users (email, username, password_hash, status, created_at)
				values ('asha@example.com', 'Asha', 'hash', 'ACTIVE', now())""").update();

		flyway().load().migrate();

		assertThat(this.players.sql("select kind from users").query(String.class).single()).isEqualTo("PLAYER");
	}

	private FluentConfiguration flyway() {
		return Flyway.configure().dataSource(this.old).locations("classpath:db/migration");
	}

	private void solve(String slug, int click, String status, String time) {
		this.players.sql("""
				insert into submissions (id, user_id, question_id, idempotency_key, code_hash, source_code, status,
					tests_passed, tests_total, received_at)
				select gen_random_uuid(), -1, id, 'click ' || :click, 'hash ' || :click, 'code', :status,
					case :status when 'SYSTEM_ERROR' then null when 'ACCEPTED' then 3 else 1 end,
					case :status when 'SYSTEM_ERROR' then null else 3 end, :time::timestamptz
				from coding_questions where slug = :slug""")
			.param("click", click)
			.param("status", status)
			.param("time", time)
			.param("slug", slug)
			.update();
	}

}
