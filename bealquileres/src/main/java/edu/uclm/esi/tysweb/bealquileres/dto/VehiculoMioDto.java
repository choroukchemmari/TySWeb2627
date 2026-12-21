package edu.uclm.esi.tysweb.bealquileres.dto;

// bateria: batería actual en % (con la carga acumulada si está aparcada en una estación)
public record VehiculoMioDto(Long id, String estado, String observaciones, String estacionId, Boolean activo,
        Double bateria) {
}