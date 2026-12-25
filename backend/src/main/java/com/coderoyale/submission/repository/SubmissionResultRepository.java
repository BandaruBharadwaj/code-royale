package com.coderoyale.submission.repository;

import java.util.List;
import java.util.UUID;

import com.coderoyale.submission.domain.SubmissionResult;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionResultRepository extends JpaRepository<SubmissionResult, Long> {

	/** In the order of the tests, because they are saved in that order. */
	List<SubmissionResult> findBySubmissionIdOrderById(UUID submissionId);

}
