package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.user.AdminUserRequest;
import cl.duoc.gaselvolcan.dto.user.UserView;
import cl.duoc.gaselvolcan.services.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/users")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Administración de usuarios", description = "CRUD de usuarios; solo ADMIN")
public class AdminController {
    private final UserService service;

    public AdminController(UserService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "Lista todos los usuarios")
    public List<UserView> all() { return service.all(); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un usuario con el rol indicado")
    @ApiResponse(responseCode = "409", description = "Correo o RUN duplicado")
    public UserView create(@Valid @RequestBody AdminUserRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualiza un usuario; si se omite password se conserva")
    public UserView update(@PathVariable Long id,
                           @Valid @RequestBody AdminUserRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/active")
    @Operation(summary = "Activa o desactiva una cuenta")
    public UserView changeEnabled(@PathVariable Long id,
                                  @Valid @RequestBody AccountState request,
                                  @AuthenticationPrincipal Jwt jwt) {
        return service.changeEnabled(id, request.enabled(), jwt.getSubject());
    }

    public record AccountState(@jakarta.validation.constraints.NotNull Boolean enabled) {}

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un usuario sin pedidos y que no sea el último administrador")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, jwt.getSubject());
    }
}
