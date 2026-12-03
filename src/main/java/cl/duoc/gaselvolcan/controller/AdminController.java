package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.ApiModels;
import cl.duoc.gaselvolcan.services.UserAdminService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/users")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {
    private final UserAdminService users;
    public AdminController(UserAdminService users) { this.users = users; }
    @GetMapping public List<ApiModels.UserView> all() { return users.all(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public ApiModels.UserView create(@Valid @RequestBody ApiModels.AdminCreateUser input) { return users.create(input); }
    @PutMapping("/{id}")
    public ApiModels.UserView edit(@PathVariable Long id, @Valid @RequestBody ApiModels.AdminUpdateUser input,
                                   @AuthenticationPrincipal Jwt jwt) { return users.update(id, input, jwt.getSubject()); }
    @PatchMapping("/{id}/deactivate")
    public ApiModels.UserView deactivate(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return users.deactivate(id, jwt.getSubject());
    }
}
