package edu.uclm.esi.tysweb.bealquileres.http;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import edu.uclm.esi.tysweb.bealquileres.dto.AlquilarRequestDto;
import edu.uclm.esi.tysweb.bealquileres.dto.AlquilerDto;
import edu.uclm.esi.tysweb.bealquileres.dto.EstacionCercanaDto;
import edu.uclm.esi.tysweb.bealquileres.dto.SesionDto;
import edu.uclm.esi.tysweb.bealquileres.services.AlquilerService;

@RestController
@RequestMapping("/api/alquileres")
@CrossOrigin("*")
public class AlquilerController {

    private final AlquilerService service;

    public AlquilerController(AlquilerService service) {
        this.service = service;
    }

    // Estación más cercana con bicicletas libres (coordenadas enviadas por el navegador del ciudadano)
    @GetMapping("/estacionCercana")
    public EstacionCercanaDto estacionCercana(@RequestParam(required = false) Double latitud,
            @RequestParam(required = false) Double longitud) {
        return this.service.estacionCercana(latitud, longitud);
    }

    // Alquilar una bicicleta de una estación
    @PostMapping("/alquilar")
    public AlquilerDto alquilar(@RequestBody AlquilarRequestDto request,
            @RequestAttribute("sesion") SesionDto sesion) {
        return this.service.alquilar(sesion, request.vehiculoId());
    }

    // Alquiler en curso del ciudadano (204 sin cuerpo si no debe ninguna bicicleta)
    @GetMapping("/actual")
    public ResponseEntity<AlquilerDto> actual(@RequestAttribute("sesion") SesionDto sesion) {
        AlquilerDto alquiler = this.service.alquilerActual(sesion);
        return alquiler == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(alquiler);
    }
}
