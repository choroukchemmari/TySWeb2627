package edu.uclm.esi.tysweb.beusu.dto;

// Respuesta del login tras correo y contraseña correctos: NO trae la sesión, sino un
// token temporal para activar (si fa2Activado es false) o verificar el doble factor
public record Login2faResponse(String token2fa, boolean fa2Activado) {
}
