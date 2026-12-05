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

/**
 * Regresión: los errores provocados por el cliente (JSON malformado, parámetro
 * con tipo incorrecto, campos fuera de rango) deben responder 400 con el
 * cuerpo { "error": "..." }, no 500 a través del manejador genérico.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ErrorHandlingIntegrationTest {
    @Autowired MockMvc http;

    private String adminToken() throws Exception {
        String body = "{\"email\":\"admin@duoc.cl\",\"password\":\"Admin1234\"}";
        return new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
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
        String body = "{\"name\":\"" + longName + "\",\"email\":\"cliente-largo-nombre@gmail.com\",\"password\":\"Prueba123\"}";
        http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("name")));
    }
}
