package com.diegus.chatbotlallastra.infrastructure.outbound.knowledge;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class CancelableCall {
    private static final java.util.concurrent.ExecutorService EXECUTOR =
            Executors.newVirtualThreadPerTaskExecutor();

    private CancelableCall() {
    }

    public static <T> T call(ThrowingSupplier<T> operation, Duration timeout) {
        Future<T> future = EXECUTOR.submit(operation::get);
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            future.cancel(true);
            throw new KnowledgeCallTimeoutException(exception);
        } catch (InterruptedException exception) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new KnowledgeCallTimeoutException(exception);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new KnowledgeCallTimeoutException(cause);
        }
    }

    @FunctionalInterface
    public interface ThrowingSupplier<T> {
        T get() throws Exception;
    }
}
