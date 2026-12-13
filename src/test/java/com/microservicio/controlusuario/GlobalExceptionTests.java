package com.microservicio.controlusuario;

import static org.junit.jupiter.api.Assertions.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.NoHandlerFoundException;

import com.microservicio.controlusuario.Exceptions.GlobalException;
import com.microservicio.controlusuario.Exceptions.UsuarioAlreadyExistException;
import com.microservicio.controlusuario.Exceptions.UsuarioNotFoundException;

class GlobalExceptionTests {

    private final GlobalException handler = new GlobalException();

    @Test
    void convierteErroresDeRutaYUsuarioEn404() {
        assertEquals(HttpStatus.NOT_FOUND,
                handler.handle404(new NoHandlerFoundException("GET", "/missing", new HttpHeaders())).getStatusCode());
        assertEquals("Ruta no encontrada",
                handler.handle404(new NoHandlerFoundException("GET", "/missing", new HttpHeaders())).getBody());
        assertEquals(HttpStatus.NOT_FOUND,
                handler.handleNoSuchElementException(new NoSuchElementException()).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND,
                handler.errorNoEncontrado(new UsuarioNotFoundException("usuario ausente")).getStatusCode());
        assertEquals("usuario ausente",
                handler.errorNoEncontrado(new UsuarioNotFoundException("usuario ausente")).getBody());
    }

    @Test
    void convierteDuplicadosEn409() {
        assertEquals(HttpStatus.CONFLICT,
                handler.handleUsuarioAlreadyExist(new UsuarioAlreadyExistException("duplicado")).getStatusCode());

        var response = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException("duplicate key"));
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(409, response.getBody().get("status"));
        assertEquals(HttpStatus.CONFLICT.getReasonPhrase(), response.getBody().get("error"));
        assertNotNull(response.getBody().get("timestamp"));
    }
}
