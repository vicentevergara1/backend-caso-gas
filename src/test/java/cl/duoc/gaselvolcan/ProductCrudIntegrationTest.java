package cl.duoc.gaselvolcan;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProductCrudIntegrationTest {
    @Autowired MockMvc http;
    @Autowired ObjectMapper mapper;

    @Test
    void administradorPuedeCrearConsultarActualizarYEliminarUnProducto() throws Exception {
        String login = "{\"email\":\"admin@test.cl\",\"password\":\"PruebaSegura123!\"}";
        String loginJson = http.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(login))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = mapper.readTree(loginJson).path("accessToken").asText();
        assertNotNull(token);

        String createBody = """
            {
              "name":"Producto para integración",
              "category":"Cilindros",
              "price":5000,
              "stock":10,
              "image":"5kg.png",
              "description":"Producto creado para comprobar las operaciones REST",
              "featured":false
            }
            """;
        String createJson = http.perform(post("/api/v1/products")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(createBody))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = mapper.readTree(createJson).path("id").asText();

        http.perform(get("/api/v1/products/{id}", id)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.price").value(5000));

        String updateBody = createBody.replace("\"price\":5000", "\"price\":6200");
        String updatedJson = http.perform(put("/api/v1/products/{id}", id)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(updateBody))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode updated = mapper.readTree(updatedJson);
        assertEquals(6200, updated.path("price").asInt());

        http.perform(delete("/api/v1/products/{id}", id)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isNoContent());
        http.perform(get("/api/v1/products/{id}", id)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isNotFound());
    }
}
