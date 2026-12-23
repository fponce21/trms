package com.francisco.trms.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import software.amazon.awssdk.core.exception.SdkClientException;

class SecretsManagerEnvironmentPostProcessorTest {

    @Test
    void applySecret_addsUsernameAndPasswordFirst() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.datasource.password", "old-value-from-file");

        SecretsManagerEnvironmentPostProcessor.applySecret(env,
                "{\"username\":\"app_user\",\"password\":\"from-secret\"}");

        assertEquals("app_user", env.getProperty("spring.datasource.username"));
        // The secret wins over anything else, because it is added first.
        assertEquals("from-secret", env.getProperty("spring.datasource.password"));
    }

    @Test
    void applySecret_missingKey_failsWithoutLeakingSecret() {
        MockEnvironment env = new MockEnvironment();

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> SecretsManagerEnvironmentPostProcessor.applySecret(env, "{\"username\":\"only-user\"}"));

        assertFalse(e.getMessage().contains("only-user"));
    }

    @Test
    void fetchWithRetry_succeedsOnThirdTry() {
        AtomicInteger calls = new AtomicInteger();

        String result = SecretsManagerEnvironmentPostProcessor.fetchWithRetry(() -> {
            if (calls.incrementAndGet() < 3) {
                throw SdkClientException.create("network blip");
            }
            return "{}";
        }, 3, 1);

        assertEquals("{}", result);
        assertEquals(3, calls.get());
    }

    @Test
    void fetchWithRetry_givesUpAfterMaxAttempts() {
        AtomicInteger calls = new AtomicInteger();

        assertThrows(IllegalStateException.class,
                () -> SecretsManagerEnvironmentPostProcessor.fetchWithRetry(() -> {
                    calls.incrementAndGet();
                    throw SdkClientException.create("still down");
                }, 3, 1));

        assertEquals(3, calls.get());
    }
}
