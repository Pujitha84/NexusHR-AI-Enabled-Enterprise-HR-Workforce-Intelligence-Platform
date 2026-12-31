package com.hr_nexus.notification;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Real-time delivery with Server-Sent Events. Each open browser tab holds one
 * connection; a new notification is pushed to the recipient's connections the
 * moment it is saved. The page still polls every 30 seconds as a fallback.
 */
@Component
public class NotificationStream {

    private static final Logger log = LoggerFactory.getLogger(NotificationStream.class);
    private static final long TIMEOUT_MS = 30L * 60L * 1000L;
    private static final int MAX_PER_RECIPIENT = 5;

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(long recipientId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        List<SseEmitter> list =
                emitters.computeIfAbsent(recipientId, id -> new CopyOnWriteArrayList<>());

        // Keep only the newest few connections per person
        while (list.size() >= MAX_PER_RECIPIENT) {
            SseEmitter oldest = list.remove(0);
            oldest.complete();
        }
        list.add(emitter);

        emitter.onCompletion(() -> list.remove(emitter));
        emitter.onTimeout(() -> list.remove(emitter));
        emitter.onError(error -> list.remove(emitter));

        try {
            emitter.send(SseEmitter.event().name("connected").data("ok"));
        } catch (IOException | IllegalStateException ex) {
            list.remove(emitter);
        }
        return emitter;
    }

    public void push(long recipientId, NotificationResponse notification) {
        List<SseEmitter> list = emitters.get(recipientId);
        if (list == null) {
            return;
        }
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().name("notification").data(notification));
            } catch (IOException | IllegalStateException ex) {
                list.remove(emitter);
            }
        }
    }

    // Keeps connections open through proxies that close idle streams
    @Scheduled(fixedDelay = 25000)
    public void heartbeat() {
        emitters.forEach((recipient, list) -> {
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().comment("keepalive"));
                } catch (IOException | IllegalStateException ex) {
                    list.remove(emitter);
                }
            }
        });
        log.trace("SSE heartbeat sent");
    }
}
