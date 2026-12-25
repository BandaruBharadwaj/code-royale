package com.coderoyale.question.domain;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One check of a solution. Never return this class from a controller: hidden tests must
 * stay hidden.
 */
@Entity
@Table(name = "test_cases")
public class TestCase {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "question_id")
	private CodingQuestion question;

	private int position;

	@Column(name = "is_hidden")
	private boolean hidden;

	@JdbcTypeCode(SqlTypes.JSON)
	private String input;

	@JdbcTypeCode(SqlTypes.JSON)
	private String expectedOutput;

	protected TestCase() {
	}

	/**
	 * @param input the method's arguments as a JSON list, for example {@code [2, 3]}
	 * @param expectedOutput the right answer as JSON, for example {@code 5}
	 */
	public TestCase(CodingQuestion question, int position, boolean hidden, String input, String expectedOutput) {
		this.question = question;
		this.position = position;
		this.hidden = hidden;
		this.input = input;
		this.expectedOutput = expectedOutput;
	}

	public Long getId() {
		return this.id;
	}

	public int getPosition() {
		return this.position;
	}

	public boolean isHidden() {
		return this.hidden;
	}

	public String getInput() {
		return this.input;
	}

	public String getExpectedOutput() {
		return this.expectedOutput;
	}

}
