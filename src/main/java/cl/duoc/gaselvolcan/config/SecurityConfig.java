package cl.duoc.gaselvolcan.config;

import cl.duoc.gaselvolcan.dto.common.ErrorResponse;
import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.UserRepository;
import cl.duoc.gaselvolcan.services.ClientIpResolver;
import cl.duoc.gaselvolcan.services.RequestRateLimiter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.HttpServletResponse;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    private static final String[] SWAGGER_PATHS =
        {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"};

    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean UserDetailsService userDetailsService(UserRepository users) {
        return email -> {
            UserAccount account = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new org.springframework.security.core.userdetails.UsernameNotFoundException("Usuario inexistente"));
            return User.withUsername(account.email).password(account.passwordHash)
                .authorities(account.role.name()).disabled(!account.enabled).build();
        };
    }

    @Bean AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean SecretKey jwtSecretKey(@Value("${app.jwt-secret-base64}") String secretBase64) {
        byte[] decoded;
        try { decoded = Base64.getDecoder().decode(secretBase64); }
        catch (IllegalArgumentException ex) { throw new IllegalStateException("JWT_SECRET_BASE64 debe ser Base64 válido", ex); }
        if (decoded.length < 32) throw new IllegalStateException("Configura JWT_SECRET_BASE64 con al menos 32 bytes aleatorios");
        return new SecretKeySpec(decoded, "HmacSHA256");
    }

    @Bean JwtEncoder jwtEncoder(SecretKey key) { return new NimbusJwtEncoder(new ImmutableSecret<>(key)); }
    @Bean JwtDecoder jwtDecoder(SecretKey key, UserRepository users) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
            .macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer("gas-el-volcan"),
            new AccountRoleValidator(users)));
        return decoder;
    }

    private static final class AccountRoleValidator implements OAuth2TokenValidator<Jwt> {
        private final UserRepository users;

        private AccountRoleValidator(UserRepository users) {
            this.users = users;
        }

        @Override
        public OAuth2TokenValidatorResult validate(Jwt token) {
            String subject = token.getSubject();
            if (subject == null || subject.isBlank())
                return failure("Token sin usuario");
            UserAccount account = users.findByEmailIgnoreCase(subject).orElse(null);
            if (account == null || !account.enabled)
                return failure("Usuario no válido");
            Object claim = token.getClaim("roles");
            if (!(claim instanceof List<?> roles))
                return failure("Roles de token inválidos");
            if (roles.size() != 1 || !(roles.get(0) instanceof String role)
                || !account.role.name().equals(role))
                return failure("Rol de token desactualizado");
            return OAuth2TokenValidatorResult.success();
        }

        private static OAuth2TokenValidatorResult failure(String description) {
            return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", description, null));
        }
    }

    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper,
                                                   RequestRateLimiter rateLimiter,
                                                   ClientIpResolver clientIps,
                                                   @Value("${app.security.strict:false}") boolean strictSecurity,
                                                   @Value("${app.public-store:false}") boolean publicStore,
                                                   @Value("${app.cors-origin}") String corsOrigin)
            throws Exception {
        List<String> origins = origins(corsOrigin);
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return http.csrf(csrf -> csrf.disable())
            .cors(cors -> {})
            .addFilterBefore(new OriginCheckFilter(new HashSet<>(origins), objectMapper), CorsFilter.class)
            .addFilterAfter(new PublicRateLimitFilter(rateLimiter, clientIps, objectMapper),
                OriginCheckFilter.class)
            .headers(headers -> headers
                .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000)))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, exception) ->
                    writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "No autenticado", objectMapper))
                .accessDeniedHandler((request, response, exception) ->
                    writeJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                        "No autorizado", objectMapper)))
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                if (strictSecurity) {
                    auth.requestMatchers(SWAGGER_PATHS).hasRole("ADMIN");
                } else {
                    auth.requestMatchers(SWAGGER_PATHS).permitAll();
                }
                auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login",
                        "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll();
                if (publicStore) {
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/contact").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/products", "/api/v1/products/**",
                            "/api/v1/categories").permitAll();
                }
                auth.requestMatchers(HttpMethod.GET, "/api/v1/products", "/api/v1/products/**",
                        "/api/v1/categories").hasAnyRole("ADMIN", "VENDEDOR", "CLIENTE")
                    .requestMatchers(HttpMethod.POST, "/api/v1/products", "/api/v1/products/**").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.PUT, "/api/v1/products/**").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.DELETE, "/api/v1/products/**").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.GET, "/api/v1/orders/mine").hasAnyRole("CLIENTE", "ADMIN")
                    .requestMatchers(HttpMethod.PATCH, "/api/v1/orders/*/status").hasAnyRole("ADMIN", "VENDEDOR")
                    .requestMatchers(HttpMethod.GET, "/api/v1/orders").hasAnyRole("ADMIN", "VENDEDOR", "OPERADORA")
                    .requestMatchers(HttpMethod.GET, "/api/v1/orders/*").hasAnyRole("ADMIN", "VENDEDOR", "OPERADORA", "CLIENTE")
                    .requestMatchers(HttpMethod.GET, "/api/v1/staff/drivers").hasAnyRole("ADMIN", "OPERADORA")
                    .requestMatchers(HttpMethod.PATCH, "/api/v1/internal/orders/*/dispatch-status")
                        .hasAnyRole("ADMIN", "OPERADORA", "REPARTIDOR")
                    .requestMatchers(HttpMethod.POST, "/api/v1/orders").hasAnyRole("ADMIN", "CLIENTE")
                    .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                    .anyRequest().authenticated();
            })
            .oauth2ResourceServer(oauth -> oauth
                .authenticationEntryPoint((request, response, exception) ->
                    writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "No autenticado", objectMapper))
                .jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
            .build();
    }

    private static void writeJsonError(HttpServletResponse response, int status,
                                       String message, ObjectMapper objectMapper) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), new ErrorResponse(message));
    }

    private static List<String> origins(String origin) {
        List<String> origins = Arrays.stream(origin.split(",")).map(String::trim)
            .filter(value -> !value.isEmpty()).toList();
        if (origins.isEmpty())
            throw new IllegalStateException("FRONTEND_ORIGIN debe definir al menos un origen");
        if (origins.contains("*"))
            throw new IllegalStateException("FRONTEND_ORIGIN no puede ser '*' cuando se envían credenciales");
        for (String value : origins) {
            if (!value.startsWith("http://") && !value.startsWith("https://"))
                throw new IllegalStateException("Origen CORS inválido: " + value);
        }
        return origins;
    }

    @Bean CorsConfigurationSource corsConfigurationSource(@Value("${app.cors-origin}") String origin) {
        List<String> origins = origins(origin);
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
