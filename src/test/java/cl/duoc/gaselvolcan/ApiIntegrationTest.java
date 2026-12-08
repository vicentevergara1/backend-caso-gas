package cl.duoc.gaselvolcan;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ApiIntegrationTest {
    @Autowired MockMvc http;

    @Test void catalogNeedsValidAuthentication() throws Exception {
        http.perform(get("/api/v1/products"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("Autenticación necesaria"));
        http.perform(get("/api/v1/products").header("Authorization", "Bearer token-invalido"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists("WWW-Authenticate"))
            .andExpect(jsonPath("$.error").value("Autenticación necesaria"));
    }

    @Test void anonymousCannotModifyProducts() throws Exception {
        http.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON)
            .content("{}" )).andExpect(status().isUnauthorized());
    }

    @Test void clientRegistrationDoesNotGrantAdminPermissions() throws Exception {
        String body = "{\"name\":\"Cliente de prueba\",\"email\":\"cliente-unico@test.cl\",\"password\":\"PruebaSegura123!\"}";
        String jwt = new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(http.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
            .get("accessToken").asText();
        http.perform(post("/api/v1/products").header("Authorization", "Bearer " + jwt)
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());
    }

    @Test void anonymousCategoriesNeedAuthentication() throws Exception {
        http.perform(get("/api/v1/categories")).andExpect(status().isUnauthorized());
    }

    @Test void catalogPermissionsMatchStoreRoles() throws Exception {
        for (String path : new String[] {"/api/v1/products", "/api/v1/categories"}) {
            for (String role : new String[] {"ROLE_OPERADORA", "ROLE_REPARTIDOR"}) {
                http.perform(get(path).with(jwt().authorities(new SimpleGrantedAuthority(role))))
                    .andExpect(status().isForbidden());
            }
            http.perform(get(path).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_VENDEDOR"))))
                .andExpect(status().isOk());
        }
    }

    @Test void catalogGetAllowsConfiguredCorsOrigin() throws Exception {
        http.perform(get("/api/v1/products")
                .header("Origin", "http://localhost:5173"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test void catalogPreflightAllowsAuthorizationHeader() throws Exception {
        http.perform(options("/api/v1/products")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization,content-type"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

}
