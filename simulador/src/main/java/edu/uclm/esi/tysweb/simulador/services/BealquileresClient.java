package edu.uclm.esi.tysweb.simulador.services;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Llamadas del simulador a bealquileres (clave de servidor X-Api-Key).
 */
@Service
public class BealquileresClient {

    private static final Logger log = LoggerFactory.getLogger(BealquileresClient.class);

    // Si bealquileres no responde, se reintenta unas veces antes de rendirse
    private static final int INTENTOS = 3;
    private static final long ESPERA_MS = 5000;

    private final RestClient restClient;
    private final String apiKey;

    public BealquileresClient(@Value("${bealquileres.url:http://localhost:8081/api}") String url,
                              @Value("${servicios.api-key}") String apiKey) {
        this.restClient = RestClient.builder().baseUrl(url).build();
        this.apiKey = apiKey;
    }

    /**
     * Caso Dejar: la bicicleta ha llegado a su estación de destino tras recorrer "metros".
     * Devuelve true si bealquileres lo ha aceptado.
     */
    public boolean dejar(int matricula, double metros) {
        for (int intento = 1; intento <= INTENTOS; intento++) {
            try {
                this.restClient.post()
                        .uri("/alquileres/dejar")
                        .header("X-Api-Key", this.apiKey)
                        .body(Map.of("vehiculoId", matricula, "metros", metros))
                        .retrieve()
                        .toBodilessEntity();
                return true;
            } catch (RestClientResponseException e) {
                // bealquileres ha contestado con un error (401, 404, 409...): reintentar no sirve
                log.warn("[dejar] bealquileres rechaza dejar la bicicleta {}: HTTP {}", matricula,
                        e.getStatusCode().value());
                return false;
            } catch (Exception e) {
                log.warn("[dejar] bealquileres no responde (intento {} de {}) al dejar la bicicleta {}",
                        intento, INTENTOS, matricula);
                if (intento < INTENTOS) {
                    try {
                        Thread.sleep(ESPERA_MS);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return false;
                    }
                }
            }
        }
        return false;
    }
}
