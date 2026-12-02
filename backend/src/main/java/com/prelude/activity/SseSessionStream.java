package com.prelude.activity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class SseSessionStream {

    private static final Logger log = LoggerFactory.getLogger(SseSessionStream.class);

    private static final long TIMEOUT_MS = 300_000L;
    private static final long HEARTBEAT_INTERVAL_MS = 30_000L;

    private static final String TIMEOUT_MESSAGE = "连接超时，请重试";

    private final SseEmitter emitter;
    private final RealtimeConnection connection;
    private final ScheduledFuture<?> heartbeat;

    private SseSessionStream(
        SseEmitter emitter,
        RealtimeConnection connection,
        ScheduledFuture<?> heartbeat
    ) {
        this.emitter = emitter;
        this.connection = connection;
        this.heartbeat = heartbeat;
    }

    public static SseSessionStream open(
        RealtimePort realtimePort,
        Long sessionId,
        ScheduledExecutorService heartbeatExecutor
    ) {
        OwnedSseEmitter emitter = new OwnedSseEmitter(TIMEOUT_MS);
        String connectionId = UUID.randomUUID().toString();
        SessionStreamSink sink = new SessionStreamSink() {
            @Override
            public void send(String eventName, Object payload) {
                try {
                    emitter.send(SseEmitter.event().name(eventName).data(payload));
                } catch (IOException error) {
                    throw new RealtimeDeliveryException(error);
                }
            }

            @Override
            public void complete() {
                emitter.complete();
            }
        };
        RealtimeConnection connection = realtimePort.register(sessionId, connectionId, sink);
        ScheduledFuture<?> heartbeat = heartbeatExecutor.scheduleAtFixedRate(
            () -> {
                try {
                    connection.send("ping", "heartbeat");
                } catch (RuntimeException error) {
                    emitter.completeWithError(error);
                }
            },
            HEARTBEAT_INTERVAL_MS,
            HEARTBEAT_INTERVAL_MS,
            TimeUnit.MILLISECONDS);
        Runnable shutdown = () -> {
            heartbeat.cancel(false);
            realtimePort.unregister(sessionId, connectionId);
        };
        SseSessionStream stream = new SseSessionStream(emitter, connection, heartbeat);
        emitter.onCompletion(shutdown);
        emitter.onTimeout(() -> {
            shutdown.run();
            stream.completeWithError(TIMEOUT_MESSAGE);
        });
        emitter.onError(error -> shutdown.run());
        emitter.lockCallbacks();
        return stream;
    }

    public SseEmitter emitter() {
        return emitter;
    }

    public void send(String eventName, Object payload) {
        connection.send(eventName, payload);
    }

    public void complete() {
        heartbeat.cancel(false);
        connection.complete();
    }

    public void completeWithError(String message) {
        try {
            connection.send("error", message);
        } catch (RuntimeException error) {
            log.warn("Failed to deliver SSE error frame", error);
        } finally {
            complete();
        }
    }

    private static final class OwnedSseEmitter extends SseEmitter {
        private boolean callbacksLocked;

        private OwnedSseEmitter(Long timeout) {
            super(timeout);
        }

        private void lockCallbacks() {
            callbacksLocked = true;
        }

        @Override
        public void onTimeout(Runnable callback) {
            ensureUnlocked();
            super.onTimeout(callback);
        }

        @Override
        public void onError(Consumer<Throwable> callback) {
            ensureUnlocked();
            super.onError(callback);
        }

        @Override
        public void onCompletion(Runnable callback) {
            ensureUnlocked();
            super.onCompletion(callback);
        }

        private void ensureUnlocked() {
            if (callbacksLocked) {
                throw new IllegalStateException("SSE lifecycle callbacks are owned by SseSessionStream");
            }
        }
    }

    private static final class RealtimeDeliveryException extends RuntimeException {
        private RealtimeDeliveryException(IOException cause) {
            super(cause);
        }
    }
}
