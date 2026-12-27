package edu.uclm.esi.tysweb.beusu.http;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.view.RedirectView;

import edu.uclm.esi.tysweb.beusu.dto.Activar2faRequest;
import edu.uclm.esi.tysweb.beusu.dto.Activar2faResponse;
import edu.uclm.esi.tysweb.beusu.dto.ConfirmarPagoRegistroRequest;
import edu.uclm.esi.tysweb.beusu.dto.FirmaDto;
import edu.uclm.esi.tysweb.beusu.dto.Login2faResponse;
import edu.uclm.esi.tysweb.beusu.dto.LoginRequest;
import edu.uclm.esi.tysweb.beusu.dto.LoginResponse;
import edu.uclm.esi.tysweb.beusu.dto.NuevaPasswordRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoResponse;
import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import edu.uclm.esi.tysweb.beusu.dto.SesionDto;
import edu.uclm.esi.tysweb.beusu.dto.SolicitarPasswordRequest;
import edu.uclm.esi.tysweb.beusu.dto.VerificarCodigoRequest;
import edu.uclm.esi.tysweb.beusu.model.Cuenta;
import edu.uclm.esi.tysweb.beusu.services.CuentaService;

@RestController
@RequestMapping("/api/cuentas")
@CrossOrigin("*")
public class CuentaController {

    @Autowired
    private CuentaService service;

    @Value("${feayto.url}")
    private String feaytoUrl;

    @Value("${feus.url}")
    private String feusUrl;

    @PostMapping("/registrar")
    public void registrar(@RequestBody RegistroRequest request) {
        this.service.registrar(request);
    }

    // Ciudadano, fase 1: crea la cuenta (sin municipio, con firma) y prepara el pago de 100 EUR
    @PostMapping("/registrarCiudadano")
    public RegistroCiudadanoResponse registrarCiudadano(@RequestBody RegistroCiudadanoRequest request) {
        return this.service.registrarCiudadano(request);
    }

    // Ciudadano, fase 2: comprueba con Stripe que pago y entonces envia el correo de confirmacion
    @PostMapping("/confirmarPagoRegistro")
    public void confirmarPagoRegistro(@RequestBody ConfirmarPagoRegistroRequest request) {
        this.service.confirmarPagoRegistro(request);
    }

    @GetMapping("/confirmar")
    public RedirectView confirmar(@RequestParam String token) {
        String tipo = this.service.confirmar(token);
        return new RedirectView(this.frontDe(tipo) + "/login");
    }

    // Paso 1 del login: correo y contraseña -> token temporal de 2FA (todavía no hay sesión)
    @PostMapping("/login")
    public Login2faResponse login(@RequestBody LoginRequest request) {
        return this.service.login(request);
    }

    // Paso 2a (solo la primera vez): con el token temporal, URL otpauth:// para pintar el QR
    @PostMapping("/activar2FA")
    public Activar2faResponse activar2FA(@RequestBody Activar2faRequest request) {
        return new Activar2faResponse(this.service.activar2FA(request.token2fa()));
    }

    // Paso 2b: con el token temporal y el código de Google Authenticator -> token de sesión
    @PostMapping("/verificarCodigo")
    public LoginResponse verificarCodigo(@RequestBody VerificarCodigoRequest request) {
        return this.service.confirmarCodigo(request.token2fa(), request.codigo());
    }

    @GetMapping("/validateSession")
    public SesionDto validateSession(@RequestParam String sessionToken) {
        return this.service.validateSession(sessionToken);
    }

    // Firma del ciudadano de la sesion (el token va en la query; el registro de operaciones no la guarda)
    @GetMapping("/firma")
    public FirmaDto firma(@RequestParam String sessionToken) {
        return this.service.obtenerFirma(sessionToken);
    }

    @PostMapping("/logout")
    public void logout(@RequestParam String sessionToken) {
        this.service.logout(sessionToken);
    }

    // Responde igual exista o no el correo (RC-SEC-03)
    @PostMapping("/solicitarNuevaPassword")
    public void solicitarNuevaPassword(@RequestBody SolicitarPasswordRequest request) {
        this.service.solicitarNuevaPassword(request.correo());
    }

    // Enlace del correo: valida el token y redirige a la pagina de nueva contraseña de su web
    // (feus si la cuenta es de ciudadano, feayto si es de ayuntamiento o no se sabe)
    @GetMapping("/nuevaPassword")
    public RedirectView nuevaPassword(@RequestParam(required = false) String token) {
        // El tipo se mira antes de validar, porque al caducar el token se borra
        String front = this.frontDe(this.service.tipoCuentaPorTokenRecuperacion(token));
        try {
            this.service.validarTokenRecuperacion(token);
            return new RedirectView(front + "/nueva-password?token=" + token);
        } catch (ResponseStatusException e) {
            return new RedirectView(front + "/nueva-password?error=1");
        }
    }

    @PostMapping("/nuevaPassword")
    public void crearNuevaPassword(@RequestBody NuevaPasswordRequest request) {
        this.service.crearNuevaPassword(request);
    }

    // Cada tipo de cuenta tiene su propio front: ciudadanos en feus, ayuntamiento (o desconocido) en feayto
    private String frontDe(String tipo) {
        return Cuenta.CIUDADANO.equals(tipo) ? this.feusUrl : this.feaytoUrl;
    }
}