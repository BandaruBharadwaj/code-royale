package com.coderoyale.question.repository;

import java.util.List;
import java.util.Optional;

import com.coderoyale.question.domain.CodingQuestion;
import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.domain.QuestionStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface CodingQuestionRepository extends JpaRepository<CodingQuestion, Long> {

	Optional<CodingQuestion> findBySlugAndStatus(String slug, QuestionStatus status);

	List<CodingQuestion> findAllByStatus(QuestionStatus status);

	@Query("""
			select question.id from CodingQuestion question
			where question.status = :status and question.difficulty = :difficulty order by question.id""")
	List<Long> findIds(QuestionStatus status, Difficulty difficulty);

	/** Lets nobody edit the question until the battle that uses it is saved. */
	@Lock(LockModeType.PESSIMISTIC_READ)
	@Query("select question from CodingQuestion question where question.id = :id and question.status = :status")
	Optional<CodingQuestion> findForUse(Long id, QuestionStatus status);

	@Query("""
			select question.id from CodingQuestion question
			where question.status = :status and question.referenceTimeMs is null order by question.id""")
	List<Long> findIdsWithoutReferenceTime(QuestionStatus status);

	/** Makes other changes of the same question wait, so that nobody edits it while it is published. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select question from CodingQuestion question where question.id = :id")
	Optional<CodingQuestion> findForChange(Long id);

}
