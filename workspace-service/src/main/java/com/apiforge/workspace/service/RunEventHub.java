package com.apiforge.workspace.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Relays run events to the frontend with Server-Sent Events.
 * Each run keeps its event history, so a client that connects after the run started
 * (or even after it ended) receives every event from the beginning.
 */
@Component
public class RunEventHub {

    private static final Logger log = LoggerFactory.getLogger(RunEventHub.class);
    private static final long SSE_TIMEOUT_MS = Duration.ofMinutes(10).toMillis();
    private static final Duration RETENTION = Duration.ofMinutes(30);

    public record Event(String name, Object data) {
    }

    private static final class Channel {
        final List<Event> history = new ArrayList<>();
        final List<SseEmitter> emitters = new ArrayList<>();
        boolean closed;
        Instant closedAt;
    }

    private final Map<UUID, Channel> channels = new ConcurrentHashMap<>();

    public void open(UUID runId) {
        channels.put(runId, new Channel());
    }

    public boolean exists(UUID runId) {
        return channels.containsKey(runId);
    }

    public void publish(UUID runId, String name, Object data) {
        Channel channel = channels.get(runId);
        if (channel == null) {
            return;
        }
        Event event = new Event(name, data);
        synchronized (channel) {
            channel.history.add(event);
            channel.emitters.removeIf(emitter -> !trySend(emitter, event));
        }
    }

    /** Ends the stream of every connected client. */
    public void close(UUID runId) {
        Channel channel = channels.get(runId);
        if (channel == null) {
            return;
        }
        synchronized (channel) {
            channel.closed = true;
            channel.closedAt = Instant.now();
            channel.emitters.forEach(SseEmitter::complete);
            channel.emitters.clear();
        }
    }

    public SseEmitter subscribe(UUID runId) {
        Channel channel = channels.get(runId);
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        if (channel == null) {
            emitter.complete();
            return emitter;
        }
        synchronized (channel) {
            for (Event event : channel.history) { // replay what the client has missed
                if (!trySend(emitter, event)) {
                    return emitter;
                }
            }
            if (channel.closed) {
                emitter.complete();
            } else {
                channel.emitters.add(emitter);
            }
        }
        Runnable remove = () -> {
            synchronized (channel) {
                channel.emitters.remove(emitter);
            }
        };
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());
        return emitter;
    }

    /** Drops the history of runs that ended a while ago. */
    @Scheduled(fixedDelay = 300_000)
    void cleanup() {
        Instant limit = Instant.now().minus(RETENTION);
        channels.entrySet().removeIf(e -> e.getValue().closed && e.getValue().closedAt.isBefore(limit));
    }

    private boolean trySend(SseEmitter emitter, Event event) {
        try {
            emitter.send(SseEmitter.event().name(event.name()).data(event.data(), MediaType.APPLICATION_JSON));
            return true;
        } catch (IOException | IllegalStateException e) {
            log.debug("SSE client gone: {}", e.getMessage());
            return false;
        }
    }
}
