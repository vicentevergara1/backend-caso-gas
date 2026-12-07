package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.ApiModels;
import cl.duoc.gaselvolcan.model.OrderEntity;
import cl.duoc.gaselvolcan.model.OrderLine;
import cl.duoc.gaselvolcan.model.OrderStatus;
import cl.duoc.gaselvolcan.model.Product;
import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.OrderRepository;
import cl.duoc.gaselvolcan.repository.ProductRepository;
import cl.duoc.gaselvolcan.repository.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderService {
    private final OrderRepository orders;
    private final ProductRepository products;
    private final UserRepository users;

    public OrderService(OrderRepository orders, ProductRepository products, UserRepository users) {
        this.orders = orders; this.products = products; this.users = users;
    }

    @Transactional
    public ApiModels.OrderView place(ApiModels.OrderRequest request, String email) {
        UserAccount account = findUser(email);
        OrderEntity order = new OrderEntity();
        order.user = account;
        order.customerName = request.name().trim();
        order.phone = request.phone().trim();
        order.email = request.email().trim();
        order.address = request.address().trim();
        order.commune = request.commune().trim();
        order.paymentMethod = request.paymentMethod();
        if (request.items().size() > 50)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Demasiados productos en el pedido");
        Set<String> used = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (ApiModels.CartLine line : request.items()) {
            if (!used.add(line.id()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Producto repetido en el pedido");
            Product product = products.lockById(line.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Producto no disponible: " + line.id()));
            if (product.stock < line.qty())
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Stock insuficiente de " + product.name);
            product.stock -= line.qty();
            total = total.add(product.price.multiply(BigDecimal.valueOf(line.qty())));
            order.items.add(new OrderLine(order, product, line.qty()));
        }
        order.total = total.setScale(2, RoundingMode.HALF_UP);
        return ApiModels.OrderView.from(orders.saveAndFlush(order));
    }

    @Transactional
    public ApiModels.OrderView updateStatus(Long id, OrderStatus next) {
        OrderEntity order = orders.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido inexistente"));
        if (!order.status.canTransitionTo(next))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Transición de estado no permitida: " + order.status + " -> " + next);
        order.status = next;
        return ApiModels.OrderView.from(orders.saveAndFlush(order));
    }

    @Transactional(readOnly = true)
    public List<ApiModels.OrderView> all() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(ApiModels.OrderView::from).toList();
    }

    @Transactional(readOnly = true)
    public ApiModels.OrderView one(Long id) {
        return ApiModels.OrderView.from(orders.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido inexistente")));
    }

    @Transactional(readOnly = true)
    public List<ApiModels.OrderView> mine(String email) {
        return orders.findByUserIdOrderByCreatedAtDesc(findUser(email).id).stream()
            .map(ApiModels.OrderView::from).toList();
    }

    private UserAccount findUser(String email) {
        return users.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no válido"));
    }
}
