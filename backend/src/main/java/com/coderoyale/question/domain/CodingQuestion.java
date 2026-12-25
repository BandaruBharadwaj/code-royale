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

	@Enumerated(EnumType.STRING)
	private Topic topic;

	@JdbcTypeCode(SqlTypes.JSON)
	private MethodSignature methodSignature;

	private String starterCode;

	/** Our own solution. Never send it to a player. */
	private String referenceSolution;

	private int battleSeconds;

	private int timeLimitMs;

	private Integer referenceTimeMs;

	private int revision;

	@Enumerated(EnumType.STRING)
	private QuestionStatus status;

	protected CodingQuestion() {
	}

	/** Creates a draft. Players do not see it until it is published. */
	public CodingQuestion(String slug, String title, String statement, Difficulty difficulty, Topic topic,
			MethodSignature methodSignature, String referenceSolution, Duration battleTime, Duration timeLimit) {
		change(slug, title, statement, difficulty, topic, methodSignature, referenceSolution, battleTime, timeLimit);
		this.status = QuestionStatus.DRAFT;
	}

	public final void change(String slug, String title, String statement, Difficulty difficulty, Topic topic,
			MethodSignature methodSignature, String referenceSolution, Duration battleTime, Duration timeLimit) {
		if (this.status == QuestionStatus.PUBLISHED) {
			throw new IllegalStateException("Players may be solving this question right now");
		}
		this.slug = slug;
		this.title = title;
		this.statement = statement;
		this.difficulty = difficulty;
		this.topic = topic;
		this.methodSignature = methodSignature;
		this.starterCode = methodSignature.toStarterCode();
		this.referenceSolution = referenceSolution;
		this.battleSeconds = Math.toIntExact(battleTime.toSeconds());
		this.timeLimitMs = Math.toIntExact(timeLimit.toMillis());
		// Measured with the old version, so it no longer counts
		this.referenceTimeMs = null;
		this.revision++;
	}

	/** Our solution has passed every test in the sandbox. */
	public void confirm(int cpuMillis) {
		this.referenceTimeMs = Math.max(1, cpuMillis);
	}

	public void publish() {
		this.status = QuestionStatus.PUBLISHED;
	}

	/** Takes it away from players without deleting what they did with it. */
	public void archive() {
		this.status = QuestionStatus.ARCHIVED;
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

	public Topic getTopic() {
		return this.topic;
	}

	public MethodSignature getMethodSignature() {
		return this.methodSignature;
	}

	public String getStarterCode() {
		return this.starterCode;
	}

	public String getReferenceSolution() {
		return this.referenceSolution;
	}

	public Duration getBattleTime() {
		return Duration.ofSeconds(this.battleSeconds);
	}

	public Duration getTimeLimit() {
		return Duration.ofMillis(this.timeLimitMs);
	}

	/** How long our own solution takes in the sandbox. Empty until it has passed every test there. */
	public Integer getReferenceTimeMs() {
		return this.referenceTimeMs;
	}

	public int getRevision() {
		return this.revision;
	}

	public QuestionStatus getStatus() {
		return this.status;
	}

}
