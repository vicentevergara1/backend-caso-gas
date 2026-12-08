package cl.duoc.gaselvolcan.config;

import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.UserRepository;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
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
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(
            org.springframework.security.oauth2.jwt.JwtValidators.createDefaultWithIssuer("gas-el-volcan"),
            jwt -> {
                UserAccount account = users.findByEmailIgnoreCase(jwt.getSubject()).orElse(null);
                if (account != null && account.enabled && jwt.getClaimAsStringList("roles") != null &&
                    jwt.getClaimAsStringList("roles").contains(account.role.name()))
                    return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success();
                return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
                    new org.springframework.security.oauth2.core.OAuth2Error("invalid_token", "Cuenta o permisos inválidos", null));
            }));
        return decoder;
    }

    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Value("${app.public-catalog:false}") boolean catalogPublic,
            @Value("${app.public-docs:false}") boolean swaggerPublic) throws Exception {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        var bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
        AuthenticationEntryPoint jsonAuthentication = (request, response, exception) -> {
            bearerEntryPoint.commence(request, response, exception);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"Autenticación necesaria\"}");
        };
        return http.csrf(csrf -> csrf.disable())
            .cors(cors -> {})
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login",
                    "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll();
                if (swaggerPublic) auth.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll();
                else auth.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").authenticated();
                if (catalogPublic) auth.requestMatchers(HttpMethod.GET,
                    "/api/v1/products", "/api/v1/products/**", "/api/v1/categories").permitAll();
                auth.requestMatchers(HttpMethod.GET,
                    "/api/v1/products", "/api/v1/products/**", "/api/v1/categories", "/api/v1/categories/*")
                    .hasAnyRole("ADMIN", "CLIENTE", "VENDEDOR");
                auth.requestMatchers("/api/v1/categories", "/api/v1/categories/**").hasRole("ADMIN");
                auth.requestMatchers("/api/v1/staff/drivers").hasAnyRole("ADMIN", "OPERADORA");
                auth.requestMatchers(HttpMethod.PATCH, "/api/v1/orders/*/status")
                    .hasAnyRole("ADMIN", "OPERADORA", "REPARTIDOR");
                auth.requestMatchers(HttpMethod.GET, "/api/v1/orders/mine").hasAnyRole("CLIENTE", "ADMIN");
                auth.requestMatchers(HttpMethod.GET, "/api/v1/orders/*")
                    .hasAnyRole("ADMIN", "VENDEDOR", "OPERADORA", "CLIENTE");
                auth.requestMatchers(HttpMethod.GET, "/api/v1/orders")
                    .hasAnyRole("ADMIN", "VENDEDOR", "OPERADORA");
                auth.requestMatchers(HttpMethod.POST, "/api/v1/orders").hasAnyRole("ADMIN", "CLIENTE");
                auth.requestMatchers(HttpMethod.POST, "/api/v1/products", "/api/v1/products/**").hasRole("ADMIN");
                auth.requestMatchers(HttpMethod.PUT, "/api/v1/products/**").hasRole("ADMIN");
                auth.requestMatchers(HttpMethod.DELETE, "/api/v1/products/**").hasRole("ADMIN");
                auth.requestMatchers("/api/v1/admin/**").hasRole("ADMIN");
                auth.anyRequest().authenticated();
            })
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

    @Bean CorsConfigurationSource corsConfigurationSource(@Value("${app.cors-origin}") String origin) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(origin.split(",")));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
