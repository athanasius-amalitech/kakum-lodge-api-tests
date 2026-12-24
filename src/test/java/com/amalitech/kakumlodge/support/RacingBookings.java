package com.amalitech.kakumlodge.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Sends booking requests at the same moment. It uses the plain JDK client, because the work REST
 * Assured does around each call spreads the requests out, and the race then almost never happens.
 */
public final class RacingBookings {

    /** One round can miss a race by luck, so each race test runs this many. */
    public static final int ROUNDS = 20;

    private static final int CONTENDERS = 10;

    /** Time to line up plus time to answer, each of which has its own limit. */
    private static final Duration ROUND_LIMIT = LodgeApi.TIMEOUT.multipliedBy(2);
    private static final ObjectMapper JSON = new ObjectMapper();

    private RacingBookings() {
    }

    public record Answer(int status, JsonNode body) {
    }

    public static List<Answer> withTheSameKey(Cabin cabin, Payload payload) {
        String key = LodgeApi.newKey();
        return race(cabin, payload, Stream.generate(() -> key).limit(CONTENDERS).toList());
    }

    public static List<Answer> withDifferentKeys(Cabin cabin, Payload payload) {
        return race(cabin, payload, Stream.generate(LodgeApi::newKey).limit(CONTENDERS).toList());
    }

    private static List<Answer> race(Cabin cabin, Payload payload, List<String> keys) {
        CyclicBarrier startLine = new CyclicBarrier(keys.size());
        try (ExecutorService executor = Executors.newFixedThreadPool(keys.size());
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(LodgeApi.TIMEOUT).build()) {
            List<CompletableFuture<Answer>> answers = keys.stream()
                    .map(key -> request(cabin, payload, key))
                    .map(request -> CompletableFuture.supplyAsync(
                            () -> sendTogether(client, request, startLine), executor))
                    .toList();
            waitForAll(answers, executor, client);
            return answers.stream().map(CompletableFuture::join).toList();
        }
    }

    // Closing the executor and the client waits for their work, so hung work is stopped first.
    private static void waitForAll(List<CompletableFuture<Answer>> answers,
            ExecutorService executor, HttpClient client) {
        try {
            CompletableFuture.allOf(answers.toArray(CompletableFuture[]::new))
                    .orTimeout(ROUND_LIMIT.toSeconds(), TimeUnit.SECONDS)
                    .join();
        } catch (CompletionException e) {
            executor.shutdownNow();
            client.shutdownNow();
            throw new IllegalStateException("A round of racing requests did not finish", e);
        }
    }

    private static HttpRequest request(Cabin cabin, Payload payload, String key) {
        return HttpRequest.newBuilder(LodgeApi.cabinBookingsUri(cabin))
                .version(HttpClient.Version.HTTP_1_1)
                .timeout(LodgeApi.TIMEOUT)
                .header("Content-Type", "application/json")
                .header(LodgeApi.IDEMPOTENCY_KEY, key)
                .POST(BodyPublishers.ofString(JSON.writeValueAsString(payload.fields())))
                .build();
    }

    private static Answer sendTogether(HttpClient client, HttpRequest request,
            CyclicBarrier startLine) {
        try {
            startLine.await(LodgeApi.TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            HttpResponse<String> response = client.send(request, BodyHandlers.ofString());
            return new Answer(response.statusCode(), JSON.readTree(response.body()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while racing to book", e);
        } catch (BrokenBarrierException | TimeoutException e) {
            throw new IllegalStateException("A racing request never reached the start line", e);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not send a racing request", e);
        }
    }
}
