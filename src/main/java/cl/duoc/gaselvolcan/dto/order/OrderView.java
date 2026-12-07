package cl.duoc.gaselvolcan.dto.order;

import cl.duoc.gaselvolcan.model.OrderEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderView(Long id, String customerName, String email, String address,
                        String commune, String phone, String paymentMethod, String status,
                        BigDecimal total, Instant createdAt, List<OrderLineView> items) {
    public OrderView {
        items = items == null ? List.of() : List.copyOf(items);
    }
    public static OrderView from(OrderEntity order) {
        return new OrderView(order.id, order.customerName, order.email, order.address,
            order.commune, order.phone, order.paymentMethod, order.status.name(),
            order.total, order.createdAt, order.items.stream()
                .map(item -> new OrderLineView(item.productId, item.productName,
                    item.unitPrice, item.quantity)).toList());
    }
}
