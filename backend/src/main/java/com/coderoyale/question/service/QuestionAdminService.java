package com.coderoyale.question.service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.coderoyale.common.web.ApiException;
import com.coderoyale.question.domain.CodingQuestion;
import com.coderoyale.question.domain.MethodSignature;
import com.coderoyale.question.domain.MethodSignature.Parameter;
import com.coderoyale.question.domain.QuestionStatus;
import com.coderoyale.question.domain.TestCase;
import com.coderoyale.question.repository.CodingQuestionRepository;
import com.coderoyale.question.repository.TestCaseRepository;
import com.coderoyale.question.repository.TestCaseRepository.TestCount;
import com.coderoyale.question.service.QuestionDraft.ParameterDraft;
import com.coderoyale.question.service.QuestionDraft.TestDraft;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Writing questions. Everything here shows hidden tests, so only admins may reach it. */
@Service
public class QuestionAdminService {

	private final CodingQuestionRepository questions;

	private final TestCaseRepository tests;

	private final QuestionChecker checker;

	private final List<QuestionUsage> usages;

	QuestionAdminService(CodingQuestionRepository questions, TestCaseRepository tests, QuestionChecker checker,
			List<QuestionUsage> usages) {
		this.questions = questions;
		this.tests = tests;
		this.checker = checker;
		this.usages = usages;
	}

	@Transactional(readOnly = true)
	public List<AdminQuestionSummary> list() {
		Map<Long, TestCount> counts = this.tests.countPerQuestion()
			.stream()
			.collect(Collectors.toMap(TestCount::getQuestionId, Function.identity()));
		return this.questions.findAll()
			.stream()
			.sorted(Comparator.comparing(CodingQuestion::getDifficulty).thenComparing(CodingQuestion::getTitle))
			.map((question) -> summary(question, counts.get(question.getId())))
			.toList();
	}

	@Transactional(readOnly = true)
	public AdminQuestion get(Long id) {
		return toAdminQuestion(this.questions.findById(id).orElseThrow(QuestionAdminService::notFound));
	}

	@Transactional
	public AdminQuestion create(QuestionDraft draft) {
		this.checker.check(draft);
		CodingQuestion question = new CodingQuestion(draft.slug(), draft.title(), draft.statement(), draft.difficulty(),
				draft.topic(), signature(draft), draft.referenceSolution(), Duration.ofMinutes(draft.battleMinutes()),
				Duration.ofMillis(draft.timeLimitMs()));
		save(question, draft);
		return toAdminQuestion(question);
	}

	@Transactional
	public AdminQuestion edit(Long id, QuestionDraft draft) {
		this.checker.check(draft);
		CodingQuestion question = findForChange(id);
		if (question.getStatus() == QuestionStatus.PUBLISHED) {
			throw new ApiException(HttpStatus.CONFLICT,
					"Players may be solving this question right now. Archive it before you change it.");
		}
		if (this.usages.stream().anyMatch((usage) -> usage.isUsed(id))) {
			throw new ApiException(HttpStatus.CONFLICT,
					"Players have already worked on this question, so it can no longer change. Create a new one.");
		}
		question.change(draft.slug(), draft.title(), draft.statement(), draft.difficulty(), draft.topic(),
				signature(draft), draft.referenceSolution(), Duration.ofMinutes(draft.battleMinutes()),
				Duration.ofMillis(draft.timeLimitMs()));
		this.tests.deleteByQuestion(id);
		save(question, draft);
		return toAdminQuestion(question);
	}

	@Transactional
	public AdminQuestion publish(Long id) {
		CodingQuestion question = findForChange(id);
		if (question.getReferenceTimeMs() == null) {
			throw new ApiException(HttpStatus.CONFLICT,
					"First check our solution. Players only get questions that surely can be solved.");
		}
		question.publish();
		return toAdminQuestion(question);
	}

	@Transactional
	public AdminQuestion archive(Long id) {
		CodingQuestion question = findForChange(id);
		question.archive();
		return toAdminQuestion(question);
	}

	/**
	 * All or none, so that a failed start can simply be repeated. The automated tests have checked
	 * these questions, and the sandbox may not be running yet.
	 */
	@Transactional
	int publishFirstQuestions(List<QuestionDraft> drafts) {
		if (this.questions.count() > 0) {
			return 0;
		}
		drafts.forEach((draft) -> findForChange(create(draft).id()).publish());
		return drafts.size();
	}

	private void save(CodingQuestion question, QuestionDraft draft) {
		try {
			this.questions.saveAndFlush(question);
		}
		catch (DataIntegrityViolationException ex) {
			if (String.valueOf(ex.getMostSpecificCause().getMessage()).contains("coding_questions_slug_unique")) {
				throw ApiException.forField(HttpStatus.CONFLICT, "slug", "Another question has this address");
			}
			throw ex;
		}
		List<TestCase> newTests = new ArrayList<>();
		for (TestDraft test : draft.tests()) {
			newTests
				.add(new TestCase(question, newTests.size() + 1, test.hidden(), test.arguments(), test.expected()));
		}
		this.tests.saveAll(newTests);
	}

	private CodingQuestion findForChange(Long id) {
		return this.questions.findForChange(id).orElseThrow(QuestionAdminService::notFound);
	}

	static ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "There is no question with this number.");
	}

	private static MethodSignature signature(QuestionDraft draft) {
		return new MethodSignature(draft.methodName(), draft.returnType(),
				draft.parameters().stream().map((each) -> new Parameter(each.name(), each.type())).toList());
	}

	private AdminQuestion toAdminQuestion(CodingQuestion question) {
		MethodSignature method = question.getMethodSignature();
		QuestionDraft content = new QuestionDraft(question.getSlug(), question.getTitle(), question.getStatement(),
				question.getDifficulty(), question.getTopic(), method.name(), method.returnType(),
				method.parameters().stream().map((each) -> new ParameterDraft(each.name(), each.type())).toList(),
				Math.toIntExact(question.getBattleTime().toMinutes()),
				Math.toIntExact(question.getTimeLimit().toMillis()), question.getReferenceSolution(),
				this.tests.findByQuestionIdOrderByPosition(question.getId())
					.stream()
					.map((test) -> new TestDraft(test.isHidden(), test.getInput(), test.getExpectedOutput()))
					.toList());
		return new AdminQuestion(question.getId(), question.getStatus(), question.getStarterCode(),
				question.getReferenceTimeMs(), content);
	}

	private static AdminQuestionSummary summary(CodingQuestion question, TestCount count) {
		int all = (count != null) ? count.getTests() : 0;
		int hidden = (count != null) ? count.getHiddenTests() : 0;
		return new AdminQuestionSummary(question.getId(), question.getSlug(), question.getTitle(),
				question.getDifficulty(), question.getTopic(), question.getStatus(), all - hidden, hidden);
	}

}
