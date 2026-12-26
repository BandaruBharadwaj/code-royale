package com.coderoyale.submission.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.domain.TestOutcome;
import com.coderoyale.evaluation.domain.Verdict;
import com.coderoyale.evaluation.service.Evaluator;
import com.coderoyale.evaluation.service.JudgeQueue;
import com.coderoyale.evaluation.service.JudgeQueue.Urgency;
import com.coderoyale.evaluation.service.SandboxReadyEvent;
import com.coderoyale.evaluation.service.SandboxUnavailableException;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.QuestionJudgingService;
import com.coderoyale.scoring.service.Efficiency;
import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.domain.SubmissionResult;
import com.coderoyale.submission.repository.SubmissionRepository;
import com.coderoyale.submission.repository.SubmissionResultRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Judges saved submissions. Nothing is locked in the database while the sandbox is working. Code
 * from battles is tried again when the sandbox fails, because it can decide who wins.
 */
@Component
class SubmissionJudge {

	private static final Logger logger = LoggerFactory.getLogger(SubmissionJudge.class);

	/** So many times, code may fail while the sandbox works for other code. */
	private static final int CHANCES = 2;

	/** So many times, correct code is measured if it looks slow. Then the fastest time counts. */
	private static final int MEASUREMENTS = 3;

	private final SubmissionRepository submissions;

	private final SubmissionResultRepository results;

	private final QuestionJudgingService questions;

	private final Evaluator evaluator;

	private final JudgeQueue queue;

	private final TransactionTemplate transaction;

	private final ApplicationEventPublisher events;

	/** Being judged at this moment. */
	private final Set<UUID> inWork = ConcurrentHashMap.newKeySet();

	/** Waiting for a worker, only for code from battles. */
	private final Set<UUID> inLine = ConcurrentHashMap.newKeySet();

	/** Code from battles that the sandbox could not judge yet, and how often that was its own fault. */
	private final Map<UUID, Integer> failures = new ConcurrentHashMap<>();

	SubmissionJudge(SubmissionRepository submissions, SubmissionResultRepository results,
			QuestionJudgingService questions, Evaluator evaluator, JudgeQueue queue,
			TransactionTemplate transaction, ApplicationEventPublisher events) {
		this.submissions = submissions;
		this.results = results;
		this.questions = questions;
		this.evaluator = evaluator;
		this.queue = queue;
		this.transaction = transaction;
		this.events = events;
	}

	@TransactionalEventListener
	void judgeBattleCode(BattleCodeReceivedEvent event) {
		judgeInBattle(event.submissionId());
	}

	private void judgeInBattle(UUID id) {
		if (this.inLine.add(id)) {
			this.queue.start(Urgency.BATTLE, () -> {
				this.inLine.remove(id);
				try {
					judge(id);
				}
				catch (RuntimeException ex) {
					// For example because the database did not answer
					this.failures.putIfAbsent(id, 0);
					throw ex;
				}
			});
		}
	}

	@Scheduled(fixedDelayString = "${code-royale.sandbox.try-again-every}",
			initialDelayString = "${code-royale.sandbox.try-again-every}")
	void tryAgain() {
		this.failures.keySet().forEach(this::judgeInBattle);
	}

	/** Code from a battle that waits until the sandbox works again. */
	boolean isTryingAgain(UUID id) {
		return this.failures.containsKey(id);
	}

	/** Does nothing if the submission has its verdict already or gets it right now. */
	void judge(UUID id) {
		if (!this.inWork.add(id)) {
			return;
		}
		try {
			Submission submission = this.submissions.findById(id).orElse(null);
			if (submission == null) {
				this.failures.remove(id);
				return;
			}
			if (!submission.isFinished()) {
				judgeNow(id, submission);
			}
			if (submission.getParticipantId() != null && !Thread.currentThread().isInterrupted()) {
				finishInBattle(id);
			}
		}
		finally {
			this.inWork.remove(id);
		}
	}

	private void finishInBattle(UUID id) {
		Submission submission = this.submissions.findById(id).orElseThrow();
		if (submission.isFinished()) {
			this.failures.remove(id);
			this.events.publishEvent(new BattleCodeJudgedEvent(submission.getParticipantId()));
		}
	}

	private void judgeNow(UUID id, Submission submission) {
		try {
			if (!change(id, Submission::start)) {
				return;
			}
			JudgedQuestion question = this.questions.get(submission.getQuestionId());
			Evaluation evaluation = this.evaluator.evaluate(submission.getSourceCode(), question, question.tests());
			Evaluation fair = (submission.getParticipantId() != null) ? measureAgain(submission, question, evaluation)
					: evaluation;
			change(id, (unfinished) -> save(unfinished, question, fair));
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
			if (submission.getParticipantId() != null && deservesAnotherChance(submission)) {
				change(id, Submission::putBack);
			}
			else {
				change(id, Submission::giveUp);
			}
		}
	}

	/**
	 * The same code can take three times as long while the computer is busy. In a battle that costs
	 * points, so code gets more chances to show how fast it is. Only its time can change by that.
	 */
	private Evaluation measureAgain(Submission submission, JudgedQuestion question, Evaluation evaluation) {
		if (evaluation.verdict() != Verdict.ACCEPTED) {
			return evaluation;
		}
		Integer reference = this.questions.findReferenceMillis(question.id()).orElse(null);
		Integer fastest = evaluation.cpuMillis();
		for (int i = 1; i < MEASUREMENTS && Efficiency.points(fastest, reference) < Efficiency.MOST_POINTS; i++) {
			try {
				Evaluation again = this.evaluator.evaluate(submission.getSourceCode(), question, question.tests());
				if (again.verdict() == Verdict.ACCEPTED && again.cpuMillis() != null) {
					fastest = Math.min(fastest, again.cpuMillis());
				}
			}
			catch (SandboxUnavailableException ex) {
				// The verdict is known already, so nobody has to wait for the sandbox
				break;
			}
		}
		return evaluation.withCpuMillis(fastest);
	}

	/**
	 * If the sandbox is broken, a battle ends without a winner. Nobody must be able to cause that
	 * with code that only breaks its own run, so our own solution shows whether the sandbox works.
	 */
	private boolean deservesAnotherChance(Submission submission) {
		int ownFault = 1;
		try {
			JudgedQuestion question = this.questions.get(submission.getQuestionId());
			this.evaluator.evaluate(question.referenceSolution(), question, question.publicTests());
		}
		catch (RuntimeException ex) {
			ownFault = 0;
		}
		return this.failures.merge(submission.getId(), ownFault, Integer::sum) < CHANCES;
	}

	/** Submissions that were waiting when the server stopped. Players may already send new ones. */
	@EventListener(SandboxReadyEvent.class)
	void judgeUnfinished() {
		this.submissions.findUnfinishedInBattles().forEach(this::judgeInBattle);
		this.submissions.findUnfinishedPractice()
			.forEach((id) -> this.queue.start(Urgency.BACKGROUND, () -> judge(id)));
	}

	/** Returns false if the submission is finished, because then nothing may change any more. */
	private boolean change(UUID id, Consumer<Submission> change) {
		return Boolean.TRUE.equals(this.transaction.execute((status) -> {
			Submission submission = this.submissions.findForChange(id).orElseThrow();
			if (submission.isFinished()) {
				// The battle did not wait any longer
				return false;
			}
			change.accept(submission);
			return true;
		}));
	}

	private void save(Submission submission, JudgedQuestion question, Evaluation evaluation) {
		submission.finish(evaluation);
		this.results.saveAll(IntStream.range(0, question.tests().size()).mapToObj((i) -> {
			TestOutcome outcome = evaluation.tests().get(i);
			return new SubmissionResult(submission, question.tests().get(i).id(), outcome.verdict(), outcome.millis());
		}).toList());
		// Whoever has solved a question in a battle gets everything when the battle is decided
		if (submission.getParticipantId() == null && evaluation.verdict() == Verdict.ACCEPTED) {
			this.events.publishEvent(new PracticeSolvedEvent(submission.getId(), submission.getUserId(),
					submission.getQuestionId(), submission.getReceivedAt()));
		}
	}

}
