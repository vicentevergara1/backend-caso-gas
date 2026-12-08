package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.auth.AuthResponse;
import cl.duoc.gaselvolcan.dto.auth.LoginRequest;
import cl.duoc.gaselvolcan.dto.auth.RegisterRequest;
import cl.duoc.gaselvolcan.dto.user.UserView;
import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.UserRepository;
import cl.duoc.gaselvolcan.services.AuthenticationService;
import cl.duoc.gaselvolcan.services.ClientIpResolver;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Registro, login, refresh, logout y perfil")
public class AuthController {
    private static final String COOKIE_NAME = "gas_refresh";
    private final AuthenticationService service;
    private final UserRepository users;
    private final ClientIpResolver clientIps;
    private final boolean secureCookie;
    private final String sameSite;

    public AuthController(AuthenticationService service, UserRepository users,
                          ClientIpResolver clientIps,
                          @Value("${app.cookie-secure}") boolean secureCookie,
                          @Value("${app.cookie-same-site}") String sameSite) {
        this.service = service; this.users = users;
        this.clientIps = clientIps;
        this.secureCookie = secureCookie; this.sameSite = sameSite;
    }

    @PostMapping("/register")
    @Operation(summary = "Registra un cliente y abre sesión")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Cliente registrado"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos"),
        @ApiResponse(responseCode = "409", description = "Correo o RUN ya registrado")
    })
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return tokenResponse(service.register(request), HttpStatus.CREATED);
    }

    @PostMapping("/login")
    @Operation(summary = "Inicia sesión con correo y contraseña")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Sesión iniciada"),
        @ApiResponse(responseCode = "401", description = "Credenciales incorrectas"),
        @ApiResponse(responseCode = "429", description = "Demasiados intentos fallidos")
    })
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest httpRequest) {
        return tokenResponse(service.login(request, clientIps.resolve(httpRequest)), HttpStatus.OK);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rota el refresh token y entrega un access token nuevo")
    public ResponseEntity<AuthResponse> refresh(
        @CookieValue(name = COOKIE_NAME, required = false) String refresh) {
        return tokenResponse(service.refresh(refresh), HttpStatus.OK);
    }

    @PostMapping("/logout")
    @Operation(summary = "Invalida el refresh token y borra la cookie")
    public ResponseEntity<Void> logout(
        @CookieValue(name = COOKIE_NAME, required = false) String refresh) {
        service.logout(refresh);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    @GetMapping("/me") @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Devuelve el usuario autenticado")
    public UserView me(@AuthenticationPrincipal Jwt jwt) {
        UserAccount user = users.findByEmailIgnoreCase(jwt.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no válido"));
        return UserView.from(user);
    }

    private ResponseEntity<AuthResponse> tokenResponse(AuthenticationService.Tokens tokens, HttpStatus status) {
        return ResponseEntity.status(status).header(HttpHeaders.SET_COOKIE,
            cookie(tokens.refreshToken(), Duration.ofDays(7)))
            .header(HttpHeaders.CACHE_CONTROL, "no-store").body(tokens.response());
    }

    private String cookie(String value, Duration duration) {
        return ResponseCookie.from(COOKIE_NAME, value).httpOnly(true).secure(secureCookie)
            .sameSite(sameSite).path("/api/v1/auth").maxAge(duration).build().toString();
    }
}
