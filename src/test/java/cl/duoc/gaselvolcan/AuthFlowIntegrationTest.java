package cl.duoc.gaselvolcan;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowIntegrationTest {
    @Autowired MockMvc http;
    @Autowired JwtEncoder jwtEncoder;
    private final ObjectMapper json = new ObjectMapper();

    private String token(String issuer, String subject, String role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer)
            .issuedAt(now).expiresAt(now.plusSeconds(300))
            .subject(subject).claim("roles", List.of(role)).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
            JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private Cookie loginCookie(String email, String password) throws Exception {
        MvcResult result = http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk()).andReturn();
        String setCookie = result.getResponse().getHeader("Set-Cookie");
        String value = setCookie.substring("gas_refresh=".length(), setCookie.indexOf(';'));
        return new Cookie("gas_refresh", value);
    }

    @Test void refreshRotatesTokenAndRejectsTheOldOne() throws Exception {
        Cookie original = loginCookie("admin@duoc.cl", "Admin1234");
        MvcResult refreshed = http.perform(post("/api/v1/auth/refresh").cookie(original)
                .header("Origin", "http://localhost:5173"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").exists())
            .andExpect(jsonPath("$.user.role").value("ADMIN"))
            .andReturn();
        String rotatedHeader = refreshed.getResponse().getHeader("Set-Cookie");
        String rotatedValue = rotatedHeader.substring("gas_refresh=".length(), rotatedHeader.indexOf(';'));
        Cookie rotated = new Cookie("gas_refresh", rotatedValue);
        org.assertj.core.api.Assertions.assertThat(rotatedValue)
            .isNotEqualTo(original.getValue());

        http.perform(post("/api/v1/auth/refresh").cookie(original)
                .header("Origin", "http://localhost:5173"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("Sesión inválida"));
        http.perform(post("/api/v1/auth/refresh").cookie(rotated)
                .header("Origin", "http://localhost:5173"))
            .andExpect(status().isOk());
    }

    @Test void logoutInvalidatesTheRefreshToken() throws Exception {
        Cookie cookie = loginCookie("vendedor@duoc.cl", "Vendedor12");
        http.perform(post("/api/v1/auth/logout").cookie(cookie)
                .header("Origin", "http://localhost:5173"))
            .andExpect(status().isNoContent());
        http.perform(post("/api/v1/auth/refresh").cookie(cookie)
                .header("Origin", "http://localhost:5173"))
            .andExpect(status().isUnauthorized());
    }

    @Test void refreshRejectsForeignOrigin() throws Exception {
        Cookie cookie = loginCookie("admin@duoc.cl", "Admin1234");
        http.perform(post("/api/v1/auth/refresh").cookie(cookie)
                .header("Origin", "http://evil.example"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("Origen no permitido"));
    }

    @Test void refreshWithoutOriginIsRejected() throws Exception {
        Cookie cookie = loginCookie("admin@duoc.cl", "Admin1234");
        http.perform(post("/api/v1/auth/refresh").cookie(cookie))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("Origen requerido"));
    }

    @Test void refreshAcceptsConfiguredRefererWhenOriginIsMissing() throws Exception {
        Cookie cookie = loginCookie("admin@duoc.cl", "Admin1234");
        http.perform(post("/api/v1/auth/refresh").cookie(cookie)
                .header("Referer", "http://localhost:5173/"))
            .andExpect(status().isOk());
    }

    @Test void unsafeRequestWithCrossSiteFetchMetadataIsRejected() throws Exception {
        http.perform(post("/api/v1/contact")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Sec-Fetch-Site", "cross-site")
                .content("{\"name\":\"Origen\",\"email\":\"origen@gmail.com\","
                    + "\"comment\":\"Prueba\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("Origen no permitido"));
    }

    @Test void meWithDeletedUserReturnsUnauthorized() throws Exception {
        String token = token("gas-el-volcan", "fantasma@gmail.com", "ROLE_CLIENTE");
        http.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("No autenticado"));
    }

    @Test void tokenWithWrongIssuerIsRejected() throws Exception {
        String token = token("otro-emisor", "admin@duoc.cl", "ROLE_ADMIN");
        http.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("No autenticado"));
    }

    @Test void tokenWithOutdatedRoleIsRejected() throws Exception {
        String token = token("gas-el-volcan", "admin@duoc.cl", "ROLE_CLIENTE");
        http.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("No autenticado"));
    }

    @Test void loginIsLimitedAfterRepeatedFailures() throws Exception {
        String body = "{\"email\":\"rate-limit@gmail.com\",\"password\":\"1234\"}";
        for (int attempt = 0; attempt < 5; attempt++) {
            http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        }
        http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("Demasiados")));
    }

    @Test void loginRateLimitUsesForwardedClientIp() throws Exception {
        String body = "{\"email\":\"rate-limit-ip@gmail.com\",\"password\":\"1234\"}";
        for (int attempt = 0; attempt < 5; attempt++) {
            http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .header("X-Forwarded-For", "203.0.113.50").content(body))
                .andExpect(status().isUnauthorized());
        }
        http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .header("X-Forwarded-For", "203.0.113.50").content(body))
            .andExpect(status().isTooManyRequests());

        http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .header("X-Forwarded-For", "203.0.113.51").content(body))
            .andExpect(status().isUnauthorized());
    }

    @Test void refreshSessionsAreCappedPerUser() throws Exception {
        String register = "{\"run\":\"30000120\",\"firstName\":\"Sesiones\",\"lastName\":\"Múltiples\","
            + "\"email\":\"sesiones-cap@gmail.com\",\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(register))
            .andExpect(status().isCreated());

        Cookie firstLogin = null;
        Cookie lastLogin = null;
        for (int attempt = 0; attempt < 11; attempt++) {
            Cookie cookie = loginCookie("sesiones-cap@gmail.com", "1234");
            if (attempt == 0) firstLogin = cookie;
            lastLogin = cookie;
        }
        org.assertj.core.api.Assertions.assertThat(firstLogin.getValue())
            .isNotEqualTo(lastLogin.getValue());
        http.perform(post("/api/v1/auth/refresh").cookie(firstLogin)
                .header("Origin", "http://localhost:5173"))
            .andExpect(status().isUnauthorized());
        http.perform(post("/api/v1/auth/refresh").cookie(lastLogin)
                .header("Origin", "http://localhost:5173"))
            .andExpect(status().isOk());
    }

    @Test void registrationRejectsDuplicateEmailAndRun() throws Exception {
        String first = "{\"run\":\"30000100\",\"firstName\":\"Duplicado\",\"lastName\":\"Uno\","
            + "\"email\":\"duplicado-uno@gmail.com\",\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(first))
            .andExpect(status().isCreated());

        String sameEmail = "{\"run\":\"30000101\",\"firstName\":\"Duplicado\",\"lastName\":\"Dos\","
            + "\"email\":\"duplicado-uno@gmail.com\",\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(sameEmail))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("El correo ya está registrado"));

        String sameRun = "{\"run\":\"30000100\",\"firstName\":\"Duplicado\",\"lastName\":\"Tres\","
            + "\"email\":\"duplicado-tres@gmail.com\",\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(sameRun))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("El RUN ya está registrado"));
    }

    @Test void registrationReturnsProfileWithoutName() throws Exception {
        String body = "{\"run\":\"30000110\",\"firstName\":\"Ana\",\"lastName\":\"Soto\","
            + "\"email\":\"ana-perfil@gmail.com\",\"password\":\"1234\",\"birthDate\":\"1990-01-20\","
            + "\"region\":\"Valparaíso\",\"commune\":\"Viña del Mar\",\"address\":\"Calle 1 234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.run").value("30000110"))
            .andExpect(jsonPath("$.user.firstName").value("Ana"))
            .andExpect(jsonPath("$.user.lastName").value("Soto"))
            .andExpect(jsonPath("$.user.birthDate").value("1990-01-20"))
            .andExpect(jsonPath("$.user.region").value("Valparaíso"))
            .andExpect(jsonPath("$.user.role").value("CLIENTE"))
            .andExpect(jsonPath("$.user.name").doesNotExist());
    }
}
