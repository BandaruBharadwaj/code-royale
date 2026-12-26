package com.coderoyale.evaluation.service;

import java.util.List;

import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.domain.Verdict;
import com.coderoyale.evaluation.service.JudgeQueue.Urgency;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.QuestionJudgingService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/** Runs our own solution on all tests. That proves a question is right and measures a fair time. */
@Service
public class ReferenceCheck {

	private static final Logger logger = LoggerFactory.getLogger(ReferenceCheck.class);

	private final QuestionJudgingService questions;

	private final Evaluator evaluator;

	private final JudgeQueue queue;

	ReferenceCheck(QuestionJudgingService questions, Evaluator evaluator, JudgeQueue queue) {
		this.questions = questions;
		this.evaluator = evaluator;
		this.queue = queue;
	}

	/** Only for admins, because the result shows hidden tests. */
	public Evaluation check(Long questionId, Long adminId) {
		JudgedQuestion question = this.questions.get(questionId);
		return this.queue.enter(adminId, Urgency.PRACTICE).runAndWait(() -> check(question));
	}

	private Evaluation check(JudgedQuestion question) {
		Evaluation evaluation = this.evaluator.evaluate(question.referenceSolution(), question, question.tests());
		if (evaluation.verdict() == Verdict.ACCEPTED) {
			this.questions.saveReferenceTime(question, evaluation.cpuMillis());
		}
		return evaluation;
	}

	/** The first questions arrive without a time, because it depends on the computer. */
	@EventListener(SandboxReadyEvent.class)
	void measureNewQuestions() {
		List<Long> ids = this.questions.findPublishedWithoutReferenceTime();
		for (Long id : ids) {
			this.queue.start(Urgency.BACKGROUND, () -> {
				JudgedQuestion question = this.questions.get(id);
				try {
					Verdict verdict = check(question).verdict();
					if (verdict != Verdict.ACCEPTED) {
						logger.error("Our own solution of {} is not accepted: {}", question, verdict);
					}
				}
				catch (SandboxUnavailableException ex) {
					logger.warn("Could not measure our solution of {}", question, ex);
				}
			});
		}
	}

}
