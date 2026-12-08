package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.ApiModels.CategoryRequest;
import cl.duoc.gaselvolcan.dto.ApiModels.CategoryView;
import cl.duoc.gaselvolcan.services.CategoryService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/categories")
@SecurityRequirement(name = "bearerAuth")
public class CategoryController {
    private final CategoryService categories;

    public CategoryController(CategoryService categories) {
        this.categories = categories;
    }

    @GetMapping
    public List<CategoryView> all() { return categories.all(); }

    @GetMapping("/{id}")
    public CategoryView one(@PathVariable Long id) { return categories.one(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryView create(@Valid @RequestBody CategoryRequest input) { return categories.create(input); }

    @PutMapping("/{id}")
    public CategoryView update(@PathVariable Long id, @Valid @RequestBody CategoryRequest input) {
        return categories.update(id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { categories.delete(id); }
}
