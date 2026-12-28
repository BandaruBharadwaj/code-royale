package com.coderoyale.gamification.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

import com.coderoyale.common.GameDay;
import com.coderoyale.gamification.domain.Achievement;
import com.coderoyale.gamification.domain.Facts;
import com.coderoyale.gamification.domain.XpSource;
import com.coderoyale.gamification.domain.XpTransaction;
import com.coderoyale.gamification.repository.XpTransactionRepository;
import com.coderoyale.gamification.service.Reward.Line;
import com.coderoyale.notification.domain.NotificationType;
import com.coderoyale.notification.service.NotificationService;
import com.coderoyale.question.service.QuestionLabel;
import com.coderoyale.question.service.QuestionService;
import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.domain.Standing;
import com.coderoyale.submission.service.PracticeSolvedEvent;
import com.coderoyale.submission.service.SubmissionHistory;
import com.coderoyale.user.service.StatisticsService;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gives players what they have earned. Everything is saved in one transaction together with the
 * verdict or the result it belongs to, and the database refuses every reward that was given before.
 */
@Service
public class RewardService {

	private static final int PRACTICE = 40;

	/** The bonus grows with every day in a row, up to this many days. */
	private static final int GROWING_DAYS = 5;

	private static final int PER_DAY = 10;

	private static final int MANY_MISTAKES = 5;

	private static final int MUCH_STRONGER = 100;

	private final XpService xp;

	private final XpTransactionRepository transactions;

	private final AchievementService achievements;

	private final StatisticsService statistics;

	private final SubmissionHistory history;

	private final QuestionService questions;

	private final NotificationService notifications;

	RewardService(XpService xp, XpTransactionRepository transactions, AchievementService achievements,
			StatisticsService statistics, SubmissionHistory history, QuestionService questions,
			NotificationService notifications) {
		this.xp = xp;
		this.transactions = transactions;
		this.achievements = achievements;
		this.statistics = statistics;
		this.history = history;
		this.questions = questions;
		this.notifications = notifications;
	}

	@EventListener
	@Transactional(propagation = Propagation.MANDATORY)
	public void practiceSolved(PracticeSolvedEvent event) {
		Long userId = event.userId();
		this.statistics.keepForRewards(List.of(userId));
		Gifts gifts = new Gifts(userId, event.submissionId().toString());
		gifts.giveForQuestion(event.questionId());
		gifts.giveForDay(event.receivedAt());
		gifts.giveAchievements(
				this.achievements.collectFacts(userId, hadManyMistakes(userId, event.questionId()), false, false));
		Reward reward = gifts.toReward();
		if (!reward.lines().isEmpty()) {
			this.notifications.send(userId, NotificationType.REWARD, gifts.eventId, new RewardNews(null, reward));
		}
	}

	/**
	 * Must be called after the rating is changed. For both players, the caller has to call
	 * {@link StatisticsService#keepForRewards} before.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void battleDecided(Long userId, BattleReport battle) {
		Gifts gifts = new Gifts(userId, battle.battleId().toString());
		boolean hasSolved = battle.standing().hasSolved();
		boolean hasWon = battle.counts() && battle.outcome() == Outcome.WIN;
		if (battle.counts()) {
			gifts.give(XpSource.BATTLE, battle.battleId().toString(), null,
					BattleXp.of(battle.difficulty(), battle.outcome(), battle.standing()));
		}
		if (hasSolved) {
			gifts.giveForDay(battle.standing().solvedAt());
		}
		gifts.giveAchievements(this.achievements.collectFacts(userId,
				hasSolved && hadManyMistakes(userId, battle.questionId()),
				hasWon && hasSolved && battle.standing().wrongCodes() == 0,
				hasWon && battle.opponentAhead() >= MUCH_STRONGER));
		Reward reward = gifts.toReward();
		if (reward.isSpecial()) {
			this.notifications.send(userId, NotificationType.REWARD, gifts.eventId,
					new RewardNews(battle.battleId(), reward));
		}
	}

	/**
	 * A battle against the computer is practice with an opponent. So every question brings its XP
	 * only once, no matter where it was solved first, and playing all day long is no way to the top.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void playedAgainstComputer(Long userId, UUID battleId, Long questionId, Standing standing) {
		if (!standing.hasSolved()) {
			return;
		}
		this.statistics.keepForRewards(List.of(userId));
		Gifts gifts = new Gifts(userId, battleId.toString());
		gifts.giveForQuestion(questionId);
		gifts.giveForDay(standing.solvedAt());
		gifts.giveAchievements(
				this.achievements.collectFacts(userId, hadManyMistakes(userId, questionId), false, false));
		Reward reward = gifts.toReward();
		if (reward.isSpecial()) {
			this.notifications.send(userId, NotificationType.REWARD, gifts.eventId, new RewardNews(battleId, reward));
		}
	}

	private boolean hadManyMistakes(Long userId, Long questionId) {
		return this.history.countMistakes(userId, questionId) >= MANY_MISTAKES;
	}

	/** What a player got for a battle. */
	@Transactional(readOnly = true)
	public Reward getForBattle(Long userId, UUID battleId) {
		List<XpTransaction> given = this.transactions.findByUserIdAndEventIdOrderById(userId, battleId.toString());
		if (given.isEmpty()) {
			return new Reward(0, List.of(), null, null);
		}
		return Reward.of(given.stream().map(RewardService::toLine).toList(),
				this.transactions.sumBefore(userId, given.getFirst().getId()));
	}

	private static Line toLine(XpTransaction given) {
		String name = (given.getSourceType() == XpSource.ACHIEVEMENT)
				? Achievement.valueOf(given.getSourceId()).getTitle() : null;
		return new Line(given.getSourceType(), name, given.getAmount());
	}

	/** Everything that one player gets for one event. */
	private final class Gifts {

		private final Long userId;

		private final String eventId;

		private final int xpBefore;

		private final List<Line> lines = new ArrayList<>();

		private Gifts(Long userId, String eventId) {
			this.userId = userId;
			this.eventId = eventId;
			this.xpBefore = RewardService.this.statistics.get(userId).xp();
		}

		private void give(XpSource source, String sourceId, String name, int amount) {
			if (RewardService.this.xp.give(this.userId, source, sourceId, amount, this.eventId)) {
				this.lines.add(new Line(source, name, amount));
			}
		}

		private void giveForQuestion(Long questionId) {
			QuestionLabel question = RewardService.this.questions.getLabels(List.of(questionId)).getFirst();
			give(XpSource.PRACTICE, question.id().toString(), question.title(),
					BattleXp.multiply(PRACTICE, question.difficulty()));
		}

		private void giveForDay(Instant solvedAt) {
			LocalDate day = GameDay.of(solvedAt);
			OptionalInt daysInARow = RewardService.this.statistics.addSolvedDay(this.userId, day);
			if (daysInARow.isPresent()) {
				give(XpSource.DAILY, day.toString(), null,
						PER_DAY * Math.min(GROWING_DAYS, daysInARow.getAsInt()));
			}
		}

		private void giveAchievements(Facts facts) {
			var unlocked = RewardService.this.achievements.findUnlocked(this.userId).keySet();
			Arrays.stream(Achievement.values())
				.filter((one) -> !unlocked.contains(one) && one.isReachedBy(facts))
				.forEach((one) -> give(XpSource.ACHIEVEMENT, one.name(), one.getTitle(), one.getXp()));
		}

		private Reward toReward() {
			return Reward.of(this.lines, this.xpBefore);
		}

	}

}
