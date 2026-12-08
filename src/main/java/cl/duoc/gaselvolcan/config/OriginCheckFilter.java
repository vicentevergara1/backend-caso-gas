package cl.duoc.gaselvolcan.config;

import cl.duoc.gaselvolcan.dto.common.ErrorResponse;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Valida el origen de las peticiones antes de que el CorsFilter responda.
 *
 * <p>Además de rechazar orígenes no configurados, exige contexto de origen en
 * los endpoints que usan la cookie de refresh ({@code /auth/refresh} y
 * {@code /auth/logout}) y en cualquier petición insegura enviada por un
 * navegador. Los clientes sin navegador (curl, integraciones) pueden seguir
 * usando los endpoints públicos sin Origin; los endpoints con cookie no.</p>
 */
public class OriginCheckFilter extends OncePerRequestFilter {
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");
    private static final Set<String> COOKIE_ENDPOINTS =
        Set.of("/api/v1/auth/refresh", "/api/v1/auth/logout");

    private final Set<String> allowedOrigins;
    private final ObjectMapper objectMapper;

    public OriginCheckFilter(Set<String> allowedOrigins, ObjectMapper objectMapper) {
        this.allowedOrigins = Set.copyOf(allowedOrigins);
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String origin = request.getHeader("Origin");
        boolean hasOrigin = origin != null && !origin.isBlank();
        boolean safeMethod = SAFE_METHODS.contains(request.getMethod().toUpperCase(Locale.ROOT));

        if (hasOrigin && !isAllowedOrigin(request, origin)) {
            reject(response, "Origen no permitido");
            return;
        }

        boolean trustedOrigin = hasOrigin;
        if (!hasOrigin && !safeMethod) {
            String referer = request.getHeader("Referer");
            if (referer != null && !referer.isBlank()) {
                if (!isAllowedReferer(request, referer)) {
                    reject(response, "Origen no permitido");
                    return;
                }
                trustedOrigin = true;
            }
        }

        boolean cookieEndpoint = COOKIE_ENDPOINTS.contains(request.getRequestURI());
        if (!safeMethod && cookieEndpoint && !trustedOrigin) {
            reject(response, "Origen requerido");
            return;
        }

        if (!safeMethod && !trustedOrigin
            && "cross-site".equalsIgnoreCase(request.getHeader("Sec-Fetch-Site"))) {
            reject(response, "Origen no permitido");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isAllowedOrigin(HttpServletRequest request, String origin) {
        return allowedOrigins.stream().anyMatch(value -> value.equalsIgnoreCase(origin))
            || isSameOrigin(request, origin);
    }

    private boolean isAllowedReferer(HttpServletRequest request, String referer) {
        String origin = originOf(referer);
        return origin != null && isAllowedOrigin(request, origin);
    }

    private static String originOf(String referer) {
        try {
            URI uri = URI.create(referer);
            if (uri.getScheme() == null || uri.getRawAuthority() == null) return null;
            return uri.getScheme().toLowerCase(Locale.ROOT) + "://"
                + uri.getRawAuthority().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static boolean isSameOrigin(HttpServletRequest request, String origin) {
        String scheme = request.getScheme();
        int port = request.getServerPort();
        boolean defaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
            || ("https".equalsIgnoreCase(scheme) && port == 443);
        String ownOrigin = scheme + "://" + request.getServerName()
            + (defaultPort ? "" : ":" + port);
        return origin.equalsIgnoreCase(ownOrigin);
    }

    private void reject(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), new ErrorResponse(message));
    }
}
