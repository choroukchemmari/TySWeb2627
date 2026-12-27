package edu.uclm.esi.tysweb.beusu.services;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.warrenstrange.googleauth.GoogleAuthenticator;
import com.warrenstrange.googleauth.GoogleAuthenticatorConfig;

/**
 * Encapsula la librería com.warrenstrange:googleauth (Google Authenticator, TOTP),
 * igual que IdeeClient encapsula idee.es. Nunca escribe en logs el secreto ni los códigos.
 */
@Service
public class GoogleAuthClient {

    private final GoogleAuthenticator gAuth;

    // Nombre del servicio que se ve en la aplicación Google Authenticator
    private final String issuer;

    public GoogleAuthClient(@Value("${beusu.2fa.issuer}") String issuer) {
        // Códigos de 30 s; ventana 3 = el intervalo actual, el anterior y el siguiente (±30 s de desfase)
        GoogleAuthenticatorConfig config = new GoogleAuthenticatorConfig.GoogleAuthenticatorConfigBuilder()
                .setWindowSize(3)
                .build();
        this.gAuth = new GoogleAuthenticator(config);
        this.issuer = issuer;
    }

    /**
     * Crea un secreto nuevo (en base32) para una cuenta.
     */
    public String createCredentials() {
        return this.gAuth.createCredentials().getKey();
    }

    /**
     * URL que se pinta como QR para que Google Authenticator dé de alta la cuenta:
     * otpauth://totp/<issuer>:<email>?secret=<secreto>&issuer=<issuer>
     */
    public String getOtpAuthURL(String email, String key) {
        return "otpauth://totp/" + codificar(this.issuer) + ":" + codificar(email)
                + "?secret=" + key
                + "&issuer=" + codificar(this.issuer);
    }

    /**
     * Comprueba el código de 6 dígitos que muestra Google Authenticator (acepta ±30 s de desfase).
     * Cualquier cosa que no sean exactamente 6 dígitos es un código incorrecto.
     */
    public Boolean authorize(String secret, String code) {
        if (secret == null || code == null || !code.matches("\\d{6}"))
            return false;
        return this.gAuth.authorize(secret, Integer.parseInt(code));
    }

    // Codifica un texto para la URL (los espacios como %20, no como +)
    private static String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
