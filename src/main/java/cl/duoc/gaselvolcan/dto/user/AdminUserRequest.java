package cl.duoc.gaselvolcan.dto.user;

import static cl.duoc.gaselvolcan.dto.common.ValidationPatterns.ALLOWED_EMAIL_DOMAINS;
import static cl.duoc.gaselvolcan.dto.common.ValidationPatterns.ROLE_PATTERN;
import static cl.duoc.gaselvolcan.dto.common.ValidationPatterns.RUN_PATTERN;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record AdminUserRequest(
    @NotBlank @Pattern(regexp = RUN_PATTERN, message = "RUN inválido") String run,
    @NotBlank @Size(max = 50) String firstName,
    @NotBlank @Size(max = 100) String lastName,
    @NotBlank @Size(max = 100) @Email
    @Pattern(regexp = ALLOWED_EMAIL_DOMAINS, message = "Dominio de correo no permitido")
    String email,
    @Size(min = 4, max = 10) String password,
    @PastOrPresent(message = "La fecha de nacimiento no puede ser futura") LocalDate birthDate,
    @Size(max = 100) String region,
    @Size(max = 100) String commune,
    @Size(max = 300) String address,
    @NotBlank @Pattern(regexp = ROLE_PATTERN, message = "Rol inválido") String role) {}
