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
    void anonymousCannotReadDeliveries() throws Exception {
        http.perform(get("/api/v1/deliveries"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void sellerCannotAssignDeliveries() throws Exception {
        http.perform(post("/api/v1/deliveries/assign")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_VENDEDOR")))
                .header("Authorization", "Bearer jwt-de-prueba")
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
                .header("Authorization", "Bearer jwt-de-prueba")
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
}
