package com.coderoyale.submission.domain;

import java.time.Instant;
import java.util.UUID;

import com.coderoyale.evaluation.domain.Evaluation;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Code sent by a player, in a battle or in practice. */
@Entity
@Table(name = "submissions")
public class Submission {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private Long userId;

	private Long questionId;

	/** Empty for practice. */
	private Long participantId;

	private String idempotencyKey;

	private String codeHash;

	private String sourceCode;

	@Enumerated(EnumType.STRING)
	private SubmissionStatus status;

	private Integer testsPassed;

	private Integer testsTotal;

	private Integer runtimeMs;

	private Integer memoryKb;

	private String compilerMessage;

	private Instant receivedAt;

	protected Submission() {
	}

	/**
	 * @param idempotencyKey chosen by the browser for each click, so a repeated request is
	 * recognised
	 * @param receivedAt the server's time, which decides the time bonus
	 */
	public Submission(Long userId, Long questionId, Long participantId, String idempotencyKey, String codeHash,
			String sourceCode, Instant receivedAt) {
		this.userId = userId;
		this.questionId = questionId;
		this.participantId = participantId;
		this.idempotencyKey = idempotencyKey;
		this.codeHash = codeHash;
		this.sourceCode = sourceCode;
		this.receivedAt = receivedAt;
		this.status = SubmissionStatus.QUEUED;
	}

	public void start() {
		this.status = SubmissionStatus.RUNNING;
	}

	public void finish(Evaluation evaluation) {
		this.status = SubmissionStatus.of(evaluation.verdict());
		this.compilerMessage = evaluation.compilerMessage();
		this.testsPassed = evaluation.passedTests();
		this.testsTotal = evaluation.tests().size();
		this.runtimeMs = evaluation.cpuMillis();
		this.memoryKb = evaluation.memoryKb();
	}

	/** The sandbox failed, but it gets another chance. */
	public void putBack() {
		this.status = SubmissionStatus.QUEUED;
	}

	/** The sandbox failed. */
	public void giveUp() {
		this.status = SubmissionStatus.SYSTEM_ERROR;
	}

	public boolean isFinished() {
		return this.status.isFinal();
	}

	public UUID getId() {
		return this.id;
	}

	public Long getUserId() {
		return this.userId;
	}

	public Long getQuestionId() {
		return this.questionId;
	}

	public Long getParticipantId() {
		return this.participantId;
	}

	public String getSourceCode() {
		return this.sourceCode;
	}

	public SubmissionStatus getStatus() {
		return this.status;
	}

	public String getCompilerMessage() {
		return this.compilerMessage;
	}

	public Integer getTestsPassed() {
		return this.testsPassed;
	}

	public Integer getTestsTotal() {
		return this.testsTotal;
	}

	public Integer getRuntimeMs() {
		return this.runtimeMs;
	}

	public Integer getMemoryKb() {
		return this.memoryKb;
	}

	public Instant getReceivedAt() {
		return this.receivedAt;
	}

}
