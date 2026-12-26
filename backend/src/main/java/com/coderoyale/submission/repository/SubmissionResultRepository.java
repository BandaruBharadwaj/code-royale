package com.coderoyale.submission.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.coderoyale.evaluation.domain.TestVerdict;
import com.coderoyale.submission.domain.SubmissionResult;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SubmissionResultRepository extends JpaRepository<SubmissionResult, Long> {

	/** Every judged test of everything that a player has sent in a battle. */
	@Query("""
			select result.submission.id as submissionId, result.submission.receivedAt as receivedAt,
				result.submission.runtimeMs as runtimeMs, result.testCaseId as testCaseId, result.verdict as verdict
			from SubmissionResult result
			where result.submission.participantId = :participantId""")
	List<CheckedTest> findCheckedTests(Long participantId);

	/** In the order of the tests, because they are saved in that order. */
	List<SubmissionResult> findBySubmissionIdOrderById(UUID submissionId);

	interface CheckedTest {

		UUID getSubmissionId();

		Instant getReceivedAt();

		Integer getRuntimeMs();

		Long getTestCaseId();

		TestVerdict getVerdict();

	}

}
