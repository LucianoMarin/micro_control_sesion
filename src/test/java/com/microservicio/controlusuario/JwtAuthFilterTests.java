package com.microservicio.controlusuario;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import com.microservicio.controlusuario.security.JwtAuthFilter;
import com.microservicio.controlusuario.security.JwtService;

@SpringBootTest
class JwtAuthFilterTests {

    @Autowired private JwtAuthFilter filter;
    @Autowired private JwtService jwtService;

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void dejaPasarPreflightYEndpointsPublicos() throws Exception {
        assertFilterPasses("OPTIONS", "/usuarios");
        assertFilterPasses("POST", "/auth/login");
        assertFilterPasses("POST", "/usuarios/registrar");
    }

    @Test
    void autenticaTokenValidoYLimpiaTokenInvalido() throws Exception {
        MockHttpServletRequest validRequest = request("GET", "/usuarios");
        validRequest.addHeader("Authorization", "Bearer " + jwtService.generarToken("lmarin"));
        AtomicBoolean validChainRan = new AtomicBoolean();
        filter.doFilter(validRequest, new MockHttpServletResponse(),
                (request, response) -> validChainRan.set(true));
        assertTrue(validChainRan.get());
        assertEquals("lmarin", SecurityContextHolder.getContext().getAuthentication().getName());

        SecurityContextHolder.clearContext();
        MockHttpServletRequest invalidRequest = request("GET", "/usuarios");
        invalidRequest.addHeader("Authorization", "Bearer invalid");
        AtomicBoolean invalidChainRan = new AtomicBoolean();
        filter.doFilter(invalidRequest, new MockHttpServletResponse(),
                (request, response) -> invalidChainRan.set(true));
        assertTrue(invalidChainRan.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private void assertFilterPasses(String method, String path) throws Exception {
        AtomicBoolean chainRan = new AtomicBoolean();
        filter.doFilter(request(method, path), new MockHttpServletResponse(),
                (request, response) -> chainRan.set(true));
        assertTrue(chainRan.get());
    }

    private MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        return request;
    }
}
