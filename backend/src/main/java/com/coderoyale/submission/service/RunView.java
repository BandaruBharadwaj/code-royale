package com.coderoyale.submission.service;

import java.util.List;

import com.coderoyale.evaluation.domain.Evaluation;
import com.coderoyale.evaluation.domain.TestOutcome;
import com.coderoyale.evaluation.domain.Verdict;

/** The result of trying code on the public tests. The program never got a hidden one. */
public record RunView(Verdict verdict, String compilerMessage, List<TestOutcome> tests) {

	static RunView of(Evaluation evaluation) {
		return new RunView(evaluation.verdict(), evaluation.compilerMessage(), evaluation.tests());
	}

}
