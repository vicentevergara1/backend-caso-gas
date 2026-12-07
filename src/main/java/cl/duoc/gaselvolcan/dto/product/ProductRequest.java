package cl.duoc.gaselvolcan.dto.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ProductRequest(
    @NotBlank @Size(min = 3, max = 50) String code,
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Size(max = 80) String category,
    @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
    @NotNull @Min(0) Integer stock,
    @NotNull @Min(0) Integer criticalStock,
    @Size(max = 120) String image,
    @Size(max = 500) String description,
    Boolean featured) {}
