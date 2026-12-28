package com.coderoyale.submission.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.coderoyale.common.AttemptLimiter;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.evaluation.service.JudgeQueue;
import com.coderoyale.evaluation.service.JudgeQueue.Urgency;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.QuestionJudgingService;
import com.coderoyale.scoring.domain.JudgedCode;
import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.domain.SubmissionStatus;
import com.coderoyale.submission.repository.SubmissionRepository;
import com.coderoyale.submission.repository.SubmissionResultRepository;
import com.coderoyale.submission.repository.SubmissionResultRepository.CheckedTest;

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

	public static final int SUBMISSIONS_PER_BATTLE = 20;

	private static final Duration BETWEEN_SUBMISSIONS = Duration.ofSeconds(10);

	private final QuestionJudgingService questions;

	private final SubmissionRepository submissions;

	private final SubmissionResultRepository results;

	private final SubmissionViews views;

	private final Evaluator evaluator;

	private final SubmissionJudge judge;

	private final JudgeQueue queue;

	private final AttemptLimiter limiter;

	private final ApplicationEventPublisher events;

	BattleCodeService(QuestionJudgingService questions, SubmissionRepository submissions,
			SubmissionResultRepository results, SubmissionViews views, Evaluator evaluator, SubmissionJudge judge,
			JudgeQueue queue, AttemptLimiter limiter, ApplicationEventPublisher events) {
		this.questions = questions;
		this.submissions = submissions;
		this.results = results;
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
		requireUnsolved(participantId);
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

	/** The same with the code itself. Only for battles that are over. */
	@Transactional(readOnly = true)
	public List<SentCode> findSentCode(Collection<Long> participantIds) {
		return this.submissions.findByParticipantIdInOrderByReceivedAt(participantIds)
			.stream()
			.map((sent) -> new SentCode(sent.getParticipantId(), sent.getReceivedAt(), sent.getStatus(),
					sent.getTestsPassed(), sent.getTestsTotal(), sent.getRuntimeMs(), sent.getSourceCode()))
			.toList();
	}

	/** Only for the player who sent it. */
	@Transactional(readOnly = true)
	public Optional<SubmissionView> findLast(Long participantId) {
		return this.submissions.findFirstByParticipantIdOrderByReceivedAtDesc(participantId).map(this.views::of);
	}

	/** What the points of a player depend on. Code that nobody could check is not in it. */
	@Transactional(readOnly = true)
	public List<JudgedCode> findJudged(Long questionId, Long participantId) {
		Set<Long> hidden = this.questions.findHiddenTestIds(questionId);
		return this.results.findCheckedTests(participantId)
			.stream()
			.collect(Collectors.groupingBy(CheckedTest::getSubmissionId))
			.values()
			.stream()
			.map((tests) -> toJudgedCode(tests, hidden))
			.toList();
	}

	private static JudgedCode toJudgedCode(List<CheckedTest> tests, Set<Long> hidden) {
		int publicPassed = 0;
		int hiddenPassed = 0;
		int hiddenTests = 0;
		for (CheckedTest test : tests) {
			int passed = (test.getVerdict() == TestVerdict.PASSED) ? 1 : 0;
			if (hidden.contains(test.getTestCaseId())) {
				hiddenPassed += passed;
				hiddenTests++;
			}
			else {
				publicPassed += passed;
			}
		}
		CheckedTest first = tests.getFirst();
		return new JudgedCode(first.getReceivedAt(), publicPassed, tests.size() - hiddenTests, hiddenPassed,
				hiddenTests, first.getRuntimeMs());
	}

	/** Whoever has solved the question is finished and only waits for the opponent. */
	private void requireUnsolved(Long participantId) {
		if (this.submissions.existsByParticipantIdAndStatus(participantId, SubmissionStatus.ACCEPTED)) {
			throw new ApiException(HttpStatus.CONFLICT, "You have solved this question, so you are finished.");
		}
	}

	@Transactional(readOnly = true)
	public boolean isJudged(Collection<Long> participantIds) {
		return this.submissions.findUnfinishedIds(participantIds).isEmpty();
	}

	/**
	 * The sandbox did not check this code in time. Returns false if it was faster in the last moment,
	 * so that everything is judged after all.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean giveUp(Collection<Long> participantIds) {
		List<Submission> unfinished = this.submissions.findUnfinishedIds(participantIds)
			.stream()
			.sorted()
			.map((id) -> this.submissions.findForChange(id).orElseThrow())
			.filter((submission) -> !submission.isFinished())
			.toList();
		unfinished.forEach(Submission::giveUp);
		return !unfinished.isEmpty();
	}

	/**
	 * @param left how many times the player can still send code in this battle
	 * @param nextAt empty if the player has sent nothing yet
	 */
	public record Limits(int left, Instant nextAt) {
	}

}
