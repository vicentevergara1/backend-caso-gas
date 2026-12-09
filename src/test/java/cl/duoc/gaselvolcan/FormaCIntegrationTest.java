package cl.duoc.gaselvolcan;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "app.public-store=false",
    "spring.datasource.url=jdbc:h2:mem:gas_forma_c;MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FormaCIntegrationTest {
    @Autowired MockMvc http;
    @Autowired ObjectMapper json;

    @Test
    void storeRequiresSessionAndOperatorCanListOnlyActiveDrivers() throws Exception {
        http.perform(get("/api/v1/products")).andExpect(status().isUnauthorized());
        http.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());

        String admin = login("admin@duoc.cl", "Admin1234");
        String operatorEmail = "operadora-evaluacion@gmail.com";
        String driverEmail = "repartidor-evaluacion@gmail.com";
        create(admin, operatorEmail, "OPERADORA");
        long driver = create(admin, driverEmail, "REPARTIDOR").get("id").asLong();
        String operator = login(operatorEmail, "Prueba123");
        String driverToken = login(driverEmail, "Prueba123");

        http.perform(get("/api/v1/staff/drivers").header("Authorization", operator))
            .andExpect(status().isOk()).andExpect(jsonPath("$[*].email", hasItem(driverEmail)));
        http.perform(get("/api/v1/admin/users").header("Authorization", operator))
            .andExpect(status().isForbidden());

        http.perform(patch("/api/v1/admin/users/{id}/active", driver).header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        http.perform(get("/api/v1/auth/me").header("Authorization", driverToken))
            .andExpect(status().isUnauthorized());
        loginRequest(driverEmail, "Prueba123").andExpect(status().isUnauthorized());
        http.perform(get("/api/v1/staff/drivers").header("Authorization", operator))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void sellerCanReadOrdersButCannotChangeStatus() throws Exception {
        String seller = login("vendedor@duoc.cl", "Vendedor12");
        http.perform(get("/api/v1/orders").header("Authorization", seller))
            .andExpect(status().isOk());
        http.perform(patch("/api/v1/orders/1/status").header("Authorization", seller)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELADO\"}"))
            .andExpect(status().isForbidden());
    }

    private String login(String email, String password) throws Exception {
        return "Bearer " + json.readTree(loginRequest(email, password).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString()).get("accessToken").asText();
    }

    private ResultActions loginRequest(String email, String password) throws Exception {
        return http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(json.createObjectNode().put("email", email).put("password", password).toString()));
    }

    private JsonNode create(String auth, String email, String role) throws Exception {
        return json.readTree(http.perform(post("/api/v1/admin/users").header("Authorization", auth)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.createObjectNode().put("firstName", "Usuario de prueba")
                .put("email", email).put("role", role).put("password", "Prueba123").toString()))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }
}
