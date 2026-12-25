package com.coderoyale.submission.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.domain.TestOutcome;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.evaluation.service.JudgeQueue;
import com.coderoyale.evaluation.service.SandboxReadyEvent;
import com.coderoyale.evaluation.service.SandboxUnavailableException;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.QuestionJudgingService;
import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.domain.SubmissionResult;
import com.coderoyale.submission.domain.SubmissionStatus;
import com.coderoyale.submission.repository.SubmissionRepository;
import com.coderoyale.submission.repository.SubmissionResultRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Judges saved submissions. Nothing is locked in the database while the sandbox is working. */
@Component
class SubmissionJudge {

	private static final Logger logger = LoggerFactory.getLogger(SubmissionJudge.class);

	private final SubmissionRepository submissions;

	private final SubmissionResultRepository results;

	private final QuestionJudgingService questions;

	private final Evaluator evaluator;

	private final JudgeQueue queue;

	private final TransactionTemplate transaction;

	/** Being judged at this moment. */
	private final Set<UUID> inWork = ConcurrentHashMap.newKeySet();

	SubmissionJudge(SubmissionRepository submissions, SubmissionResultRepository results,
			QuestionJudgingService questions, Evaluator evaluator, JudgeQueue queue,
			TransactionTemplate transaction) {
		this.submissions = submissions;
		this.results = results;
		this.questions = questions;
		this.evaluator = evaluator;
		this.queue = queue;
		this.transaction = transaction;
	}

	/** Does nothing if the submission has its verdict already or gets it right now. */
	void judge(UUID id) {
		if (!this.inWork.add(id)) {
			return;
		}
		try {
			if (!this.submissions.findById(id).orElseThrow().isFinished()) {
				judgeNow(id);
			}
		}
		finally {
			this.inWork.remove(id);
		}
	}

	private void judgeNow(UUID id) {
		try {
			Submission submission = change(id, Submission::start);
			JudgedQuestion question = this.questions.get(submission.getQuestionId());
			Evaluation evaluation = this.evaluator.evaluate(submission.getSourceCode(), question, question.tests());
			this.transaction.executeWithoutResult((status) -> save(id, question, evaluation));
		}
		catch (RuntimeException ex) {
			if (Thread.currentThread().isInterrupted()) {
				// The server is stopping. It judges this submission after the next start.
				return;
			}
			if (ex instanceof SandboxUnavailableException) {
				logger.warn("The sandbox could not judge submission {}", id, ex);
			}
			else {
				logger.error("Could not judge submission {}", id, ex);
			}
			change(id, Submission::giveUp);
		}
	}

	/** Submissions that were waiting when the server stopped. Players may already send new ones. */
	@EventListener(SandboxReadyEvent.class)
	void judgeUnfinished() {
		List<UUID> unfinished = this.submissions
			.findIdsByStatusIn(List.of(SubmissionStatus.QUEUED, SubmissionStatus.RUNNING));
		unfinished.forEach((id) -> this.queue.startInBackground(() -> judge(id)));
	}

	private Submission change(UUID id, Consumer<Submission> change) {
		return this.transaction.execute((status) -> {
			Submission submission = this.submissions.findById(id).orElseThrow();
			change.accept(submission);
			return submission;
		});
	}

	private void save(UUID id, JudgedQuestion question, Evaluation evaluation) {
		Submission submission = this.submissions.findById(id).orElseThrow();
		submission.finish(evaluation);
		this.results.saveAll(IntStream.range(0, question.tests().size()).mapToObj((i) -> {
			TestOutcome outcome = evaluation.tests().get(i);
			return new SubmissionResult(submission, question.tests().get(i).id(), outcome.verdict(), outcome.millis());
		}).toList());
	}

}
