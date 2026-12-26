package com.coderoyale;

import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import com.coderoyale.evaluation.service.SandboxUnavailableException;

import org.springframework.context.annotation.Primary;

/** A sandbox for our own code that tests can stop or break. */
@Primary
public class TestSandbox extends LocalSandbox {

	private final List<Program> programs = new CopyOnWriteArrayList<>();

	private final Map<Program, Execution> known = new ConcurrentHashMap<>();

	private volatile boolean broken;

	private volatile String deadly;

	/** How many programs still work. */
	private final AtomicInteger healthy = new AtomicInteger(Integer.MAX_VALUE);

	private volatile CountDownLatch gate = new CountDownLatch(0);

	private volatile String held;

	/** Times to report, by a text in the program. */
	private final Map<String, Queue<Integer>> times = new ConcurrentHashMap<>();

	@Override
	public Execution execute(Program program) {
		this.programs.add(program);
		try {
			if (this.held == null || program.source().contains(this.held)) {
				this.gate.await();
			}
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new SandboxUnavailableException("stopped", ex);
		}
		if (this.broken || this.healthy.getAndDecrement() <= 0
				|| (this.deadly != null && program.source().contains(this.deadly))) {
			throw new SandboxUnavailableException("broken", null);
		}
		Execution execution = remember(program);
		return this.times.entrySet()
			.stream()
			.filter((entry) -> program.source().contains(entry.getKey()))
			.findFirst()
			.map((entry) -> entry.getValue().poll())
			.map((millis) -> new Execution(execution.outcome(), execution.output(), millis, execution.memoryKb()))
			.orElse(execution);
	}

	/**
	 * Starting Java takes about a second, and most tests send the same few programs. "Too slow" is
	 * not remembered, because it may only have been a busy moment.
	 */
	private Execution remember(Program program) {
		Execution known = this.known.get(program);
		if (known != null) {
			return known;
		}
		Execution execution = super.execute(program);
		if (execution.outcome() != Outcome.TIME_LIMIT && !execution.output().contains("TIME_LIMIT")) {
			this.known.put(program, execution);
		}
		return execution;
	}

	/** Every program that arrived since the last reset. */
	public List<Program> getPrograms() {
		return this.programs;
	}

	public void setBroken(boolean broken) {
		this.broken = broken;
	}

	/** The sandbox breaks after so many programs. */
	public void failAfter(int programs) {
		this.healthy.set(programs);
	}

	/** Programs with this text break their own sandbox. Others are not affected. */
	public void setDeadly(String deadly) {
		this.deadly = deadly;
	}

	/** Programs with this text report these times, one after the other. After that, it is 100 again. */
	public void setTimes(String text, Integer... cpuMillis) {
		this.times.put(text, new ConcurrentLinkedQueue<>(List.of(cpuMillis)));
	}

	/** Only programs with this text have to wait until the test calls open(). */
	public void hold(String text) {
		this.held = text;
		close();
	}

	/** Programs have to wait until the test calls open(). */
	public void close() {
		this.gate = new CountDownLatch(1);
	}

	public void open() {
		this.gate.countDown();
	}

	public void reset() {
		open();
		this.broken = false;
		this.healthy.set(Integer.MAX_VALUE);
		this.deadly = null;
		this.held = null;
		this.times.clear();
		this.programs.clear();
	}

}
