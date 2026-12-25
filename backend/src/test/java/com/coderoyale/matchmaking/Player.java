package com.coderoyale.matchmaking;

import java.util.List;
import java.util.Map;

import com.coderoyale.Browser;
import com.jayway.jsonpath.JsonPath;

import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** A player who looks for battles through the public API. */
class Player extends Browser {

	private static final String QUEUE = "/api/v1/matchmaking/queue";

	private static final String BATTLES = "/api/v1/battles/";

	Player(MockMvcTester mvc, String username) {
		super(mvc);
		register(username);
	}

	/** Opens a lobby and returns the battle. */
	Map<String, Object> challenge(String difficulty) {
		return json(tryToChallenge(difficulty));
	}

	MvcTestResult tryToChallenge(String difficulty) {
		return post(BATTLES + "challenges", Map.of("difficulty", difficulty));
	}

	MvcTestResult look(Object inviteCode) {
		return get(BATTLES + "challenges/" + inviteCode);
	}

	MvcTestResult join(Object inviteCode) {
		return post(BATTLES + "challenges/" + inviteCode + "/join", null);
	}

	MvcTestResult battle(Object id) {
		return get(BATTLES + id);
	}

	MvcTestResult current() {
		return get(BATTLES + "current");
	}

	MvcTestResult ready(Object id) {
		return post(BATTLES + id + "/ready", null);
	}

	MvcTestResult leave(Object id) {
		return post(BATTLES + id + "/leave", null);
	}

	MvcTestResult tryToSearch(String difficulty) {
		return post(QUEUE, Map.of("difficulty", difficulty));
	}

	/** Starts to look for a random opponent. */
	Map<String, Object> search(String difficulty) {
		return json(tryToSearch(difficulty));
	}

	/** Asks how the search is going, as the page does all the time. */
	Map<String, Object> ask() {
		return json(get(QUEUE));
	}

	MvcTestResult stop() {
		return send(HttpMethod.DELETE, QUEUE, null);
	}

	static Map<String, Object> json(MvcTestResult result) {
		if (result.getResponse().getStatus() >= 300) {
			throw new AssertionError(result.getResponse().getStatus() + " " + text(result));
		}
		return JsonPath.read(text(result), "$");
	}

	/** Reads for example "opponent.state". */
	static Object read(Map<String, Object> json, String path) {
		Object value = json;
		for (String key : List.of(path.split("\\."))) {
			value = (value instanceof Map<?, ?> map) ? map.get(key) : null;
		}
		return value;
	}

}
