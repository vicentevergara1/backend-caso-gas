package cl.duoc.gaselvolcan.services;

import static cl.duoc.gaselvolcan.dto.common.ValidationPatterns.IMAGE_PATTERN;

import cl.duoc.gaselvolcan.dto.product.ProductRequest;
import cl.duoc.gaselvolcan.dto.product.ProductView;
import cl.duoc.gaselvolcan.model.Category;
import cl.duoc.gaselvolcan.model.Product;
import cl.duoc.gaselvolcan.repository.CategoryRepository;
import cl.duoc.gaselvolcan.repository.ProductRepository;

import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductService {
    private final ProductRepository products;
    private final CategoryRepository categories;

    public ProductService(ProductRepository products, CategoryRepository categories) {
        this.products = products; this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<ProductView> all(boolean criticalOnly) {
        return products.findAll().stream()
            .filter(product -> !criticalOnly || product.stock <= product.criticalStock)
            .map(ProductView::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductView one(String id) {
        return ProductView.from(products.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto inexistente")));
    }

    @Transactional
    public ProductView create(ProductRequest request) {
        String code = request.code().trim();
        if (products.existsByCodeIgnoreCase(code))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un producto con ese código");
        Product product = new Product("producto-" + UUID.randomUUID(), code, "", category(request.category()),
            request.price(), 0, 0, "", "", false);
        fill(product, request);
        try {
            return ProductView.from(products.saveAndFlush(product));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un producto con ese código");
        }
    }

    @Transactional
    public ProductView update(String id, ProductRequest request) {
        Product product = products.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto inexistente"));
        String code = request.code().trim();
        products.findByCodeIgnoreCase(code)
            .filter(other -> !other.id.equals(product.id))
            .ifPresent(other -> {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya existe un producto con ese código");
            });
        fill(product, request);
        try {
            return ProductView.from(products.saveAndFlush(product));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un producto con ese código");
        }
    }

    @Transactional
    public void delete(String id) {
        Product product = products.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto inexistente"));
        products.delete(product);
    }

    private Category category(String name) {
        return categories.findByName(name)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Categoría no válida"));
    }

    private void fill(Product product, ProductRequest input) {
        String image = input.image() == null ? "" : input.image().trim();
        if (!image.isEmpty() && !image.matches(IMAGE_PATTERN))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagen inválida: usa un nombre de archivo de public/assets/images");
        String description = input.description() == null ? "" : input.description().trim();
        if (input.name().trim().length() > 100 || description.length() > 500)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Texto demasiado largo");
        product.code = input.code().trim();
        product.name = input.name().trim();
        product.category = category(input.category());
        product.price = input.price().setScale(2, RoundingMode.HALF_UP);
        product.stock = input.stock();
        product.criticalStock = input.criticalStock();
        product.image = image;
        product.description = description;
        product.featured = Boolean.TRUE.equals(input.featured());
    }
}
