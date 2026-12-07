package cl.duoc.gaselvolcan.services;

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
 * Límite de intentos fallidos de login en memoria. Cuenta por correo + cliente
 * y se reinicia al autenticar correctamente. No reemplaza un WAF ni un límite
 * distribuido; para una instancia única es suficiente.
 */
@Component
public class LoginRateLimiter {
    static final int MAX_ATTEMPTS = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int CLEANUP_THRESHOLD = 10_000;
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public void check(String key) {
        Deque<Instant> attempts = failures.get(key);
        if (attempts == null) return;
        synchronized (attempts) {
            prune(attempts);
            if (attempts.size() >= MAX_ATTEMPTS) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Demasiados intentos de inicio de sesión. Intenta más tarde");
            }
        }
    }

    public void registerFailure(String key) {
        Deque<Instant> attempts = failures.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (attempts) {
            prune(attempts);
            attempts.addLast(Instant.now());
        }
        cleanup();
    }

    public void clear(String key) {
        failures.remove(key);
    }

    private void cleanup() {
        if (failures.size() <= CLEANUP_THRESHOLD) return;
        Instant limit = Instant.now().minus(WINDOW);
        failures.entrySet().removeIf(entry -> {
            Deque<Instant> attempts = entry.getValue();
            synchronized (attempts) {
                prune(attempts);
                return attempts.isEmpty() || attempts.peekLast().isBefore(limit);
            }
        });
    }

    private static void prune(Deque<Instant> attempts) {
        Instant limit = Instant.now().minus(WINDOW);
        while (!attempts.isEmpty() && attempts.peekFirst().isBefore(limit)) attempts.removeFirst();
    }
}
