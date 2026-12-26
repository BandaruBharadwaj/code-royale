package com.coderoyale.battle;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;
import com.coderoyale.battle.service.BattleService;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.user.service.UserService;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Which question a battle gets, and that nobody can change it meanwhile. */
@ApplicationTest
class BattleQuestionTest {

	@Autowired
	private BattleService battles;

	@Autowired
	private UserService users;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private MockMvcTester mvc;

	private Long asha;

	private Long ben;

	private List<Long> easy;

	@BeforeEach
	void createPlayers() {
		this.asha = this.users.create("asha@example.com", "Asha", "no password");
		this.ben = this.users.create("ben@example.com", "Ben", "no password");
		this.easy = this.jdbc
			.sql("select id from coding_questions where difficulty = 'EASY' and status = 'PUBLISHED' order by id")
			.query(Long.class)
			.list();
		assertThat(this.easy).hasSizeGreaterThan(3);
	}

	@AfterEach
	void cleanUp() {
		this.jdbc.sql("delete from submissions").update();
		this.jdbc.sql("delete from battles").update();
		this.jdbc.sql("delete from users").update();
	}

	@Test
	void everyQuestionOfTheDifficultyCanCome() {
		Set<Long> seen = new HashSet<>();
		for (int i = 0; i < 200 && seen.size() < this.easy.size(); i++) {
			seen.add(playAndCancel());
		}

		assertThat(seen).containsExactlyInAnyOrderElementsOf(this.easy);
	}

	@Test
	void neitherPlayerKnowsTheQuestion() {
		Long unknown = this.easy.get(2);
		for (Long question : this.easy) {
			if (question % 2 == 0 && !question.equals(unknown)) {
				submit(this.asha, question, 1);
			}
			else if (!question.equals(unknown)) {
				playedBefore(this.ben, question, 1);
			}
		}

		for (int i = 0; i < 5; i++) {
			assertThat(playAndCancel()).isEqualTo(unknown);
		}
	}

	@Test
	void ifAllAreKnownTheOldestComesAgain() {
		int daysAgo = 5;
		for (Long question : this.easy) {
			submit(this.asha, question, daysAgo);
		}
		Long oldest = this.easy.get(1);
		this.jdbc.sql("update submissions set received_at = now() - interval '9 days' where question_id = ?")
			.param(oldest)
			.update();
		assertThat(playAndCancel()).isEqualTo(oldest);

		// Ben had it yesterday, so now another one is the oldest
		playedBefore(this.ben, oldest, 1);
		Long nextOldest = this.easy.get(3);
		this.jdbc.sql("update submissions set received_at = now() - interval '7 days' where question_id = ?")
			.param(nextOldest)
			.update();
		assertThat(playAndCancel()).isEqualTo(nextOldest);
	}

	@Test
	void questionCannotChangeDuringTheBattle() {
		Browser admin = new Browser(this.mvc);
		admin.register("Boss");
		this.jdbc.sql("""
				insert into user_roles select users.id, roles.id from users, roles
				where users.username = 'Boss' and roles.name = 'ADMIN'""").update();
		admin.refresh();
		UUID battle = startCountdown();
		String address = "/api/v1/admin/questions/" + questionOf(battle);
		Map<String, Object> content = JsonPath.read(Browser.text(admin.get(address)), "$.content");

		assertThat(admin.post(address + "/archive", null)).hasStatusOk();
		try {
			assertThat(admin.send(HttpMethod.PUT, address, content)).hasStatus(HttpStatus.CONFLICT);
		}
		finally {
			this.jdbc.sql("update coding_questions set status = 'PUBLISHED' where id = ?")
				.param(questionOf(battle))
				.update();
		}
	}

	private Long playAndCancel() {
		UUID battle = startCountdown();
		Long question = questionOf(battle);
		this.jdbc.sql("update battle_participants set active = false where battle_id = ?").param(battle).update();
		this.jdbc.sql("update battles set status = 'CANCELLED' where id = ?").param(battle).update();
		return question;
	}

	private UUID startCountdown() {
		this.battles.startRandomBattle(Difficulty.EASY, this.asha, this.ben);
		UUID battle = this.battles.findCurrentId(this.asha).orElseThrow();
		this.battles.ready(this.asha, battle);
		this.battles.ready(this.ben, battle);
		return battle;
	}

	private Long questionOf(UUID battle) {
		return this.jdbc.sql("select question_id from battles where id = ?")
			.param(battle)
			.query(Long.class)
			.single();
	}

	private void submit(Long player, Long question, int daysAgo) {
		this.jdbc.sql("""
				insert into submissions (id, user_id, question_id, idempotency_key, code_hash, source_code, status,
					received_at)
				values (gen_random_uuid(), ?, ?, gen_random_uuid(), 'hash', 'code', 'WRONG_ANSWER',
					now() - ? * interval '1 day')""").params(player, question, daysAgo).update();
	}

	private void playedBefore(Long player, Long question, int daysAgo) {
		UUID battle = UUID.randomUUID();
		this.jdbc.sql("""
				insert into battles (id, mode, match_type, status, difficulty, question_id, created_at, starts_at,
					deadline_at, ended_at, completed_at)
				select ?, 'ONE_VS_ONE', 'RANDOM', 'COMPLETED', 'EASY', ?, day, day, day + interval '10 minutes', day,
					day
				from (select now() - ? * interval '1 day' as day) as days""")
			.params(battle, question, daysAgo)
			.update();
		this.jdbc.sql("insert into battle_participants (battle_id, user_id, state, active) values (?, ?, 'READY', false)")
			.params(battle, player)
			.update();
	}

}
