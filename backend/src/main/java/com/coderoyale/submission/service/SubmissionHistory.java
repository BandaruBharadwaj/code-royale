package com.coderoyale.submission.service;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.coderoyale.submission.domain.SubmissionStatus;
import com.coderoyale.submission.repository.SubmissionRepository;
import com.coderoyale.submission.repository.SubmissionRepository.LastSubmission;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tells other modules what players have worked on. */
@Service
public class SubmissionHistory {

	/** Correct, not judged yet, or not judged because of the sandbox. */
	private static final Set<SubmissionStatus> NO_MISTAKE = Set.of(SubmissionStatus.ACCEPTED, SubmissionStatus.QUEUED,
			SubmissionStatus.RUNNING, SubmissionStatus.SYSTEM_ERROR);

	private final SubmissionRepository submissions;

	SubmissionHistory(SubmissionRepository submissions) {
		this.submissions = submissions;
	}

	/** The questions that a player has solved, in practice or in battles. */
	@Transactional(readOnly = true)
	public List<Long> findSolved(Long userId) {
		return this.submissions.findSolved(userId);
	}

	/** How often a player has sent wrong code for a question. */
	@Transactional(readOnly = true)
	public int countMistakes(Long userId, Long questionId) {
		return this.submissions.countByUserIdAndQuestionIdAndStatusNotIn(userId, questionId, NO_MISTAKE);
	}

	/** The questions for which one of these players has sent code, and when that was the last time. */
	@Transactional(readOnly = true)
	public Map<Long, Instant> findLastSubmissions(Collection<Long> userIds, Collection<Long> questionIds) {
		return this.submissions.findLastSubmissions(userIds, questionIds)
			.stream()
			.collect(Collectors.toMap(LastSubmission::getQuestionId, LastSubmission::getLastTime));
	}

}
