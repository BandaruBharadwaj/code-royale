package com.coderoyale.question.domain;

import java.util.List;

/** The method a player has to write, for example {@code int add(int a, int b)}. */
public record MethodSignature(String name, String returnType, List<Parameter> parameters) {

	public record Parameter(String name, String type) {
	}

}
