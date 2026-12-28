package com.coderoyale.submission.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.coderoyale.submission.domain.Submission;
import com.coderoyale.submission.domain.SubmissionStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface SubmissionRepository extends JpaRepository<Submission, UUID> {

	/** The sandbox and the end of a battle may want to change the same submission. They wait for each other here. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select submission from Submission submission where submission.id = :id")
	Optional<Submission> findForChange(UUID id);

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

	/** The questions that a player has solved, in practice or in battles. */
	@Query("""
			select distinct submission.questionId from Submission submission
			where submission.userId = :userId
				and submission.status = com.coderoyale.submission.domain.SubmissionStatus.ACCEPTED""")
	List<Long> findSolved(Long userId);

	@Query("""
			select distinct submission.questionId from Submission submission
			where submission.userId = :userId and submission.participantId is null
				and submission.status = com.coderoyale.submission.domain.SubmissionStatus.ACCEPTED""")
	List<Long> findSolvedInPractice(Long userId);

	int countByUserIdAndQuestionIdAndStatusNotIn(Long userId, Long questionId, Collection<SubmissionStatus> status);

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

	boolean existsByParticipantIdAndStatus(Long participantId, SubmissionStatus status);

	boolean existsByParticipantIdAndCodeHashAndStatusNot(Long participantId, String codeHash, SubmissionStatus status);

	Optional<Submission> findFirstByParticipantIdOrderByReceivedAtDesc(Long participantId);

	List<Submission> findByParticipantIdInOrderByReceivedAt(Collection<Long> participantIds);

	/** Without the code itself, because a battle can have a lot of it. */
	@Query("""
			select submission.participantId as participantId, submission.receivedAt as receivedAt,
				submission.status as status, submission.testsPassed as testsPassed
			from Submission submission
			where submission.participantId in :participantIds
			order by submission.receivedAt""")
	List<Sent> findSent(Collection<Long> participantIds);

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
