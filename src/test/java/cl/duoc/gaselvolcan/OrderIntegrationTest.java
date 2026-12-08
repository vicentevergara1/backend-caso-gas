package cl.duoc.gaselvolcan;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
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
class OrderIntegrationTest {
    @Autowired MockMvc http;
    private final ObjectMapper json = new ObjectMapper();

    private String token(String email, String password) throws Exception {
        return json.readTree(http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
    }

    private String adminToken() throws Exception { return token("admin@duoc.cl", "Admin1234"); }

    private String clientToken(String email, String run) throws Exception {
        String body = "{\"run\":\"" + run + "\",\"firstName\":\"Cliente\",\"lastName\":\"Pedido\","
            + "\"email\":\"" + email + "\",\"password\":\"1234\"}";
        return json.readTree(http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
    }

    private JsonNode createProduct(String token, int stock) throws Exception {
        return createProduct(token, stock, "1234.56");
    }

    private JsonNode createProduct(String token, int stock, String price) throws Exception {
        String code = "ORD-" + UUID.randomUUID().toString().substring(0, 8);
        String body = "{\"code\":\"" + code + "\",\"name\":\"Cilindro de pedido\",\"category\":\"Cilindros\","
            + "\"price\":" + price + ",\"stock\":" + stock + ",\"criticalStock\":1,\"image\":\"5kg.png\"}";
        return json.readTree(http.perform(post("/api/v1/products").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private String orderBody(String productId, int qty, String email, String address) {
        return "{\"items\":[{\"id\":\"" + productId + "\",\"qty\":" + qty + "}],"
            + "\"name\":\"Cliente Pedido\",\"phone\":\"+56912345678\","
            + "\"email\":\"" + email + "\",\"address\":\"" + address + "\","
            + "\"commune\":\"Santiago\",\"paymentMethod\":\"cash\"}";
    }

    @Test void orderCalculatesDecimalTotalAndDecrementsStock() throws Exception {
        String admin = adminToken();
        JsonNode product = createProduct(admin, 10);
        String productId = product.get("id").asText();
        String client = clientToken("pedido-total@gmail.com", "30000300");

        String response = http.perform(post("/api/v1/orders").header("Authorization", "Bearer " + client)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderBody(productId, 2, "pedido-total@gmail.com", "Calle 1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDIENTE"))
            .andExpect(jsonPath("$.total").value(2469.12))
            .andExpect(jsonPath("$.items[0].unitPrice").value(1234.56))
            .andReturn().getResponse().getContentAsString();
        long orderId = json.readTree(response).get("id").asLong();

        http.perform(get("/api/v1/products/" + productId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stock").value(8));
        http.perform(get("/api/v1/orders/mine").header("Authorization", "Bearer " + client))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == " + orderId + ")]").exists());
    }

    @Test void adminChangesStatusAndInvalidTransitionReturnsConflict() throws Exception {
        String admin = adminToken();
        JsonNode product = createProduct(admin, 5);
        String client = clientToken("pedido-estado@gmail.com", "30000301");
        String body = orderBody(product.get("id").asText(), 1, "pedido-estado@gmail.com", "Calle 2");
        long orderId = json.readTree(http.perform(post("/api/v1/orders")
                .header("Authorization", "Bearer " + client).contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("id").asLong();

        http.perform(patch("/api/v1/orders/" + orderId + "/status")
                .header("Authorization", "Bearer " + admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"EN_PREPARACION\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("EN_PREPARACION"));

        http.perform(patch("/api/v1/orders/" + orderId + "/status")
                .header("Authorization", "Bearer " + admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ENTREGADO\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value(containsString("Transición")));

        http.perform(patch("/api/v1/orders/" + orderId + "/status")
                .header("Authorization", "Bearer " + client).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ENVIADO\"}"))
            .andExpect(status().isForbidden());
    }

    @Test void insufficientStockReturnsConflict() throws Exception {
        String admin = adminToken();
        JsonNode product = createProduct(admin, 1);
        String client = clientToken("pedido-stock@gmail.com", "30000302");
        http.perform(post("/api/v1/orders").header("Authorization", "Bearer " + client)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderBody(product.get("id").asText(), 2, "pedido-stock@gmail.com", "Calle 3")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value(containsString("Stock insuficiente")));
    }

    @Test void unknownStatusReturnsBadRequest() throws Exception {
        http.perform(patch("/api/v1/orders/1/status").header("Authorization", "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"VOLANDO\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Cuerpo de la solicitud inválido"));
    }

    @Test void unknownProductReturnsBadRequest() throws Exception {
        String client = clientToken("pedido-inexistente@gmail.com", "30000303");
        http.perform(post("/api/v1/orders").header("Authorization", "Bearer " + client)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderBody("no-existe", 1, "pedido-inexistente@gmail.com", "Calle 4")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("Producto no disponible")));
    }

    @Test void cancellingOrderRestoresStockOnlyOnce() throws Exception {
        String admin = adminToken();
        JsonNode product = createProduct(admin, 10);
        String productId = product.get("id").asText();
        String client = clientToken("pedido-cancelado@gmail.com", "30000304");

        String response = http.perform(post("/api/v1/orders").header("Authorization", "Bearer " + client)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderBody(productId, 2, "pedido-cancelado@gmail.com", "Calle 5")))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        long orderId = json.readTree(response).get("id").asLong();

        http.perform(get("/api/v1/products/" + productId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stock").value(8));

        http.perform(patch("/api/v1/orders/" + orderId + "/status")
                .header("Authorization", "Bearer " + admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELADO\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELADO"));

        http.perform(get("/api/v1/products/" + productId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stock").value(10));

        http.perform(patch("/api/v1/orders/" + orderId + "/status")
                .header("Authorization", "Bearer " + admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELADO\"}"))
            .andExpect(status().isOk());

        http.perform(get("/api/v1/products/" + productId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stock").value(10));
    }

    @Test void totalAboveDatabasePrecisionIsRejected() throws Exception {
        String admin = adminToken();
        JsonNode product = createProduct(admin, 100, "9999999999.99");
        String client = clientToken("pedido-maximo@gmail.com", "30000305");

        http.perform(post("/api/v1/orders").header("Authorization", "Bearer " + client)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderBody(product.get("id").asText(), 50, "pedido-maximo@gmail.com", "Calle 6")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("máximo")));

        http.perform(get("/api/v1/products/" + product.get("id").asText()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stock").value(100));
    }
}
