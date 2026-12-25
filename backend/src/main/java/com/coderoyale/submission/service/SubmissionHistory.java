package com.coderoyale.submission.service;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

import com.coderoyale.submission.repository.SubmissionRepository;
import com.coderoyale.submission.repository.SubmissionRepository.LastSubmission;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tells other modules what players have worked on. */
@Service
public class SubmissionHistory {

	private final SubmissionRepository submissions;

	SubmissionHistory(SubmissionRepository submissions) {
		this.submissions = submissions;
	}

	/** The questions for which one of these players has sent code, and when that was the last time. */
	@Transactional(readOnly = true)
	public Map<Long, Instant> findLastSubmissions(Collection<Long> userIds, Collection<Long> questionIds) {
		return this.submissions.findLastSubmissions(userIds, questionIds)
			.stream()
			.collect(Collectors.toMap(LastSubmission::getQuestionId, LastSubmission::getLastTime));
	}

}
