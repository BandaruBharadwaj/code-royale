package com.coderoyale.submission.domain;

import com.coderoyale.evaluation.domain.TestVerdict;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** The verdict of one test for one submission. */
@Entity
@Table(name = "submission_results")
public class SubmissionResult {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "submission_id")
	private Submission submission;

	private Long testCaseId;

	@Enumerated(EnumType.STRING)
	private TestVerdict verdict;

	private Integer runtimeMs;

	protected SubmissionResult() {
	}

	public SubmissionResult(Submission submission, Long testCaseId, TestVerdict verdict, Integer runtimeMs) {
		this.submission = submission;
		this.testCaseId = testCaseId;
		this.verdict = verdict;
		this.runtimeMs = runtimeMs;
	}

	public Long getId() {
		return this.id;
	}

	public Long getTestCaseId() {
		return this.testCaseId;
	}

	public TestVerdict getVerdict() {
		return this.verdict;
	}

	public Integer getRuntimeMs() {
		return this.runtimeMs;
	}

}
