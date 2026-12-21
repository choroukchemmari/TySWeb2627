package edu.uclm.esi.tysweb.bealquileres.http;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private AutenticacionInterceptor autenticacionInterceptor;

    @Autowired
    private RegistroOperacionesInterceptor registroOperacionesInterceptor;

    @Autowired
    private SoloAyuntamientoInterceptor soloAyuntamientoInterceptor;

    // Casos de uso del ayuntamiento: sesión válida y además cuenta de tipo AYUNTAMIENTO
    private static final String[] RUTAS_AYUNTAMIENTO = {
            "/api/vehiculos/createVehicles",
            "/api/vehiculos/getVehiculos",
            "/api/vehiculos/asignarVehiculos",
            "/api/vehiculos/ubicar",
            "/api/vehiculos/cambiarEstado",
            "/api/vehiculos/mios",
            "/api/municipios/load",
            "/api/estaciones/**",
            "/api/compras/prerreservar" };

    // Caso de uso Alquilar: cualquier sesión válida (alquilar exige además ser ciudadano)
    private static final String[] RUTAS_CIUDADANO = { "/api/alquileres/**" };

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Registro de operaciones (RT-LOG-01): todas las rutas /api
        registry.addInterceptor(this.registroOperacionesInterceptor)
                .addPathPatterns("/api/**");

        // Primero se valida la sesión con beusu (401) ...
        registry.addInterceptor(this.autenticacionInterceptor)
                .addPathPatterns(RUTAS_AYUNTAMIENTO)
                .addPathPatterns(RUTAS_CIUDADANO)
                // Dejar lo llama el simulador con la clave de servidor, no con sesión
                .excludePathPatterns("/api/alquileres/dejar");

        // ... y después, en las rutas del ayuntamiento, que no sea un ciudadano (403)
        registry.addInterceptor(this.soloAyuntamientoInterceptor)
                .addPathPatterns(RUTAS_AYUNTAMIENTO);
    }
}