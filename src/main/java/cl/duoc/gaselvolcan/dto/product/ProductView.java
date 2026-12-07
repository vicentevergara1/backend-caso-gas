package cl.duoc.gaselvolcan.dto.product;

import cl.duoc.gaselvolcan.model.Product;

import java.math.BigDecimal;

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
