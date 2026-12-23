package com.amalitech.kakumlodge.support;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

/** Runs the same call many times at one moment, to catch faults that only show under a race. */
public final class Simultaneously {

    private Simultaneously() {
    }

    public static <T> List<T> run(int times, IntFunction<T> call) {
        CountDownLatch everyoneReady = new CountDownLatch(times);
        try (ExecutorService executor = Executors.newFixedThreadPool(times)) {
            List<CompletableFuture<T>> calls = IntStream.range(0, times)
                    .mapToObj(attempt -> CompletableFuture.supplyAsync(() -> {
                        waitForTheOthers(everyoneReady);
                        return call.apply(attempt);
                    }, executor))
                    .toList();
            return calls.stream().map(CompletableFuture::join).toList();
        }
    }

    private static void waitForTheOthers(CountDownLatch everyoneReady) {
        everyoneReady.countDown();
        try {
            everyoneReady.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while lining up the calls", e);
        }
    }
}
