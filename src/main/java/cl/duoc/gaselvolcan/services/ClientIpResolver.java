package cl.duoc.gaselvolcan.services;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Obtiene la IP del cliente que ya fue resuelta por el soporte de forwarded
 * headers de Spring Boot. Con {@code server.forward-headers-strategy=framework},
 * {@code getRemoteAddr()} refleja el valor de {@code X-Forwarded-For} que agrega
 * Tailscale Funnel, sin leer directamente cabeceras que un cliente podría
 * falsificar.
 */
@Component
public class ClientIpResolver {
    private static final String UNKNOWN = "desconocida";

    public String resolve(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        return remote == null || remote.isBlank() ? UNKNOWN : remote.trim();
    }
}
