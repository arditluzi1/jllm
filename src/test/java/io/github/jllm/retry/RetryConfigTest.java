package io.github.jllm.retry;

import io.github.jllm.config.RetryConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.*;

class RetryConfigTest {

    @Test
    void defaultConfig_hasReasonableDefaults() {
        RetryConfig config = RetryConfig.DEFAULT;

        assertThat(config.getMaxRetries()).isEqualTo(3);
        assertThat(config.getInitialDelay()).isEqualTo(Duration.ofMillis(500));
        assertThat(config.getMaxDelay()).isEqualTo(Duration.ofSeconds(30));
        assertThat(config.getMultiplier()).isEqualTo(2.0);
    }

    @Test
    void noRetryConfig_hasZeroRetries() {
        RetryConfig config = RetryConfig.NONE;

        assertThat(config.getMaxRetries()).isZero();
    }

    @Test
    void builder_createsCustomConfig() {
        RetryConfig config = RetryConfig.builder()
            .maxRetries(5)
            .initialDelay(Duration.ofSeconds(1))
            .maxDelay(Duration.ofMinutes(1))
            .multiplier(3.0)
            .build();

        assertThat(config.getMaxRetries()).isEqualTo(5);
        assertThat(config.getInitialDelay()).isEqualTo(Duration.ofSeconds(1));
        assertThat(config.getMaxDelay()).isEqualTo(Duration.ofMinutes(1));
        assertThat(config.getMultiplier()).isEqualTo(3.0);
    }

    @Test
    void getDelayForAttempt_calculatesExponentialBackoff() {
        RetryConfig config = RetryConfig.builder()
            .initialDelay(Duration.ofMillis(100))
            .maxDelay(Duration.ofSeconds(10))
            .multiplier(2.0)
            .build();

        assertThat(config.getDelayForAttempt(0)).isEqualTo(Duration.ofMillis(100));
        assertThat(config.getDelayForAttempt(1)).isEqualTo(Duration.ofMillis(200));
        assertThat(config.getDelayForAttempt(2)).isEqualTo(Duration.ofMillis(400));
        assertThat(config.getDelayForAttempt(3)).isEqualTo(Duration.ofMillis(800));
    }

    @Test
    void getDelayForAttempt_doesNotExceedMaxDelay() {
        RetryConfig config = RetryConfig.builder()
            .initialDelay(Duration.ofSeconds(1))
            .maxDelay(Duration.ofSeconds(5))
            .multiplier(10.0)
            .build();

        assertThat(config.getDelayForAttempt(3)).isEqualTo(Duration.ofSeconds(5));
    }

    @Test
    void constructor_rejectsNegativeRetries() {
        assertThatThrownBy(() -> new RetryConfig(-1, Duration.ZERO, Duration.ZERO, 1.0))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("maxRetries");
    }

    @Test
    void constructor_rejectsMultiplierLessThanOne() {
        assertThatThrownBy(() -> new RetryConfig(3, Duration.ZERO, Duration.ZERO, 0.5))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("multiplier");
    }
}
