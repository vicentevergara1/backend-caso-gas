package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.contact.AdminContactView;
import cl.duoc.gaselvolcan.services.ContactService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/contact")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Contacto administrativo", description = "Consulta de mensajes; solo ADMIN")
public class AdminContactController {
    private final ContactService service;

    public AdminContactController(ContactService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista los mensajes de contacto, del más reciente al más antiguo")
    public Page<AdminContactView> all(@PageableDefault(size = 20) Pageable pageable) {
        return service.all(pageable);
    }
}
