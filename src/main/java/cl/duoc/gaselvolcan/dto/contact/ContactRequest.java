package cl.duoc.gaselvolcan.dto.contact;

import static cl.duoc.gaselvolcan.dto.common.ValidationPatterns.ALLOWED_EMAIL_DOMAINS;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContactRequest(
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Size(max = 100) @Email
    @Pattern(regexp = ALLOWED_EMAIL_DOMAINS, message = "Dominio de correo no permitido")
    String email,
    @NotBlank @Size(max = 500) String comment) {}
