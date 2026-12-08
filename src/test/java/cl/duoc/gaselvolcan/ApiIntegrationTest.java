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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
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
            .andExpect(jsonPath("$[0].id").exists())
            .andExpect(jsonPath("$[0].code").exists())
            .andExpect(jsonPath("$[0].price").isNumber());
    }

    @Test void anonymousCannotModifyProducts() throws Exception {
        http.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON)
            .content("{}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("No autenticado"));
    }

    @Test void clientRegistrationDoesNotGrantAdminPermissions() throws Exception {
        String body = "{\"run\":\"30000001\",\"firstName\":\"Cliente\",\"lastName\":\"Prueba\","
            + "\"email\":\"cliente-unico@gmail.com\",\"password\":\"Prueba123\"}";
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
        String body = "{\"run\":\"30000002\",\"firstName\":\"Cliente\",\"lastName\":\"Prueba\","
            + "\"email\":\"cliente@test.cl\",\"password\":\"Prueba123\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("Dominio")));
    }

    @Test void registrationRejectsShortPassword() throws Exception {
        String body = "{\"run\":\"30000003\",\"firstName\":\"Cliente\",\"lastName\":\"Prueba\","
            + "\"email\":\"cliente-corto@gmail.com\",\"password\":\"123\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body))
            .andExpect(status().isBadRequest());
    }

    @Test void registrationRejectsLongPassword() throws Exception {
        String body = "{\"run\":\"30000004\",\"firstName\":\"Cliente\",\"lastName\":\"Prueba\","
            + "\"email\":\"cliente-largo@gmail.com\",\"password\":\"12345678901\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body))
            .andExpect(status().isBadRequest());
    }

    @Test void registrationRejectsInvalidRun() throws Exception {
        String body = "{\"run\":\"12AB\",\"firstName\":\"Cliente\",\"lastName\":\"Prueba\","
            + "\"email\":\"cliente-run@gmail.com\",\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("RUN")));
    }

    @Test void registrationAllowsMissingRunAndLastName() throws Exception {
        String first = "{\"firstName\":\"Cliente\",\"email\":\"cliente-sin-run@gmail.com\","
            + "\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(first))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").exists())
            .andExpect(jsonPath("$.user.run").isEmpty())
            .andExpect(jsonPath("$.user.lastName").value(""));

        String second = "{\"firstName\":\"Otro\",\"email\":\"cliente-sin-run-dos@gmail.com\","
            + "\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(second))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.run").isEmpty());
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

    @Test void openApiIncludesNewEndpoints() throws Exception {
        http.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/v1/contact'].post").exists())
            .andExpect(jsonPath("$.paths['/api/v1/admin/users'].post").exists())
            .andExpect(jsonPath("$.paths['/api/v1/orders/{id}/status'].patch").exists())
            .andExpect(jsonPath("$.components.schemas.UserView").exists())
            .andExpect(jsonPath("$.components.schemas.ProductView").exists())
            .andExpect(jsonPath("$.components.schemas.ContactView").exists());
    }
}
