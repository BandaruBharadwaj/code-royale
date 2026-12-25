package com.coderoyale.question.domain;

import java.util.Arrays;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import tools.jackson.databind.JsonNode;

/**
 * The Java types that a question may use, and how their values look in JSON. The program that
 * calls the player's method has to know every one of them.
 */
public enum ValueType {

	INT("int", "0", (json) -> json.isIntegralNumber() && json.canConvertToInt()),

	LONG("long", "0", (json) -> json.isIntegralNumber() && json.canConvertToLong()),

	DOUBLE("double", "0", (json) -> json.isNumber() && json.doubleValueOpt().stream().anyMatch(Double::isFinite)),

	BOOLEAN("boolean", "false", JsonNode::isBoolean),

	STRING("String", "\"\"", (json) -> json.isString() && isStorable(json.stringValue())),

	INT_ARRAY("int[]", "new int[0]", listOf(INT)),

	STRING_ARRAY("String[]", "new String[0]", listOf(STRING)),

	INT_TABLE("int[][]", "new int[0][]", listOf(INT_ARRAY)),

	INT_LIST("List<Integer>", "List.of()", listOf(INT)),

	STRING_LIST("List<String>", "List.of()", listOf(STRING));

	private final String javaName;

	private final String emptyValue;

	private final Predicate<JsonNode> check;

	ValueType(String javaName, String emptyValue, Predicate<JsonNode> check) {
		this.javaName = javaName;
		this.emptyValue = emptyValue;
		this.check = check;
	}

	private static Predicate<JsonNode> listOf(ValueType element) {
		return (json) -> json.isArray() && json.valueStream().allMatch(element::accepts);
	}

	/** PostgreSQL cannot store NUL characters or halves of an emoji. */
	private static boolean isStorable(String text) {
		return text.codePoints().noneMatch((sign) -> sign == 0 || Character.getType(sign) == Character.SURROGATE);
	}

	public static Optional<ValueType> find(String javaName) {
		return Arrays.stream(values()).filter((type) -> type.javaName.equals(javaName)).findFirst();
	}

	public static String allNames() {
		return Arrays.stream(values()).map(ValueType::getJavaName).collect(Collectors.joining(", "));
	}

	public boolean accepts(JsonNode json) {
		return this.check.test(json);
	}

	public String getJavaName() {
		return this.javaName;
	}

	/** Java code for a value to start with, so that unfinished solutions compile. */
	public String getEmptyValue() {
		return this.emptyValue;
	}

}
