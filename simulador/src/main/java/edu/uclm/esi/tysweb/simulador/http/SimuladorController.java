package edu.uclm.esi.tysweb.simulador.http;

import java.util.List;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import edu.uclm.esi.tysweb.simulador.dto.AlquilerSimuladoDto;
import edu.uclm.esi.tysweb.simulador.dto.GeneracionDto;
import edu.uclm.esi.tysweb.simulador.dto.MunicipioDto;
import edu.uclm.esi.tysweb.simulador.dto.PuntoRutaDto;
import edu.uclm.esi.tysweb.simulador.dto.VehiculoDto;
import edu.uclm.esi.tysweb.simulador.services.SimuladorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/simulador")
@CrossOrigin("*")
@Tag(
    name = "Vehículos",
    description = "Operaciones relacionadas con la simulación de la circulación de bicicletas"
)
public class SimuladorController {

    private static final Logger log = LoggerFactory.getLogger(SimuladorController.class);

    @Autowired
    private SimuladorService service;

    // Clave compartida con bealquileres para las llamadas entre servidores
    @Value("${servicios.api-key}")
    private String apiKey;

    @PostMapping("/alquiler")
    @Operation(summary = "Aviso de bealquileres: un ciudadano ha alquilado una bicicleta y empieza a circular")
    public void alquiler(@RequestBody AlquilerSimuladoDto aviso,
            @RequestHeader(value = "X-Api-Key", required = false) String clave) {
        log.info("[alquiler] Aviso recibido: matrícula {}, municipio '{}'",
                aviso == null ? null : aviso.matricula(), aviso == null ? null : aviso.municipio());
        boolean valida = clave != null && MessageDigest.isEqual(
                clave.getBytes(StandardCharsets.UTF_8), this.apiKey.getBytes(StandardCharsets.UTF_8));
        if (!valida) {
            log.warn("[alquiler] Aviso rechazado: clave de servidor no válida");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Clave de servidor no válida");
        }

        this.service.iniciarAlquiler(aviso);
    }

    @GetMapping("/getCities") @Operation(summary = "Devuelve las ciudades dadas de alta")
    public List<MunicipioDto> getCities() {
        return this.service.getCities();
    }

    @PostMapping("/simulacionAleatoria")
    @Operation(
        summary = "Genera bicicletas en coordenadas aleatorias para la ciudad pasada como parámetro"
    )
    public void simulacionAleatoria(@RequestParam @Parameter(description = "Nombre de la ciudad") String city) {
        this.service.simulacionAleatoria(city);
    }

    @PostMapping("/generateBicycle")
    @Operation(
        summary = "Genera una bicicleta en coordenadas aleatorias para la ciudad pasada como parámetro"
    )
    public GeneracionDto generateBicycle(@RequestParam @Parameter(description = "Nombre de la ciudad") String city) {
        return this.service.generateBicycle(city);
    }

    @GetMapping("/getVehiculos/{city}")
    @Operation(
        summary = "Devuelve los vehículos que están circulando en la ciudad pasada como parámetro"
    )
    public List<VehiculoDto> getVehiculos(@PathVariable @Parameter(description = "Nombre de la ciudad") String city) {
        return this.service.getVehiculos(city);
    }

    @GetMapping("/getRuta/{city}")
    public List<PuntoRutaDto> getRuta(@PathVariable @Parameter(description = "Nombre de la ciudad") String city,
             @RequestParam @Parameter(description = "Matrícula del vehículo") Integer matricula) {
        return this.service.getRuta(city, matricula);
    }
}
