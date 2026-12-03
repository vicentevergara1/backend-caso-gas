package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.ApiModels;
import cl.duoc.gaselvolcan.services.UserAdminService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/staff")
@SecurityRequirement(name = "bearerAuth")
public class StaffController {
    private final UserAdminService users;
    public StaffController(UserAdminService users) { this.users = users; }
    @GetMapping("/drivers") public List<ApiModels.UserView> drivers() { return users.drivers(); }
}
