package cl.duoc.gaselvolcan;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserAdminIntegrationTest {
    @Autowired MockMvc http;
    private final ObjectMapper json = new ObjectMapper();

    private JsonNode login(String email, String password) throws Exception {
        return json.readTree(http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private String adminToken() throws Exception {
        return login("admin@duoc.cl", "Admin1234").get("accessToken").asText();
    }

    private Cookie refreshCookie(String email, String password) throws Exception {
        MvcResult result = http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk()).andReturn();
        String setCookie = result.getResponse().getHeader("Set-Cookie");
        String value = setCookie.substring("gas_refresh=".length(), setCookie.indexOf(';'));
        return new Cookie("gas_refresh", value);
    }

    private String userBody(String run, String firstName, String email, String role, String password) {
        return "{\"run\":\"" + run + "\",\"firstName\":\"" + firstName + "\",\"lastName\":\"Apellido\","
            + "\"email\":\"" + email + "\",\"birthDate\":\"1995-03-10\",\"region\":\"Metropolitana\","
            + "\"commune\":\"Maipú\",\"address\":\"Av. Pajaritos 123\",\"role\":\"" + role + "\""
            + (password == null ? "" : ",\"password\":\"" + password + "\"") + "}";
    }

    @Test void adminCanCreateUpdateAndDeleteUser() throws Exception {
        String admin = adminToken();
        String response = http.perform(post("/api/v1/admin/users").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody("30000400", "Ana", "ana-admin@gmail.com", "VENDEDOR", "1234")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("VENDEDOR"))
            .andExpect(jsonPath("$.firstName").value("Ana"))
            .andExpect(jsonPath("$.run").value("30000400"))
            .andReturn().getResponse().getContentAsString();
        long id = json.readTree(response).get("id").asLong();

        http.perform(put("/api/v1/admin/users/" + id).header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody("30000400", "Ana María", "ana-admin@gmail.com", "VENDEDOR", null)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.firstName").value("Ana María"));

        http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ana-admin@gmail.com\",\"password\":\"1234\"}"))
            .andExpect(status().isOk());

        http.perform(delete("/api/v1/admin/users/" + id).header("Authorization", "Bearer " + admin))
            .andExpect(status().isNoContent());
    }

    @Test void duplicateEmailAndRunReturnConflict() throws Exception {
        String admin = adminToken();
        http.perform(post("/api/v1/admin/users").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody("30000410", "Duplicado", "usuario-dup@gmail.com", "CLIENTE", "1234")))
            .andExpect(status().isCreated());

        http.perform(post("/api/v1/admin/users").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody("30000411", "Duplicado", "usuario-dup@gmail.com", "CLIENTE", "1234")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("El correo ya está registrado"));

        http.perform(post("/api/v1/admin/users").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody("30000410", "Duplicado", "usuario-dup-dos@gmail.com", "CLIENTE", "1234")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("El RUN ya está registrado"));
    }

    @Test void adminCannotDeleteOwnAccount() throws Exception {
        JsonNode login = login("admin@duoc.cl", "Admin1234");
        long id = login.get("user").get("id").asLong();
        http.perform(delete("/api/v1/admin/users/" + id)
                .header("Authorization", "Bearer " + login.get("accessToken").asText()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("No puedes eliminar tu propia cuenta"));
    }

    @Test void lastAdminCannotLoseAdminRole() throws Exception {
        JsonNode login = login("admin@duoc.cl", "Admin1234");
        long id = login.get("user").get("id").asLong();
        http.perform(put("/api/v1/admin/users/" + id)
                .header("Authorization", "Bearer " + login.get("accessToken").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody("11111111", "Administrador", "admin@duoc.cl", "CLIENTE", null)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value(containsString("último administrador")));
    }

    @Test void deleteUserWithOrdersReturnsConflict() throws Exception {
        String admin = adminToken();
        String response = http.perform(post("/api/v1/admin/users").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody("30000420", "Con", "usuario-pedidos@gmail.com", "CLIENTE", "1234")))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(response).get("id").asLong();
        String client = login("usuario-pedidos@gmail.com", "1234").get("accessToken").asText();

        String product = "{\"code\":\"USR-ORD-1\",\"name\":\"Producto usuario\",\"category\":\"Cilindros\","
            + "\"price\":100.00,\"stock\":5,\"criticalStock\":1,\"image\":\"5kg.png\"}";
        String productResponse = http.perform(post("/api/v1/products").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(product))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String productId = json.readTree(productResponse).get("id").asText();

        String order = "{\"items\":[{\"id\":\"" + productId + "\",\"qty\":1}],"
            + "\"name\":\"Con Pedido\",\"phone\":\"+56912345678\","
            + "\"email\":\"usuario-pedidos@gmail.com\",\"address\":\"Calle 5\","
            + "\"commune\":\"Santiago\",\"paymentMethod\":\"cash\"}";
        http.perform(post("/api/v1/orders").header("Authorization", "Bearer " + client)
                .contentType(MediaType.APPLICATION_JSON).content(order))
            .andExpect(status().isCreated());

        http.perform(delete("/api/v1/admin/users/" + id).header("Authorization", "Bearer " + admin))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("El usuario tiene pedidos asociados"));
    }

    @Test void updatingPasswordRevokesRefreshSessions() throws Exception {
        String admin = adminToken();
        String email = "revocar-sesion@gmail.com";
        String response = http.perform(post("/api/v1/admin/users").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody("30000440", "Sesión", email, "CLIENTE", "1234")))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(response).get("id").asLong();
        Cookie cookie = refreshCookie(email, "1234");

        http.perform(put("/api/v1/admin/users/" + id).header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody("30000440", "Sesión", email, "CLIENTE", "5678")))
            .andExpect(status().isOk());

        http.perform(post("/api/v1/auth/refresh").cookie(cookie)
                .header("Origin", "http://localhost:5173"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("Sesión inválida"));
    }

    @Test void clientCannotAccessAdminUsers() throws Exception {
        String register = "{\"run\":\"30000430\",\"firstName\":\"Cliente\",\"lastName\":\"Admin\","
            + "\"email\":\"cliente-admin@gmail.com\",\"password\":\"1234\"}";
        String client = json.readTree(http.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(register))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
        http.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + client))
            .andExpect(status().isForbidden());
    }
}
