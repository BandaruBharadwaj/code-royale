package com.coderoyale.question.service;

import java.util.List;

import com.coderoyale.question.domain.Difficulty;
import com.coderoyale.question.domain.Topic;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Everything an admin writes about a question. {@link QuestionChecker} checks the rest. */
public record QuestionDraft(
		@NotNull(message = SLUG_RULE) @Size(max = 80, message = "Use at most 80 characters") @Pattern(
				regexp = "[a-z0-9]+(-[a-z0-9]+)*", message = SLUG_RULE) String slug,
		@NotNull(message = REQUIRED) @Pattern(regexp = VISIBLE + LINE + "{1,120}",
				message = "Use 1 to 120 characters on one line") String title,
		@NotNull(message = REQUIRED) @Pattern(regexp = VISIBLE + TEXT + "{1,10000}",
				message = "Use 1 to 10,000 characters") String statement,
		@NotNull(message = REQUIRED) Difficulty difficulty, @NotNull(message = REQUIRED) Topic topic,
		@NotNull(message = REQUIRED) String methodName, @NotNull(message = REQUIRED) String returnType,
		@NotNull(message = REQUIRED) @Size(min = 1, max = 6,
				message = "Use 1 to 6 parameters") List<@NotNull(message = REQUIRED) @Valid ParameterDraft> parameters,
		@NotNull(message = REQUIRED) @Min(value = 5, message = MINUTES_RULE) @Max(value = 60,
				message = MINUTES_RULE) Integer battleMinutes,
		@NotNull(message = REQUIRED) @Min(value = 500, message = TIME_RULE) @Max(value = 5000,
				message = TIME_RULE) Integer timeLimitMs,
		@NotNull(message = REQUIRED) @Pattern(regexp = VISIBLE + TEXT + "{1,50000}",
				message = "Use 1 to 50,000 characters") String referenceSolution,
		@NotNull(message = REQUIRED) @Size(min = 2, max = 50,
				message = "Use 2 to 50 tests") List<@NotNull(message = REQUIRED) @Valid TestDraft> tests) {

	private static final String REQUIRED = "Fill this in";

	private static final String SLUG_RULE = "Use small letters, digits and single hyphens, like two-numbers";

	private static final String MINUTES_RULE = "Use 5 to 60 minutes";

	private static final String TIME_RULE = "Use 500 to 5,000 milliseconds";

	/** Not only spaces. */
	private static final String VISIBLE = "(?s)(?=.*\\S)";

	/** No control characters, because PostgreSQL cannot store all of them. */
	private static final String LINE = "[^\\p{Cc}\\p{Cs}]";

	private static final String TEXT = "[\\n\\t[^\\p{Cc}\\p{Cs}]]";

	/** Short, because the whole draft contains secrets that do not belong into a log. */
	@Override
	public String toString() {
		return "QuestionDraft[" + this.slug + "]";
	}

	public record ParameterDraft(@NotNull(message = REQUIRED) String name, @NotNull(message = REQUIRED) String type) {
	}

	/**
	 * Both values are JSON texts and not JSON itself, because JavaScript would silently round
	 * large numbers.
	 *
	 * @param arguments the method's arguments as a list, for example {@code [[2, 7], 9]}
	 */
	public record TestDraft(@NotNull(message = REQUIRED) Boolean hidden,
			@NotNull(message = REQUIRED) @Size(max = 200_000, message = "This is too long") String arguments,
			@NotNull(message = REQUIRED) @Size(max = 200_000, message = "This is too long") String expected) {
	}

}
