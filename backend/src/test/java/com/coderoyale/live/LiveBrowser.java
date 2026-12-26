package com.coderoyale.live;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;

import org.awaitility.Awaitility;

/** A live connection that can send anything, also what our website never would. */
final class LiveBrowser implements WebSocket.Listener, AutoCloseable {

	static final String BATTLES = "/user/queue/battles";

	static final String NOTIFICATIONS = "/user/queue/notifications";

	private final List<String> frames = new CopyOnWriteArrayList<>();

	private final StringBuilder unfinished = new StringBuilder();

	private final HttpClient client = HttpClient.newHttpClient();

	private final WebSocket socket;

	private volatile Integer closeCode;

	LiveBrowser(int port, String... headers) {
		var builder = this.client.newWebSocketBuilder().subprotocols("v12.stomp");
		for (int i = 0; i < headers.length; i += 2) {
			builder.header(headers[i], headers[i + 1]);
		}
		this.socket = builder.buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws"), this).join();
	}

	/** Opens a connection, signs in and listens to a channel. */
	static LiveBrowser listening(int port, String accessToken, String channel) {
		LiveBrowser browser = new LiveBrowser(port);
		browser.signIn(accessToken);
		browser.waitForFrame("CONNECTED");
		browser.subscribe(channel);
		return browser;
	}

	void signIn(String accessToken) {
		send("CONNECT", Map.of("accept-version", "1.2", "Authorization", "Bearer " + accessToken), "");
	}

	void subscribe(String channel) {
		send("SUBSCRIBE", Map.of("id", "sub" + channel, "destination", channel), "");
	}

	void send(String command, Map<String, String> headers, String body) {
		StringBuilder frame = new StringBuilder(command).append('\n');
		headers.forEach((name, value) -> frame.append(name).append(':').append(value).append('\n'));
		sendPiece(frame.append('\n').append(body).append('\0'));
	}

	void sendPiece(CharSequence text) {
		this.socket.sendText(text, true).join();
	}

	String waitForFrame(String command) {
		return Awaitility.await()
			.atMost(5, TimeUnit.SECONDS)
			.until(() -> this.frames.stream().filter((frame) -> frame.startsWith(command + "\n")).findFirst(),
					(frame) -> frame.isPresent())
			.orElseThrow();
	}

	/** The battles that have arrived, in this order. */
	List<Map<String, Object>> battles() {
		return messages(BATTLES);
	}

	/** Everything that has arrived on this channel, in this order. */
	List<Map<String, Object>> messages(String channel) {
		return this.frames.stream()
			.filter((frame) -> frame.startsWith("MESSAGE\n") && frame.contains("\ndestination:" + channel + "\n"))
			.map((frame) -> JsonPath.<Map<String, Object>>read(frame.substring(frame.indexOf("\n\n") + 2), "$"))
			.toList();
	}

	List<String> frames() {
		return this.frames;
	}

	/** Empty while the connection is open. */
	Integer closeCode() {
		return this.closeCode;
	}

	@Override
	public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
		this.unfinished.append(data);
		int end;
		while ((end = this.unfinished.indexOf("\0")) >= 0) {
			this.frames.add(this.unfinished.substring(0, end).stripLeading());
			this.unfinished.delete(0, end + 1);
		}
		socket.request(1);
		return null;
	}

	@Override
	public CompletionStage<?> onClose(WebSocket socket, int statusCode, String reason) {
		this.closeCode = statusCode;
		return null;
	}

	@Override
	public void onError(WebSocket socket, Throwable error) {
		this.closeCode = -1;
	}

	@Override
	public void close() {
		this.socket.abort();
		this.client.shutdownNow();
	}

}
