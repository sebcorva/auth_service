package com.duoc.auth_users.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PagoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    /** Registra un usuario nuevo (no premium) y devuelve su header Authorization. */
    private String usuarioNuevo(String email) throws Exception {
        mockMvc.perform(post("/auth/registro").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nombre":"Ana","apellido":"Perez","email":"%s","password":"Clave2026!"}
                        """.formatted(email)))
                .andExpect(status().isCreated());
        String body = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"Clave2026!\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    @Test
    void comprarPremiumDevuelve201ConElComprobanteYUnaSesionPremium() throws Exception {
        String token = usuarioNuevo("compra@test.cl");

        mockMvc.perform(post("/pagos/premium").header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.id").isNumber())
                .andExpect(jsonPath("$.pago.monto").value(2000))
                .andExpect(jsonPath("$.sesion.token").isString())
                .andExpect(jsonPath("$.sesion.usuario.premium").value(true));
    }

    @Test
    void comprarPremiumDosVecesDevuelve409() throws Exception {
        String token = usuarioNuevo("doble@test.cl");
        mockMvc.perform(post("/pagos/premium").header("Authorization", token)).andExpect(status().isCreated());

        mockMvc.perform(post("/pagos/premium").header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("El usuario ya es premium"));
    }

    @Test
    void historialMuestraSoloLosPagosDelUsuario() throws Exception {
        String conPago = usuarioNuevo("historial@test.cl");
        String sinPago = usuarioNuevo("sinpago@test.cl");
        mockMvc.perform(post("/pagos/premium").header("Authorization", conPago)).andExpect(status().isCreated());

        mockMvc.perform(get("/pagos").header("Authorization", conPago))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].monto").value(2000));
        mockMvc.perform(get("/pagos").header("Authorization", sinPago))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void sinTokenDevuelve401() throws Exception {
        mockMvc.perform(post("/pagos/premium")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/pagos")).andExpect(status().isUnauthorized());
    }
}
