package cl.duoc.gaselvolcan;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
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
class ProductIntegrationTest {
    @Autowired MockMvc http;
    private final ObjectMapper json = new ObjectMapper();

    private String adminToken() throws Exception {
        return json.readTree(http.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@duoc.cl\",\"password\":\"Admin1234\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
    }

    private String code(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String productBody(String code, String price, int stock, int criticalStock, String image) {
        return productBody(code, price, stock, criticalStock, image, "Descripción opcional");
    }

    private String productBody(String code, String price, int stock, int criticalStock,
                               String image, String description) {
        return "{\"code\":\"" + code + "\",\"name\":\"Producto de prueba\",\"category\":\"Cilindros\","
            + "\"price\":" + price + ",\"stock\":" + stock + ",\"criticalStock\":" + criticalStock
            + (image == null ? "" : ",\"image\":\"" + image + "\"")
            + (description == null ? "" : ",\"description\":\"" + description + "\"")
            + ",\"featured\":false}";
    }

    private JsonNode createProduct(String token, String code, String price, int stock,
                                   int criticalStock, String image) throws Exception {
        String response = http.perform(post("/api/v1/products").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(productBody(code, price, stock, criticalStock, image)))
            .andExpect(status().isCreated()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response);
    }

    @Test void adminCreatesProductWithCodeAndDecimalPrice() throws Exception {
        JsonNode product = createProduct(adminToken(), code("TST"), "1234.56", 10, 2, "5kg.png");
        org.assertj.core.api.Assertions.assertThat(product.get("code").asText()).startsWith("TST-");
        org.assertj.core.api.Assertions.assertThat(product.get("price").decimalValue())
            .isEqualByComparingTo("1234.56");
        org.assertj.core.api.Assertions.assertThat(product.get("criticalStock").asInt()).isEqualTo(2);
        org.assertj.core.api.Assertions.assertThat(product.get("description").asText())
            .isEqualTo("Descripción opcional");
    }

    @Test void duplicateCodeReturnsConflict() throws Exception {
        String token = adminToken();
        String code = code("DUP");
        createProduct(token, code, "100.00", 1, 1, "5kg.png");
        http.perform(post("/api/v1/products").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(productBody(code.toLowerCase(), "200.00", 1, 1, "5kg.png")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("Ya existe un producto con ese código"));
    }

    @Test void invalidImageReturnsBadRequest() throws Exception {
        http.perform(post("/api/v1/products").header("Authorization", "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(productBody(code("IMG"), "100.00", 1, 1, "https://example.com/foto.png")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value(containsString("Imagen inválida")));
    }

    @Test void priceWithMoreThanTwoDecimalsReturnsBadRequest() throws Exception {
        http.perform(post("/api/v1/products").header("Authorization", "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(productBody(code("DEC"), "10.123", 1, 1, "5kg.png")))
            .andExpect(status().isBadRequest());
    }

    @Test void zeroPriceIsValid() throws Exception {
        String body = productBody(code("ZERO"), "0.00", 0, 0, null, null);
        JsonNode product = json.readTree(http.perform(post("/api/v1/products")
                .header("Authorization", "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8));
        org.assertj.core.api.Assertions.assertThat(product.get("price").decimalValue())
            .isEqualByComparingTo("0.00");
        org.assertj.core.api.Assertions.assertThat(product.get("image").asText()).isEmpty();
        org.assertj.core.api.Assertions.assertThat(product.get("description").asText()).isEmpty();
    }

    @Test void criticalStockFilterReturnsOnlyLowStockProducts() throws Exception {
        String token = adminToken();
        JsonNode critical = createProduct(token, code("CRI"), "100.00", 1, 5, "5kg.png");
        JsonNode healthy = createProduct(token, code("OK"), "100.00", 10, 5, "5kg.png");
        String response = http.perform(get("/api/v1/products").param("criticalStock", "true"))
            .andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
        JsonNode list = json.readTree(response);
        org.assertj.core.api.Assertions.assertThat(list.findValuesAsText("id"))
            .contains(critical.get("id").asText())
            .doesNotContain(healthy.get("id").asText());
    }

    @Test void clientCannotCreateProducts() throws Exception {
        String register = "{\"run\":\"30000200\",\"firstName\":\"Cliente\",\"lastName\":\"Producto\","
            + "\"email\":\"cliente-producto@gmail.com\",\"password\":\"1234\"}";
        String token = json.readTree(http.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(register))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
        http.perform(post("/api/v1/products").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(productBody(code("NOP"), "100.00", 1, 1, "5kg.png")))
            .andExpect(status().isForbidden());
    }
}
