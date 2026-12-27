package edu.uclm.esi.tysweb.beusu.dto;

// codigo: los 6 dígitos que muestra Google Authenticator
public record VerificarCodigoRequest(String token2fa, String codigo) {
}
