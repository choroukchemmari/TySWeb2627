package edu.uclm.esi.tysweb.bealquileres.http;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import edu.uclm.esi.tysweb.bealquileres.dto.SesionDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Rutas de los casos de uso del ayuntamiento: solo para cuentas de tipo AYUNTAMIENTO.
 * Se ejecuta después de AutenticacionInterceptor, que deja la sesión validada por
 * beusu en el atributo "sesion". Un ciudadano recibe 403.
 */
@Component
public class SoloAyuntamientoInterceptor implements HandlerInterceptor {

    public static final String AYUNTAMIENTO = "AYUNTAMIENTO";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {

        if ("OPTIONS".equalsIgnoreCase(request.getMethod()))
            return true;

        SesionDto sesion = (SesionDto) request.getAttribute("sesion");
        if (sesion == null || !AYUNTAMIENTO.equals(sesion.tipo()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo el personal del ayuntamiento puede hacer esta operación");

        return true;
    }
}
