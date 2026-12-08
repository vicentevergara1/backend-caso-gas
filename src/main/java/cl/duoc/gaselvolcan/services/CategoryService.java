package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.ApiModels.CategoryRequest;
import cl.duoc.gaselvolcan.dto.ApiModels.CategoryView;
import cl.duoc.gaselvolcan.model.Category;
import cl.duoc.gaselvolcan.repository.CategoryRepository;
import cl.duoc.gaselvolcan.repository.ProductRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class CategoryService {
    private final CategoryRepository categories;
    private final ProductRepository products;

    public CategoryService(CategoryRepository categories, ProductRepository products) {
        this.categories = categories;
        this.products = products;
    }

    public List<CategoryView> all() {
        return categories.findAll().stream().map(CategoryService::view).toList();
    }

    public CategoryView one(Long id) {
        return view(find(id));
    }

    @Transactional
    public CategoryView create(CategoryRequest request) {
        return view(categories.saveAndFlush(new Category(request.name().trim(), request.slug())));
    }

    @Transactional
    public CategoryView update(Long id, CategoryRequest request) {
        Category category = find(id);
        category.name = request.name().trim();
        category.slug = request.slug();
        categories.flush();
        return view(category);
    }

    @Transactional
    public void delete(Long id) {
        Category category = find(id);
        if (products.existsByCategoryId(id))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La categoría tiene productos asociados");
        categories.delete(category);
        categories.flush();
    }

    private Category find(Long id) {
        return categories.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoría inexistente"));
    }

    private static CategoryView view(Category category) {
        return new CategoryView(category.id, category.name, category.slug);
    }
}
