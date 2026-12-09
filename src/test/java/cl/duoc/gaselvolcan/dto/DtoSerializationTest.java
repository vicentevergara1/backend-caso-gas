package cl.duoc.gaselvolcan.dto;

import cl.duoc.gaselvolcan.dto.auth.AuthResponse;
import cl.duoc.gaselvolcan.dto.common.ErrorResponse;
import cl.duoc.gaselvolcan.dto.contact.ContactView;
import cl.duoc.gaselvolcan.dto.order.OrderLineView;
import cl.duoc.gaselvolcan.dto.order.OrderView;
import cl.duoc.gaselvolcan.dto.product.CategoryView;
import cl.duoc.gaselvolcan.dto.product.ProductView;
import cl.duoc.gaselvolcan.dto.user.UserView;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class DtoSerializationTest {
    private final ObjectMapper mapper = new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void userViewSerializesContractFields() {
        JsonNode json = mapper.valueToTree(sampleUser());

        assertFields(json, "id", "run", "firstName", "lastName", "email", "birthDate",
            "region", "commune", "address", "role", "enabled");
        assertThat(json.get("id").asLong()).isEqualTo(7L);
        assertThat(json.get("birthDate").asText()).isEqualTo("1990-05-20");
        assertThat(json.has("name")).isFalse();
    }

    @Test
    void authResponseSerializesTokenAndUser() {
        JsonNode json = mapper.valueToTree(new AuthResponse("access-token", sampleUser()));

        assertFields(json, "accessToken", "user");
        assertThat(json.get("accessToken").asText()).isEqualTo("access-token");
        assertFields(json.get("user"), "id", "run", "firstName", "lastName", "email",
            "birthDate", "region", "commune", "address", "role", "enabled");
    }

    @Test
    void productAndCategoryViewsSerializeContractFields() {
        ProductView product = new ProductView("p-1", "CIL-5", "Cilindro 5 kg", "Cilindros",
            "cilindros", new BigDecimal("12990.50"), 12, 3, "cilindro.png",
            "Cilindro de gas", true);
        JsonNode json = mapper.valueToTree(product);

        assertFields(json, "id", "code", "name", "category", "categoryAnchor", "price",
            "stock", "criticalStock", "image", "description", "featured");
        assertThat(json.get("price").decimalValue()).isEqualByComparingTo("12990.50");
        assertThat(json.get("stock").asInt()).isEqualTo(12);
        assertThat(json.get("featured").asBoolean()).isTrue();

        JsonNode category = mapper.valueToTree(new CategoryView(1L, "Cilindros", "cilindros"));
        assertFields(category, "id", "name", "slug");
    }

    @Test
    void orderViewSerializesAmountsAndNestedLines() {
        OrderLineView line = new OrderLineView("p-1", "Cilindro 5 kg",
            new BigDecimal("12990.50"), 2);
        OrderView order = new OrderView(9L, "Ana Pérez", "ana@duoc.cl",
            "Av. Siempre Viva 742", "Santiago", "+56912345678", "card", "PENDIENTE",
            new BigDecimal("25981.00"), Instant.parse("2026-05-20T12:30:00Z"),
            List.of(line));
        JsonNode json = mapper.valueToTree(order);

        assertFields(json, "id", "customerName", "email", "address", "commune", "phone",
            "paymentMethod", "status", "total", "createdAt", "items");
        assertThat(json.get("total").decimalValue()).isEqualByComparingTo("25981.00");
        assertThat(json.get("createdAt").asText()).isEqualTo("2026-05-20T12:30:00Z");
        assertFields(json.get("items").get(0), "productId", "productName", "unitPrice", "quantity");
    }

    @Test
    void contactAndErrorResponsesSerializeContractFields() {
        JsonNode contact = mapper.valueToTree(new ContactView(5L,
            Instant.parse("2026-05-20T12:30:00Z"), "NUEVO"));
        assertFields(contact, "id", "createdAt", "status");
        assertThat(contact.get("status").asText()).isEqualTo("NUEVO");

        JsonNode error = mapper.valueToTree(new ErrorResponse("Datos inválidos"));
        assertFields(error, "error");
        assertThat(error.get("error").asText()).isEqualTo("Datos inválidos");
    }

    private static UserView sampleUser() {
        return new UserView(7L, "12345678", "Ana", "Pérez", "ana@duoc.cl",
            LocalDate.of(1990, 5, 20), "Metropolitana", "Santiago",
            "Av. Siempre Viva 742", "CLIENTE", true);
    }

    private static void assertFields(JsonNode node, String... expected) {
        List<String> fields = new ArrayList<>();
        node.fieldNames().forEachRemaining(fields::add);
        assertThat(fields).containsExactlyInAnyOrder(expected);
    }
}
