package com.coderoyale.submission.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.coderoyale.common.AttemptLimiter;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.evaluation.service.JudgeQueue;
import com.coderoyale.evaluation.service.JudgeQueue.Urgency;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.QuestionJudgingService;
import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.domain.SubmissionStatus;
import com.coderoyale.submission.repository.SubmissionRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Trying and sending code in battles. The battle module decides who may do that and when. Its
 * lock on the battle also makes sure that code arrives here one after the other.
 */
@Service
public class BattleCodeService {

	private static final int RUNS_PER_MINUTE = 20;

	private static final int SUBMISSIONS_PER_BATTLE = 20;

	private static final Duration BETWEEN_SUBMISSIONS = Duration.ofSeconds(10);

	private final QuestionJudgingService questions;

	private final SubmissionRepository submissions;

	private final SubmissionViews views;

	private final Evaluator evaluator;

	private final SubmissionJudge judge;

	private final JudgeQueue queue;

	private final AttemptLimiter limiter;

	private final ApplicationEventPublisher events;

	BattleCodeService(QuestionJudgingService questions, SubmissionRepository submissions, SubmissionViews views,
			Evaluator evaluator, SubmissionJudge judge, JudgeQueue queue, AttemptLimiter limiter,
			ApplicationEventPublisher events) {
		this.questions = questions;
		this.submissions = submissions;
		this.views = views;
		this.evaluator = evaluator;
		this.judge = judge;
		this.queue = queue;
		this.limiter = limiter;
		this.events = events;
	}

	/** Waits for the result on the public tests. Must not be called while something is locked. */
	@Transactional(propagation = Propagation.NEVER)
	public RunView run(Long userId, Long questionId, String sourceCode) {
		JudgedQuestion question = this.questions.get(questionId);
		this.limiter.count("battle runs " + userId, RUNS_PER_MINUTE, Duration.ofMinutes(1));
		return this.queue.enter(userId, Urgency.BATTLE)
			.runAndWait(() -> RunView.of(this.evaluator.evaluate(sourceCode, question, question.publicTests())));
	}

	/** Recognises a request that the browser sends again, because it did not get the answer. */
	@Transactional(readOnly = true)
	public boolean isKnownRequest(Long userId, String idempotencyKey) {
		return this.submissions.findByUserIdAndIdempotencyKey(userId, idempotencyKey).isPresent();
	}

	/**
	 * Saves the code. The sandbox gets it as soon as the changes of the battle are saved too.
	 * @param now the moment for which the caller has checked that the battle is running
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void submit(Long userId, Long questionId, Long participantId, String idempotencyKey, String sourceCode,
			Instant now) {
		String codeHash = CodeHash.of(sourceCode);
		if (this.submissions.existsByParticipantIdAndCodeHashAndStatusNot(participantId, codeHash,
				SubmissionStatus.SYSTEM_ERROR)) {
			throw new ApiException(HttpStatus.CONFLICT,
					"You have sent exactly this code before. Your best code counts, so there is nothing to do.");
		}
		List<UUID> unfinished = this.submissions.findUnfinishedIds(List.of(participantId));
		// Nobody has to wait for code that waits for a broken sandbox itself
		if (!unfinished.stream().allMatch(this.judge::isTryingAgain)) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Your last code is still being checked.")
				.withHeader(HttpHeaders.RETRY_AFTER, "2");
		}
		Limits limits = limitsAfter(findAttempts(List.of(participantId)));
		if (limits.left() <= 0) {
			throw new ApiException(HttpStatus.CONFLICT,
					"You have used all " + SUBMISSIONS_PER_BATTLE + " submissions of this battle.");
		}
		if (limits.nextAt() != null && now.isBefore(limits.nextAt())) {
			long seconds = Duration.between(now, limits.nextAt()).plusMillis(999).toSeconds();
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
					"Wait " + seconds + ((seconds == 1) ? " second" : " seconds") + " before you send code again.")
				.withHeader(HttpHeaders.RETRY_AFTER, String.valueOf(seconds));
		}
		Submission saved = this.submissions.saveAndFlush(
				new Submission(userId, questionId, participantId, idempotencyKey, codeHash, sourceCode, now));
		this.events.publishEvent(new BattleCodeReceivedEvent(saved.getId()));
	}

	/** Code that the sandbox could not check does not use up a submission. */
	public Limits limitsAfter(List<Attempt> attempts) {
		int used = (int) attempts.stream().filter((attempt) -> !attempt.hasFailed()).count();
		return new Limits(SUBMISSIONS_PER_BATTLE - used,
				attempts.isEmpty() ? null : attempts.getLast().receivedAt().plus(BETWEEN_SUBMISSIONS));
	}

	/** Everything that these players have sent, the oldest first. */
	@Transactional(readOnly = true)
	public List<Attempt> findAttempts(Collection<Long> participantIds) {
		return this.submissions.findSent(participantIds)
			.stream()
			.map((sent) -> new Attempt(sent.getParticipantId(), sent.getReceivedAt(), sent.getStatus().isFinal(),
					sent.getTestsPassed()))
			.toList();
	}

	/** Only for the player who sent it. */
	@Transactional(readOnly = true)
	public Optional<SubmissionView> findLast(Long participantId) {
		return this.submissions.findFirstByParticipantIdOrderByReceivedAtDesc(participantId).map(this.views::of);
	}

	@Transactional(readOnly = true)
	public boolean haveAllSolved(Collection<Long> participantIds) {
		return this.submissions.countSolvedBy(participantIds) == participantIds.size();
	}

	@Transactional(readOnly = true)
	public boolean isJudged(Collection<Long> participantIds) {
		return this.submissions.findUnfinishedIds(participantIds).isEmpty();
	}

	/** The sandbox did not check this code in time. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void giveUp(Collection<Long> participantIds) {
		this.submissions.findAllById(this.submissions.findUnfinishedIds(participantIds)).forEach(Submission::giveUp);
	}

	/**
	 * @param left how many times the player can still send code in this battle
	 * @param nextAt empty if the player has sent nothing yet
	 */
	public record Limits(int left, Instant nextAt) {
	}

}
