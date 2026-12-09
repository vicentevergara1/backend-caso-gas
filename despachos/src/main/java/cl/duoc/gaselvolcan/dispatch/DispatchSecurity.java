package cl.duoc.gaselvolcan.dispatch;

import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;

@Configuration
public class DispatchSecurity {
    @Bean JwtDecoder jwtDecoder(@Value("${app.jwt-secret-base64}") String encoded) {
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(encoded); }
        catch (IllegalArgumentException exception) { throw new IllegalStateException("JWT_SECRET_BASE64 inválido", exception); }
        if (bytes.length < 32) throw new IllegalStateException("JWT_SECRET_BASE64 necesita 32 bytes o más");
        SecretKey key = new SecretKeySpec(bytes, "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("gas-el-volcan"));
        return decoder;
    }
    @Bean SecurityFilterChain filterChain(HttpSecurity http,
       @Value("${app.public-docs:false}") boolean publicDocs) throws Exception {
        JwtGrantedAuthoritiesConverter grants = new JwtGrantedAuthoritiesConverter();
        grants.setAuthoritiesClaimName("roles"); grants.setAuthorityPrefix("");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(grants);
        var bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
        AuthenticationEntryPoint jsonAuthentication = (request, response, exception) -> {
            bearerEntryPoint.commence(request, response, exception);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"Autenticación necesaria\"}");
        };
        return http.csrf(csrf -> csrf.disable()).cors(cors -> {})
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                    .access((authentication, context) ->
                        new org.springframework.security.authorization.AuthorizationDecision(
                            publicDocs || (authentication.get() != null && authentication.get().isAuthenticated() &&
                                !(authentication.get() instanceof org.springframework.security.authentication.AnonymousAuthenticationToken))))
                .requestMatchers(HttpMethod.POST, "/api/v1/deliveries/assign").hasAnyRole("ADMIN", "OPERADORA")
                .requestMatchers(HttpMethod.GET, "/api/v1/deliveries").hasAnyRole("ADMIN", "OPERADORA")
                .requestMatchers(HttpMethod.GET, "/api/v1/deliveries/mine").hasAnyRole("REPARTIDOR", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/deliveries/*/status").hasAnyRole("REPARTIDOR", "OPERADORA", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/deliveries/*/location").hasRole("REPARTIDOR")
                .requestMatchers(HttpMethod.GET, "/api/v1/deliveries/order/*").authenticated()
                .anyRequest().denyAll())
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint(jsonAuthentication)
                .accessDeniedHandler((request, response, exception) -> {
                    response.setStatus(403);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"error\":\"Acceso denegado\"}");
                }))
            .oauth2ResourceServer(oauth -> oauth.authenticationEntryPoint(jsonAuthentication)
                .jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
            .build();
    }
    @Bean CorsConfigurationSource corsConfigurationSource(@Value("${app.cors-origin}") String allowed) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(allowed.split(",")));
        cors.setAllowedMethods(List.of("GET", "POST", "PATCH", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
