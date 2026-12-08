package cl.duoc.gaselvolcan.dto;

import cl.duoc.gaselvolcan.model.OrderEntity;
import cl.duoc.gaselvolcan.model.Product;
import cl.duoc.gaselvolcan.model.UserAccount;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class ApiModels {
    private ApiModels() {}

    public record RegisterRequest(@NotBlank @Size(min = 2, max = 50) String name, @Email @NotBlank @Size(max = 100) String email,
                                  @NotBlank @Size(min = 8, max = 72) String password) {}
    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
    public record UserView(Long id, String name, String email, String role, boolean enabled) {
        public static UserView from(UserAccount user) {
            return new UserView(user.id, user.name, user.email, user.role.name().replace("ROLE_", ""), user.enabled);
        }
    }
    public record AdminCreateUser(@NotBlank @Size(max = 120) String name,
        @Email @NotBlank String email, @NotBlank @Size(min = 8) String password,
        @NotBlank String role) {}
    public record AdminUpdateUser(@Size(max = 120) String name, @Email String email,
        @Size(min = 8) String password, String role, Boolean enabled) {}
    public record OrderStatusRequest(@NotBlank String status) {}
    public record AuthResponse(String accessToken, UserView user) {}
    public record CategoryRequest(@NotBlank @Size(max = 80) String name,
        @NotBlank @Size(max = 80) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String slug) {}
    public record CategoryView(Long id, String name, String slug) {}
    public record ProductRequest(@NotBlank String name, @NotBlank String category,
                                 @NotNull @Min(1) Integer price, @NotBlank String image,
                                 @NotBlank String description, Boolean featured,
                                 @NotNull @Min(0) Integer stock) {}
    public record ProductView(String id, String name, String category, String categoryAnchor,
                              int price, int stock, String image, String description, boolean featured) {
        public static ProductView from(Product product) {
            return new ProductView(product.id, product.name, product.category.name,
                product.category.slug, product.price, product.stock, product.image,
                product.description, product.featured);
        }
    }
    public record CartLine(@NotBlank String id, @NotNull @Min(1) @Max(50) Integer qty) {}
    public record OrderRequest(@NotEmpty @Size(max = 50) List<@NotNull @Valid CartLine> items,
                               @NotBlank @Size(max = 100) String name, @NotBlank @Size(max = 18) String phone,
                               @Email @NotBlank @Size(max = 100) String email,
                               @NotBlank @Size(max = 255) String address,
                               @NotBlank @Size(max = 100) String commune,
                               @NotBlank @Pattern(regexp = "cash") String paymentMethod) {}
    public record OrderLineView(String productId, String productName, int unitPrice, int quantity) {}
    public record OrderView(Long id, String customerName, String email, String address,
                            String commune, String phone, String paymentMethod, String status,
                            int total, Instant createdAt, List<OrderLineView> items) {
        public static OrderView from(OrderEntity order) {
            return new OrderView(order.id, order.customerName, order.email, order.address,
                order.commune, order.phone, order.paymentMethod, order.status,
                order.total, order.createdAt, order.items.stream()
                    .map(item -> new OrderLineView(item.productId, item.productName,
                        item.unitPrice, item.quantity)).toList());
        }
    }
    public record ErrorResponse(String error) {}
}
