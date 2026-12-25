package com.coderoyale.submission.service;

import com.coderoyale.question.service.QuestionUsage;
import com.coderoyale.submission.repository.SubmissionRepository;

import org.springframework.stereotype.Component;

@Component
class SubmissionUsage implements QuestionUsage {

	private final SubmissionRepository submissions;

	SubmissionUsage(SubmissionRepository submissions) {
		this.submissions = submissions;
	}

	@Override
	public boolean isUsed(Long questionId) {
		return this.submissions.existsByQuestionId(questionId);
	}

}
