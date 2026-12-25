package com.coderoyale.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.nio.file.Path;
import java.util.List;

import com.coderoyale.question.domain.MethodSignature;
import com.coderoyale.question.domain.MethodSignature.Parameter;
import com.coderoyale.question.domain.ValueType;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import tools.jackson.databind.json.JsonMapper;

class ValueTypeTest {

	@TempDir
	private Path folder;

	@ParameterizedTest
	@EnumSource
	void starterCodeCompilesForEveryType(ValueType type) {
		var method = new MethodSignature("solve", type.getJavaName(),
				List.of(new Parameter("value", type.getJavaName())));

		assertThatCode(() -> TrustedCode.compile(this.folder, method.toStarterCode(), "solve"))
			.doesNotThrowAnyException();
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
			INT          | 2147483647                 | true
			INT          | 2147483648                 | false
			INT          | 5.0                        | false
			LONG         | 9223372036854775807        | true
			LONG         | 9223372036854775808        | false
			DOUBLE       | 0.1                        | true
			DOUBLE       | 3                          | true
			DOUBLE       | 1e999                      | false
			BOOLEAN      | false                      | true
			BOOLEAN      | 0                          | false
			STRING       | ""                         | true
			STRING       | "é 🎮"                     | true
			STRING       | "\\u0000"                   | false
			STRING       | "\\ud83c"                   | false
			INT_ARRAY    | []                         | true
			INT_ARRAY    | [1, "2"]                   | false
			INT_ARRAY    | 1                          | false
			STRING_ARRAY | ["a", null]                | false
			INT_TABLE    | [[1], [], [2, 3]]          | true
			INT_TABLE    | [1]                        | false
			INT_LIST     | [1, 2]                     | true
			STRING_LIST  | ["a"]                      | true
			STRING_LIST  | {"0": "a"}                 | false
			""")
	void onlyFittingValuesAreAccepted(ValueType type, String json, boolean accepted) {
		assertThat(type.accepts(JsonMapper.shared().readTree(json))).isEqualTo(accepted);
	}

	@ParameterizedTest
	@EnumSource
	void hugeNumbersAreRefusedByEveryType(ValueType type) {
		assertThat(type.accepts(JsonMapper.shared().readTree("9".repeat(400)))).isFalse();
	}

}
