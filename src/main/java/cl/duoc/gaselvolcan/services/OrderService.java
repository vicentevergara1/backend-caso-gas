package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.order.CartLine;
import cl.duoc.gaselvolcan.dto.order.OrderRequest;
import cl.duoc.gaselvolcan.dto.order.OrderView;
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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderService {
    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999.99");

    private final OrderRepository orders;
    private final ProductRepository products;
    private final UserRepository users;

    private final String dispatchKey;

    public OrderService(OrderRepository orders, ProductRepository products, UserRepository users,
                        @Value("${app.dispatch-internal-token:}") String dispatchKey) {
        this.orders = orders; this.products = products; this.users = users;
        this.dispatchKey = dispatchKey;
    }

    @Transactional
    public OrderView place(OrderRequest request, String email) {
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
        List<CartLine> lines = request.items().stream()
            .sorted(Comparator.comparing(CartLine::id))
            .toList();
        Set<String> used = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (CartLine line : lines) {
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
        BigDecimal roundedTotal = total.setScale(2, RoundingMode.HALF_UP);
        if (roundedTotal.compareTo(MAX_TOTAL) > 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "El total del pedido excede el máximo permitido");
        order.total = roundedTotal;
        return OrderView.from(orders.saveAndFlush(order));
    }

    @Transactional
    public OrderView updateStatus(Long id, OrderStatus next) {
        OrderEntity order = orders.lockById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido inexistente"));
        OrderStatus previous = order.status;
        if (next == OrderStatus.ASIGNADO || next == OrderStatus.EN_CAMINO
            || !previous.canTransitionTo(next))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Transición de estado no permitida: " + previous + " -> " + next);
        if (next == OrderStatus.CANCELADO && previous != OrderStatus.CANCELADO) {
            order.items.stream()
                .sorted(Comparator.comparing(line -> line.productId))
                .forEach(line -> products.lockById(line.productId)
                    .ifPresent(product -> product.stock += line.quantity));
        }
        order.status = next;
        return OrderView.from(orders.saveAndFlush(order));
    }

    @Transactional(readOnly = true)
    public List<OrderView> all() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(OrderView::from).toList();
    }

    @Transactional(readOnly = true)
    public OrderView one(Long id, String email) {
        UserAccount actor = findUser(email);
        var result = actor.role == UserAccount.Role.ROLE_CLIENTE
            ? orders.findByIdAndUserId(id, actor.id) : orders.findById(id);
        return result.map(OrderView::from)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido inexistente"));
    }

    @Transactional
    public void updateDispatchStatus(Long id, OrderStatus next, String suppliedKey) {
        if (dispatchKey.isBlank() || suppliedKey == null || !MessageDigest.isEqual(
            dispatchKey.getBytes(StandardCharsets.UTF_8), suppliedKey.getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Credencial de despachos inválida");
        OrderStatus expected = switch (next) {
            case ASIGNADO -> OrderStatus.PENDIENTE;
            case EN_CAMINO -> OrderStatus.ASIGNADO;
            case ENTREGADO -> OrderStatus.EN_CAMINO;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estado de despacho inválido");
        };
        OrderEntity order = orders.lockById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido inexistente"));
        if (order.status == next) return;
        if (order.status != expected)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El estado del pedido cambió");
        order.status = next;
    }

    @Transactional(readOnly = true)
    public List<OrderView> mine(String email) {
        return orders.findByUserIdOrderByCreatedAtDesc(findUser(email).id).stream()
            .map(OrderView::from).toList();
    }

    private UserAccount findUser(String email) {
        return users.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no válido"));
    }
}
