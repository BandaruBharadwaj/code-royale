package com.coderoyale.submission.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.question.service.JudgedQuestion;
import com.coderoyale.question.service.JudgedQuestion.JudgedTest;
import com.coderoyale.question.service.QuestionJudgingService;
import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.repository.SubmissionResultRepository;
import com.coderoyale.submission.service.SubmissionView.TestView;

import org.springframework.stereotype.Component;

/** Leaves out everything about a submission that its player must not see. */
@Component
class SubmissionViews {

	private final QuestionJudgingService questions;

	private final SubmissionResultRepository results;

	SubmissionViews(QuestionJudgingService questions, SubmissionResultRepository results) {
		this.questions = questions;
		this.results = results;
	}

	SubmissionView of(Submission submission) {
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

}
