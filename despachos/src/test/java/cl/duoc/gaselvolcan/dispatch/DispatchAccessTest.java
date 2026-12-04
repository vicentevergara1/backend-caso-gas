package cl.duoc.gaselvolcan.dispatch;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DispatchAccessTest {
    @Autowired MockMvc http;
    @Test void anonymousCannotAssignDeliveries() throws Exception {
        http.perform(post("/api/v1/deliveries/assign")).andExpect(status().isUnauthorized());
    }
    @Test void anonymousCannotReadDeliveries() throws Exception {
        http.perform(get("/api/v1/deliveries")).andExpect(status().isUnauthorized());
    }
}
