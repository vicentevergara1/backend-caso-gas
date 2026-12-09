package cl.duoc.gaselvolcan.dispatch;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DispatchService {
    private final DeliveryRepository repository;
    private final RestClient main;
    private final String internalToken;
    public DispatchService(DeliveryRepository repository,
         @Value("${app.main-api-base}") String mainBase,
         @Value("${app.dispatch-internal-token}") String internalToken) {
        this.repository = repository;
        var httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        var requests = new JdkClientHttpRequestFactory(httpClient);
        requests.setReadTimeout(Duration.ofSeconds(8));
        this.main = RestClient.builder().requestFactory(requests).baseUrl(mainBase).build();
        this.internalToken = internalToken;
    }
    public void requireActiveAccount(String token) {
        try {
            main.get().uri("/api/v1/auth/me")
                .header("Authorization", bearer(token)).retrieve().toBodilessEntity();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().is5xxServerError())
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo verificar la cuenta");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión o permisos ya no válidos");
        } catch (org.springframework.web.client.ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo verificar la cuenta");
        }
    }
    private String bearer(String token) { return "Bearer " + token; }
    private DispatchModels.OrderInfo order(Long id, String token) {
        try { return main.get().uri("/api/v1/orders/{id}", id)
            .header("Authorization", bearer(token)).retrieve().body(DispatchModels.OrderInfo.class); }
        catch (RestClientResponseException ex) {
            throw new ResponseStatusException(ex.getStatusCode(), "No se pudo consultar el pedido en el servicio principal");
        } catch (org.springframework.web.client.ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Servicio de pedidos no disponible");
        }
    }
    private List<DispatchModels.UserInfo> drivers(String token) {
        try { var data = main.get().uri("/api/v1/staff/drivers")
            .header("Authorization", bearer(token)).retrieve()
            .body(DispatchModels.UserInfo[].class);
            return data == null ? List.of() : Arrays.asList(data);
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(ex.getStatusCode(), "No se pudo consultar los repartidores");
        } catch (org.springframework.web.client.ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Servicio de usuarios no disponible");
        }
    }
    @Transactional
    public DispatchModels.DeliveryView assign(DispatchModels.Assignment input, String token) {
        if (repository.findByOrderId(input.orderId()).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pedido ya asignado");
        var info = order(input.orderId(), token);
        if (info == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido inexistente");
        String email = input.driverEmail().trim().toLowerCase(Locale.ROOT);
        if (drivers(token).stream().noneMatch(d -> d.enabled() && email.equalsIgnoreCase(d.email())))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El repartidor no existe o está desactivado");
        DeliveryEntity delivery = new DeliveryEntity(info.id(), email,
            info.address() + ", " + info.commune(), info.total(), input.latitude(), input.longitude(), info.paymentMethod());
        var saved = repository.saveAndFlush(delivery);
        syncOrder(saved.orderId, "ASIGNADO", token);
        return DispatchModels.DeliveryView.of(saved);
    }
    private void syncOrder(Long orderId, String status, String token) {
        if (internalToken.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
            "Falta configurar DISPATCH_INTERNAL_TOKEN");
        try { main.patch().uri("/api/v1/internal/orders/{id}/dispatch-status", orderId)
            .header("Authorization", bearer(token))
            .header("X-Dispatch-Service-Key", internalToken)
            .contentType(MediaType.APPLICATION_JSON)
            .body(new DispatchModels.Status(status, false))
            .retrieve().toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(ex.getStatusCode(), "No se pudo actualizar el estado del pedido");
        } catch (org.springframework.web.client.ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Servicio de pedidos no disponible");
        }
    }
    @Transactional(readOnly = true)
    public List<DispatchModels.DeliveryView> all() {
        return repository.findAllByOrderByUpdatedAtDesc().stream().map(DispatchModels.DeliveryView::of).toList();
    }
    @Transactional(readOnly = true)
    public List<DispatchModels.DeliveryView> mine(String email) {
        return repository.findByDriverEmailIgnoreCaseOrderByUpdatedAtDesc(email).stream().map(DispatchModels.DeliveryView::of).toList();
    }
    @Transactional
    public DispatchModels.DeliveryView updateLocation(Long id, DispatchModels.Location coords, String email) {
        DeliveryEntity d = assignedTo(id, email);
        if ("ENTREGADO".equals(d.status)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Entrega ya finalizada");
        Instant now = Instant.now();
        d.driverLatitude = coords.latitude();
        d.driverLongitude = coords.longitude();
        d.locationUpdatedAt = now;
        d.updatedAt = now;
        return DispatchModels.DeliveryView.of(d);
    }
    @Transactional
    public DispatchModels.DeliveryView changeStatus(Long id, DispatchModels.Status status, String email,
                                                      String token, boolean operator) {
        DeliveryEntity d = operator
            ? repository.lockById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))
            : assignedTo(id, email);
        String target = status.status().trim().toUpperCase(Locale.ROOT);
        boolean next = ("ASIGNADO".equals(d.status) && "EN_CAMINO".equals(target)) ||
                       ("EN_CAMINO".equals(d.status) && "ENTREGADO".equals(target));
        if (target.equals(d.status)) return DispatchModels.DeliveryView.of(d);
        if (!next) throw new ResponseStatusException(HttpStatus.CONFLICT, "Transición de estado inválida");
        if ("ENTREGADO".equals(target) && !status.paymentConfirmed())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Debes confirmar la recepción del pago");
        syncOrder(d.orderId, target, token);
        Instant now = Instant.now();
        d.status = target;
        d.updatedAt = now;
        if ("ENTREGADO".equals(target)) {
            d.deliveredAt = now;
            d.paymentRegisteredAt = now;
        }
        return DispatchModels.DeliveryView.of(d);
    }
    private DeliveryEntity assignedTo(Long id, String email) {
        DeliveryEntity d = repository.lockById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!d.driverEmail.equalsIgnoreCase(email))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Pedido no asignado al repartidor");
        return d;
    }
    @Transactional(readOnly = true)
    public DispatchModels.DeliveryView tracking(Long orderId, String email, List<String> roles, String token) {
        boolean customer = roles.contains("ROLE_CLIENTE");
        if (customer) order(orderId, token);

        DeliveryEntity delivery = repository.findByOrderId(orderId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sin despacho asignado"));
        if (customer) return DispatchModels.DeliveryView.forCustomer(delivery);
        if (roles.contains("ROLE_ADMIN") || roles.contains("ROLE_OPERADORA") ||
            (roles.contains("ROLE_REPARTIDOR") && delivery.driverEmail.equalsIgnoreCase(email)))
            return DispatchModels.DeliveryView.of(delivery);
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver este despacho");
    }
}
