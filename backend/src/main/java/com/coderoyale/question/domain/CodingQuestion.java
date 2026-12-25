package com.coderoyale.question.domain;

import java.time.Duration;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "coding_questions")
public class CodingQuestion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String slug;

	private String title;

	private String statement;

	@Enumerated(EnumType.STRING)
	private Difficulty difficulty;

	private String topic;

	@JdbcTypeCode(SqlTypes.JSON)
	private MethodSignature methodSignature;

	private String starterCode;

	private int battleSeconds;

	private int timeLimitMs;

	private Integer referenceTimeMs;

	@Enumerated(EnumType.STRING)
	private QuestionStatus status;

	protected CodingQuestion() {
	}

	/** Creates a draft. Players do not see it until it is published. */
	public CodingQuestion(String slug, String title, String statement, Difficulty difficulty, String topic,
			MethodSignature methodSignature, String starterCode, Duration battleTime, Duration timeLimit) {
		this.slug = slug;
		this.title = title;
		this.statement = statement;
		this.difficulty = difficulty;
		this.topic = topic;
		this.methodSignature = methodSignature;
		this.starterCode = starterCode;
		this.battleSeconds = Math.toIntExact(battleTime.toSeconds());
		this.timeLimitMs = Math.toIntExact(timeLimit.toMillis());
		this.status = QuestionStatus.DRAFT;
	}

	public Long getId() {
		return this.id;
	}

	public String getSlug() {
		return this.slug;
	}

	public String getTitle() {
		return this.title;
	}

	public String getStatement() {
		return this.statement;
	}

	public Difficulty getDifficulty() {
		return this.difficulty;
	}

	public String getTopic() {
		return this.topic;
	}

	public MethodSignature getMethodSignature() {
		return this.methodSignature;
	}

	public String getStarterCode() {
		return this.starterCode;
	}

	public Duration getBattleTime() {
		return Duration.ofSeconds(this.battleSeconds);
	}

	public Duration getTimeLimit() {
		return Duration.ofMillis(this.timeLimitMs);
	}

	public QuestionStatus getStatus() {
		return this.status;
	}

}
