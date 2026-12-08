package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.ApiModels;
import cl.duoc.gaselvolcan.model.OrderEntity;
import cl.duoc.gaselvolcan.model.OrderLine;
import cl.duoc.gaselvolcan.model.Product;
import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.OrderRepository;
import cl.duoc.gaselvolcan.repository.ProductRepository;
import cl.duoc.gaselvolcan.repository.UserRepository;

import java.util.Comparator;
import java.util.HashSet;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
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
    private final String dispatchKey;
    public OrderService(OrderRepository orders, ProductRepository products, UserRepository users,
                        @Value("${app.dispatch-internal-token:}") String dispatchKey) {
        this.orders = orders; this.products = products; this.users = users;
        this.dispatchKey = dispatchKey;
    }

    @Transactional
    public ApiModels.OrderView place(ApiModels.OrderRequest request, String email) {
        UserAccount account = findUser(email);
        OrderEntity order = new OrderEntity();
        order.user = account;
        order.customerName = request.name().trim(); order.phone = request.phone().trim();
        order.email = request.email().trim(); order.address = request.address().trim();
        order.commune = request.commune().trim(); order.paymentMethod = request.paymentMethod();
        int digits = order.phone.replaceAll("\\D", "").length();
        if (digits < 8 || digits > 12)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresa un teléfono de 8 a 12 dígitos");
        Set<String> used = new HashSet<>();
        int total = 0;
        for (ApiModels.CartLine line : request.items().stream().sorted(Comparator.comparing(ApiModels.CartLine::id)).toList()) {
            if (!used.add(line.id()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Producto repetido en el pedido");
            Product product = products.lockById(line.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Producto no disponible: " + line.id()));
            if (product.stock < line.qty())
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Stock insuficiente de " + product.name);
            product.stock -= line.qty();
            try { total = Math.addExact(total, Math.multiplyExact(product.price, line.qty())); }
            catch (ArithmeticException exception) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Total de compra inválido");
            }
            order.items.add(new OrderLine(order, product, line.qty()));
        }
        order.total = total;
        return ApiModels.OrderView.from(orders.saveAndFlush(order));
    }

    @Transactional(readOnly = true)
    public List<ApiModels.OrderView> all() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(ApiModels.OrderView::from).toList();
    }
    @Transactional(readOnly = true)
    public ApiModels.OrderView one(Long id, String customerEmail) {
        var order = customerEmail == null
            ? orders.findById(id)
            : orders.findByIdAndUserId(id, findUser(customerEmail).id);
        return ApiModels.OrderView.from(order
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido inexistente")));
    }
    @Transactional(readOnly = true)
    public List<ApiModels.OrderView> mine(String email) {
        return orders.findByUserIdOrderByCreatedAtDesc(findUser(email).id).stream()
            .map(ApiModels.OrderView::from).toList();
    }
    @Transactional
    public ApiModels.OrderView updateStatus(Long id, String status, String suppliedKey, String actorEmail) {
        if (dispatchKey.isBlank() || !MessageDigest.isEqual(
            dispatchKey.getBytes(StandardCharsets.UTF_8), suppliedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso restringido al servicio de despacho");
        }
        UserAccount actor = findUser(actorEmail);
        if (!actor.enabled || !(actor.role == UserAccount.Role.ROLE_ADMIN ||
            actor.role == UserAccount.Role.ROLE_OPERADORA || actor.role == UserAccount.Role.ROLE_REPARTIDOR))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Operación no permitida");
        if (!Set.of("ASIGNADO", "EN_CAMINO", "ENTREGADO").contains(status))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estado de despacho inválido");
        OrderEntity order = orders.lockById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido inexistente"));
        if (status.equals(order.status)) return ApiModels.OrderView.from(order);
        String expected = switch (order.status) {
            case "PENDIENTE" -> "ASIGNADO";
            case "ASIGNADO" -> "EN_CAMINO";
            case "EN_CAMINO" -> "ENTREGADO";
            default -> "";
        };
        if (!expected.equals(status))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Transición de estado inválida");
        order.status = status;
        return ApiModels.OrderView.from(order);
    }
    private UserAccount findUser(String email) {
        return users.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no válido"));
    }
}
