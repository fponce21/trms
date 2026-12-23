package com.francisco.trms.config;

import java.net.URI;
import java.util.Map;
import java.util.function.Supplier;

import org.apache.commons.logging.Log;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClientBuilder;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueRequest;
import tools.jackson.databind.json.JsonMapper;

/**
 * Loads the database username and password from AWS Secrets Manager at startup.
 *
 * Runs after Spring reads application.properties and env vars, but BEFORE beans are
 * created, so the DataSource already sees the credentials. Registered in
 * META-INF/spring.factories.
 *
 * Same code locally and in prod; only config changes:
 * - locally: trms.secrets.endpoint points at the fake AWS (Moto)
 * - in AWS:  endpoint is empty, so the SDK uses the real Secrets Manager, and the
 *            credentials come from the pod's IAM role (default credential chain)
 */
public class SecretsManagerEnvironmentPostProcessor implements EnvironmentPostProcessor {

    static final String PROPERTY_SOURCE_NAME = "awsSecretsManager";
    static final int MAX_ATTEMPTS = 3;
    private static final long FIRST_BACKOFF_MILLIS = 1000;

    private final Log log;

    // Spring Boot passes a "deferred" logger: logging isn't set up yet this early,
    // so messages are held and printed once it is.
    public SecretsManagerEnvironmentPostProcessor(DeferredLogFactory logFactory) {
        this.log = logFactory.getLog(SecretsManagerEnvironmentPostProcessor.class);
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication application) {
        // Escape hatch for tests or tools that must start without AWS.
        if (!env.getProperty("trms.secrets.enabled", Boolean.class, true)) {
            log.info("Secrets Manager loading is disabled (trms.secrets.enabled=false)");
            return;
        }

        // 1. Read our settings. Required ones fail fast if missing.
        String secretId = env.getRequiredProperty("trms.secrets.db-secret-id");
        String region = env.getRequiredProperty("trms.secrets.region");
        String endpoint = env.getProperty("trms.secrets.endpoint");

        // 2. Build the client, then fetch the secret with retries.
        try (SecretsManagerClient client = buildClient(region, endpoint)) {
            String secretJson = fetchWithRetry(
                    () -> client.getSecretValue(
                            GetSecretValueRequest.builder().secretId(secretId).build()).secretString(),
                    MAX_ATTEMPTS, FIRST_BACKOFF_MILLIS);

            // 3. Parse the JSON and hand the values to Spring.
            applySecret(env, secretJson);
            log.info("Loaded database credentials from Secrets Manager secret '" + secretId + "'");
        }
    }

    static SecretsManagerClient buildClient(String region, String endpoint) {
        SecretsManagerClientBuilder builder = SecretsManagerClient.builder()
                .region(Region.of(region));
        if (endpoint != null && !endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint));
        }
        return builder.build();
    }

    /**
     * Calls fetch up to maxAttempts times, waiting longer after each failure
     * (exponential backoff: 1s, 2s, ...). If every attempt fails, the app refuses to start.
     */
    static String fetchWithRetry(Supplier<String> fetch, int maxAttempts, long firstBackoffMillis) {
        long backoff = firstBackoffMillis;
        for (int attempt = 1; ; attempt++) {
            try {
                return fetch.get();
            } catch (SdkException e) {
                if (attempt >= maxAttempts) {
                    throw new IllegalStateException(
                            "Could not load secret from AWS Secrets Manager after " + maxAttempts + " attempts", e);
                }
                sleep(backoff);
                backoff *= 2;
            }
        }
    }

    /** Puts username/password from the secret JSON in front of every other property source. */
    @SuppressWarnings("unchecked")
    static void applySecret(ConfigurableEnvironment env, String secretJson) {
        Map<String, Object> secret = JsonMapper.builder().build().readValue(secretJson, Map.class);
        Object username = secret.get("username");
        Object password = secret.get("password");
        if (username == null || password == null) {
            // Never include the secret itself in the message.
            throw new IllegalStateException("DB secret must contain 'username' and 'password' keys");
        }
        env.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, Map.of(
                "spring.datasource.username", username,
                "spring.datasource.password", password)));
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to retry Secrets Manager", e);
        }
    }
}
