package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.ApiModels;
import cl.duoc.gaselvolcan.repository.RefreshSessionRepository;
import cl.duoc.gaselvolcan.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthenticationServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final RefreshSessionRepository sessions = mock(RefreshSessionRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final AuthenticationManager manager = mock(AuthenticationManager.class);
    private final JwtEncoder jwtEncoder = mock(JwtEncoder.class);
    private final AuthenticationService service = new AuthenticationService(
        users, sessions, encoder, manager, jwtEncoder, new LoginRateLimiter());

    @Test void registrationRaceOnUniqueEmailReturnsConflict() {
        when(users.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(users.existsByRun(anyString())).thenReturn(false);
        when(encoder.encode(anyString())).thenReturn("hash");
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicado"));
        ApiModels.RegisterRequest request = new ApiModels.RegisterRequest("30000500", "Race",
            "Condition", "race@gmail.com", "1234", LocalDate.of(1990, 1, 1),
            null, null, null);

        assertThatThrownBy(() -> service.register(request))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT))
            .hasMessageContaining("correo o RUN");
    }
}
