package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.auth.AuthResponse;
import cl.duoc.gaselvolcan.dto.auth.LoginRequest;
import cl.duoc.gaselvolcan.dto.auth.RegisterRequest;
import cl.duoc.gaselvolcan.dto.user.UserView;
import cl.duoc.gaselvolcan.model.RefreshSession;
import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.RefreshSessionRepository;
import cl.duoc.gaselvolcan.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthenticationService {
    private static final int MAX_REFRESH_SESSIONS = 10;

    private final UserRepository users;
    private final RefreshSessionRepository refreshSessions;
    private final PasswordEncoder encoder;
    private final AuthenticationManager manager;
    private final JwtEncoder jwtEncoder;
    private final LoginRateLimiter rateLimiter;
    private final SecureRandom random = new SecureRandom();

    public record Tokens(AuthResponse response, String refreshToken) {}

    public AuthenticationService(UserRepository users, RefreshSessionRepository refreshSessions,
                                 PasswordEncoder encoder, AuthenticationManager manager,
                                 JwtEncoder jwtEncoder, LoginRateLimiter rateLimiter) {
        this.users = users; this.refreshSessions = refreshSessions;
        this.encoder = encoder; this.manager = manager; this.jwtEncoder = jwtEncoder;
        this.rateLimiter = rateLimiter;
    }

    @Transactional
    public Tokens register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        String run = clean(request.run());
        if (users.existsByEmailIgnoreCase(email))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo ya está registrado");
        if (run != null && users.existsByRun(run))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El RUN ya está registrado");
        String lastName = request.lastName() == null ? "" : request.lastName().trim();
        UserAccount user;
        try {
            user = users.saveAndFlush(new UserAccount(run, request.firstName().trim(),
                lastName, email, encoder.encode(request.password()),
                request.birthDate(), clean(request.region()), clean(request.commune()),
                clean(request.address()), UserAccount.Role.ROLE_CLIENTE));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "El correo o RUN ya está registrado");
        }
        return createTokens(user);
    }

    @Transactional
    public Tokens login(LoginRequest request, String clientKey) {
        String email = request.email().trim().toLowerCase();
        String key = email + "|" + clientKey;
        rateLimiter.check(key);
        try {
            manager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));
        } catch (AuthenticationException exception) {
            rateLimiter.registerFailure(key);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas");
        }
        rateLimiter.clear(key);
        UserAccount user = users.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas"));
        return createTokens(user);
    }

    @Transactional
    public Tokens refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión no disponible");
        RefreshSession session = refreshSessions.findByTokenHash(hash(refreshToken))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"));
        if (!session.expiresAt.isAfter(Instant.now())) {
            refreshSessions.delete(session);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión expirada");
        }
        UserAccount user = session.user;
        if (!user.enabled)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Cuenta desactivada");
        refreshSessions.delete(session);
        refreshSessions.flush();
        return createTokens(user);
    }

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank())
            refreshSessions.findByTokenHash(hash(refreshToken)).ifPresent(refreshSessions::delete);
    }

    private Tokens createTokens(UserAccount user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("gas-el-volcan")
            .issuedAt(now).expiresAt(now.plus(Duration.ofMinutes(15)))
            .subject(user.email).claim("roles", List.of(user.role.name())).build();
        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(
            JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        refreshSessions.deleteByExpiresAtBefore(now);
        long active = refreshSessions.countByUserId(user.id);
        if (active >= MAX_REFRESH_SESSIONS) {
            List<RefreshSession> oldest = refreshSessions.findByUserIdOrderByExpiresAtAsc(user.id);
            int remove = (int) (active - MAX_REFRESH_SESSIONS + 1);
            refreshSessions.deleteAll(oldest.subList(0, Math.min(remove, oldest.size())));
        }

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String rawRefresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshSessions.save(new RefreshSession(user, hash(rawRefresh), now.plus(Duration.ofDays(7))));
        return new Tokens(new AuthResponse(accessToken, UserView.from(user)), rawRefresh);
    }

    private static String clean(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
