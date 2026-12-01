package edu.uclm.esi.tysweb.beusu.dto;

public record RegistroCiudadanoRequest(
        String nombre,
        String apellidos,
        String correo,
        String password,
        String confirmacionPassword,
        String firma) {
}