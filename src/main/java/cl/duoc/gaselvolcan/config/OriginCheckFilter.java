package cl.duoc.gaselvolcan.config;

import cl.duoc.gaselvolcan.dto.common.ErrorResponse;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Rechaza con el contrato JSON uniforme cualquier origen no configurado antes
 * de que el CorsFilter de Spring Security responda con texto plano. Los
 * orígenes válidos siguen su curso y reciben los encabezados CORS habituales.
 */
public class OriginCheckFilter extends OncePerRequestFilter {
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
        if (origin != null && !origin.isBlank() && !allowedOrigins.contains(origin)
            && !isSameOrigin(request, origin)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(), new ErrorResponse("Origen no permitido"));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static boolean isSameOrigin(HttpServletRequest request, String origin) {
        String scheme = request.getScheme();
        int port = request.getServerPort();
        boolean defaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
            || ("https".equalsIgnoreCase(scheme) && port == 443);
        String ownOrigin = scheme + "://" + request.getServerName() + (defaultPort ? "" : ":" + port);
        return origin.equalsIgnoreCase(ownOrigin);
    }
}
