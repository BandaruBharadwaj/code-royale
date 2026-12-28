package com.coderoyale.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.List;
import java.util.stream.Stream;

import com.coderoyale.battle.domain.BattleMode;
import com.coderoyale.battle.domain.BattleOutcome;
import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.domain.EndReason;
import com.coderoyale.battle.domain.MatchType;
import com.coderoyale.battle.domain.ParticipantState;
import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.gamification.domain.XpSource;
import com.coderoyale.notification.domain.NotificationType;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.domain.QuestionStatus;
import com.coderoyale.question.domain.Topic;
import com.coderoyale.submission.domain.SubmissionStatus;
import com.coderoyale.user.domain.AccountKind;
import com.coderoyale.user.domain.UserStatus;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Tries to break every rule with plain SQL, as a bug in our own code might. */
@DatabaseTest
class DatabaseRulesTest {

	/**
	 * Asha (-1) and Ben (-2) play battle b1. Chen (-3) does not. Lobby b2 has no players. The
	 * ids are negative, so they never meet an id that the database generates.
	 */
	private static final List<String> EXAMPLE_DATA = List.of("""
			insert into users (id, kind, email, username, password_hash, status, created_at) overriding system value values
				(-1, 'PLAYER', 'asha@example.com', 'Asha', 'hash', 'ACTIVE', now()),
				(-2, 'PLAYER', 'ben@example.com', 'Ben', 'hash', 'ACTIVE', now()),
				(-3, 'PLAYER', 'chen@example.com', 'Chen', 'hash', 'ACTIVE', now()),
				(-4, 'COMPUTER', null, 'Royale-Bot', null, 'ACTIVE', now())""",
			"insert into user_statistics (user_id, rating) values (-1, 1000)", """
			insert into refresh_tokens (user_id, token_hash, created_at, expires_at)
			values (-1, 'token-1', now(), now() + interval '1 day')""", """
			insert into coding_questions (id, slug, title, statement, difficulty, topic, method_signature, starter_code,
				reference_solution, battle_seconds, time_limit_ms, status) overriding system value
			values (-1, 'add', 'Add', 'Add two numbers', 'EASY', 'MATHS', '{}', 'code', 'ours', 1200, 2000, 'PUBLISHED')""", """
			insert into test_cases (id, question_id, position, is_hidden, input, expected_output) overriding system value
			values (-1, -1, 1, false, '[2, 3]', '5')""", """
			insert into battles (id, mode, match_type, status, difficulty, question_id, invite_code, created_at, expires_at,
				starts_at, deadline_at) values
				('00000000-0000-0000-0000-0000000000b1', 'ONE_VS_ONE', 'FRIEND', 'IN_PROGRESS', 'EASY', -1, 'INVITE1', now(),
					null, now(), now() + interval '20 minutes'),
				('00000000-0000-0000-0000-0000000000b2', 'ONE_VS_ONE', 'RANDOM', 'READY_CHECK', 'EASY', null, null, now(),
					now() + interval '15 seconds', null, null)""", """
			insert into battle_participants (id, battle_id, user_id, state, active) overriding system value values
				(-1, '00000000-0000-0000-0000-0000000000b1', -1, 'READY', true),
				(-2, '00000000-0000-0000-0000-0000000000b1', -2, 'READY', true)""", """
			insert into submissions (id, user_id, question_id, participant_id, idempotency_key, code_hash, source_code, status,
				received_at)
			values ('00000000-0000-0000-0000-0000000000c1', -1, -1, -1, 'click-1', 'hash', 'code', 'QUEUED', now())""", """
			insert into submission_results (submission_id, test_case_id, verdict)
			values ('00000000-0000-0000-0000-0000000000c1', -1, 'PASSED')""", """
			insert into battle_results (battle_id, winner_user_id, outcome, end_reason, decided_at)
			values ('00000000-0000-0000-0000-0000000000b1', -1, 'WIN', 'DEADLINE', now())""", """
			insert into xp_transactions (user_id, amount, source_type, source_id, event_id, created_at)
			values (-1, 100, 'BATTLE', 'battle-1', 'battle-1', now())""", """
			insert into bought_avatars (user_id, avatar_key, price, bought_at) values (-1, 'ghost', 25, now())""", """
			insert into notifications (user_id, type, source_id, payload, created_at)
			values (-1, 'REWARD', 'battle-1', '{}', now())""");

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private Flyway flyway;

	@BeforeEach
	void insertExampleData() {
		EXAMPLE_DATA.forEach((sql) -> this.jdbc.sql(sql).update());
	}

	static Stream<Arguments> forbidden() {
		String battle1 = "'00000000-0000-0000-0000-0000000000b1'";
		String battle2 = "'00000000-0000-0000-0000-0000000000b2'";
		String submission = "'00000000-0000-0000-0000-0000000000c1'";
		String newUser = "insert into users (kind, email, username, password_hash, status, created_at) values ";
		String newSignIn = "insert into refresh_tokens (user_id, token_hash, created_at, expires_at) values ";
		String newTest = "insert into test_cases (question_id, position, is_hidden, input, expected_output) values ";
		String newPlayer = "insert into battle_participants (battle_id, user_id, state, active) values ";
		String newResult = "insert into battle_results (battle_id, winner_user_id, outcome, end_reason, decided_at) values ";
		String newSubmission = "insert into submissions (id, user_id, question_id, participant_id, idempotency_key, "
				+ "code_hash, source_code, status, received_at) values (gen_random_uuid(), ";
		String newXp = "insert into xp_transactions (user_id, amount, source_type, source_id, event_id, created_at) values ";
		String newAvatar = "insert into bought_avatars (user_id, avatar_key, price, bought_at) values ";
		String newNews = "insert into notifications (user_id, type, source_id, payload, created_at) values ";
		String score = "update battle_participants set (correctness_points, efficiency_points, time_points, final_score) = ";
		return Stream.of(
				// Accounts
				arguments("same email in capitals", "users_email_unique",
						newUser + "('PLAYER', 'ASHA@example.com', 'Dev', 'hash', 'ACTIVE', now())"),
				arguments("same username in capitals", "users_username_unique",
						newUser + "('PLAYER', 'dev@example.com', 'ASHA', 'hash', 'ACTIVE', now())"),
				arguments("username with a space", "users_username_format",
						newUser + "('PLAYER', 'dev@example.com', 'De v', 'hash', 'ACTIVE', now())"),
				arguments("player who looks like a guest", "users_username_format",
						newUser + "('PLAYER', 'dev@example.com', 'Guest-ABC234', 'hash', 'ACTIVE', now())"),
				arguments("guest who looks like a player", "users_username_format",
						newUser + "('GUEST', null, 'Dev', null, 'ACTIVE', now())"),
				arguments("guest with an email", "users_only_players_sign_in",
						newUser + "('GUEST', 'dev@example.com', 'Guest-ABC234', null, 'ACTIVE', now())"),
				arguments("guest with a password", "users_only_players_sign_in",
						newUser + "('GUEST', null, 'Guest-ABC234', 'hash', 'ACTIVE', now())"),
				arguments("player without a password", "users_only_players_sign_in",
						newUser + "('PLAYER', 'dev@example.com', 'Dev', null, 'ACTIVE', now())"),
				arguments("player without an email", "users_only_players_sign_in",
						newUser + "('PLAYER', null, 'Dev', 'hash', 'ACTIVE', now())"),
				arguments("second computer", "users_one_computer",
						newUser + "('COMPUTER', null, 'Other-Bot', null, 'ACTIVE', now())"),
				arguments("the same role twice", "roles_name_unique", "insert into roles (name) values ('ADMIN')"),
				arguments("the same sign-in twice", "refresh_tokens_hash_unique", newSignIn + "(-2, 'token-1', now(), "
						+ "now() + interval '1 day')"),
				arguments("sign-in that is over at once", "refresh_tokens_expires_later",
						newSignIn + "(-2, 'token-2', now(), now())"),
				// Questions
				arguments("same question address twice", "coding_questions_slug_unique", """
						insert into coding_questions (slug, title, statement, difficulty, topic, method_signature,
							starter_code, reference_solution, battle_seconds, time_limit_ms, status)
						values ('add', 'Add', 'Add', 'EASY', 'MATHS', '{}', 'code', 'ours', 1200, 2000, 'DRAFT')"""),
				arguments("question address with a space", "coding_questions_slug_format",
						"update coding_questions set slug = 'two sum'"),
				arguments("signature that is a list", "coding_questions_signature_is_object",
						"update coding_questions set method_signature = '[]'"),
				arguments("battle without time", "coding_questions_times_positive",
						"update coding_questions set battle_seconds = 0"),
				arguments("two tests in one position", "test_cases_position_unique",
						newTest + "(-1, 1, true, '[1, 1]', '2')"),
				arguments("test in position 0", "test_cases_position_positive", newTest + "(-1, 0, true, '[1, 1]', '2')"),
				arguments("arguments that are not a list", "test_cases_input_is_list", newTest + "(-1, 2, true, '7', '2')"),
				// Battles
				arguments("same invite code twice", "battles_invite_code_unique",
						"update battles set invite_code = 'INVITE1' where id = " + battle2),
				arguments("friend battle without a code", "battles_friend_needs_invite",
						"update battles set invite_code = null where id = " + battle1),
				arguments("running battle without a question", "battles_started_is_complete",
						"update battles set question_id = null where id = " + battle1),
				arguments("deadline before the start", "battles_deadline_after_start",
						"update battles set deadline_at = starts_at - interval '1 second' where id = " + battle1),
				arguments("completed without a time", "battles_completed_has_time",
						"update battles set status = 'COMPLETED' where id = " + battle1),
				arguments("playing against yourself", "battle_participants_player_once",
						newPlayer + "(" + battle1 + ", -1, 'JOINED', false)"),
				arguments("two battles at once", "battle_participants_one_battle_at_a_time",
						newPlayer + "(" + battle2 + ", -1, 'JOINED', true)"),
				arguments("ready check without an end", "battles_waiting_has_end",
						"update battles set expires_at = null where id = " + battle2),
				arguments("negative rating", "user_statistics_rating_range", "update user_statistics set rating = -1"),
				// Scores
				arguments("score without its parts", "battle_participants_score_complete",
						"update battle_participants set final_score = 900"),
				arguments("more points than possible", "battle_participants_score_range", score + "(801, 0, 0, 801)"),
				arguments("total that does not add up", "battle_participants_score_sum", score + "(800, 80, 60, 1000)"),
				arguments("time bonus for a wrong solution", "battle_participants_bonus_needs_all_tests",
						score + "(799, 0, 1, 800)"),
				arguments("rating without its beginning", "battle_participants_rating_complete",
						"update battle_participants set rating_after = 1016"),
				arguments("negative rating after a battle", "battle_participants_rating_range",
						"update battle_participants set (rating_before, rating_after) = (10, -1)"),
				// Rewards
				arguments("negative number of wins", "user_statistics_counts_not_negative",
						"update user_statistics set wins = -1"),
				arguments("the same reward twice", "xp_transactions_once_per_source",
						newXp + "(-1, 100, 'BATTLE', 'battle-1', 'battle-2', now())"),
				arguments("reward without XP", "xp_transactions_amount_positive",
						newXp + "(-1, 0, 'BATTLE', 'battle-2', 'battle-2', now())"),
				arguments("spending coins that nobody has earned", "user_statistics_coins_earned",
						"update user_statistics set (xp_total, coins_spent) = (99, 10)"),
				arguments("spending less than nothing", "user_statistics_coins_earned",
						"update user_statistics set coins_spent = -1"),
				arguments("the same avatar twice", "bought_avatars_once_per_player",
						newAvatar + "(-1, 'ghost', 25, now())"),
				arguments("avatar that brings coins", "bought_avatars_price_positive",
						newAvatar + "(-1, 'robot', -5, now())"),
				arguments("streak that is longer than the best one", "user_statistics_streak_possible",
						"update user_statistics set (streak_days, best_streak_days, last_solved_on) = (3, 2, now())"),
				arguments("streak without a day", "user_statistics_streak_possible",
						"update user_statistics set (streak_days, best_streak_days) = (1, 1)"),
				// Notifications
				arguments("the same news twice", "notifications_once_per_source",
						newNews + "(-1, 'REWARD', 'battle-1', '{}', now())"),
				arguments("news without content", "notifications_payload_is_object",
						newNews + "(-1, 'REWARD', 'battle-2', '[]', now())"),
				// Results
				arguments("deciding a battle twice", "battle_results_one_per_battle",
						newResult + "(" + battle1 + ", -2, 'WIN', 'DEADLINE', now())"),
				arguments("winner who did not play", "battle_results_winner_played",
						"update battle_results set winner_user_id = -3"),
				arguments("draw with a winner", "battle_results_only_a_win_has_a_winner",
						"update battle_results set outcome = 'DRAW'"),
				arguments("win without a winner", "battle_results_only_a_win_has_a_winner",
						newResult + "(" + battle2 + ", null, 'WIN', 'DEADLINE', now())"),
				arguments("battle that ends after its deadline", "battles_ended_while_it_ran",
						"update battles set ended_at = deadline_at + interval '1 second' where id = " + battle1),
				arguments("solution that needs no time", "battles_reference_time_positive",
						"update battles set reference_time_ms = 0"),
				arguments("lead that is safe after the end", "battles_clinched_while_it_ran",
						"update battles set clinched_at = deadline_at + interval '1 second' where id = " + battle1),
				arguments("battle that is over without an end", "battles_over_has_end",
						"update battles set status = 'VOID', ended_at = null where id = " + battle1),
				// Submissions
				arguments("double click", "submissions_one_per_request",
						newSubmission + "-1, -1, -1, 'click-1', 'hash', 'code', 'QUEUED', now())"),
				arguments("submitting for the opponent", "submissions_own_battle_only",
						newSubmission + "-2, -1, -1, 'click-2', 'hash', 'code', 'QUEUED', now())"),
				arguments("empty code", "submissions_code_size", "update submissions set source_code = ''"),
				arguments("huge code", "submissions_code_size",
						"update submissions set source_code = repeat('x', 50001)"),
				arguments("more tests passed than exist", "submissions_test_counts",
						"update submissions set tests_passed = 11, tests_total = 10"),
				arguments("accepted with a failed test", "submissions_accepted_passed_all",
						"update submissions set status = 'ACCEPTED', tests_passed = 9, tests_total = 10"),
				arguments("accepted without any tests", "submissions_accepted_passed_all",
						"update submissions set status = 'ACCEPTED'"),
				arguments("negative runtime", "submissions_measurements_positive",
						"update submissions set runtime_ms = -1"),
				arguments("printed text saved as a compiler message", "submissions_message_from_compiler",
						"update submissions set status = 'WRONG_ANSWER', compiler_message = 'hidden test'"),
				arguments("endless compiler message", "submissions_message_from_compiler",
						"update submissions set status = 'COMPILE_ERROR', compiler_message = repeat('x', 4001)"),
				arguments("question without a version", "coding_questions_revision_positive",
						"update coding_questions set revision = 0"),
				arguments("two verdicts for one test", "submission_results_one_per_test",
						"insert into submission_results (submission_id, test_case_id, verdict) values (" + submission
								+ ", -1, 'PASSED')"),
				arguments("negative runtime of a test", "submission_results_runtime_positive",
						"update submission_results set runtime_ms = -1"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("forbidden")
	void databaseRefuses(String attempt, String rule, String sql) {
		assertThatThrownBy(() -> this.jdbc.sql(sql).update()).isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining('"' + rule + '"');
	}

	@ParameterizedTest
	@ValueSource(strings = { "(800, 80, 62, 942)", "(799, 0, 0, 799)", "(0, 0, 0, 0)" })
	void databaseAcceptsFairScores(String score) {
		assertThatCode(() -> this.jdbc
			.sql("update battle_participants set (correctness_points, efficiency_points, time_points, final_score) = "
					+ score)
			.update()).doesNotThrowAnyException();
	}

	@Test
	void everyRuleIsTested() {
		List<String> rules = this.jdbc.sql("""
				select conname from pg_constraint
				where connamespace = 'public'::regnamespace and contype in ('c', 'u', 'f')
					and conname not like '%\\_fkey' and conname not like '%\\_known'
					and conname not like 'flyway%' and conname <> 'battle_participants_id_and_user'""")
			.query(String.class)
			.list();
		assertThat(forbidden().map((attempt) -> attempt.get()[1])).containsAll(rules);
	}

	static Stream<Arguments> listsOfValues() {
		return Stream.of(arguments("users_kind_known", AccountKind.values()),
				arguments("users_status_known", UserStatus.values()),
				arguments("coding_questions_difficulty_known", Difficulty.values()),
				arguments("coding_questions_status_known", QuestionStatus.values()),
				arguments("coding_questions_topic_known", Topic.values()),
				arguments("battles_mode_known", BattleMode.values()),
				arguments("battles_match_type_known", MatchType.values()),
				arguments("battles_status_known", BattleStatus.values()),
				arguments("battles_difficulty_known", Difficulty.values()),
				arguments("battle_participants_state_known", ParticipantState.values()),
				arguments("xp_transactions_source_type_known", XpSource.values()),
				arguments("notifications_type_known", NotificationType.values()),
				arguments("battle_results_outcome_known", BattleOutcome.values()),
				arguments("battle_results_end_reason_known", EndReason.values()),
				arguments("submissions_status_known", SubmissionStatus.values()),
				arguments("submission_results_verdict_known", TestVerdict.values()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("listsOfValues")
	void javaAndDatabaseKnowTheSameValues(String rule, Enum<?>[] javaValues) {
		List<String> databaseValues = this.jdbc
			.sql("""
					select (regexp_matches(pg_get_constraintdef(oid), '''([A-Z_]+)''', 'g'))[1]
					from pg_constraint where conname = ?""")
			.param(rule)
			.query(String.class)
			.list();
		assertThat(databaseValues).containsExactlyInAnyOrderElementsOf(Stream.of(javaValues).map(Enum::name).toList());
	}

	@Test
	void migrationsRunOnlyOnce() {
		assertThat(this.flyway.info().applied()).isNotEmpty();
		assertThat(this.flyway.info().pending()).isEmpty();
		assertThat(this.flyway.migrate().migrationsExecuted).isZero();
	}

}
