package com.brillo.staff.service;

import com.brillo.staff.security.StaffContext;
import com.brillo.staff.util.Details;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class SseService {

    private static final Logger log = LoggerFactory.getLogger(SseService.class);

    private final List<Client> clients = new CopyOnWriteArrayList<>();

    public SseEmitter connect(StaffContext staff) {
        SseEmitter emitter = new SseEmitter(0L);
        Client client = new Client(emitter, staff.staffId(), staff.deviceId());
        clients.add(client);

        emitter.onCompletion(() -> clients.remove(client));
        emitter.onTimeout(() -> {
            clients.remove(client);
            emitter.complete();
        });
        emitter.onError(ex -> clients.remove(client));

        try {
            emitter.send(SseEmitter.event().reconnectTime(5000L));
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(Details.of(
                            "staffId", staff.staffId(),
                            "role", staff.staffRole(),
                            "deviceId", staff.deviceId()), MediaType.APPLICATION_JSON));
        } catch (Exception ex) {
            clients.remove(client);
            emitter.completeWithError(ex);
        }
        return emitter;
    }

    public void broadcast(String event, Map<String, Object> payload) {
        if (clients.isEmpty()) {
            return;
        }
        Map<String, Object> body = payload == null ? Map.of() : payload;
        for (Client client : clients) {
            try {
                synchronized (client.emitter()) {
                    client.emitter().send(SseEmitter.event()
                            .name(event)
                            .data(body, MediaType.APPLICATION_JSON));
                }
            } catch (Exception ex) {
                clients.remove(client);
                try {
                    client.emitter().complete();
                } catch (Exception ignored) {
                    // Already closed.
                }
            }
        }
    }

    public int clientCount() {
        return clients.size();
    }

    @Scheduled(fixedDelay = 25000)
    public void heartbeat() {
        if (clients.isEmpty()) {
            return;
        }
        for (Client client : clients) {
            try {
                synchronized (client.emitter()) {
                    client.emitter().send(SseEmitter.event().comment("ping"));
                }
            } catch (Exception ex) {
                clients.remove(client);
                try {
                    client.emitter().complete();
                } catch (Exception ignored) {
                    log.debug("SSE emitter already closed.");
                }
            }
        }
    }

    private record Client(SseEmitter emitter, String staffId, String deviceId) {
    }
}
