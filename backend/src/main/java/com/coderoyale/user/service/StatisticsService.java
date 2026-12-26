package com.coderoyale.user.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.OptionalInt;

import com.coderoyale.common.GameDay;
import com.coderoyale.common.Placement;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.service.EloRating;
import com.coderoyale.user.domain.UserStatistics;
import com.coderoyale.user.repository.UserStatisticsRepository;
import com.coderoyale.user.service.MyProgress.Streak;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** What players have reached: rating, won battles, XP and days in a row. */
@Service
public class StatisticsService {

	private final UserStatisticsRepository statistics;

	private final Clock clock;

	StatisticsService(UserStatisticsRepository statistics, Clock clock) {
		this.statistics = statistics;
		this.clock = clock;
	}

	/**
	 * Has to be called before a player gets a reward. Until the transaction ends, all other rewards
	 * of these players wait, so nothing is counted twice.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void keepForRewards(Collection<Long> userIds) {
		this.statistics.findAllForChange(userIds);
	}

	/** Has to be saved together with the result of the battle, so that it counts exactly once. */
	@Transactional(propagation = Propagation.MANDATORY)
	public RatingChanges addBattle(Long userId, Long opponentId, Outcome outcome) {
		List<UserStatistics> both = this.statistics.findAllForChange(List.of(userId, opponentId));
		UserStatistics player = find(both, userId);
		UserStatistics opponent = find(both, opponentId);
		int change = EloRating.change(player.getRating(), opponent.getRating(), outcome);
		return new RatingChanges(add(player, outcome, change), add(opponent, outcome.reverse(), -change));
	}

	private static RatingChange add(UserStatistics player, Outcome outcome, int change) {
		int before = player.getRating();
		player.addBattle(outcome, change);
		return new RatingChange(before, player.getRating());
	}

	private static UserStatistics find(List<UserStatistics> both, Long userId) {
		return both.stream().filter((player) -> player.getUserId().equals(userId)).findFirst().orElseThrow();
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void addXp(Long userId, int amount) {
		this.statistics.findAllForChange(List.of(userId)).getFirst().addXp(amount);
	}

	/**
	 * The player has solved a question on this day.
	 * @return how many days in a row that makes, or nothing if the day has been counted before
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public OptionalInt addSolvedDay(Long userId, LocalDate day) {
		UserStatistics player = this.statistics.findAllForChange(List.of(userId)).getFirst();
		return player.addSolvedDay(day) ? OptionalInt.of(player.getStreakOn(day)) : OptionalInt.empty();
	}

	@Transactional(readOnly = true)
	public Statistics get(Long userId) {
		UserStatistics player = this.statistics.findById(userId).orElseThrow(StatisticsService::noAccount);
		return new Statistics(player.getRating(), player.getWins() + player.getLosses() + player.getDraws(),
				player.getWins(), player.getXpTotal(), player.getBestStreakDays());
	}

	@Transactional(readOnly = true)
	public MyProgress getProgress(Long userId) {
		UserStatistics player = this.statistics.findById(userId).orElseThrow(StatisticsService::noAccount);
		LocalDate today = GameDay.of(this.clock.instant());
		return new MyProgress(Progress.at(player.getXpTotal()), player.getCoins(),
				new Streak(player.getStreakOn(today), player.getBestStreakDays(),
						today.equals(player.getLastSolvedOn()), GameDay.startOf(today.plusDays(1))));
	}

	private static ApiException noAccount() {
		return new ApiException(HttpStatus.NOT_FOUND, "This account no longer exists.");
	}

	/**
	 * Only players who have a battle that counts.
	 * @param lines how many players at most
	 * @param userId is always in the answer, at the end if necessary
	 */
	@Transactional(readOnly = true)
	public List<Placement> findBestByRating(int lines, Long userId) {
		return this.statistics.findBestByRating(lines, userId);
	}

	/** The same for the XP of all time. */
	@Transactional(readOnly = true)
	public List<Placement> findBestByXp(int lines, Long userId) {
		return this.statistics.findBestByXp(lines, userId);
	}

	public record RatingChange(int before, int after) {
	}

	public record RatingChanges(RatingChange player, RatingChange opponent) {
	}

}
