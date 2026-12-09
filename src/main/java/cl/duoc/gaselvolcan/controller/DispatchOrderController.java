package cl.duoc.gaselvolcan.controller;

import cl.duoc.gaselvolcan.dto.order.OrderStatusRequest;
import cl.duoc.gaselvolcan.services.OrderService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@Hidden
@RequestMapping("/api/v1/internal/orders")
public class DispatchOrderController {
    private final OrderService orders;

    public DispatchOrderController(OrderService orders) {
        this.orders = orders;
    }

    @PatchMapping("/{id}/dispatch-status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable Long id,
                       @RequestHeader(value = "X-Dispatch-Service-Key", required = false) String key,
                       @Valid @RequestBody OrderStatusRequest request) {
        orders.updateDispatchStatus(id, request.status(), key);
    }
}
