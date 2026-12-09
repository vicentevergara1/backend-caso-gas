package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.contact.ContactRequest;
import cl.duoc.gaselvolcan.dto.contact.ContactView;
import cl.duoc.gaselvolcan.services.ContactService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/contact")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Contacto", description = "Consultas del formulario de la tienda")
public class ContactController {
    private final ContactService service;

    public ContactController(ContactService service) { this.service = service; }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra una consulta de contacto")
    @ApiResponse(responseCode = "201", description = "Consulta registrada")
    @ApiResponse(responseCode = "429", description = "Demasiadas consultas desde la misma conexión")
    public ContactView create(@Valid @RequestBody ContactRequest request) {
        return service.create(request);
    }
}
