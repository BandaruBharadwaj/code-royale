package com.coderoyale;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** A player who looks for battles through the public API. */
public class Player extends Browser {

	private static final String QUEUE = "/api/v1/matchmaking/queue";

	private static final String BATTLES = "/api/v1/battles/";

	public Player(MockMvcTester mvc, String username) {
		super(mvc);
		register(username);
	}

	/** Opens a lobby and returns the battle. */
	public Map<String, Object> challenge(String difficulty) {
		return json(tryToChallenge(difficulty));
	}

	public MvcTestResult tryToChallenge(String difficulty) {
		return post(BATTLES + "challenges", Map.of("difficulty", difficulty));
	}

	public MvcTestResult look(Object inviteCode) {
		return get(BATTLES + "challenges/" + inviteCode);
	}

	public MvcTestResult join(Object inviteCode) {
		return post(BATTLES + "challenges/" + inviteCode + "/join", null);
	}

	public MvcTestResult battle(Object id) {
		return get(BATTLES + id);
	}

	public MvcTestResult current() {
		return get(BATTLES + "current");
	}

	public MvcTestResult ready(Object id) {
		return post(BATTLES + id + "/ready", null);
	}

	public MvcTestResult leave(Object id) {
		return post(BATTLES + id + "/leave", null);
	}

	public MvcTestResult run(Object id, String code) {
		return post(BATTLES + id + "/run", Map.of("sourceCode", code));
	}

	public MvcTestResult submit(Object id, String code) {
		return submit(id, code, UUID.randomUUID());
	}

	public MvcTestResult submit(Object id, String code, UUID click) {
		return post(BATTLES + id + "/submissions", Map.of("sourceCode", code), click.toString());
	}

	public MvcTestResult surrender(Object id) {
		return post(BATTLES + id + "/surrender", null);
	}

	public MvcTestResult rematch(Object id) {
		return post(BATTLES + id + "/rematch", null);
	}

	/** Starts a battle against the computer. */
	public MvcTestResult playComputer(String difficulty) {
		return post(BATTLES + "computer", Map.of("difficulty", difficulty));
	}

	public MvcTestResult replay(Object id) {
		return get(BATTLES + id + "/replay");
	}

	/** The last battles, the newest first. */
	public List<Map<String, Object>> lastBattles() {
		return JsonPath.read(text(get("/api/v1/battles")), "$");
	}

	public MvcTestResult tryToSearch(String difficulty) {
		return post(QUEUE, Map.of("difficulty", difficulty));
	}

	/** Starts to look for a random opponent. */
	public Map<String, Object> search(String difficulty) {
		return json(tryToSearch(difficulty));
	}

	/** Asks how the search is going, as the page does all the time. */
	public Map<String, Object> ask() {
		return json(get(QUEUE));
	}

	public MvcTestResult stop() {
		return send(HttpMethod.DELETE, QUEUE, null);
	}

	public static Map<String, Object> json(MvcTestResult result) {
		if (result.getResponse().getStatus() >= 300) {
			throw new AssertionError(result.getResponse().getStatus() + " " + text(result));
		}
		return JsonPath.read(text(result), "$");
	}

	/** Reads for example "opponent.state". */
	public static Object read(Map<String, Object> json, String path) {
		Object value = json;
		for (String key : List.of(path.split("\\."))) {
			value = (value instanceof Map<?, ?> map) ? map.get(key) : null;
		}
		return value;
	}

}
