package com.coderoyale.leaderboard.service;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import com.coderoyale.common.GameDay;
import com.coderoyale.common.Placement;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.gamification.service.XpService;
import com.coderoyale.leaderboard.service.LeaderboardView.Line;
import com.coderoyale.leaderboard.service.LeaderboardView.Season;
import com.coderoyale.user.service.PlayerCard;
import com.coderoyale.user.service.Progress;
import com.coderoyale.user.service.StatisticsService;
import com.coderoyale.user.service.UserService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rankings of all players. Nothing is saved for them: they are always calculated from the current
 * numbers, and those of a month from the XP that were earned in it. So they can never be out of date.
 */
@Service
public class LeaderboardService {

	private static final int LINES = 50;

	private final XpService xp;

	private final StatisticsService statistics;

	private final UserService users;

	private final Clock clock;

	LeaderboardService(XpService xp, StatisticsService statistics, UserService users, Clock clock) {
		this.xp = xp;
		this.statistics = statistics;
		this.users = users;
		this.clock = clock;
	}

	/** @param month only for the ranking of a month. Without it, the current one is shown. */
	@Transactional(readOnly = true)
	public LeaderboardView get(Long userId, Board board, YearMonth month) {
		return switch (board) {
			case MONTH -> {
				Season season = findSeason(month);
				yield show(userId, board, season, this.xp.findBestOf(season.month(), LINES, userId));
			}
			case RATING -> show(userId, board, null, this.statistics.findBestByRating(LINES, userId));
			case XP -> show(userId, board, null, this.statistics.findBestByXp(LINES, userId));
		};
	}

	private Season findSeason(YearMonth wanted) {
		YearMonth current = YearMonth.from(GameDay.of(this.clock.instant()));
		YearMonth first = this.xp.findFirstMonth();
		YearMonth month = (wanted != null) ? wanted : current;
		if (month.isAfter(current) || (month.isBefore(first) && month.isBefore(current))) {
			throw new ApiException(HttpStatus.NOT_FOUND, "There is no ranking for this month.");
		}
		boolean isOver = month.isBefore(current);
		return new Season(month, GameDay.startOf(month.plusMonths(1).atDay(1)), isOver,
				month.isAfter(first) ? month.minusMonths(1) : null, isOver ? month.plusMonths(1) : null);
	}

	private LeaderboardView show(Long userId, Board board, Season season, List<Placement> best) {
		Map<Long, PlayerCard> cards = this.users.getPlayers(best.stream().map(Placement::userId).toList());
		Line you = best.stream()
			.filter((one) -> one.userId().equals(userId))
			.findFirst()
			.map((one) -> toLine(one, cards))
			.orElse(null);
		return new LeaderboardView(board, season,
				best.stream().limit(LINES).map((one) -> toLine(one, cards)).toList(), you);
	}

	private static Line toLine(Placement one, Map<Long, PlayerCard> cards) {
		PlayerCard card = cards.get(one.userId());
		Progress progress = Progress.at(card.xp());
		return new Line(one.place(), card.username(), card.displayName(), card.avatarKey(), progress.level(),
				progress.rank(), one.value());
	}

}
