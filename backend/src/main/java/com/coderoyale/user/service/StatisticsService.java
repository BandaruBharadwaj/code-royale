package com.coderoyale.user.service;

import java.util.List;

import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.service.EloRating;
import com.coderoyale.user.domain.UserStatistics;
import com.coderoyale.user.repository.UserStatisticsRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** What players have reached: rating, won battles and XP. */
@Service
public class StatisticsService {

	private final UserStatisticsRepository statistics;

	StatisticsService(UserStatisticsRepository statistics) {
		this.statistics = statistics;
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

	public record RatingChange(int before, int after) {
	}

	public record RatingChanges(RatingChange player, RatingChange opponent) {
	}

}
