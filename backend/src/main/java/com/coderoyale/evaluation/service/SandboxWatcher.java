package com.coderoyale.evaluation.service;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Waits for the sandbox, which needs up to a minute longer to start than this server. */
@Component
class SandboxWatcher {

	private static final Logger logger = LoggerFactory.getLogger(SandboxWatcher.class);

	private static final Duration ASK_AGAIN_AFTER = Duration.ofSeconds(2);

	private static final int WARN_AFTER_ATTEMPTS = 45;

	private final CodeExecutor executor;

	private final ApplicationEventPublisher events;

	SandboxWatcher(CodeExecutor executor, ApplicationEventPublisher events) {
		this.executor = executor;
		this.events = events;
	}

	@EventListener(ApplicationReadyEvent.class)
	void start() {
		// Virtual threads never keep a stopping server alive
		Thread.ofVirtual().name("sandbox-watcher").start(this::waitForSandbox);
	}

	private void waitForSandbox() {
		for (int attempt = 1; !this.executor.isReady(); attempt++) {
			if (attempt == WARN_AFTER_ATTEMPTS) {
				logger.warn("The sandbox does not answer, so nobody can run code. Is Judge0 running?");
			}
			try {
				Thread.sleep(ASK_AGAIN_AFTER);
			}
			catch (InterruptedException ex) {
				return;
			}
		}
		logger.info("The sandbox is ready");
		this.events.publishEvent(new SandboxReadyEvent());
	}

}
