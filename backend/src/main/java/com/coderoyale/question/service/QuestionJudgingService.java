package com.coderoyale.question.service;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.coderoyale.question.domain.CodingQuestion;
import com.coderoyale.question.domain.QuestionStatus;
import com.coderoyale.question.repository.CodingQuestionRepository;
import com.coderoyale.question.repository.TestCaseRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Questions with their hidden tests, only for judging solutions. */
@Service
public class QuestionJudgingService {

	private final CodingQuestionRepository questions;

	private final TestCaseRepository tests;

	QuestionJudgingService(CodingQuestionRepository questions, TestCaseRepository tests) {
		this.questions = questions;
		this.tests = tests;
	}

	/** Players can only send code for questions that they can see. */
	@Transactional(readOnly = true)
	public JudgedQuestion getPublished(String slug) {
		return withTests(this.questions.findBySlugAndStatus(slug, QuestionStatus.PUBLISHED)
			.orElseThrow(QuestionService::notFound));
	}

	@Transactional(readOnly = true)
	public JudgedQuestion get(Long id) {
		return withTests(this.questions.findById(id).orElseThrow(QuestionAdminService::notFound));
	}

	/** Which tests are hidden, without loading them. */
	@Transactional(readOnly = true)
	public Set<Long> findHiddenTestIds(Long id) {
		return this.tests.findHiddenIds(id);
	}

	/** How long our own solution works. Empty until the sandbox has measured it. */
	@Transactional(readOnly = true)
	public Optional<Integer> findReferenceMillis(Long id) {
		return this.questions.findById(id).map(CodingQuestion::getReferenceTimeMs);
	}

	@Transactional(readOnly = true)
	public List<Long> findPublishedWithoutReferenceTime() {
		return this.questions.findIdsWithoutReferenceTime(QuestionStatus.PUBLISHED);
	}

	/**
	 * Remembers that our solution passed every test. This does nothing if someone has changed the
	 * question since then.
	 */
	@Transactional
	public void saveReferenceTime(JudgedQuestion checked, int cpuMillis) {
		this.questions.findForChange(checked.id())
			.filter((question) -> question.getRevision() == checked.revision())
			.ifPresent((question) -> question.confirm(cpuMillis));
	}

	private JudgedQuestion withTests(CodingQuestion question) {
		return JudgedQuestion.of(question, this.tests.findByQuestionIdOrderByPosition(question.getId()));
	}

}
