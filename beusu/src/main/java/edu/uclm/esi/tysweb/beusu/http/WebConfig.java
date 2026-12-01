package edu.uclm.esi.tysweb.beusu.http;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private RegistroOperacionesInterceptor registroOperacionesInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Registro de operaciones (RT-LOG-01): todas las rutas /api
        registry.addInterceptor(this.registroOperacionesInterceptor)
                .addPathPatterns("/api/**");
    }
}