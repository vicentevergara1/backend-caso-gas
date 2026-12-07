package cl.duoc.gaselvolcan;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RefreshSessionIntegrationTest {
    @Autowired MockMvc http;
    @Autowired ObjectMapper mapper;

    @Test
    void loginRenovacionYLogoutInvalidanLasCookiesAntiguas() throws Exception {
        String login = "{\"email\":\"admin@test.cl\",\"password\":\"PruebaSegura123!\"}";
        MvcResult logged = http.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(login))
            .andExpect(status().isOk())
            .andExpect(header().exists("Set-Cookie"))
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andReturn();
        String cookie = logged.getResponse().getHeader("Set-Cookie");
        assertNotNull(cookie);
        assertTrue(cookie.contains("HttpOnly"));
        String firstRefresh = refreshValue(cookie);

        MvcResult renewed = http.perform(post("/api/v1/auth/refresh")
                .cookie(new Cookie("gas_refresh", firstRefresh)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andReturn();
        String secondRefresh = refreshValue(renewed.getResponse().getHeader("Set-Cookie"));
        assertNotEquals(firstRefresh, secondRefresh);

        http.perform(post("/api/v1/auth/refresh").cookie(new Cookie("gas_refresh", firstRefresh)))
            .andExpect(status().isUnauthorized());

        http.perform(post("/api/v1/auth/logout").cookie(new Cookie("gas_refresh", secondRefresh)))
            .andExpect(status().isNoContent());

        http.perform(post("/api/v1/auth/refresh").cookie(new Cookie("gas_refresh", secondRefresh)))
            .andExpect(status().isUnauthorized());
    }

    private static String refreshValue(String header) {
        assertNotNull(header, "Se esperaba una cookie de renovación");
        assertTrue(header.startsWith("gas_refresh="));
        return header.substring("gas_refresh=".length()).split(";", 2)[0];
    }
}
