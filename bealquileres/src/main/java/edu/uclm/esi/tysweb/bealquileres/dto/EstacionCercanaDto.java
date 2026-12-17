package edu.uclm.esi.tysweb.bealquileres.dto;

import java.util.List;

// Estación más cercana al ciudadano que tiene bicicletas libres, con esas bicicletas
public record EstacionCercanaDto(String id, String direccion, String municipio,
        Double latitud, Double longitud, long distanciaMetros, List<BiciAlquilableDto> bicis) {
}
