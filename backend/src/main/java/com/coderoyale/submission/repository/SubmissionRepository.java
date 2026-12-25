package com.coderoyale.submission.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.domain.SubmissionStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SubmissionRepository extends JpaRepository<Submission, UUID> {

	Optional<Submission> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

	/** The same code from the same player in practice, unless the sandbox failed. */
	Optional<Submission> findFirstByQuestionIdAndUserIdAndCodeHashAndParticipantIdIsNullAndStatusNot(Long questionId,
			Long userId, String codeHash, SubmissionStatus status);

	Optional<Submission> findByIdAndUserId(UUID id, Long userId);

	boolean existsByQuestionId(Long questionId);

	@Query("""
			select submission.questionId as questionId, max(submission.receivedAt) as lastTime
			from Submission submission
			where submission.userId in :userIds and submission.questionId in :questionIds
			group by submission.questionId""")
	List<LastSubmission> findLastSubmissions(Collection<Long> userIds, Collection<Long> questionIds);

	@Query("select submission.id from Submission submission where submission.status in :statuses order by submission.receivedAt")
	List<UUID> findIdsByStatusIn(Collection<SubmissionStatus> statuses);

	interface LastSubmission {

		Long getQuestionId();

		Instant getLastTime();

	}

}
