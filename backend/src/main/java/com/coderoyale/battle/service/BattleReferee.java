package com.coderoyale.battle.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.coderoyale.battle.domain.Battle;
import com.coderoyale.battle.domain.BattleParticipant;
import com.coderoyale.battle.domain.BattleResult;
import com.coderoyale.battle.domain.EndReason;
import com.coderoyale.battle.domain.ParticipantState;
import com.coderoyale.battle.repository.BattleResultRepository;
import com.coderoyale.gamification.service.BattleReport;
import com.coderoyale.gamification.service.RewardService;
import com.coderoyale.scoring.domain.JudgedCode;
import com.coderoyale.scoring.domain.Outcome;
import com.coderoyale.scoring.domain.Standing;
import com.coderoyale.scoring.service.ScoreRules;
import com.coderoyale.submission.service.BattleCodeService;
import com.coderoyale.user.service.StatisticsService;
import com.coderoyale.user.service.StatisticsService.RatingChanges;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decides who is ahead and who wins. It only looks at code that the sandbox has judged. The caller
 * has locked the battle.
 */
@Component
class BattleReferee {

	/** Otherwise two friends could trade wins all day. */
	private static final int RATED_BATTLES = 3;

	private static final Duration RATED_WITHIN = Duration.ofHours(24);

	private final BattleResultRepository results;

	private final BattleCodeService code;

	private final StatisticsService statistics;

	private final RewardService rewards;

	BattleReferee(BattleResultRepository results, BattleCodeService code, StatisticsService statistics,
			RewardService rewards) {
		this.results = results;
		this.code = code;
		this.statistics = statistics;
		this.rewards = rewards;
	}

	/**
	 * When the battle ends if nobody sends better code: as soon as nobody can overtake a player who
	 * is finished, at the latest at the deadline.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	Instant findEnd(Battle battle, List<BattleParticipant> players, Instant now) {
		Side one = side(battle, players.getFirst());
		Side other = side(battle, players.getLast());
		if (one.isFinished() && other.isFinished()) {
			return now;
		}
		Side leader = one.isFinished() ? one : other;
		Side behind = (leader == one) ? other : one;
		Long leaderId = ((leader == one) ? players.getFirst() : players.getLast()).getId();
		// Older code that is still being checked could be wrong and cost the leader points
		if (!leader.standing().hasSolved() || !this.code.isJudged(List.of(leaderId))) {
			return battle.getDeadlineAt();
		}
		Instant end = leader.rules().lastChanceAgainst(leader.standing().score(), behind.standing().wrongCodes());
		return end.isBefore(now) ? now : end;
	}

	/** Must be called only once per battle, and not before everything is judged that can still count. */
	@Transactional(propagation = Propagation.MANDATORY)
	void decide(Battle battle, List<BattleParticipant> players, Instant now) {
		BattleParticipant one = players.getFirst();
		BattleParticipant other = players.getLast();
		Standing ofOne = side(battle, one).standing();
		Standing ofOther = side(battle, other).standing();
		one.setScore(ofOne.score());
		other.setScore(ofOther.score());
		Outcome outcome = compare(one, ofOne, other, ofOther);
		EndReason reason = findReason(battle, players);
		this.statistics.keepForRewards(List.of(one.getUserId(), other.getUserId()));
		Instant since = now.minus(RATED_WITHIN);
		boolean counts = this.results.countRated(one.getUserId(), other.getUserId(), since) < RATED_BATTLES;
		int otherIsAhead = 0;
		if (counts) {
			RatingChanges changes = this.statistics.addBattle(one.getUserId(), other.getUserId(), outcome);
			one.setRating(changes.player().before(), changes.player().after());
			other.setRating(changes.opponent().before(), changes.opponent().after());
			otherIsAhead = changes.opponent().before() - changes.player().before();
		}
		this.rewards.battleDecided(one.getUserId(), new BattleReport(battle.getId(), battle.getQuestionId(),
				battle.getDifficulty(), outcome, ofOne, counts, otherIsAhead));
		this.rewards.battleDecided(other.getUserId(), new BattleReport(battle.getId(), battle.getQuestionId(),
				battle.getDifficulty(), outcome.reverse(), ofOther, counts, -otherIsAhead));
		this.results.save(switch (outcome) {
			case WIN -> BattleResult.wonBy(one.getUserId(), battle, reason, now);
			case DRAW -> BattleResult.draw(battle, reason, now);
			case LOSS -> BattleResult.wonBy(other.getUserId(), battle, reason, now);
		});
	}

	/** Whoever surrenders loses, no matter who has more points. */
	private static Outcome compare(BattleParticipant one, Standing ofOne, BattleParticipant other, Standing ofOther) {
		if (one.getState() == ParticipantState.SURRENDERED) {
			return Outcome.LOSS;
		}
		if (other.getState() == ParticipantState.SURRENDERED || ofOne.isBetterThan(ofOther)) {
			return Outcome.WIN;
		}
		return ofOther.isBetterThan(ofOne) ? Outcome.LOSS : Outcome.DRAW;
	}

	private static EndReason findReason(Battle battle, List<BattleParticipant> players) {
		if (players.stream().anyMatch((player) -> player.getState() == ParticipantState.SURRENDERED)) {
			return EndReason.SURRENDER;
		}
		return battle.getEndedAt().isBefore(battle.getDeadlineAt()) ? EndReason.CLINCHED : EndReason.DEADLINE;
	}

	private Side side(Battle battle, BattleParticipant player) {
		ScoreRules rules = new ScoreRules(battle.getStartsAt(), battle.getDeadlineAt(), battle.getReferenceTimeMs());
		List<JudgedCode> codes = this.code.findJudged(battle.getQuestionId(), player.getId());
		return new Side(rules, rules.rate(codes), codes.size());
	}

	/** What one player has done so far. */
	private record Side(ScoreRules rules, Standing standing, int judgedCodes) {

		/** Nothing that this player could still do changes the points. */
		boolean isFinished() {
			return this.standing.hasSolved() || this.judgedCodes >= BattleCodeService.SUBMISSIONS_PER_BATTLE;
		}

	}

}
