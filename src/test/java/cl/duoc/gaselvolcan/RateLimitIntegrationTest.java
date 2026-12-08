package cl.duoc.gaselvolcan;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "app.rate-limit.contact.max-requests=2",
    "app.rate-limit.contact.window=PT15M",
    "app.rate-limit.register.max-requests=2",
    "app.rate-limit.register.window=PT1H"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RateLimitIntegrationTest {
    @Autowired MockMvc http;

    @Test void contactIsLimitedPerClientIp() throws Exception {
        String body = "{\"name\":\"Contacto Límite\",\"email\":\"contacto-limite@gmail.com\","
            + "\"comment\":\"Consulta de prueba\"}";
        for (int attempt = 0; attempt < 2; attempt++) {
            http.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON)
                    .header("X-Forwarded-For", "203.0.113.70").content(body))
                .andExpect(status().isCreated());
        }
        http.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON)
                .header("X-Forwarded-For", "203.0.113.70").content(body))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.error").value(containsString("consultas")));

        String otherBody = "{\"name\":\"Contacto Otro\",\"email\":\"contacto-otro@gmail.com\","
            + "\"comment\":\"Otra consulta\"}";
        http.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON)
                .header("X-Forwarded-For", "203.0.113.71").content(otherBody))
            .andExpect(status().isCreated());
    }

    @Test void invalidRegistrationAttemptsConsumeLimit() throws Exception {
        String invalid = "{\"firstName\":\"\",\"email\":\"no-es-correo\",\"password\":\"1\"}";
        for (int attempt = 0; attempt < 2; attempt++) {
            http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                    .header("X-Forwarded-For", "203.0.113.82").content(invalid))
                .andExpect(status().isBadRequest());
        }

        String valid = "{\"firstName\":\"Registro\",\"email\":\"registro-invalido-"
            + System.nanoTime() + "@gmail.com\",\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .header("X-Forwarded-For", "203.0.113.82").content(valid))
            .andExpect(status().isTooManyRequests());
    }

    @Test void registrationIsLimitedPerClientIp() throws Exception {
        long suffix = System.nanoTime();
        for (int attempt = 0; attempt < 2; attempt++) {
            String body = "{\"firstName\":\"Registro\",\"email\":\"registro-limite-"
                + suffix + "-" + attempt + "@gmail.com\",\"password\":\"1234\"}";
            http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                    .header("X-Forwarded-For", "203.0.113.80").content(body))
                .andExpect(status().isCreated());
        }

        String blocked = "{\"firstName\":\"Registro\",\"email\":\"registro-bloqueado-"
            + suffix + "@gmail.com\",\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .header("X-Forwarded-For", "203.0.113.80").content(blocked))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.error").value(containsString("registros")));

        String other = "{\"firstName\":\"Registro\",\"email\":\"registro-otro-"
            + suffix + "@gmail.com\",\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .header("X-Forwarded-For", "203.0.113.81").content(other))
            .andExpect(status().isCreated());
    }
}
