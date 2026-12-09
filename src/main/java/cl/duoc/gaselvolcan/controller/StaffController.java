package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.services.UserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/staff")
@SecurityRequirement(name = "bearerAuth")
public class StaffController {
    private final UserService users;

    public StaffController(UserService users) {
        this.users = users;
    }

    @GetMapping("/drivers")
    public List<DriverView> drivers() {
        return users.activeDrivers().stream()
            .map(user -> new DriverView(user.id(), (user.firstName() + " " + user.lastName()).trim(),
                user.email(), user.enabled()))
            .toList();
    }

    public record DriverView(Long id, String name, String email, boolean enabled) {}
}
