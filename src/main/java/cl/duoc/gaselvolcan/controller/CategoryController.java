package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.product.CategoryView;
import cl.duoc.gaselvolcan.repository.CategoryRepository;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/categories")
@SecurityRequirement(name = "bearerAuth")
public class CategoryController {
    private final CategoryRepository categories;
    public CategoryController(CategoryRepository categories) { this.categories = categories; }
    @GetMapping public List<CategoryView> all() {
        return categories.findAll().stream().map(c -> new CategoryView(c.id, c.name, c.slug)).toList();
    }
}
