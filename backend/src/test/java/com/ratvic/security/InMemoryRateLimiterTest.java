package com.ratvic.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryRateLimiterTest {

    @Test
    void blocksCallsBeyondTheLimitWithinTheWindow() {
        RateLimiter limiter = new InMemoryRateLimiter();
        Duration window = Duration.ofMinutes(1);

        assertThat(limiter.tryAcquire("user-1", 3, window)).isTrue();
        assertThat(limiter.tryAcquire("user-1", 3, window)).isTrue();
        assertThat(limiter.tryAcquire("user-1", 3, window)).isTrue();
        assertThat(limiter.tryAcquire("user-1", 3, window)).isFalse();
        assertThat(limiter.tryAcquire("user-2", 3, window)).isTrue();
    }
}
