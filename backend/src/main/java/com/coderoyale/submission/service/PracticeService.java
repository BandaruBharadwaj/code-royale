package com.coderoyale.submission.service;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import com.coderoyale.common.AttemptLimiter;
import com.coderoyale.common.web.ApiException;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.evaluation.service.JudgeQueue;
import com.coderoyale.evaluation.service.JudgeQueue.Place;
import com.coderoyale.evaluation.service.JudgeQueue.Urgency;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.QuestionJudgingService;
import com.coderoyale.question.service.QuestionLabel;
import com.coderoyale.question.service.QuestionService;
import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.domain.SubmissionStatus;
import com.coderoyale.submission.repository.SubmissionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Trying and sending code outside of battles. */
@Service
public class PracticeService {

	/** Running and submitting together. */
	private static final int PROGRAMS_PER_MINUTE = 20;

	private final QuestionJudgingService questions;

	private final QuestionService questionLabels;

	private final SubmissionRepository submissions;

	private final SubmissionViews views;

	private final PracticeGuard guard;

	private final Evaluator evaluator;

	private final SubmissionJudge judge;

	private final JudgeQueue queue;

	private final AttemptLimiter limiter;

	private final Clock clock;

	/** Players share these, which costs a few milliseconds at most. */
	private final List<Object> locks = IntStream.range(0, 64).mapToObj((i) -> new Object()).toList();

	PracticeService(QuestionJudgingService questions, QuestionService questionLabels,
			SubmissionRepository submissions, SubmissionViews views, PracticeGuard guard, Evaluator evaluator,
			SubmissionJudge judge, JudgeQueue queue, AttemptLimiter limiter, Clock clock) {
		this.questions = questions;
		this.questionLabels = questionLabels;
		this.submissions = submissions;
		this.views = views;
		this.guard = guard;
		this.evaluator = evaluator;
		this.judge = judge;
		this.queue = queue;
		this.limiter = limiter;
		this.clock = clock;
	}

	/** Waits for the result. Only the public tests reach the program, so its output is no secret. */
	public RunView run(Long userId, String slug, String sourceCode) {
		JudgedQuestion question = this.questions.getPublished(slug);
		this.guard.requireAllowed(userId, question.id());
		countProgram(userId);
		return this.queue.enter(userId, Urgency.PRACTICE)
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
				return this.views.of(sameRequest.get());
			}
			JudgedQuestion question = this.questions.getPublished(slug);
			this.guard.requireAllowed(userId, question.id());
			String codeHash = CodeHash.of(sourceCode);
			return this.submissions
				.findFirstByQuestionIdAndUserIdAndCodeHashAndParticipantIdIsNullAndStatusNot(question.id(), userId,
						codeHash, SubmissionStatus.SYSTEM_ERROR)
				.map(this.views::of)
				.orElseGet(() -> this.views.of(saveAndJudge(new Submission(userId, question.id(), null, idempotencyKey,
						codeHash, sourceCode, this.clock.instant()))));
		}
	}

	private Submission saveAndJudge(Submission submission) {
		countProgram(submission.getUserId());
		Place place = this.queue.enter(submission.getUserId(), Urgency.PRACTICE);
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
			.map(this.views::of)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "There is no submission with this number."));
	}

	/** The addresses of the questions that a player has solved in practice. */
	@Transactional(readOnly = true)
	public List<String> findSolved(Long userId) {
		return this.questionLabels.getLabels(this.submissions.findSolvedInPractice(userId))
			.stream()
			.map(QuestionLabel::slug)
			.sorted()
			.toList();
	}

	private void countProgram(Long userId) {
		this.limiter.count("programs " + userId, PROGRAMS_PER_MINUTE, Duration.ofMinutes(1));
	}

}
