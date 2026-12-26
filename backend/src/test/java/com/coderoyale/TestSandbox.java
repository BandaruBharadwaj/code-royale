package com.coderoyale;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

import com.coderoyale.evaluation.service.SandboxUnavailableException;

import org.springframework.context.annotation.Primary;

/** A sandbox for our own code that tests can stop or break. */
@Primary
public class TestSandbox extends LocalSandbox {

	private final List<Program> programs = new CopyOnWriteArrayList<>();

	private volatile boolean broken;

	private volatile String deadly;

	private volatile CountDownLatch gate = new CountDownLatch(0);

	@Override
	public Execution execute(Program program) {
		this.programs.add(program);
		try {
			this.gate.await();
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new SandboxUnavailableException("stopped", ex);
		}
		if (this.broken || (this.deadly != null && program.source().contains(this.deadly))) {
			throw new SandboxUnavailableException("broken", null);
		}
		return super.execute(program);
	}

	/** Every program that arrived since the last reset. */
	public List<Program> getPrograms() {
		return this.programs;
	}

	public void setBroken(boolean broken) {
		this.broken = broken;
	}

	/** Programs with this text break their own sandbox. Others are not affected. */
	public void setDeadly(String deadly) {
		this.deadly = deadly;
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
		this.deadly = null;
		this.programs.clear();
	}

}
