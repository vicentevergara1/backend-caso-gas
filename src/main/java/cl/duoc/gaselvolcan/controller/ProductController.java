package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.product.ProductRequest;
import cl.duoc.gaselvolcan.dto.product.ProductView;
import cl.duoc.gaselvolcan.services.ProductService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Productos", description = "Consulta de catálogo y gestión de productos")
public class ProductController {
    private final ProductService service;

    public ProductController(ProductService service) { this.service = service; }

    @GetMapping @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Lista el catálogo; criticalStock=true filtra stock bajo")
    public List<ProductView> all(
        @RequestParam(name = "criticalStock", defaultValue = "false") boolean criticalStock) {
        return service.all(criticalStock);
    }

    @GetMapping("/{id}") @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Obtiene un producto por id")
    public ProductView one(@PathVariable String id) { return service.one(id); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED) @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Crea un producto; el código debe ser único")
    public ProductView create(@Valid @RequestBody ProductRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}") @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Actualiza un producto")
    public ProductView update(@PathVariable String id,
                              @Valid @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Elimina un producto")
    public void delete(@PathVariable String id) { service.delete(id); }
}
