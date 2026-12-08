package cl.duoc.gaselvolcan.model;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "boleta")
public class OrderEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id")
    public UserAccount user;

    @Column(nullable = false)
    public Instant createdAt = Instant.now();

    @Column(nullable = false, length = 100)
    public String customerName;

    @Column(nullable = false, length = 20)
    public String phone;

    @Column(nullable = false, length = 100)
    public String email;

    @Column(nullable = false, length = 300)
    public String address;

    @Column(nullable = false, length = 100)
    public String commune;

    @Column(nullable = false, length = 20)
    public String paymentMethod;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 25)
    public OrderStatus status = OrderStatus.PENDIENTE;

    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal total;

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    public List<OrderLine> items = new ArrayList<>();

    public OrderEntity() {}
}
