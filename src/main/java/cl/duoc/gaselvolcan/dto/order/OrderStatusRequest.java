package cl.duoc.gaselvolcan.dto.order;

import cl.duoc.gaselvolcan.model.OrderStatus;

import jakarta.validation.constraints.NotNull;

public record OrderStatusRequest(@NotNull OrderStatus status) {}
