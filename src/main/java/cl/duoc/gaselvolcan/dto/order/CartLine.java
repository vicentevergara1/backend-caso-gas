package cl.duoc.gaselvolcan.dto.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CartLine(@NotBlank @Size(max = 90) String id,
                       @NotNull @Min(1) @Max(50) Integer qty) {}
