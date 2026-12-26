package com.coderoyale.gamification.service;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.coderoyale.gamification.domain.Achievement;
import com.coderoyale.gamification.domain.Facts;
import com.coderoyale.gamification.domain.XpSource;
import com.coderoyale.gamification.domain.XpTransaction;
import com.coderoyale.gamification.repository.XpTransactionRepository;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.service.QuestionLabel;
import com.coderoyale.question.service.QuestionService;
import com.coderoyale.submission.service.SubmissionHistory;
import com.coderoyale.user.service.Statistics;
import com.coderoyale.user.service.StatisticsService;
import com.coderoyale.user.service.UserService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Which achievements players have, and how far they are from the others. */
@Service
public class AchievementService {

	private final XpTransactionRepository transactions;

	private final StatisticsService statistics;

	private final SubmissionHistory history;

	private final QuestionService questions;

	private final UserService users;

	AchievementService(XpTransactionRepository transactions, StatisticsService statistics, SubmissionHistory history,
			QuestionService questions, UserService users) {
		this.transactions = transactions;
		this.statistics = statistics;
		this.history = history;
		this.questions = questions;
		this.users = users;
	}

	/** All of them, with your own progress. */
	@Transactional(readOnly = true)
	public List<AchievementView> getAll(Long userId) {
		Map<Achievement, Instant> unlocked = findUnlocked(userId);
		Facts facts = collectFacts(userId, false, false, false);
		return Arrays.stream(Achievement.values())
			.map((one) -> AchievementView.of(one, unlocked.containsKey(one) ? one.getGoal() : one.getProgress(facts),
					unlocked.get(one)))
			.toList();
	}

	/** Those that a player has unlocked, the newest first. Everybody may see them. */
	@Transactional(readOnly = true)
	public List<AchievementView> getUnlocked(String username) {
		return findUnlocked(this.users.getId(username)).entrySet()
			.stream()
			.sorted(Map.Entry.<Achievement, Instant>comparingByValue().reversed())
			.map((one) -> AchievementView.of(one.getKey(), one.getKey().getGoal(), one.getValue()))
			.toList();
	}

	Map<Achievement, Instant> findUnlocked(Long userId) {
		return this.transactions.findByUserIdAndSourceTypeOrderById(userId, XpSource.ACHIEVEMENT)
			.stream()
			.collect(Collectors.toMap((line) -> Achievement.valueOf(line.getSourceId()), XpTransaction::getCreatedAt));
	}

	Facts collectFacts(Long userId, boolean solvedAfterManyMistakes, boolean wonWithoutMistake,
			boolean beatStrongerPlayer) {
		List<QuestionLabel> solved = this.questions.getLabels(this.history.findSolved(userId));
		Statistics numbers = this.statistics.get(userId);
		return new Facts(solved.size(),
				(int) solved.stream().filter((question) -> question.difficulty() == Difficulty.HARD).count(),
				(int) solved.stream().map(QuestionLabel::topic).distinct().count(), numbers.battles(), numbers.wins(),
				numbers.bestStreak(), numbers.rating(), solvedAfterManyMistakes, wonWithoutMistake,
				beatStrongerPlayer);
	}

}
