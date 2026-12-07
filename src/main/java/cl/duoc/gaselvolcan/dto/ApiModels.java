package cl.duoc.gaselvolcan.dto;

import cl.duoc.gaselvolcan.model.ContactMessage;
import cl.duoc.gaselvolcan.model.OrderEntity;
import cl.duoc.gaselvolcan.model.OrderStatus;
import cl.duoc.gaselvolcan.model.Product;
import cl.duoc.gaselvolcan.model.UserAccount;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ApiModels {
    public static final String ALLOWED_EMAIL_DOMAINS =
        "(?i)^[A-Z0-9._%+-]+@(duoc\\.cl|profesor\\.duoc\\.cl|gmail\\.com)$";
    public static final String RUN_PATTERN = "^\\d{7,9}$";
    public static final String IMAGE_PATTERN = "^[A-Za-z0-9._-]{1,100}\\.(png|jpe?g|webp|avif)$";
    public static final String ROLE_PATTERN = "^(ADMIN|VENDEDOR|CLIENTE)$";

    private ApiModels() {}

    public record RegisterRequest(
        @NotBlank @Pattern(regexp = RUN_PATTERN, message = "RUN inválido") String run,
        @NotBlank @Size(max = 50) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(max = 100) @Email
        @Pattern(regexp = ALLOWED_EMAIL_DOMAINS, message = "Dominio de correo no permitido")
        String email,
        @NotBlank @Size(min = 4, max = 10) String password,
        @PastOrPresent(message = "La fecha de nacimiento no puede ser futura") LocalDate birthDate,
        @Size(max = 100) String region,
        @Size(max = 100) String commune,
        @Size(max = 300) String address) {}

    public record LoginRequest(
        @NotBlank @Size(max = 100) @Email
        @Pattern(regexp = ALLOWED_EMAIL_DOMAINS, message = "Dominio de correo no permitido")
        String email,
        @NotBlank @Size(min = 4, max = 10) String password) {}

    public record UserView(Long id, String run, String firstName, String lastName,
                           String email, LocalDate birthDate, String region,
                           String commune, String address, String role) {
        public static UserView from(UserAccount user) {
            return new UserView(user.id, user.run, user.firstName, user.lastName, user.email,
                user.birthDate, user.region, user.commune, user.address,
                user.role.name().replace("ROLE_", ""));
        }
    }

    public record AuthResponse(String accessToken, UserView user) {}

    public record CategoryView(Long id, String name, String slug) {}

    public record ProductRequest(
        @NotBlank @Size(min = 3, max = 50) String code,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 80) String category,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull @Min(0) Integer stock,
        @NotNull @Min(0) Integer criticalStock,
        @Size(max = 120) String image,
        @Size(max = 500) String description,
        Boolean featured) {}

    public record ProductView(String id, String code, String name, String category,
                              String categoryAnchor, BigDecimal price, int stock,
                              int criticalStock, String image, String description,
                              boolean featured) {
        public static ProductView from(Product product) {
            return new ProductView(product.id, product.code, product.name, product.category.name,
                product.category.slug, product.price, product.stock, product.criticalStock,
                product.image, product.description, product.featured);
        }
    }

    public record CartLine(@NotBlank @Size(max = 90) String id,
                           @NotNull @Min(1) @Max(50) Integer qty) {}

    public record OrderRequest(
        @NotEmpty @Size(max = 50) List<@NotNull @Valid CartLine> items,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 20)
        @Pattern(regexp = "^[+0-9 ()-]{8,20}$", message = "Teléfono inválido") String phone,
        @NotBlank @Size(max = 100) @Email
        @Pattern(regexp = ALLOWED_EMAIL_DOMAINS, message = "Dominio de correo no permitido")
        String email,
        @NotBlank @Size(max = 300) String address,
        @NotBlank @Size(max = 100) String commune,
        @NotBlank @Pattern(regexp = "card|transfer|cash", message = "Método de pago inválido")
        String paymentMethod) {
        public OrderRequest {
            items = items == null ? null : List.copyOf(items);
        }
    }

    public record OrderLineView(String productId, String productName,
                                BigDecimal unitPrice, int quantity) {}

    public record OrderView(Long id, String customerName, String email, String address,
                            String commune, String phone, String paymentMethod, String status,
                            BigDecimal total, Instant createdAt, List<OrderLineView> items) {
        public OrderView {
            items = items == null ? List.of() : List.copyOf(items);
        }
        public static OrderView from(OrderEntity order) {
            return new OrderView(order.id, order.customerName, order.email, order.address,
                order.commune, order.phone, order.paymentMethod, order.status.name(),
                order.total, order.createdAt, order.items.stream()
                    .map(item -> new OrderLineView(item.productId, item.productName,
                        item.unitPrice, item.quantity)).toList());
        }
    }

    public record OrderStatusRequest(@NotNull OrderStatus status) {}

    public record AdminUserRequest(
        @NotBlank @Pattern(regexp = RUN_PATTERN, message = "RUN inválido") String run,
        @NotBlank @Size(max = 50) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(max = 100) @Email
        @Pattern(regexp = ALLOWED_EMAIL_DOMAINS, message = "Dominio de correo no permitido")
        String email,
        @Size(min = 4, max = 10) String password,
        @PastOrPresent(message = "La fecha de nacimiento no puede ser futura") LocalDate birthDate,
        @Size(max = 100) String region,
        @Size(max = 100) String commune,
        @Size(max = 300) String address,
        @NotBlank @Pattern(regexp = ROLE_PATTERN, message = "Rol inválido") String role) {}

    public record ContactRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 100) @Email
        @Pattern(regexp = ALLOWED_EMAIL_DOMAINS, message = "Dominio de correo no permitido")
        String email,
        @NotBlank @Size(max = 500) String comment) {}

    public record ContactView(Long id, Instant createdAt, String status) {
        public static ContactView from(ContactMessage message) {
            return new ContactView(message.id, message.createdAt, message.status);
        }
    }

    public record ErrorResponse(String error) {}
}
