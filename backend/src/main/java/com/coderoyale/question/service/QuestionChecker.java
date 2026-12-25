package com.coderoyale.question.service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import javax.lang.model.SourceVersion;

import com.coderoyale.common.web.ApiException;
import com.coderoyale.question.domain.ValueType;
import com.coderoyale.question.service.QuestionDraft.ParameterDraft;
import com.coderoyale.question.service.QuestionDraft.TestDraft;

import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Finds mistakes that would only show up in the middle of a battle: names that are not valid
 * Java, or tests that do not fit the method.
 */
@Component
class QuestionChecker {

	/** Players read public tests, so they have to fit on the page. */
	private static final int PUBLIC_TEST_LENGTH = 300;

	private final JsonMapper json;

	QuestionChecker(JsonMapper json) {
		this.json = json;
	}

	void check(QuestionDraft draft) {
		Map<String, String> errors = new TreeMap<>();
		checkMethod(draft, errors);
		checkTests(draft, errors);
		if (!errors.isEmpty()) {
			throw ApiException.forFields(errors);
		}
	}

	private void checkMethod(QuestionDraft draft, Map<String, String> errors) {
		checkName(draft.methodName(), "methodName", errors);
		checkType(draft.returnType(), "returnType", errors);
		Set<String> names = new HashSet<>();
		for (int i = 0; i < draft.parameters().size(); i++) {
			ParameterDraft parameter = draft.parameters().get(i);
			String field = "parameters[" + i + "]";
			checkName(parameter.name(), field + ".name", errors);
			checkType(parameter.type(), field + ".type", errors);
			if (!names.add(parameter.name())) {
				errors.putIfAbsent(field + ".name", "Two parameters have this name");
			}
		}
	}

	private void checkName(String name, String field, Map<String, String> errors) {
		if (!name.matches("[a-z][A-Za-z0-9]{0,39}") || SourceVersion.isKeyword(name)) {
			errors.put(field, "Use a Java name that starts with a small letter");
		}
	}

	private void checkType(String type, String field, Map<String, String> errors) {
		if (ValueType.find(type).isEmpty()) {
			errors.put(field, "Use one of these types: " + ValueType.allNames());
		}
	}

	private void checkTests(QuestionDraft draft, Map<String, String> errors) {
		long hidden = draft.tests().stream().filter(TestDraft::hidden).count();
		if (hidden == 0 || hidden == draft.tests().size()) {
			errors.put("tests", "Use at least one public and one hidden test");
		}
		for (int i = 0; i < draft.tests().size(); i++) {
			TestDraft test = draft.tests().get(i);
			String field = "tests[" + i + "]";
			checkArguments(draft.parameters(), test, field + ".arguments", errors);
			checkExpected(draft.returnType(), test, field + ".expected", errors);
		}
	}

	private void checkArguments(List<ParameterDraft> parameters, TestDraft test, String field,
			Map<String, String> errors) {
		JsonNode values = parse(test.arguments()).orElse(null);
		if (values == null || !values.isArray()) {
			errors.put(field, "Write a JSON list, like [[2, 7], 9]");
			return;
		}
		if (values.size() != parameters.size()) {
			errors.put(field, "The method has " + parameters.size() + " parameters, but the list has " + values.size()
					+ " values");
			return;
		}
		for (int i = 0; i < parameters.size(); i++) {
			ParameterDraft parameter = parameters.get(i);
			if (!fits(values.get(i), parameter.type())) {
				errors.put(field, "The value for " + parameter.name() + " is not a valid " + parameter.type());
				return;
			}
		}
		checkLength(test, test.arguments(), field, errors);
	}

	private void checkExpected(String returnType, TestDraft test, String field, Map<String, String> errors) {
		Optional<JsonNode> value = parse(test.expected());
		if (value.isEmpty() || !fits(value.get(), returnType)) {
			errors.put(field, "Write a valid " + returnType + " as JSON");
			return;
		}
		checkLength(test, test.expected(), field, errors);
	}

	private void checkLength(TestDraft test, String value, String field, Map<String, String> errors) {
		if (!test.hidden() && value.length() > PUBLIC_TEST_LENGTH) {
			errors.put(field, "Players read this test. Use at most " + PUBLIC_TEST_LENGTH + " characters, or hide it");
		}
	}

	/** A wrong type is reported at its own field already. */
	private boolean fits(JsonNode value, String type) {
		return ValueType.find(type).map((known) -> known.accepts(value)).orElse(true);
	}

	private Optional<JsonNode> parse(String text) {
		try {
			return Optional.of(this.json.readTree(text)).filter((node) -> !node.isMissingNode());
		}
		catch (JacksonException ex) {
			return Optional.empty();
		}
	}

}
