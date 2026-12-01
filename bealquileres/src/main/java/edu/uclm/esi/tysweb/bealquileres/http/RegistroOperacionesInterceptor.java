package edu.uclm.esi.tysweb.bealquileres.http;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Registro de operaciones (RT-LOG-01 / RC-AUD).
 * Apunta metodo, ruta, codigo de respuesta y duracion.
 * NUNCA registra cabeceras, cuerpo ni query string (pueden llevar tokens o credenciales).
 */
@Component
public class RegistroOperacionesInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger("operaciones");
    private static final String INICIO = "registro.inicio";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(INICIO, System.currentTimeMillis());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
            Exception ex) {
        Object inicio = request.getAttribute(INICIO);
        long ms = inicio == null ? -1 : System.currentTimeMillis() - (Long) inicio;
        log.info("{} {} -> {} ({} ms) desde {}", request.getMethod(), request.getRequestURI(),
                response.getStatus(), ms, request.getRemoteAddr());
    }
}