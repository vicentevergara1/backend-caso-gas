package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.order.OrderRequest;
import cl.duoc.gaselvolcan.dto.order.OrderStatusRequest;
import cl.duoc.gaselvolcan.dto.order.OrderView;
import cl.duoc.gaselvolcan.services.OrderService;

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
@RequestMapping("/api/v1/orders")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Pedidos", description = "Registro de pedidos, listados y cambios de estado")
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) { this.service = service; }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un pedido, calcula el total y descuenta stock")
    @ApiResponse(responseCode = "409", description = "Stock insuficiente")
    public OrderView place(@Valid @RequestBody OrderRequest request,
                           @AuthenticationPrincipal Jwt jwt) {
        return service.place(request, jwt.getSubject());
    }

    @GetMapping
    @Operation(summary = "Lista todos los pedidos (más recientes primero)")
    public List<OrderView> all() { return service.all(); }

    @GetMapping("/mine")
    @Operation(summary = "Lista los pedidos del usuario autenticado")
    public List<OrderView> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(jwt.getSubject());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtiene el detalle de un pedido")
    public OrderView one(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.one(id, jwt.getSubject());
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Cambia el estado de un pedido")
    @ApiResponse(responseCode = "409", description = "Transición de estado no permitida")
    public OrderView updateStatus(@PathVariable Long id,
                                  @Valid @RequestBody OrderStatusRequest request) {
        return service.updateStatus(id, request.status());
    }
}
