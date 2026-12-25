package com.coderoyale.question.domain;

import java.util.List;
import java.util.stream.Collectors;

/** The method a player has to write, for example {@code int add(int a, int b)}. */
public record MethodSignature(String name, String returnType, List<Parameter> parameters) {

	public record Parameter(String name, String type) {
	}

	/** What the editor shows at the beginning. It compiles, but it does not solve anything. */
	public String toStarterCode() {
		String parameterList = this.parameters.stream()
			.map((parameter) -> parameter.type() + " " + parameter.name())
			.collect(Collectors.joining(", "));
		String emptyValue = ValueType.find(this.returnType).orElseThrow().getEmptyValue();
		return """
				import java.util.*;

				class Solution {

				    %s %s(%s) {
				        // Write your solution here
				        return %s;
				    }
				}
				""".formatted(this.returnType, this.name, parameterList, emptyValue);
	}

}
