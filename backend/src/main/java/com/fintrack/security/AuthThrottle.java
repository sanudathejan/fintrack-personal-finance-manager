package com.fintrack.security;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

import com.fintrack.api.ApiFailure;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class AuthThrottle {
	private static final int MAX_CLIENTS = 4096;
	private static final int MAX_ATTEMPTS = 12;
	private final Clock clock;
	private final Map<String, Integer> attempts = new HashMap<>();
	private final Semaphore hashingSlots = new Semaphore(4);
	private long currentMinute = -1;

	public AuthThrottle(Clock clock) {
		this.clock = clock;
	}

	public <T> T execute(String peer, Supplier<T> work) {
		countAttempt(peer);
		if (!hashingSlots.tryAcquire()) {
			throw throttled();
		}
		try {
			return work.get();
		} finally {
			hashingSlots.release();
		}
	}

	private synchronized void countAttempt(String peer) {
		long minute = clock.instant().getEpochSecond() / 60;
		if (minute != currentMinute) {
			attempts.clear();
			currentMinute = minute;
		}
		int count = attempts.getOrDefault(peer, 0);
		if (count >= MAX_ATTEMPTS || (count == 0 && attempts.size() >= MAX_CLIENTS)) {
			throw throttled();
		}
		attempts.put(peer, count + 1);
	}

	private ApiFailure throttled() {
		return new ApiFailure(HttpStatus.TOO_MANY_REQUESTS, "Too many authentication requests. Try again shortly.");
	}
}
