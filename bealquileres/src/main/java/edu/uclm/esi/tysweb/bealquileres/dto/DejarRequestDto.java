package edu.uclm.esi.tysweb.bealquileres.dto;

// Aviso del simulador: la bicicleta "vehiculoId" ha llegado a su estación de destino
// después de recorrer "metros" metros
public record DejarRequestDto(Long vehiculoId, Double metros) {
}
