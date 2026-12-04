package cl.duoc.gaselvolcan;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ApiIntegrationTest {
    @Autowired MockMvc http;

    private String adminToken() throws Exception {
        String body = "{\"email\":\"admin@duoc.cl\",\"password\":\"Admin1234\"}";
        return new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
    }

    @Test void publicCatalogIsAvailable() throws Exception {
        http.perform(get("/api/v1/products")).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").exists());
    }

    @Test void anonymousCannotModifyProducts() throws Exception {
        http.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON)
            .content("{}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("No autenticado"));
    }

    @Test void clientRegistrationDoesNotGrantAdminPermissions() throws Exception {
        String body = "{\"name\":\"Cliente de prueba\",\"email\":\"cliente-unico@gmail.com\",\"password\":\"Prueba123\"}";
        String jwt = new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
        http.perform(post("/api/v1/products").header("Authorization", "Bearer " + jwt)
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("No autorizado"));
    }

    @Test void registrationRejectsForeignEmailDomain() throws Exception {
        String body = "{\"name\":\"Cliente de prueba\",\"email\":\"cliente@test.cl\",\"password\":\"Prueba123\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("Dominio")));
    }

    @Test void registrationRejectsShortPassword() throws Exception {
        String body = "{\"name\":\"Cliente de prueba\",\"email\":\"cliente-corto@gmail.com\",\"password\":\"123\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body))
            .andExpect(status().isBadRequest());
    }

    @Test void registrationRejectsLongPassword() throws Exception {
        String body = "{\"name\":\"Cliente de prueba\",\"email\":\"cliente-largo@gmail.com\",\"password\":\"12345678901\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body))
            .andExpect(status().isBadRequest());
    }

    @Test void loginRejectsForeignEmailDomain() throws Exception {
        String body = "{\"email\":\"admin@test.cl\",\"password\":\"Admin1234\"}";
        http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("Dominio")));
    }

    @Test void loginRejectsOutOfRangePassword() throws Exception {
        String body = "{\"email\":\"admin@duoc.cl\",\"password\":\"123\"}";
        http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(body))
            .andExpect(status().isBadRequest());
    }

    @Test void unknownRouteReturnsJsonNotFound() throws Exception {
        http.perform(get("/api/v1/no-existe").header("Authorization", "Bearer " + adminToken()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("Recurso no encontrado"));
    }

    @Test void unsupportedMethodReturnsJson405() throws Exception {
        http.perform(patch("/api/v1/products").header("Authorization", "Bearer " + adminToken())
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.error").value("Método no permitido"));
    }
}
