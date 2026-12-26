package com.coderoyale.evaluation.service;

import java.util.ArrayList;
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

	/** One measurement alone could be far from what is usual, so the middle one of several counts. */
	private static final int MEASUREMENTS = 5;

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
		return this.queue.enter(adminId, Urgency.PRACTICE).runAndWait(() -> {
			List<Integer> times = new ArrayList<>();
			Evaluation evaluation = check(question, times);
			while (evaluation.verdict() == Verdict.ACCEPTED && times.size() < MEASUREMENTS) {
				evaluation = check(question, times);
			}
			return (evaluation.verdict() == Verdict.ACCEPTED) ? evaluation.withCpuMillis(middle(times)) : evaluation;
		});
	}

	/** Adds the time to the others. The last one completes the measurement. */
	private Evaluation check(JudgedQuestion question, List<Integer> times) {
		Evaluation evaluation = this.evaluator.evaluate(question.referenceSolution(), question, question.tests());
		if (evaluation.verdict() == Verdict.ACCEPTED) {
			times.add(evaluation.cpuMillis());
			if (times.size() == MEASUREMENTS) {
				this.questions.saveReferenceTime(question, middle(times));
			}
		}
		return evaluation;
	}

	private static int middle(List<Integer> times) {
		return times.stream().sorted().toList().get(times.size() / 2);
	}

	/** The first questions arrive without a time, because it depends on the computer. */
	@EventListener(SandboxReadyEvent.class)
	void measureNewQuestions() {
		List<Long> ids = this.questions.findPublishedWithoutReferenceTime();
		ids.forEach((id) -> measureInBackground(this.questions.get(id), new ArrayList<>()));
	}

	/** Every measurement goes to the end of the line, so that players never wait for all of them. */
	private void measureInBackground(JudgedQuestion question, List<Integer> times) {
		this.queue.start(Urgency.BACKGROUND, () -> {
			try {
				Verdict verdict = check(question, times).verdict();
				if (verdict != Verdict.ACCEPTED) {
					logger.error("Our own solution of {} is not accepted: {}", question, verdict);
				}
				else if (times.size() < MEASUREMENTS) {
					measureInBackground(question, times);
				}
			}
			catch (SandboxUnavailableException ex) {
				logger.warn("Could not measure our solution of {}", question, ex);
			}
		});
	}

}
