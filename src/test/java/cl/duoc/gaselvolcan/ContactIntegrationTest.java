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
class ContactIntegrationTest {
    @Autowired MockMvc http;

    @Test void publicContactRequestIsStored() throws Exception {
        String body = "{\"name\":\"Juan Pérez\",\"email\":\"juan-contacto@gmail.com\","
            + "\"comment\":\"Consulta por cilindro de 15 kg\"}";
        http.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.createdAt").exists())
            .andExpect(jsonPath("$.status").value("NUEVO"));
    }

    @Test void invalidEmailDomainReturnsBadRequest() throws Exception {
        String body = "{\"name\":\"Juan Pérez\",\"email\":\"juan@test.cl\",\"comment\":\"Consulta\"}";
        http.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("Dominio")));
    }

    @Test void oversizedCommentReturnsBadRequest() throws Exception {
        String body = "{\"name\":\"Juan Pérez\",\"email\":\"juan-contacto@gmail.com\","
            + "\"comment\":\"" + "x".repeat(501) + "\"}";
        http.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("comment")));
    }

    @Test void emptyNameReturnsBadRequest() throws Exception {
        String body = "{\"name\":\"\",\"email\":\"juan-contacto@gmail.com\",\"comment\":\"Consulta\"}";
        http.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest());
    }
}
