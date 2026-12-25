package com.coderoyale.question.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.coderoyale.common.web.ApiException;
import com.coderoyale.question.domain.CodingQuestion;
import com.coderoyale.question.domain.MethodSignature.Parameter;
import com.coderoyale.question.domain.QuestionStatus;
import com.coderoyale.question.domain.TestCase;
import com.coderoyale.question.repository.CodingQuestionRepository;
import com.coderoyale.question.repository.TestCaseRepository;
import com.coderoyale.question.service.QuestionDetails.Argument;
import com.coderoyale.question.service.QuestionDetails.Example;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Questions as players see them. It never loads a hidden test, so it cannot reveal one. */
@Service
public class QuestionService {

	private final CodingQuestionRepository questions;

	private final TestCaseRepository tests;

	private final JsonMapper json;

	QuestionService(CodingQuestionRepository questions, TestCaseRepository tests, JsonMapper json) {
		this.questions = questions;
		this.tests = tests;
		this.json = json;
	}

	@Transactional(readOnly = true)
	public List<QuestionSummary> listPublished() {
		return this.questions.findAllByStatus(QuestionStatus.PUBLISHED)
			.stream()
			.sorted(Comparator.comparing(CodingQuestion::getDifficulty).thenComparing(CodingQuestion::getTitle))
			.map(QuestionSummary::of)
			.toList();
	}

	/** Drafts and archived questions look exactly like questions that do not exist. */
	@Transactional(readOnly = true)
	public QuestionDetails getPublished(String slug) {
		CodingQuestion question = this.questions.findBySlugAndStatus(slug, QuestionStatus.PUBLISHED)
			.orElseThrow(QuestionService::notFound);
		List<Example> examples = this.tests.findByQuestionIdAndHiddenFalseOrderByPosition(question.getId())
			.stream()
			.map((test) -> toExample(question, test))
			.toList();
		return new QuestionDetails(question.getSlug(), question.getTitle(), question.getDifficulty(),
				question.getTopic(), question.getStatement(), question.getStarterCode(),
				question.getTimeLimit().toMillis(), examples,
				this.tests.countByQuestionIdAndHiddenTrue(question.getId()));
	}

	static ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "There is no question at this address.");
	}

	private Example toExample(CodingQuestion question, TestCase test) {
		List<Parameter> parameters = question.getMethodSignature().parameters();
		JsonNode values = this.json.readTree(test.getInput());
		List<Argument> arguments = new ArrayList<>();
		for (int i = 0; i < parameters.size(); i++) {
			arguments.add(new Argument(parameters.get(i).name(), values.get(i).toString()));
		}
		return new Example(arguments, this.json.readTree(test.getExpectedOutput()).toString());
	}

}
