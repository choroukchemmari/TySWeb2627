package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoSimulado;

@Component
public class SimuladorClient {

    private final RestClient restClient;

    // Clave compartida con el simulador para las llamadas entre servidores
    private final String apiKey;

    public SimuladorClient(@Value("${simulador.url:http://localhost:8082}") String simuladorUrl,
                           @Value("${servicios.api-key}") String apiKey) {
        this.restClient = RestClient.builder()
                .baseUrl(simuladorUrl)
                .build();
        this.apiKey = apiKey;
    }

    /**
     * Avisa al simulador de que un ciudadano ha alquilado la bicicleta: empieza
     * a circular desde el punto de interés de su estación hacia el de la estación de destino.
     */
    public void avisarAlquiler(long matricula, String municipio, String featureOrigenId, String featureDestinoId) {
        this.restClient.post()
                .uri("/simulador/alquiler")
                .header("X-Api-Key", this.apiKey)
                .body(Map.of("matricula", matricula, "municipio", municipio,
                        "featureOrigenId", featureOrigenId, "featureDestinoId", featureDestinoId))
                .retrieve()
                .toBodilessEntity();
    }

    public List<VehiculoSimulado> getVehiculos(String city) {
        List<VehiculoSimulado> vehiculos = restClient.get()
                .uri("/simulador/getVehiculos/{city}", city)
                .retrieve()
                .body(new ParameterizedTypeReference<List<VehiculoSimulado>>() {});

        return vehiculos == null ? List.of() : vehiculos;
    }

    /**
     * Devuelve tal cual el JSON que da el simulador (lista de vehículos de la ciudad),
     * para reenviarlo por WebSocket sin convertirlo.
     */
    public String getVehiculosJson(String city) {
        String json = restClient.get()
                .uri("/simulador/getVehiculos/{city}", city)
                .retrieve()
                .body(String.class);

        return json == null ? "[]" : json;
    }
}