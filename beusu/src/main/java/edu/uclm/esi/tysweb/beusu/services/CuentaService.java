package edu.uclm.esi.tysweb.beusu.services;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.beusu.dao.CuentaDao;
import edu.uclm.esi.tysweb.beusu.dao.IntentoLoginFallidoDao;
import edu.uclm.esi.tysweb.beusu.dto.ConfirmarPagoRegistroRequest;
import edu.uclm.esi.tysweb.beusu.dto.Login2faResponse;
import edu.uclm.esi.tysweb.beusu.dto.FirmaDto;
import edu.uclm.esi.tysweb.beusu.dto.LoginRequest;
import edu.uclm.esi.tysweb.beusu.dto.LoginResponse;
import edu.uclm.esi.tysweb.beusu.dto.NuevaPasswordRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoResponse;
import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import edu.uclm.esi.tysweb.beusu.dto.SesionDto;
import edu.uclm.esi.tysweb.beusu.model.Cuenta;
import edu.uclm.esi.tysweb.beusu.model.IntentoLoginFallido;

@Service
public class CuentaService {

    // Tope de la firma (imagen en base64) para no llenar la BD
    private static final int MAX_FIRMA = 500_000;

    @Autowired
    private CuentaDao dao;

    @Autowired
    private IntentoLoginFallidoDao intentoLoginFallidoDao;

    @Autowired
    private IdeeClient ideeClient;

    @Autowired
    private EmailService emailService;

    @Autowired
    private PaymentsService paymentsService;

    @Autowired
    private GoogleAuthClient googleAuthClient;

    @Value("${beusu.token.minutos-caducidad}")
    private long minutosCaducidad;

    @Value("${beusu.sesion.minutos-caducidad}")
    private long minutosCaducidadSesion;

    @Value("${beusu.recuperacion.minutos-caducidad}")
    private long minutosCaducidadRecuperacion;

    @Value("${beusu.2fa.minutos-caducidad}")
    private long minutosCaducidad2fa;

    @Value("${beusu.2fa.max-intentos}")
    private int maxIntentos2fa;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public void registrar(RegistroRequest request) {

        if (!request.password().equals(request.confirmacionPassword()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Las contraseñas no coinciden");

        this.validarPassword(request.password());

        Cuenta existente = this.dao.findByCorreo(request.correo());

        if (existente != null) {
            if (existente.isActiva())
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta activa con ese correo");

            this.dao.delete(existente);
        }

        if (!this.ideeClient.existe(request.municipio()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe el municipio " + request.municipio());

        Cuenta cuenta = new Cuenta();
        cuenta.setTipo(Cuenta.AYUNTAMIENTO);
        cuenta.setNombre(request.nombre());
        cuenta.setApellidos(request.apellidos());
        cuenta.setCorreo(request.correo());
        cuenta.setMunicipio(request.municipio());
        cuenta.setLatitud(request.latitud());
        cuenta.setLongitud(request.longitud());
        cuenta.setPassword(this.passwordEncoder.encode(request.password()));

        String token = UUID.randomUUID().toString();
        cuenta.setToken(token);
        cuenta.setFechaCreacionToken(LocalDateTime.now());
        cuenta.setFechaValidacion(null);

        this.dao.save(cuenta);

        this.emailService.enviarConfirmacionRegistro(cuenta.getCorreo(), token);
    }

    // ---------- Registro de ciudadano (con pago de 100 euros y firma) ----------

    /**
     * Fase 1: valida los datos, guarda la cuenta (inactiva, sin municipio) con su firma
     * y prepara el pago de 100 EUR. NO se envia el correo de confirmacion hasta que
     * se compruebe el pago (fase 2).
     */
    public RegistroCiudadanoResponse registrarCiudadano(RegistroCiudadanoRequest request) {

        if (esVacio(request.nombre()) || esVacio(request.apellidos()) || esVacio(request.correo())
                || esVacio(request.password()) || esVacio(request.firma()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faltan datos obligatorios (incluida la firma)");

        if (!request.password().equals(request.confirmacionPassword()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Las contraseñas no coinciden");

        this.validarPassword(request.password());

        if (!request.firma().startsWith("data:image/png;base64,") || request.firma().length() > MAX_FIRMA)
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "La firma no es válida");

        Cuenta existente = this.dao.findByCorreo(request.correo());
        if (existente != null && existente.isActiva())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta activa con ese correo");

        // Si Stripe falla, no se toca nada de la BD
        String clientSecret = this.paymentsService.crearPagoRegistro();

        if (existente != null)
            this.dao.delete(existente);

        Cuenta cuenta = new Cuenta();
        cuenta.setTipo(Cuenta.CIUDADANO);
        cuenta.setNombre(request.nombre());
        cuenta.setApellidos(request.apellidos());
        cuenta.setCorreo(request.correo());
        cuenta.setMunicipio(null);
        cuenta.setPassword(this.passwordEncoder.encode(request.password()));
        cuenta.setFirma(request.firma());
        cuenta.setIdPagoRegistro(clientSecret);
        cuenta.setToken(UUID.randomUUID().toString());
        cuenta.setFechaCreacionToken(LocalDateTime.now());
        cuenta.setFechaValidacion(null);
        this.dao.save(cuenta);

        return new RegistroCiudadanoResponse(clientSecret);
    }

    /**
     * Fase 2: el cliente dice que ha pagado, pero beusu se lo pregunta a Stripe.
     * Solo si el pago consta como completado se envia el correo de confirmacion.
     */
    public void confirmarPagoRegistro(ConfirmarPagoRegistroRequest request) {

        if (esVacio(request.correo()) || esVacio(request.clientSecret()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faltan datos");

        Cuenta cuenta = this.dao.findByCorreo(request.correo());

        if (cuenta == null || !Cuenta.CIUDADANO.equals(cuenta.getTipo()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe esa cuenta");

        if (!request.clientSecret().equals(cuenta.getIdPagoRegistro()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La transacción no es de esta cuenta");

        if (cuenta.getFechaPagoRegistro() != null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El pago ya estaba confirmado");

        // 402 si Stripe no tiene el pago como completado
        this.paymentsService.comprobarPagoRegistro(request.clientSecret());

        cuenta.setFechaPagoRegistro(LocalDateTime.now());
        // El plazo para confirmar el correo empieza ahora, no al rellenar el formulario
        cuenta.setFechaCreacionToken(LocalDateTime.now());
        this.dao.save(cuenta);

        this.emailService.enviarConfirmacionRegistro(cuenta.getCorreo(), cuenta.getToken());
    }

    // Devuelve el tipo de la cuenta (AYUNTAMIENTO o CIUDADANO) para saber a qué login redirigir
    public String confirmar(String token) {

        Cuenta cuenta = this.dao.findByToken(token);

        if (cuenta == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Token no válido");

        if (cuenta.isActiva())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cuenta ya está confirmada");

        LocalDateTime caducidad = cuenta.getFechaCreacionToken().plusMinutes(this.minutosCaducidad);

        if (LocalDateTime.now().isAfter(caducidad))
            throw new ResponseStatusException(HttpStatus.GONE, "El token ha caducado, vuelve a registrarte");

        cuenta.setFechaValidacion(LocalDateTime.now());
        this.dao.save(cuenta);

        this.emailService.enviarCuentaConfirmada(cuenta.getCorreo());

        return cuenta.getTipo();
    }

    /**
     * Primer paso del login: correo y contraseña. Si son correctos NO se crea la sesión:
     * se devuelve un token temporal de 2FA (corta duración) y si la cuenta ya tiene el
     * doble factor activo (entonces se pide el código) o no (entonces se activa primero).
     */
    public Login2faResponse login(LoginRequest request) {

        Cuenta cuenta = this.dao.findByCorreo(request.correo());

        if (cuenta == null) {
            this.registrarIntentoFallido(request.correo(), "Correo no encontrado");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo o contraseña incorrectos");
        }

        if (!this.passwordEncoder.matches(request.password(), cuenta.getPassword())) {
            this.registrarIntentoFallido(request.correo(), "Contraseña incorrecta");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo o contraseña incorrectos");
        }

        if (!cuenta.isActiva())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta todavía no ha sido confirmada");

        // Cada login correcto da un token temporal nuevo (el anterior deja de valer) y reinicia los intentos
        cuenta.setToken2fa(UUID.randomUUID().toString());
        cuenta.setFechaToken2fa(LocalDateTime.now());
        cuenta.setIntentos2fa(0);
        this.dao.save(cuenta);

        return new Login2faResponse(cuenta.getToken2fa(), cuenta.isFa2Activated());
    }

    // ---------- Doble factor (2FA) con Google Authenticator ----------

    /**
     * Activar el 2FA (primera vez): con el token temporal del login, devuelve la URL
     * otpauth:// que el front pinta como QR. Si el 2FA ya está activo: 409 y el secreto
     * no cambia. Si ya había un secreto sin confirmar se reutiliza (el QR ya escaneado sigue valiendo).
     */
    @Transactional
    public String activar2FA(String token2fa) {
        Cuenta cuenta = this.cuentaPorToken2fa(token2fa);

        if (cuenta.isFa2Activated())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El doble factor ya está activado en esta cuenta");

        if (cuenta.getSecretKey() == null) {
            cuenta.setSecretKey(this.googleAuthClient.createCredentials());
            this.dao.save(cuenta);
        }

        return this.googleAuthClient.getOtpAuthURL(cuenta.getCorreo(), cuenta.getSecretKey());
    }

    /**
     * Verificar el código de Google Authenticator con el token temporal del login. Solo un
     * código válido crea la sesión. El primer código correcto activa el 2FA de la cuenta.
     * Un código incorrecto gasta un intento (401); al agotarlos, el token temporal deja de valer.
     * noRollbackFor: el intento fallido se guarda aunque se lance el 401.
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public LoginResponse confirmarCodigo(String token2fa, String codigo) {
        // 400: faltan datos
        if (esVacio(codigo))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falta el código");

        Cuenta cuenta = this.cuentaPorToken2fa(token2fa);

        // 409: todavía no se ha pedido el QR (no hay secreto con el que comprobar)
        if (cuenta.getSecretKey() == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Primero hay que activar el doble factor");

        if (!this.googleAuthClient.authorize(cuenta.getSecretKey(), codigo.trim())) {
            int intentos = cuenta.getIntentos2fa() + 1;
            cuenta.setIntentos2fa(intentos);
            if (intentos >= this.maxIntentos2fa) {
                cuenta.setToken2fa(null);
                cuenta.setFechaToken2fa(null);
            }
            this.dao.save(cuenta);
            this.registrarIntentoFallido(cuenta.getCorreo(), "Código 2FA incorrecto");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Código incorrecto");
        }

        // Código correcto: el primero activa el 2FA; el token temporal es de un solo uso
        cuenta.setFa2Activated(true);
        cuenta.setToken2fa(null);
        cuenta.setFechaToken2fa(null);
        cuenta.setIntentos2fa(0);

        String tokenSesion = UUID.randomUUID().toString();
        cuenta.setTokenSesion(tokenSesion);
        cuenta.setHoraTokenSesion(LocalDateTime.now());
        this.dao.save(cuenta);

        return new LoginResponse(tokenSesion, cuenta.getNombre(), cuenta.getApellidos(), cuenta.getCorreo());
    }

    /**
     * Cuenta del token temporal de 2FA, con su fila bloqueada hasta el final de la transacción.
     * 400 si falta; 401 (mismo mensaje) si no existe o ha caducado.
     */
    private Cuenta cuentaPorToken2fa(String token2fa) {
        if (esVacio(token2fa))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falta el token de doble factor");

        ResponseStatusException invalido = new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "El token de doble factor no es válido o ha caducado: vuelve a iniciar sesión");

        Cuenta cuenta = this.dao.findByToken2faForUpdate(token2fa);
        if (cuenta == null)
            throw invalido;

        LocalDateTime caducidad = cuenta.getFechaToken2fa().plusMinutes(this.minutosCaducidad2fa);
        if (LocalDateTime.now().isAfter(caducidad)) {
            cuenta.setToken2fa(null);
            cuenta.setFechaToken2fa(null);
            this.dao.save(cuenta);
            throw invalido;
        }
        return cuenta;
    }

    public SesionDto validateSession(String tokenSesion) {

        // Sin token no hay sesión (si no, findByTokenSesion(null) casaría con cuentas sin sesión)
        if (tokenSesion == null || tokenSesion.isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Falta el token de sesión");

        Cuenta cuenta = this.dao.findByTokenSesion(tokenSesion);

        if (cuenta == null)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión no válida");

        LocalDateTime caducidadSesion = cuenta.getHoraTokenSesion().plusMinutes(this.minutosCaducidadSesion);

        if (LocalDateTime.now().isAfter(caducidadSesion)) {
            cuenta.setTokenSesion(null);
            this.dao.save(cuenta);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La sesión ha caducado");
        }

        return new SesionDto(cuenta.getNombre(), cuenta.getApellidos(), cuenta.getCorreo(), cuenta.getMunicipio(),
                cuenta.getTipo(), cuenta.getFechaPagoRegistro() != null);
    }

    // Firma dibujada al crear la cuenta de ciudadano (se muestra en cada login)
    public FirmaDto obtenerFirma(String tokenSesion) {
        this.validateSession(tokenSesion); // 401 si no hay sesion valida
        Cuenta cuenta = this.dao.findByTokenSesion(tokenSesion);
        if (cuenta.getFirma() == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Esta cuenta no tiene firma");
        return new FirmaDto(cuenta.getFirma());
    }

    public void logout(String tokenSesion) {
        Cuenta cuenta = this.dao.findByTokenSesion(tokenSesion);
        if (cuenta != null) {
            cuenta.setTokenSesion(null);
            this.dao.save(cuenta);
        }
    }

    // ---------- Recuperación de contraseña ----------

    public void solicitarNuevaPassword(String correo) {

        Cuenta cuenta = (correo == null) ? null : this.dao.findByCorreo(correo);

        // Si no existe o no está activa, no se hace nada: el controlador
        // responde igual en todos los casos (RC-SEC-03, mensaje neutro)
        if (cuenta == null || !cuenta.isActiva())
            return;

        // Al sobrescribir el token se invalida cualquier solicitud anterior
        String token = UUID.randomUUID().toString();
        cuenta.setTokenRecuperacion(token);
        cuenta.setFechaTokenRecuperacion(LocalDateTime.now());
        this.dao.save(cuenta);

        this.emailService.enviarRecuperacionPassword(cuenta.getCorreo(), token);
    }

    public void validarTokenRecuperacion(String token) {
        this.cuentaPorTokenRecuperacion(token);
    }

    // Tipo de la cuenta (AYUNTAMIENTO o CIUDADANO) dueña de un token de recuperación, o null
    // si no hay ninguna. No comprueba la caducidad ni cambia nada: solo sirve para saber a qué
    // web redirigir el enlace del correo (también cuando ha caducado).
    public String tipoCuentaPorTokenRecuperacion(String token) {
        if (this.esVacio(token))
            return null;
        Cuenta cuenta = this.dao.findByTokenRecuperacion(token);
        return cuenta == null ? null : cuenta.getTipo();
    }

    public void crearNuevaPassword(NuevaPasswordRequest request) {

        Cuenta cuenta = this.cuentaPorTokenRecuperacion(request.token());

        if (request.password() == null || !request.password().equals(request.confirmacionPassword()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Las contraseñas no coinciden");

        this.validarPassword(request.password());

        cuenta.setPassword(this.passwordEncoder.encode(request.password()));

        // El token es de un solo uso (RC-SEC-04) y se cierran las sesiones abiertas
        // (y cualquier login a medias del doble factor)
        cuenta.setTokenRecuperacion(null);
        cuenta.setFechaTokenRecuperacion(null);
        cuenta.setTokenSesion(null);
        cuenta.setToken2fa(null);
        cuenta.setFechaToken2fa(null);
        this.dao.save(cuenta);

        this.emailService.enviarPasswordCambiada(cuenta.getCorreo());
    }

    private Cuenta cuentaPorTokenRecuperacion(String token) {

        // Mismo error si no existe o si ha caducado: no se revela cuál de los dos
        ResponseStatusException invalido = new ResponseStatusException(
                HttpStatus.GONE, "El enlace no es válido o ha caducado");

        if (token == null || token.isBlank())
            throw invalido;

        Cuenta cuenta = this.dao.findByTokenRecuperacion(token);

        if (cuenta == null)
            throw invalido;

        LocalDateTime caducidad = cuenta.getFechaTokenRecuperacion()
                .plusMinutes(this.minutosCaducidadRecuperacion);

        if (LocalDateTime.now().isAfter(caducidad)) {
            cuenta.setTokenRecuperacion(null);
            cuenta.setFechaTokenRecuperacion(null);
            this.dao.save(cuenta);
            throw invalido;
        }

        return cuenta;
    }

    private boolean esVacio(String texto) {
        return texto == null || texto.isBlank();
    }

    // Regla de contraseña: mínimo 8 caracteres, con mayúscula, minúscula, número y símbolo
    private void validarPassword(String password) {
        if (password == null
                || !password.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$"))
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE,
                    "La contraseña debe tener al menos 8 caracteres, con mayúscula, minúscula, número y símbolo");
    }

    private void registrarIntentoFallido(String correo, String motivo) {
        IntentoLoginFallido intento = new IntentoLoginFallido();
        intento.setCorreo(correo);
        intento.setFecha(LocalDateTime.now());
        intento.setMotivo(motivo);
        this.intentoLoginFallidoDao.save(intento);
    }
}