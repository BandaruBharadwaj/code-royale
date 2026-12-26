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

	/** Code from practice that has no verdict yet. */
	@Query("""
			select submission.id from Submission submission
			where submission.participantId is null
				and submission.status in (com.coderoyale.submission.domain.SubmissionStatus.QUEUED,
					com.coderoyale.submission.domain.SubmissionStatus.RUNNING)
			order by submission.receivedAt""")
	List<UUID> findUnfinishedPractice();

	/** Code from battles that has no verdict yet. */
	@Query("""
			select submission.id from Submission submission
			where submission.participantId is not null
				and submission.status in (com.coderoyale.submission.domain.SubmissionStatus.QUEUED,
					com.coderoyale.submission.domain.SubmissionStatus.RUNNING)
			order by submission.receivedAt""")
	List<UUID> findUnfinishedInBattles();

	@Query("""
			select submission.id from Submission submission
			where submission.participantId in :participantIds
				and submission.status in (com.coderoyale.submission.domain.SubmissionStatus.QUEUED,
					com.coderoyale.submission.domain.SubmissionStatus.RUNNING)""")
	List<UUID> findUnfinishedIds(Collection<Long> participantIds);

	boolean existsByParticipantIdAndCodeHashAndStatusNot(Long participantId, String codeHash, SubmissionStatus status);

	Optional<Submission> findFirstByParticipantIdOrderByReceivedAtDesc(Long participantId);

	/** Without the code itself, because a battle can have a lot of it. */
	@Query("""
			select submission.participantId as participantId, submission.receivedAt as receivedAt,
				submission.status as status, submission.testsPassed as testsPassed
			from Submission submission
			where submission.participantId in :participantIds
			order by submission.receivedAt""")
	List<Sent> findSent(Collection<Long> participantIds);

	/** How many of these players have passed all tests. */
	@Query("""
			select count(distinct submission.participantId) from Submission submission
			where submission.participantId in :participantIds
				and submission.status = com.coderoyale.submission.domain.SubmissionStatus.ACCEPTED""")
	long countSolvedBy(Collection<Long> participantIds);

	interface Sent {

		Long getParticipantId();

		Instant getReceivedAt();

		SubmissionStatus getStatus();

		Integer getTestsPassed();

	}

	interface LastSubmission {

		Long getQuestionId();

		Instant getLastTime();

	}

}
