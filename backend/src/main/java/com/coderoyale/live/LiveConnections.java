package com.coderoyale.live;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;

/**
 * Knows all live connections. A connection must not live longer than the access token it was
 * opened with. The website then connects again with a new one, and the player notices nothing.
 */
@Component
class LiveConnections {

	private static final Logger logger = LoggerFactory.getLogger(LiveConnections.class);

	private static final Duration TIME_TO_SIGN_IN = Duration.ofSeconds(10);

	/** For several tabs, and for lost connections that the server has not noticed yet. */
	private static final int PER_PLAYER = 10;

	/** The website renews its token when it sees this. */
	static final CloseStatus SIGN_IN_AGAIN = new CloseStatus(4001, "Sign in again");

	static final CloseStatus NOT_ALLOWED = new CloseStatus(4003, "Not allowed");

	private final Map<String, Connection> connections = new ConcurrentHashMap<>();

	private final Clock clock;

	LiveConnections(Clock clock) {
		this.clock = clock;
	}

	/** Lets us see when connections open and close. */
	WebSocketHandler watch(WebSocketHandler handler) {
		return new WebSocketHandlerDecorator(handler) {

			@Override
			public void afterConnectionEstablished(WebSocketSession session) throws Exception {
				LiveConnections.this.connections.put(session.getId(), new Connection(session, null,
						LiveConnections.this.clock.instant().plus(TIME_TO_SIGN_IN)));
				super.afterConnectionEstablished(session);
			}

			@Override
			public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
				LiveConnections.this.connections.remove(session.getId());
				super.afterConnectionClosed(session, status);
			}

		};
	}

	/** Returns false if the player has too many connections already. */
	synchronized boolean signIn(String sessionId, String userId, Instant until) {
		long others = this.connections.values().stream().filter((other) -> userId.equals(other.userId())).count();
		if (others >= PER_PLAYER) {
			return false;
		}
		this.connections.computeIfPresent(sessionId,
				(id, connection) -> new Connection(connection.session(), userId, until));
		return true;
	}

	void close(String sessionId, CloseStatus reason) {
		Connection connection = this.connections.get(sessionId);
		if (connection != null) {
			close(connection, reason);
		}
	}

	boolean isConnected(String userId) {
		return this.connections.values().stream().anyMatch((connection) -> userId.equals(connection.userId()));
	}

	int count() {
		return this.connections.size();
	}

	@Scheduled(fixedDelayString = "${code-royale.live.check-every}",
			initialDelayString = "${code-royale.live.check-every}")
	void closeOverdue() {
		Instant now = this.clock.instant();
		this.connections.values()
			.stream()
			.filter((connection) -> !now.isBefore(connection.until()))
			.forEach((connection) -> close(connection, SIGN_IN_AGAIN));
	}

	private static void close(Connection connection, CloseStatus reason) {
		try {
			connection.session().close(reason);
		}
		catch (IOException ex) {
			logger.debug("The connection was closed already", ex);
		}
	}

	/** @param userId empty before the sign-in */
	private record Connection(WebSocketSession session, String userId, Instant until) {
	}

}
