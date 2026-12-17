package edu.uclm.esi.tysweb.bealquileres.http;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import edu.uclm.esi.tysweb.bealquileres.dto.SesionDto;
import edu.uclm.esi.tysweb.bealquileres.services.BeusuClient;

/**
 * Antes de abrir el WebSocket, pregunta a beusu si el token de sesión es válido.
 * Si no lo es, rechaza la conexión con el 4XX correspondiente.
 */
@Component
public class AutenticacionHandshakeInterceptor implements HandshakeInterceptor {

    @Autowired
    private BeusuClient beusuClient;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
            WebSocketHandler wsHandler, Map<String, Object> attributes) {

        String token = null;
        if (request instanceof ServletServerHttpRequest servletRequest)
            token = servletRequest.getServletRequest().getParameter("sessionToken");

        if (token == null || token.isBlank()) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        try {
            SesionDto sesion = this.beusuClient.validar(token);
            // El mapa del municipio es solo para el personal del ayuntamiento
            if (!SoloAyuntamientoInterceptor.AYUNTAMIENTO.equals(sesion.tipo())) {
                response.setStatusCode(HttpStatus.FORBIDDEN);
                return false;
            }
            attributes.put("sesion", sesion);
            return true;
        } catch (ResponseStatusException e) {
            response.setStatusCode(e.getStatusCode());
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
            WebSocketHandler wsHandler, Exception exception) {
        // Nada que hacer
    }
}