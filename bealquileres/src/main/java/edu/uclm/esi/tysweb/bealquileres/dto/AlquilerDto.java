package edu.uclm.esi.tysweb.bealquileres.dto;

import java.time.LocalDateTime;

// Alquiler en curso del ciudadano
public record AlquilerDto(String id, Long vehiculoId, String matricula, Double bateria,
        String estacionOrigen, String estacionDestino, LocalDateTime fechaInicio) {
}
