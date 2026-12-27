package edu.uclm.esi.tysweb.beusu.dto;

// url: otpauth://... que el front pinta como QR para Google Authenticator
public record Activar2faResponse(String url) {
}
