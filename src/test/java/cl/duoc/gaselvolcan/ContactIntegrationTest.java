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
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ContactIntegrationTest {
    @Autowired MockMvc http;
    @Autowired ObjectMapper json;

    private String loginToken(String email, String password) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
        return json.readTree(http.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
    }

    private String adminToken() throws Exception {
        return loginToken("admin@duoc.cl", "Admin1234");
    }

    private String clientToken() throws Exception {
        String email = "contacto-cliente-" + System.nanoTime() + "@gmail.com";
        String body = "{\"firstName\":\"Cliente\",\"email\":\"" + email
            + "\",\"password\":\"1234\"}";
        return json.readTree(http.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
    }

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

    @Test void adminCanListContactMessages() throws Exception {
        String email = "admin-lista-" + System.nanoTime() + "@gmail.com";
        String body = "{\"name\":\"Consulta Admin\",\"email\":\"" + email
            + "\",\"comment\":\"Mensaje visible para administración\"}";
        http.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated());

        http.perform(get("/api/v1/admin/contact?page=0&size=20")
                .header("Authorization", "Bearer " + adminToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].email", hasItem(email)))
            .andExpect(jsonPath("$.content[*].name", hasItem("Consulta Admin")))
            .andExpect(jsonPath("$.content[*].comment",
                hasItem("Mensaje visible para administración")))
            .andExpect(jsonPath("$.content[*].status", hasItem("NUEVO")))
            .andExpect(jsonPath("$.totalElements").isNumber());
    }

    @Test void adminContactListIsPaginated() throws Exception {
        http.perform(get("/api/v1/admin/contact?page=0&size=1")
                .header("Authorization", "Bearer " + adminToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.size").value(1))
            .andExpect(jsonPath("$.number").value(0));
    }

    @Test void anonymousCannotListContactMessages() throws Exception {
        http.perform(get("/api/v1/admin/contact"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("No autenticado"));
    }

    @Test void clientCannotListContactMessages() throws Exception {
        http.perform(get("/api/v1/admin/contact")
                .header("Authorization", "Bearer " + clientToken()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("No autorizado"));
    }
}
