package com.coderoyale.question.repository;

import java.util.List;
import java.util.Set;

import com.coderoyale.question.domain.TestCase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TestCaseRepository extends JpaRepository<TestCase, Long> {

	/** The only tests that code for players may load. */
	List<TestCase> findByQuestionIdAndHiddenFalseOrderByPosition(Long questionId);

	int countByQuestionIdAndHiddenTrue(Long questionId);

	@Query("select test.id from TestCase test where test.question.id = :questionId and test.hidden = true")
	Set<Long> findHiddenIds(Long questionId);

	/** With the hidden ones. Only for admins and for judging. */
	List<TestCase> findByQuestionIdOrderByPosition(Long questionId);

	@Query("""
			select test.question.id as questionId, count(test) as tests,
				sum(case when test.hidden = true then 1 else 0 end) as hiddenTests
			from TestCase test group by test.question.id""")
	List<TestCount> countPerQuestion();

	@Modifying
	@Query("delete from TestCase test where test.question.id = :questionId")
	void deleteByQuestion(Long questionId);

	interface TestCount {

		Long getQuestionId();

		int getTests();

		int getHiddenTests();

	}

}
