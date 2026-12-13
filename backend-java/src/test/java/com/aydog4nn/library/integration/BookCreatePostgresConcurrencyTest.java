package com.aydog4nn.library.integration;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import org.aopalliance.intercept.MethodInterceptor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;

/** Opt-in: scripts/test_postgres_concurrency.py provisions a disposable PostgreSQL database. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("postgres-concurrency")
@Import(BookCreatePostgresConcurrencyTest.RaceConfiguration.class)
@EnabledIfEnvironmentVariable(named = "LIBRARY_POSTGRES_TEST_URL", matches = "jdbc:postgresql:.*")
class BookCreatePostgresConcurrencyTest {
    private static final Path UPLOADS = temporaryDirectory();
    private static final RaceGate GATE = new RaceGate();
    @Autowired JdbcTemplate jdbc;
    @Autowired Environment environment;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        String url = System.getenv("LIBRARY_POSTGRES_TEST_URL");
        if (url == null || !url.matches("jdbc:postgresql://(localhost|127\\.0\\.0\\.1):[0-9]+/library_concurrency_[a-z0-9_]+")) {
            throw new IllegalArgumentException("Only a disposable local library_concurrency_* database is allowed");
        }
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.datasource.username", () -> System.getenv("LIBRARY_POSTGRES_TEST_USERNAME"));
        properties.add("spring.datasource.password", () -> System.getenv("LIBRARY_POSTGRES_TEST_PASSWORD"));
        properties.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        properties.add("spring.datasource.hikari.maximum-pool-size", () -> 8);
        properties.add("spring.flyway.enabled", () -> true);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("library.upload-directory", UPLOADS::toString);
    }

    @Test
    void overlappingHttpCreatesCommitOnlyOneBookAndCleanUpTheLoser() throws Exception {
        assertThat(jdbc.queryForObject("select count(*) from books", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where success", Long.class)).isPositive();
        try (var executor = Executors.newFixedThreadPool(2);
             var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            // Repeated, deliberately overlapping transactions; this is not a throughput benchmark.
            for (int round = 1; round <= 5; round++) {
                String title = "Eş zamanlı kitap " + round;
                GATE.arm(title);
                byte[] body = multipart(title, round);
                var first = executor.submit(() -> send(client, body));
                var second = executor.submit(() -> send(client, body));
                var responses = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
                assertThat(GATE.arrivals.get()).as("Both SERIALIZABLE transactions observed the title as absent").isEqualTo(2);
                assertThat(responses.stream().map(HttpResponse::statusCode).toList())
                        .withFailMessage("Expected 201 + 409, got: %s", responses.stream()
                                .map(response -> response.statusCode() + " " + response.body()).toList())
                        .containsExactlyInAnyOrder(201, 409);
                GATE.disarm();
                assertThat(send(client, body).statusCode()).as("Retry must not create duplicates").isEqualTo(409);
                assertCountsAndFiles(round);
            }
        } finally {
            GATE.disarm();
        }
    }

    private HttpResponse<String> send(HttpClient client, byte[] body) throws Exception {
        String port = environment.getRequiredProperty("local.server.port");
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/books"))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "multipart/form-data; boundary=library-concurrency-boundary")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void assertCountsAndFiles(int expected) throws IOException {
        for (String table : List.of("books", "authors", "categories")) {
            assertThat(jdbc.queryForObject("select count(*) from " + table, Long.class))
                    .as("Physical rows in " + table + " (including hidden records)").isEqualTo(expected);
        }
        var covers = jdbc.queryForList("select cover_image_path from books", String.class);
        try (var files = Files.walk(UPLOADS)) {
            assertThat(files.filter(Files::isRegularFile).map(path -> path.getFileName().toString()).toList())
                    .containsExactlyInAnyOrderElementsOf(covers);
        }
    }

    private byte[] multipart(String title, int round) throws IOException {
        var bytes = new ByteArrayOutputStream();
        String json = "{\"title\":\"" + title + "\",\"publishYear\":2000,"
                + "\"newAuthorFirstName\":\"Yazar " + round + "\",\"newAuthorLastName\":\"Soyad\","
                + "\"newCategoryName\":\"Kategori " + round + "\"}";
        bytes.write(("--library-concurrency-boundary\r\nContent-Disposition: form-data; name=\"book\"\r\n"
                + "Content-Type: application/json\r\n\r\n" + json + "\r\n"
                + "--library-concurrency-boundary\r\nContent-Disposition: form-data; name=\"cover\"; filename=\"cover.png\"\r\n"
                + "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", bytes);
        bytes.write("\r\n--library-concurrency-boundary--\r\n".getBytes(StandardCharsets.UTF_8));
        return bytes.toByteArray();
    }

    @AfterAll
    static void removeUploads() throws IOException {
        try (var paths = Files.walk(UPLOADS)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }

    private static Path temporaryDirectory() {
        try { return Files.createTempDirectory("library-postgres-race-"); }
        catch (IOException exception) { throw new UncheckedIOException(exception); }
    }

    static final class RaceGate {
        volatile String title;
        volatile CyclicBarrier barrier;
        final AtomicInteger arrivals = new AtomicInteger();

        void arm(String title) {
            arrivals.set(0);
            barrier = new CyclicBarrier(2);
            this.title = title;
        }

        void disarm() { title = null; }

        void afterRead(String candidate, Object exists) throws Exception {
            if (candidate.equals(title) && Boolean.FALSE.equals(exists)
                    && TransactionSynchronizationManager.isActualTransactionActive()
                    && Integer.valueOf(Connection.TRANSACTION_SERIALIZABLE).equals(
                            TransactionSynchronizationManager.getCurrentTransactionIsolationLevel())) {
                arrivals.incrementAndGet();
                barrier.await(10, TimeUnit.SECONDS);
            }
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RaceConfiguration {
        @Bean
        static BeanPostProcessor synchronizeTitleReads() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String name) {
                    if (!name.equals("bookRepository")) return bean;
                    ProxyFactory proxy = new ProxyFactory(bean);
                    proxy.addAdvice((MethodInterceptor) invocation -> {
                        Object result = invocation.proceed();
                        if (invocation.getMethod().getName().equals("existsByTitleIgnoreCaseAndDeletedFalse")) {
                            GATE.afterRead((String) invocation.getArguments()[0], result);
                        }
                        return result;
                    });
                    return proxy.getProxy();
                }
            };
        }
    }
}
