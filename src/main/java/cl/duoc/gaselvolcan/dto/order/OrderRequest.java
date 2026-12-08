package cl.duoc.gaselvolcan.dto.order;

import static cl.duoc.gaselvolcan.dto.common.ValidationPatterns.ALLOWED_EMAIL_DOMAINS;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record OrderRequest(
    @NotEmpty @Size(max = 50) List<@NotNull @Valid CartLine> items,
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Size(max = 20)
    @Pattern(regexp = "^[+0-9 ()-]{8,20}$", message = "Teléfono inválido") String phone,
    @NotBlank @Size(max = 100) @Email
    @Pattern(regexp = ALLOWED_EMAIL_DOMAINS, message = "Dominio de correo no permitido")
    String email,
    @NotBlank @Size(max = 300) String address,
    @NotBlank @Size(max = 100) String commune,
    @NotBlank @Pattern(regexp = "card|transfer|cash", message = "Método de pago inválido")
    String paymentMethod) {
    public OrderRequest {
        items = items == null ? null : List.copyOf(items);
    }
}
