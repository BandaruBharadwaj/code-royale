package com.coderoyale.question.service;

import java.time.Duration;
import java.util.List;

import com.coderoyale.question.domain.CodingQuestion;
import com.coderoyale.question.domain.MethodSignature;
import com.coderoyale.question.domain.TestCase;

/**
 * A question with everything that is needed to judge a solution. Never send it to a player.
 *
 * @param revision the version of the question that this is
 */
public record JudgedQuestion(Long id, String slug, int revision, MethodSignature method, Duration timeLimit,
		String referenceSolution, List<JudgedTest> tests) {

	static JudgedQuestion of(CodingQuestion question, List<TestCase> tests) {
		return new JudgedQuestion(question.getId(), question.getSlug(), question.getRevision(),
				question.getMethodSignature(), question.getTimeLimit(), question.getReferenceSolution(),
				tests.stream()
					.map((test) -> new JudgedTest(test.getId(), test.isHidden(), test.getInput(),
							test.getExpectedOutput()))
					.toList());
	}

	public List<JudgedTest> publicTests() {
		return this.tests.stream().filter((test) -> !test.hidden()).toList();
	}

	/** Short, because everything else is secret. */
	@Override
	public String toString() {
		return "JudgedQuestion[" + this.slug + "]";
	}

	/** Both values are JSON. */
	public record JudgedTest(Long id, boolean hidden, String input, String expected) {

		@Override
		public String toString() {
			return "JudgedTest[" + this.id + "]";
		}

	}

}
