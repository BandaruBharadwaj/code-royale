package com.coderoyale.submission.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.coderoyale.common.AttemptLimiter;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.evaluation.service.JudgeQueue;
import com.coderoyale.evaluation.service.JudgeQueue.Place;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.JudgedQuestion.JudgedTest;
import com.coderoyale.question.service.QuestionJudgingService;
import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.domain.SubmissionStatus;
import com.coderoyale.submission.repository.SubmissionRepository;
import com.coderoyale.submission.repository.SubmissionResultRepository;
import com.coderoyale.submission.service.SubmissionView.TestView;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Trying and sending code outside of battles. */
@Service
public class PracticeService {

	/** Running and submitting together. */
	private static final int PROGRAMS_PER_MINUTE = 20;

	private final QuestionJudgingService questions;

	private final SubmissionRepository submissions;

	private final SubmissionResultRepository results;

	private final Evaluator evaluator;

	private final SubmissionJudge judge;

	private final JudgeQueue queue;

	private final AttemptLimiter limiter;

	private final Clock clock;

	/** Players share these, which costs a few milliseconds at most. */
	private final List<Object> locks = IntStream.range(0, 64).mapToObj((i) -> new Object()).toList();

	PracticeService(QuestionJudgingService questions, SubmissionRepository submissions,
			SubmissionResultRepository results, Evaluator evaluator, SubmissionJudge judge, JudgeQueue queue,
			AttemptLimiter limiter, Clock clock) {
		this.questions = questions;
		this.submissions = submissions;
		this.results = results;
		this.evaluator = evaluator;
		this.judge = judge;
		this.queue = queue;
		this.limiter = limiter;
		this.clock = clock;
	}

	/** Waits for the result. Only the public tests reach the program, so its output is no secret. */
	public RunView run(Long userId, String slug, String sourceCode) {
		JudgedQuestion question = this.questions.getPublished(slug);
		countProgram(userId);
		return this.queue.enter(userId)
			.runAndWait(() -> RunView.of(this.evaluator.evaluate(sourceCode, question, question.publicTests())));
	}

	/**
	 * Saves the code and judges it in the background. Sending the same request or the same code
	 * again returns the first submission.
	 */
	public SubmissionView submit(Long userId, String slug, String idempotencyKey, String sourceCode) {
		// Two clicks at the same moment have to wait for each other
		synchronized (this.locks.get(Math.floorMod(userId, this.locks.size()))) {
			Optional<Submission> sameRequest = this.submissions.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
			if (sameRequest.isPresent()) {
				return view(sameRequest.get());
			}
			JudgedQuestion question = this.questions.getPublished(slug);
			String codeHash = hash(sourceCode);
			return this.submissions
				.findFirstByQuestionIdAndUserIdAndCodeHashAndParticipantIdIsNullAndStatusNot(question.id(), userId,
						codeHash, SubmissionStatus.SYSTEM_ERROR)
				.map(this::view)
				.orElseGet(() -> view(saveAndJudge(new Submission(userId, question.id(), null, idempotencyKey, codeHash,
						sourceCode, this.clock.instant()))));
		}
	}

	private Submission saveAndJudge(Submission submission) {
		countProgram(submission.getUserId());
		Place place = this.queue.enter(submission.getUserId());
		try {
			Submission saved = this.submissions.save(submission);
			place.start(() -> {
				this.judge.judge(saved.getId());
				return null;
			});
			return saved;
		}
		catch (RuntimeException ex) {
			place.leave();
			throw ex;
		}
	}

	/** Submissions of other players look like unknown ones. */
	@Transactional(readOnly = true)
	public SubmissionView get(Long userId, UUID id) {
		return this.submissions.findByIdAndUserId(id, userId)
			.map(this::view)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "There is no submission with this number."));
	}

	private SubmissionView view(Submission submission) {
		JudgedQuestion question = this.questions.get(submission.getQuestionId());
		Map<Long, JudgedTest> tests = question.tests()
			.stream()
			.collect(Collectors.toMap(JudgedTest::id, (test) -> test));
		List<TestView> testViews = this.results.findBySubmissionIdOrderById(submission.getId())
			.stream()
			.map((result) -> new TestView(tests.get(result.getTestCaseId()).hidden(),
					result.getVerdict() == TestVerdict.PASSED))
			.toList();
		return new SubmissionView(submission.getId(), question.slug(), submission.getStatus(),
				submission.getReceivedAt(), submission.getCompilerMessage(), submission.getTestsPassed(),
				submission.getTestsTotal(), submission.getRuntimeMs(), submission.getMemoryKb(), testViews);
	}

	private void countProgram(Long userId) {
		this.limiter.count("programs " + userId, PROGRAMS_PER_MINUTE, Duration.ofMinutes(1));
	}

	private static String hash(String sourceCode) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(sourceCode.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
