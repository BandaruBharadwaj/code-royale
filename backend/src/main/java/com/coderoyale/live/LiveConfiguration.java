package com.coderoyale.live;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/**
 * Live connections (WebSocket). They only carry news from the server to the browser. Whatever a
 * player does goes through the normal API, where all rules are checked.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSocketMessageBroker
class LiveConfiguration implements WebSocketMessageBrokerConfigurer {

	/** Browsers only send their token and short subscriptions. */
	private static final int MAX_MESSAGE_BYTES = 8 * 1024;

	/** Both sides show this often that they are still there, so a dead connection is noticed. */
	private static final long[] HEARTBEAT_MILLIS = { 10_000, 10_000 };

	private final LiveAccess access;

	private final LiveConnections connections;

	LiveConfiguration(LiveAccess access, LiveConnections connections) {
		this.access = access;
		this.connections = connections;
	}

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		// Only pages from our own address may connect. That is Spring's normal setting.
		registry.addEndpoint("/ws");
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registry) {
		registry.enableSimpleBroker("/queue").setHeartbeatValue(HEARTBEAT_MILLIS).setTaskScheduler(heartbeats());
	}

	@Override
	public void configureClientInboundChannel(ChannelRegistration registration) {
		registration.interceptors(this.access);
	}

	@Override
	public void configureWebSocketTransport(WebSocketTransportRegistration registry) {
		registry.setMessageSizeLimit(MAX_MESSAGE_BYTES);
		registry.addDecoratorFactory(this.connections::watch);
	}

	private static TaskScheduler heartbeats() {
		var scheduler = new ThreadPoolTaskScheduler();
		scheduler.setThreadNamePrefix("heartbeat-");
		scheduler.setDaemon(true);
		scheduler.initialize();
		return scheduler;
	}

}
