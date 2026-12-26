package com.coderoyale.live;

import java.security.Principal;
import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;

/**
 * Checks everything that browsers send over a live connection. The first message must contain
 * the access token. Afterwards a player can only listen to their own news. Our website never does
 * anything else, so everything else closes the connection.
 */
@Component
class LiveAccess implements ChannelInterceptor {

	private static final String BEARER = "Bearer ";

	/** Spring gives every player a separate channel behind each of these names. */
	private static final Set<String> CHANNELS = Set.of("/user" + LiveMessages.BATTLES,
			"/user" + LiveMessages.NOTIFICATIONS);

	private final JwtDecoder decoder;

	private final LiveConnections connections;

	LiveAccess(JwtDecoder decoder, LiveConnections connections) {
		this.decoder = decoder;
		this.connections = connections;
	}

	@Override
	public Message<?> preSend(Message<?> message, MessageChannel channel) {
		StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
		if (accessor == null || accessor.getCommand() == null) {
			// A heartbeat
			return message;
		}
		CloseStatus refusal = switch (accessor.getCommand()) {
			case CONNECT, STOMP -> signIn(accessor);
			case SUBSCRIBE -> mayListen(accessor) ? null : LiveConnections.NOT_ALLOWED;
			case UNSUBSCRIBE, DISCONNECT -> null;
			default -> LiveConnections.NOT_ALLOWED;
		};
		if (refusal != null) {
			this.connections.close(accessor.getSessionId(), refusal);
			// Spring then forgets the message
			return null;
		}
		return message;
	}

	private static boolean mayListen(StompHeaderAccessor accessor) {
		return accessor.getUser() != null && CHANNELS.contains(accessor.getDestination());
	}

	/** Returns why the player cannot come in, or null. */
	private CloseStatus signIn(StompHeaderAccessor accessor) {
		String header = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.startsWith(BEARER)) {
			return LiveConnections.SIGN_IN_AGAIN;
		}
		try {
			Jwt token = this.decoder.decode(header.substring(BEARER.length()));
			accessor.setUser(new Player(token.getSubject()));
			boolean welcome = this.connections.signIn(accessor.getSessionId(), token.getSubject(),
					token.getExpiresAt());
			return welcome ? null : LiveConnections.NOT_ALLOWED;
		}
		catch (JwtException ex) {
			return LiveConnections.SIGN_IN_AGAIN;
		}
	}

	/** The name is the user's id, as in the token. */
	private record Player(String name) implements Principal {

		@Override
		public String getName() {
			return this.name;
		}

	}

}
