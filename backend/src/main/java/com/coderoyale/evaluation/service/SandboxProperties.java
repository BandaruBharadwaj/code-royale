package com.coderoyale.evaluation.service;

import java.net.URI;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The "code-royale.sandbox" part of application.yaml.
 *
 * @param language the number of our language in infra/judge0/java21.rb
 * @param workers how many programs run at the same time, the same number as COUNT in
 * infra/judge0/compose.yaml
 */
@Validated
@ConfigurationProperties("code-royale.sandbox")
record SandboxProperties(@NotNull URI url, @NotNull String token, int language, @Min(1) @Max(32) int workers) {

	@Override
	public String toString() {
		return "SandboxProperties";
	}

}
