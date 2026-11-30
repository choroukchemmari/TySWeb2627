package edu.uclm.esi.tysweb.bealquileres.dto;

public record EstacionListaDto(String id, String direccion, Double latitud, Double longitud,
        int capacidad, long ocupadas) {
}