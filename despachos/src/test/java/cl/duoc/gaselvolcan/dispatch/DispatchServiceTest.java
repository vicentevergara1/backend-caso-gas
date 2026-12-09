package cl.duoc.gaselvolcan.dispatch;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DispatchServiceTest {
    @Mock DeliveryRepository deliveries;
    private DispatchService service;
    private HttpServer principal;
    private final AtomicInteger orderUpdates = new AtomicInteger();
    private volatile String lastUpdateBody;
    private volatile String lastServiceKey;

    @BeforeEach
    void iniciarServiciosSimulados() throws IOException {
        principal = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        principal.createContext("/api/v1/internal/orders/42/dispatch-status", request -> {
            lastServiceKey = request.getRequestHeaders().getFirst("X-Dispatch-Service-Key");
            lastUpdateBody = new String(request.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            orderUpdates.incrementAndGet();
            respond(request, 200, "{}");
        });
        principal.createContext("/api/v1/orders/42", request ->
            respond(request, 200, """
                {"id":42,"email":"cliente@test.cl","address":"Av. Central 100",
                 "commune":"Santiago","total":16000,"paymentMethod":"cash"}"""));
        principal.createContext("/api/v1/staff/drivers", request ->
            respond(request, 200, """
                [{"id":5,"email":"repartidor@test.cl","role":"REPARTIDOR","enabled":true}]"""));
        principal.createContext("/api/v1/auth/me", request ->
            respond(request, 200, """
                {"id":1,"name":"Pruebas","email":"cliente@test.cl","role":"CLIENTE","enabled":true}"""));
        principal.start();
        service = new DispatchService(deliveries,
            "http://127.0.0.1:" + principal.getAddress().getPort(), "clave-interna-de-prueba");
    }

    @AfterEach
    void detenerServiciosSimulados() {
        if (principal != null) principal.stop(0);
    }

    @Test
    void asignacionValidaCompruebaRepartidorYSincronizaEstadoDelPedido() {
        when(deliveries.findByOrderId(42L)).thenReturn(Optional.empty());
        when(deliveries.saveAndFlush(any(DeliveryEntity.class))).thenAnswer(invocation -> {
            DeliveryEntity saved = invocation.getArgument(0);
            saved.id = 7L;
            return saved;
        });

        DispatchModels.DeliveryView result = service.assign(
            new DispatchModels.Assignment(42L, "REPARTIDOR@test.cl", -33.45, -70.65), "jwt-de-prueba");

        assertEquals(7L, result.id());
        assertEquals(42L, result.orderId());
        assertEquals("repartidor@test.cl", result.driverEmail());
        assertEquals("ASIGNADO", result.status());
        assertEquals(1, orderUpdates.get());
        assertEquals("clave-interna-de-prueba", lastServiceKey);
        assertTrue(lastUpdateBody.contains("ASIGNADO"));
    }

    @Test
    void pedidoYaAsignadoNoSeVuelveARegistrar() {
        when(deliveries.findByOrderId(42L)).thenReturn(Optional.of(delivery()));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.assign(new DispatchModels.Assignment(42L, "repartidor@test.cl", -33.45, -70.65),
                                  "jwt-de-prueba"));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(deliveries, never()).saveAndFlush(any());
        assertEquals(0, orderUpdates.get());
    }

    @Test
    void estadoPasaDeAsignadoAEnCaminoYSincronizaConBackendPrincipal() {
        DeliveryEntity d = delivery();
        when(deliveries.lockById(7L)).thenReturn(Optional.of(d));

        DispatchModels.DeliveryView result = service.changeStatus(7L,
            new DispatchModels.Status("EN_CAMINO", false), "operadora@test.cl", "jwt-de-prueba", true);

        assertEquals("EN_CAMINO", result.status());
        assertEquals(1, orderUpdates.get());
        assertTrue(lastUpdateBody.contains("EN_CAMINO"));
    }

    @Test
    void noPermiteEntregarSinPasarPorEnCamino() {
        when(deliveries.lockById(7L)).thenReturn(Optional.of(delivery()));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.changeStatus(7L, new DispatchModels.Status("ENTREGADO", true),
                "operadora@test.cl", "jwt-de-prueba", true));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(0, orderUpdates.get());
    }

    @Test
    void confirmaElPagoAntesDeMarcarEntregado() {
        DeliveryEntity d = delivery();
        d.status = "EN_CAMINO";
        when(deliveries.lockById(7L)).thenReturn(Optional.of(d));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.changeStatus(7L, new DispatchModels.Status("ENTREGADO", false),
                "repartidor@test.cl", "jwt-de-prueba", false));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(0, orderUpdates.get());
    }

    @Test
    void repartidorPuedeActualizarSuUbicacionPeroNoLaDeOtro() {
        DeliveryEntity d = delivery();
        when(deliveries.lockById(7L)).thenReturn(Optional.of(d));

        DispatchModels.DeliveryView result = service.updateLocation(7L,
            new DispatchModels.Location(-33.451, -70.651), "repartidor@test.cl");
        assertEquals(-33.451, result.driverLatitude());
        assertNotNull(result.locationUpdatedAt());

        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
            () -> service.updateLocation(7L,
                new DispatchModels.Location(-33.5, -70.7), "otro@test.cl"));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
    }

    @Test
    void clienteVeSoloDespachosQuePertenecenASusPedidos() {
        when(deliveries.findByOrderId(42L)).thenReturn(Optional.of(delivery()));
        DispatchModels.DeliveryView result = service.tracking(42L, "cliente@test.cl",
            List.of("ROLE_CLIENTE"), "jwt-de-prueba");
        assertEquals(42L, result.orderId());
        assertNull(result.driverEmail());
    }

    @Test
    void elClienteNoConsultaDespachoDeUnPedidoAjeno() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.tracking(43L, "cliente@test.cl", List.of("ROLE_CLIENTE"), "jwt-de-prueba"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(deliveries);
    }

    private DeliveryEntity delivery() {
        DeliveryEntity d = new DeliveryEntity(42L, "repartidor@test.cl",
            "Av. Central 100, Santiago", java.math.BigDecimal.valueOf(16000), -33.45, -70.65, "cash");
        d.id = 7L;
        return d;
    }

    private static void respond(HttpExchange request, int status, String response) throws IOException {
        byte[] body = response.getBytes(StandardCharsets.UTF_8);
        request.getResponseHeaders().set("Content-Type", "application/json");
        request.sendResponseHeaders(status, body.length);
        try (var output = request.getResponseBody()) { output.write(body); }
    }
}
