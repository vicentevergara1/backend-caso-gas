package cl.duoc.gaselvolcan.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de peticiones públicas por cliente en memoria. Se aplica a contacto y
 * registro; el login mantiene su propio límite de fallos. No reemplaza un WAF
 * ni un límite distribuido; para una instancia única es suficiente.
 */
@Component
public class RequestRateLimiter {
    private static final int CLEANUP_THRESHOLD = 10_000;
    private final Map<String, Deque<Instant>> requests = new ConcurrentHashMap<>();
    private final Limit contact;
    private final Limit registration;
    private final Duration longestWindow;

    public RequestRateLimiter(
        @Value("${app.rate-limit.contact.max-requests:5}") int contactMax,
        @Value("${app.rate-limit.contact.window:PT15M}") Duration contactWindow,
        @Value("${app.rate-limit.register.max-requests:5}") int registerMax,
        @Value("${app.rate-limit.register.window:PT1H}") Duration registerWindow) {
        this.contact = new Limit(contactMax, contactWindow,
            "Demasiadas consultas de contacto. Intenta más tarde");
        this.registration = new Limit(registerMax, registerWindow,
            "Demasiados registros. Intenta más tarde");
        this.longestWindow = contactWindow.compareTo(registerWindow) >= 0
            ? contactWindow : registerWindow;
    }

    public void checkContact(String clientIp) {
        check("contact|" + clientIp, contact);
    }

    public void checkRegistration(String clientIp) {
        check("register|" + clientIp, registration);
    }

    private void check(String key, Limit limit) {
        Deque<Instant> attempts = requests.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (attempts) {
            prune(attempts, limit.window());
            if (attempts.size() >= limit.maxRequests()) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, limit.message());
            }
            attempts.addLast(Instant.now());
        }
        cleanup();
    }

    private void cleanup() {
        if (requests.size() <= CLEANUP_THRESHOLD) return;
        Instant limit = Instant.now().minus(longestWindow);
        requests.entrySet().removeIf(entry -> {
            Deque<Instant> attempts = entry.getValue();
            synchronized (attempts) {
                prune(attempts, longestWindow);
                return attempts.isEmpty() || attempts.peekLast().isBefore(limit);
            }
        });
    }

    private static void prune(Deque<Instant> attempts, Duration window) {
        Instant limit = Instant.now().minus(window);
        while (!attempts.isEmpty() && attempts.peekFirst().isBefore(limit)) attempts.removeFirst();
    }

    private record Limit(int maxRequests, Duration window, String message) {
        private Limit {
            if (maxRequests <= 0) {
                throw new IllegalStateException("El límite de peticiones debe ser mayor que cero");
            }
            if (window == null || window.isZero() || window.isNegative()) {
                throw new IllegalStateException("La ventana del límite debe ser positiva");
            }
        }
    }
}
