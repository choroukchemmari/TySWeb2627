package edu.uclm.esi.tysweb.bealquileres.dto;

// Datos de la sesión certificados por beusu.
// tipo: AYUNTAMIENTO o CIUDADANO. pagado: true si el ciudadano pagó los 100 EUR del registro.
public record SesionDto(String nombre, String apellidos, String correo, String municipio,
        String tipo, boolean pagado) {
}
