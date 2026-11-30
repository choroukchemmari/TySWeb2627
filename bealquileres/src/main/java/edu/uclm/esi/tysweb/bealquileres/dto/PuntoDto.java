package edu.uclm.esi.tysweb.bealquileres.dto;

public record PuntoDto(String id, String nombre, String numero, String codigoPostal,
        Double latitud, Double longitud, boolean tieneEstacion) {
}