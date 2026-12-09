package cl.duoc.gaselvolcan.dispatch;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
@Entity
@Table(name = "despacho")
public class DeliveryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true) public Long orderId;
    @Column(nullable = false, length = 180) public String driverEmail;
    @Column(nullable = false, length = 402) public String address;
    @Column(nullable = false, length = 32) public String status = "ASIGNADO";
    @Column(nullable = false, precision = 12, scale = 2) public BigDecimal total;
    public Double deliveryLatitude;
    public Double deliveryLongitude;
    public Double driverLatitude;
    public Double driverLongitude;
    public Instant locationUpdatedAt;
    public Instant deliveredAt;
    public Instant paymentRegisteredAt;
    @Column(length = 32) public String paymentMethod;
    public Instant updatedAt = Instant.now();
    protected DeliveryEntity() {}
    public DeliveryEntity(Long orderId, String driverEmail, String address, BigDecimal total,
                          Double latitude, Double longitude, String paymentMethod) {
        this.orderId = orderId; this.driverEmail = driverEmail; this.address = address;
        this.total = total; this.deliveryLatitude = latitude; this.deliveryLongitude = longitude;
        this.paymentMethod = paymentMethod;
    }
}
