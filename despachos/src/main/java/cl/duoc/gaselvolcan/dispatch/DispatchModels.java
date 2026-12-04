package cl.duoc.gaselvolcan.dispatch;

import jakarta.validation.constraints.*;
import java.time.Instant;

public final class DispatchModels {
    private DispatchModels() {}
    public record Assignment(@NotNull @Positive Long orderId, @NotBlank String driverEmail,
                             @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
                             @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude) {}
    public record Location(@NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
                           @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude) {}
    public record Status(@NotBlank String status, boolean paymentConfirmed) {}
    public record DeliveryView(Long id, Long orderId, String driverEmail, String address,
             String status, int total, Double deliveryLatitude, Double deliveryLongitude,
             Double driverLatitude, Double driverLongitude, Instant locationUpdatedAt,
             Instant deliveredAt, Instant paymentRegisteredAt, String paymentMethod, Instant updatedAt) {
        public static DeliveryView of(DeliveryEntity d) { return new DeliveryView(d.id, d.orderId,
            d.driverEmail, d.address, d.status, d.total, d.deliveryLatitude,
            d.deliveryLongitude, d.driverLatitude, d.driverLongitude,
            d.locationUpdatedAt, d.deliveredAt, d.paymentRegisteredAt, d.paymentMethod, d.updatedAt); }
    }
    public record OrderInfo(Long id, String email, String address, String commune, int total, String paymentMethod) {}
    public record UserInfo(Long id, String email, String role, boolean enabled) {}
    public record ErrorInfo(String error) {}
}
