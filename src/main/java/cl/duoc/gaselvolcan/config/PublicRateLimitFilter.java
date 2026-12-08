package cl.duoc.gaselvolcan.config;

import cl.duoc.gaselvolcan.dto.common.ErrorResponse;
import cl.duoc.gaselvolcan.services.ClientIpResolver;
import cl.duoc.gaselvolcan.services.RequestRateLimiter;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

/**
 * Aplica el límite de peticiones públicas antes de que Spring MVC valide el
 * cuerpo. Así también cuentan los intentos con datos inválidos.
 */
public class PublicRateLimitFilter extends OncePerRequestFilter {
    private static final String CONTACT = "/api/v1/contact";
    private static final String REGISTER = "/api/v1/auth/register";

    private final RequestRateLimiter rateLimiter;
    private final ClientIpResolver clientIps;
    private final ObjectMapper objectMapper;

    public PublicRateLimitFilter(RequestRateLimiter rateLimiter,
                                 ClientIpResolver clientIps,
                                 ObjectMapper objectMapper) {
        this.rateLimiter = rateLimiter;
        this.clientIps = clientIps;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if ("POST".equalsIgnoreCase(request.getMethod())) {
            String path = request.getRequestURI();
            String clientIp = clientIps.resolve(request);
            try {
                if (CONTACT.equals(path)) {
                    rateLimiter.checkContact(clientIp);
                } else if (REGISTER.equals(path)) {
                    rateLimiter.checkRegistration(clientIp);
                }
            } catch (ResponseStatusException exception) {
                response.setStatus(exception.getStatusCode().value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                objectMapper.writeValue(response.getWriter(),
                    new ErrorResponse(exception.getReason()));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
