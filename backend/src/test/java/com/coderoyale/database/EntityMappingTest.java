package com.coderoyale.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.domain.BattleOutcome;
import com.coderoyale.battle.domain.BattleParticipant;
import com.coderoyale.battle.domain.BattleResult;
import com.coderoyale.battle.domain.BattleStatus;
import com.coderoyale.battle.domain.EndReason;
import com.coderoyale.battle.domain.ParticipantState;
import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.domain.TestOutcome;
import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.gamification.domain.XpSource;
import com.coderoyale.gamification.domain.XpTransaction;
import com.coderoyale.notification.domain.Notification;
import com.coderoyale.notification.domain.NotificationType;
import com.coderoyale.question.domain.CodingQuestion;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.domain.MethodSignature;
import com.coderoyale.question.domain.MethodSignature.Parameter;
import com.coderoyale.question.domain.QuestionStatus;
import com.coderoyale.question.domain.TestCase;
import com.coderoyale.question.domain.Topic;
import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.domain.SubmissionResult;
import com.coderoyale.submission.domain.SubmissionStatus;
import com.coderoyale.user.domain.Avatar;
import com.coderoyale.user.domain.BoughtAvatar;
import com.coderoyale.user.domain.Role;
import com.coderoyale.user.domain.RoleName;
import com.coderoyale.user.domain.User;
import com.coderoyale.user.domain.UserProfile;
import com.coderoyale.user.domain.UserStatistics;
import com.coderoyale.user.domain.UserStatus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

/** Saves each kind of object, reads it back and compares. */
@DatabaseTest
class EntityMappingTest {

	private static final Instant NOW = Instant.parse("2026-12-25T10:15:30.123456Z");

	private static final MethodSignature ADD = new MethodSignature("add", "int",
			List.of(new Parameter("a", "int"), new Parameter("b", "int")));

	@Autowired
	private TestEntityManager database;

	@Test
	void account() {
		User asha = saveUser("Asha");
		this.database.persist(new UserProfile(asha, "Asha R.", "fox"));
		this.database.persist(new UserStatistics(asha));
		forgetEverything();

		User found = this.database.find(User.class, asha.getId());
		assertThat(found.getEmail()).isEqualTo("asha@example.com");
		assertThat(found.getUsername()).isEqualTo("Asha");
		assertThat(found.getPasswordHash()).isEqualTo("hash");
		assertThat(found.getStatus()).isEqualTo(UserStatus.ACTIVE);
		assertThat(found.getCreatedAt()).isEqualTo(NOW);
		assertThat(found.getRoles()).extracting(Role::getName).containsExactly(RoleName.PLAYER);
		UserProfile profile = this.database.find(UserProfile.class, asha.getId());
		assertThat(profile.getDisplayName()).isEqualTo("Asha R.");
		assertThat(profile.getAvatarKey()).isEqualTo("fox");
		assertThat(profile.getBio()).isNull();
		assertThat(this.database.find(UserStatistics.class, asha.getId()).getRating()).isEqualTo(1000);
	}

	@Test
	void questionWithHiddenTest() {
		CodingQuestion question = saveQuestion();
		TestCase test = this.database.persist(new TestCase(question, 1, true, "[2, 3]", "5"));
		forgetEverything();

		CodingQuestion found = this.database.find(CodingQuestion.class, question.getId());
		assertThat(found.getStatus()).isEqualTo(QuestionStatus.DRAFT);
		assertThat(found.getDifficulty()).isEqualTo(Difficulty.EASY);
		assertThat(found.getTopic()).isEqualTo(Topic.MATHS);
		assertThat(found.getMethodSignature()).isEqualTo(ADD);
		assertThat(found.getStarterCode()).contains("int add(int a, int b) {");
		assertThat(found.getReferenceSolution()).isEqualTo("class Solution { /* ours */ }");
		assertThat(found.getBattleTime()).isEqualTo(Duration.ofMinutes(20));
		assertThat(found.getTimeLimit()).isEqualTo(Duration.ofSeconds(2));
		TestCase foundTest = this.database.find(TestCase.class, test.getId());
		assertThat(foundTest.isHidden()).isTrue();
		assertThat(foundTest.getInput()).isEqualTo("[2, 3]");
		assertThat(foundTest.getExpectedOutput()).isEqualTo("5");
	}

	@Test
	void battleWithResult() {
		User asha = saveUser("Asha");
		Battle battle = this.database.persist(Battle.againstFriend(Difficulty.HARD, "INVITE", NOW, NOW.plusSeconds(600)));
		BattleParticipant player = this.database.persist(new BattleParticipant(battle, asha.getId()));
		this.database.flush();
		BattleResult result = this.database
			.persist(BattleResult.wonBy(asha.getId(), battle, EndReason.SURRENDER, NOW.plusSeconds(60)));
		forgetEverything();

		Battle found = this.database.find(Battle.class, battle.getId());
		assertThat(found.getStatus()).isEqualTo(BattleStatus.LOBBY);
		assertThat(found.getDifficulty()).isEqualTo(Difficulty.HARD);
		assertThat(found.getInviteCode()).isEqualTo("INVITE");
		assertThat(found.getCreatedAt()).isEqualTo(NOW);
		assertThat(found.getExpiresAt()).isEqualTo(NOW.plusSeconds(600));
		assertThat(found.getQuestionId()).isNull();
		BattleParticipant foundPlayer = this.database.find(BattleParticipant.class, player.getId());
		assertThat(foundPlayer.getBattle().getId()).isEqualTo(battle.getId());
		assertThat(foundPlayer.getUserId()).isEqualTo(asha.getId());
		assertThat(foundPlayer.getState()).isEqualTo(ParticipantState.JOINED);
		assertThat(foundPlayer.isActive()).isTrue();
		assertThat(foundPlayer.getScore()).isNull();
		BattleResult foundResult = this.database.find(BattleResult.class, result.getId());
		assertThat(foundResult.getOutcome()).isEqualTo(BattleOutcome.WIN);
		assertThat(foundResult.getWinnerUserId()).isEqualTo(asha.getId());
		assertThat(foundResult.getEndReason()).isEqualTo(EndReason.SURRENDER);
		assertThat(foundResult.getDecidedAt()).isEqualTo(NOW.plusSeconds(60));
	}

	@Test
	void battleThatWasPlayed() {
		Long question = saveQuestion().getId();
		Battle battle = Battle.againstRandomPlayer(Difficulty.EASY, NOW, NOW.plusSeconds(15));
		battle.startCountdown(question, NOW.plusSeconds(5), NOW.plusSeconds(605));
		battle.start(230);
		battle.stop(NOW.plusSeconds(300));
		battle.complete(NOW.plusSeconds(302));
		this.database.persist(battle);
		forgetEverything();

		Battle found = this.database.find(Battle.class, battle.getId());
		assertThat(found.getStatus()).isEqualTo(BattleStatus.COMPLETED);
		assertThat(found.getQuestionId()).isEqualTo(question);
		assertThat(found.getExpiresAt()).isNull();
		assertThat(found.getStartsAt()).isEqualTo(NOW.plusSeconds(5));
		assertThat(found.getDeadlineAt()).isEqualTo(NOW.plusSeconds(605));
		assertThat(found.getEndedAt()).isEqualTo(NOW.plusSeconds(300));
		assertThat(found.getCompletedAt()).isEqualTo(NOW.plusSeconds(302));
		assertThat(found.getRevision()).isEqualTo(4);
	}

	@Test
	void practiceSubmissionWithVerdict() {
		User asha = saveUser("Asha");
		CodingQuestion question = saveQuestion();
		TestCase test = this.database.persist(new TestCase(question, 1, false, "[2, 3]", "5"));
		Submission submission = this.database.persist(new Submission(asha.getId(), question.getId(), null, "click-1",
				"code-hash", "class Solution { /* é ₹ 你好 */ }", NOW));
		SubmissionResult result = this.database
			.persist(new SubmissionResult(submission, test.getId(), TestVerdict.PASSED, 12));
		forgetEverything();

		Submission found = this.database.find(Submission.class, submission.getId());
		assertThat(found.getUserId()).isEqualTo(asha.getId());
		assertThat(found.getQuestionId()).isEqualTo(question.getId());
		assertThat(found.getParticipantId()).isNull();
		assertThat(found.getSourceCode()).isEqualTo("class Solution { /* é ₹ 你好 */ }");
		assertThat(found.getStatus()).isEqualTo(SubmissionStatus.QUEUED);
		assertThat(found.getReceivedAt()).isEqualTo(NOW);
		SubmissionResult foundResult = this.database.find(SubmissionResult.class, result.getId());
		assertThat(foundResult.getTestCaseId()).isEqualTo(test.getId());
		assertThat(foundResult.getVerdict()).isEqualTo(TestVerdict.PASSED);
		assertThat(foundResult.getRuntimeMs()).isEqualTo(12);
	}

	@Test
	void judgedSubmission() {
		Long asha = saveUser("Asha").getId();
		Long question = saveQuestion().getId();
		Submission accepted = new Submission(asha, question, null, "click-1", "hash-1", "code", NOW);
		accepted.finish(Evaluation.of(
				List.of(TestOutcome.of(TestVerdict.PASSED), TestOutcome.of(TestVerdict.PASSED)), 130, 41_000));
		Submission broken = new Submission(asha, question, null, "click-2", "hash-2", "code", NOW);
		broken.finish(Evaluation.compileError("';' expected", 2));
		this.database.persist(accepted);
		this.database.persist(broken);
		forgetEverything();

		assertThat(this.database.find(Submission.class, accepted.getId())).satisfies((found) -> {
			assertThat(found.getStatus()).isEqualTo(SubmissionStatus.ACCEPTED);
			assertThat(found.getTestsPassed()).isEqualTo(2);
			assertThat(found.getTestsTotal()).isEqualTo(2);
			assertThat(found.getRuntimeMs()).isEqualTo(130);
			assertThat(found.getMemoryKb()).isEqualTo(41_000);
			assertThat(found.getCompilerMessage()).isNull();
		});
		assertThat(this.database.find(Submission.class, broken.getId())).satisfies((found) -> {
			assertThat(found.getStatus()).isEqualTo(SubmissionStatus.COMPILE_ERROR);
			assertThat(found.getTestsPassed()).isZero();
			assertThat(found.getCompilerMessage()).isEqualTo("';' expected");
		});
	}

	@Test
	void rewards() {
		User asha = saveUser("Asha");
		UserStatistics numbers = new UserStatistics(asha);
		numbers.addXp(1000);
		numbers.spend(25);
		numbers.addSolvedDay(LocalDate.of(2026, 12, 25));
		numbers.addSolvedDay(LocalDate.of(2026, 12, 26));
		this.database.persist(numbers);
		XpTransaction xp = this.database
			.persist(new XpTransaction(asha.getId(), 25, XpSource.ACHIEVEMENT, "FIRST_SOLVE", "event-1", NOW));
		BoughtAvatar avatar = this.database.persist(new BoughtAvatar(asha.getId(), Avatar.GHOST, NOW));
		Notification news = this.database.persist(
				new Notification(asha.getId(), NotificationType.REMATCH, "battle-1", "{\"name\": \"é ₹ 你好\"}", NOW));
		forgetEverything();

		assertThat(this.database.find(UserStatistics.class, asha.getId())).satisfies((found) -> {
			assertThat(found.getXpTotal()).isEqualTo(1000);
			assertThat(found.getCoins()).isEqualTo(75);
			assertThat(found.getLastSolvedOn()).isEqualTo("2026-12-26");
			assertThat(found.getStreakOn(LocalDate.of(2026, 12, 27))).isEqualTo(2);
			assertThat(found.getBestStreakDays()).isEqualTo(2);
		});
		assertThat(this.database.find(XpTransaction.class, xp.getId())).satisfies((found) -> {
			assertThat(found.getUserId()).isEqualTo(asha.getId());
			assertThat(found.getAmount()).isEqualTo(25);
			assertThat(found.getSourceType()).isEqualTo(XpSource.ACHIEVEMENT);
			assertThat(found.getSourceId()).isEqualTo("FIRST_SOLVE");
			assertThat(found.getEventId()).isEqualTo("event-1");
			assertThat(found.getCreatedAt()).isEqualTo(NOW);
		});
		assertThat(this.database.find(BoughtAvatar.class, avatar.getId())).satisfies((found) -> {
			assertThat(found.getUserId()).isEqualTo(asha.getId());
			assertThat(found.getAvatarKey()).isEqualTo("ghost");
			assertThat(found.getPrice()).isEqualTo(25);
			assertThat(found.getBoughtAt()).isEqualTo(NOW);
		});
		assertThat(this.database.find(Notification.class, news.getId())).satisfies((found) -> {
			assertThat(found.getUserId()).isEqualTo(asha.getId());
			assertThat(found.getType()).isEqualTo(NotificationType.REMATCH);
			assertThat(found.getSourceId()).isEqualTo("battle-1");
			assertThat(found.getPayload()).isEqualTo("{\"name\": \"é ₹ 你好\"}");
			assertThat(found.getCreatedAt()).isEqualTo(NOW);
			assertThat(found.getReadAt()).isNull();
		});
	}

	private User saveUser(String username) {
		Role player = this.database.getEntityManager()
			.createQuery("select role from Role role where role.name = :name", Role.class)
			.setParameter("name", RoleName.PLAYER)
			.getSingleResult();
		return this.database
			.persist(User.player(username.toLowerCase() + "@example.com", username, "hash", player, NOW));
	}

	private CodingQuestion saveQuestion() {
		return this.database.persist(new CodingQuestion("add", "Add", "Add two numbers", Difficulty.EASY, Topic.MATHS,
				ADD, "class Solution { /* ours */ }", Duration.ofMinutes(20), Duration.ofSeconds(2)));
	}

	/** Makes the next read come from the database and not from memory. */
	private void forgetEverything() {
		this.database.flush();
		this.database.clear();
	}

}
