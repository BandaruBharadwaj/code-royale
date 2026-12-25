package com.coderoyale;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.Cookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.json.JsonMapper;

/** Behaves like one browser: it keeps the sign-in cookie and the access token. */
public class Browser {

	public static final String PASSWORD = "correct horse battery";

	private final MockMvcTester mvc;

	/** Every browser has its own address, so tests do not use up each other's attempts. */
	private final String address = UUID.randomUUID().toString();

	private Cookie cookie;

	private String accessToken;

	public Browser(MockMvcTester mvc) {
		this.mvc = mvc;
	}

	public MvcTestResult register(String username) {
		return signIn("/api/v1/auth/register",
				Map.of("email", username.toLowerCase() + "@example.com", "username", username, "password", PASSWORD));
	}

	public MvcTestResult login(String email, String password) {
		return signIn("/api/v1/auth/login", Map.of("email", email, "password", password));
	}

	public MvcTestResult signIn(String path, Object body) {
		MvcTestResult result = send(HttpMethod.POST, path, body);
		rememberSession(result);
		return result;
	}

	public MvcTestResult refresh() {
		MvcTestResult result = send(HttpMethod.POST, "/api/v1/auth/refresh", null);
		rememberSession(result);
		return result;
	}

	public MvcTestResult logout() {
		return send(HttpMethod.POST, "/api/v1/auth/logout", null);
	}

	public MvcTestResult get(String path) {
		return send(HttpMethod.GET, path, null);
	}

	public MvcTestResult post(String path, Object body) {
		return send(HttpMethod.POST, path, body);
	}

	public MvcTestResult post(String path, Object body, String idempotencyKey) {
		return send(HttpMethod.POST, path, body, Map.of("Idempotency-Key", idempotencyKey));
	}

	public MvcTestResult send(HttpMethod method, String path, Object body) {
		return send(method, path, body, Map.of());
	}

	private MvcTestResult send(HttpMethod method, String path, Object body, Map<String, String> headers) {
		var request = this.mvc.method(method).uri(path).remoteAddress(this.address);
		headers.forEach(request::header);
		if (this.cookie != null) {
			request.cookie(this.cookie);
		}
		if (this.accessToken != null && !path.startsWith("/api/v1/auth/")) {
			request.header(HttpHeaders.AUTHORIZATION, "Bearer " + this.accessToken);
		}
		if (body != null) {
			String json = (body instanceof String text) ? text : JsonMapper.shared().writeValueAsString(body);
			request.contentType(MediaType.APPLICATION_JSON).content(json);
		}
		return request.exchange();
	}

	private void rememberSession(MvcTestResult result) {
		if (result.getResponse().getStatus() < 300) {
			this.accessToken = JsonPath.read(text(result), "$.accessToken");
			Cookie received = result.getResponse().getCookie("refresh_token");
			if (received != null) {
				this.cookie = received;
			}
		}
	}

	public static String text(MvcTestResult result) {
		return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
	}

	public String getAccessToken() {
		return this.accessToken;
	}

	public void setAccessToken(String accessToken) {
		this.accessToken = accessToken;
	}

	public String getRefreshToken() {
		return this.cookie.getValue();
	}

}
