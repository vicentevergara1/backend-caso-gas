package cl.duoc.gaselvolcan;

import com.fasterxml.jackson.databind.ObjectMapper;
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

/**
 * Regresión: los errores provocados por el cliente (JSON malformado, parámetro
 * con tipo incorrecto, campos fuera de rango) deben responder 400 con el
 * cuerpo { "error": "..." }, no 500 a través del manejador genérico.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ErrorHandlingIntegrationTest {
    @Autowired MockMvc http;
    private final ObjectMapper json = new ObjectMapper();

    private String adminToken() throws Exception {
        String body = "{\"email\":\"admin@duoc.cl\",\"password\":\"Admin1234\"}";
        return json.readTree(http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
    }

    private String clientToken(String email, String run) throws Exception {
        String body = "{\"run\":\"" + run + "\",\"firstName\":\"Cliente\",\"lastName\":\"Prueba\","
            + "\"email\":\"" + email + "\",\"password\":\"1234\"}";
        return json.readTree(http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
    }

    @Test void malformedJsonBodyReturnsBadRequest() throws Exception {
        http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{not-json"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Cuerpo de la solicitud inválido"));
    }

    @Test void nonNumericPathVariableReturnsBadRequest() throws Exception {
        http.perform(get("/api/v1/orders/abc").header("Authorization", "Bearer " + adminToken()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("Parámetro inválido")));
    }

    @Test void oversizedNameReturnsBadRequest() throws Exception {
        String longName = "x".repeat(200);
        String body = "{\"run\":\"30000010\",\"firstName\":\"" + longName + "\",\"lastName\":\"Prueba\","
            + "\"email\":\"cliente-largo-nombre@gmail.com\",\"password\":\"1234\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("firstName")));
    }

    @Test void orderWithNullItemReturnsBadRequest() throws Exception {
        String jwt = clientToken("null-item@gmail.com", "30000011");
        String body = "{\"items\":[null],\"name\":\"Cliente\",\"phone\":\"+56912345678\","
            + "\"email\":\"null-item@gmail.com\",\"address\":\"Calle 1\",\"commune\":\"Santiago\","
            + "\"paymentMethod\":\"cash\"}";
        http.perform(post("/api/v1/orders").header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest());
    }

    @Test void oversizedOrderAddressReturnsBadRequest() throws Exception {
        String jwt = clientToken("large-address@gmail.com", "30000012");
        String body = "{\"items\":[{\"id\":\"cilindro-5kg\",\"qty\":1}],\"name\":\"Cliente\","
            + "\"phone\":\"+56912345678\",\"email\":\"large-address@gmail.com\","
            + "\"address\":\"" + "x".repeat(301) + "\",\"commune\":\"Santiago\","
            + "\"paymentMethod\":\"cash\"}";
        http.perform(post("/api/v1/orders").header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("address")));
    }
}
