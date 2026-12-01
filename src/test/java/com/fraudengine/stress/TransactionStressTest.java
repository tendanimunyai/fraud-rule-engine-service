package com.fraudengine.stress;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Opt-in HTTP load test against an isolated application instance. */
@Tag("stress")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TransactionStressTest {
  @LocalServerPort int port;

  @Test
  void assesses_concurrent_transactions() throws Exception {
    int requests = Integer.getInteger("stress.requests", 200);
    int concurrency = Integer.getInteger("stress.concurrency", 10);
    if (requests < 1 || concurrency < 1 || concurrency > requests) {
      throw new IllegalArgumentException("Require requests >= concurrency >= 1");
    }
    var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    var latencies = Collections.synchronizedList(new ArrayList<Long>());
    var failures = new AtomicInteger();
    var executor = Executors.newFixedThreadPool(concurrency);
    long start = System.nanoTime();
    try {
      var tasks = new ArrayList<java.util.concurrent.Callable<Void>>(requests);
      for (int i = 0; i < requests; i++) {
        tasks.add(
            () -> {
              String body =
                  """
              {"externalTransactionId":"%s","customerId":"%s","category":"CARD_PAYMENT","amount":125.50,"currency":"ZAR","countryCode":"ZA","occurredAt":"2020-01-01T00:00:00Z"}
              """
                      .formatted(UUID.randomUUID(), UUID.randomUUID());
              var request =
                  HttpRequest.newBuilder(
                          URI.create("http://localhost:" + port + "/api/v1/transactions"))
                      .timeout(Duration.ofSeconds(30))
                      .header("Content-Type", "application/json")
                      .POST(HttpRequest.BodyPublishers.ofString(body))
                      .build();
              long requestStart = System.nanoTime();
              try {
                if (client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode()
                    != 201) failures.incrementAndGet();
              } catch (Exception ex) {
                failures.incrementAndGet();
                if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
              } finally {
                latencies.add(System.nanoTime() - requestStart);
              }
              return null;
            });
      }
      for (var result : executor.invokeAll(tasks)) result.get();
    } finally {
      executor.shutdownNow();
      executor.awaitTermination(10, TimeUnit.SECONDS);
    }
    double elapsedSeconds = (System.nanoTime() - start) / 1_000_000_000.0;
    List<Long> sorted = latencies.stream().sorted().toList();
    System.out.printf(
        "Requests: %d, concurrency: %d, failures: %d, throughput: %.1f requests/s, p50: %.1f ms, p95: %.1f ms, p99: %.1f ms%n",
        requests,
        concurrency,
        failures.get(),
        requests / elapsedSeconds,
        percentile(sorted, 0.50),
        percentile(sorted, 0.95),
        percentile(sorted, 0.99));
    assertThat(failures.get()).as("requests that failed or returned a non-201 status").isZero();
  }

  private static double percentile(List<Long> sorted, double percentile) {
    return sorted.get((int) Math.ceil(sorted.size() * percentile) - 1) / 1_000_000.0;
  }
}
