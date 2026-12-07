package cl.duoc.gaselvolcan.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "producto")
public class Product {
    @Id @Column(length = 90)
    public String id;

    @Column(nullable = false, unique = true, length = 50)
    public String code;

    @Column(nullable = false, length = 100)
    public String name;

    @ManyToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "categoria_id")
    public Category category;

    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal price;

    @Column(nullable = false)
    public int stock;

    @Column(nullable = false)
    public int criticalStock;

    @Column(nullable = false, length = 120)
    public String image;

    @Column(nullable = false, length = 500)
    public String description;

    @Column(nullable = false)
    public boolean featured;

    protected Product() {}

    public Product(String id, String code, String name, Category category, BigDecimal price,
                   int stock, int criticalStock, String image, String description, boolean featured) {
        this.id = id; this.code = code; this.name = name; this.category = category; this.price = price;
        this.stock = stock; this.criticalStock = criticalStock; this.image = image;
        this.description = description; this.featured = featured;
    }
}
