package cl.duoc.gaselvolcan.dispatch;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DispatchAccessTest {
    @Autowired MockMvc http;
    @MockBean DispatchService dispatch;

    @Test
    void anonymousCannotAssignDeliveries() throws Exception {
        http.perform(post("/api/v1/deliveries/assign"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void readingDeliveriesNeedsValidAuthentication() throws Exception {
        http.perform(get("/api/v1/deliveries"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("Autenticación necesaria"));
        http.perform(get("/api/v1/deliveries").header("Authorization", "Bearer token-invalido"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists("WWW-Authenticate"))
            .andExpect(jsonPath("$.error").value("Autenticación necesaria"));
    }

    @Test
    void sellerCannotAssignDeliveries() throws Exception {
        http.perform(post("/api/v1/deliveries/assign")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_VENDEDOR")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"orderId":42,"driverEmail":"repartidor@test.cl",
                     "latitude":-33.45,"longitude":-70.65}"""))
            .andExpect(status().isForbidden());
    }

    @Test
    void clientCannotPublishDriverLocation() throws Exception {
        http.perform(patch("/api/v1/deliveries/7/location")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENTE")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"latitude":-33.45,"longitude":-70.65}"""))
            .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedUserCannotReadTracking() throws Exception {
        http.perform(get("/api/v1/deliveries/order/42"))
            .andExpect(status().isUnauthorized());
    }
    @Test
    void gitHubPagesCanPreflightAuthenticatedPatch() throws Exception {
        String origin = "http://localhost:5173";
        http.perform(options("/api/v1/deliveries/42/location")
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "PATCH")
                .header("Access-Control-Request-Headers", "authorization,content-type"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", origin));
    }
}
