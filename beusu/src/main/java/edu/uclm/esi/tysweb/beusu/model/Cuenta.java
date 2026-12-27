package edu.uclm.esi.tysweb.beusu.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;

@Entity
public class Cuenta {

    public static final String AYUNTAMIENTO = "AYUNTAMIENTO";
    public static final String CIUDADANO = "CIUDADANO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombre;
    private String apellidos;
    private String correo;
    private String municipio;
    private Double latitud;
    private Double longitud;
    private String password;

    // AYUNTAMIENTO o CIUDADANO (las cuentas antiguas, sin valor, son de ayuntamiento)
    private String tipo;

    // Firma dibujada en el canvas (imagen en base64), solo ciudadanos
    @Lob
    @Column(columnDefinition = "longtext")
    private String firma;

    // Pago unico de 100 euros al crear la cuenta de ciudadano
    @Column(length = 255)
    private String idPagoRegistro;
    private LocalDateTime fechaPagoRegistro;

    private String token;
    private LocalDateTime fechaCreacionToken;
    private LocalDateTime fechaValidacion;

    @Column(length = 36, unique = true)
    private String tokenSesion;
    private LocalDateTime horaTokenSesion;

    @Column(length = 36, unique = true)
    private String tokenRecuperacion;
    private LocalDateTime fechaTokenRecuperacion;

    // ---------- Doble factor (2FA) con Google Authenticator ----------

    // Secreto TOTP compartido con la aplicación Google Authenticator (nunca se escribe en logs)
    @Column(length = 64)
    private String secretKey;

    // Se pone a true con el PRIMER código correcto (las cuentas antiguas, sin valor, no lo tienen activo)
    private Boolean fa2Activated = false;

    // Token temporal que da el login (tras correo y contraseña correctos) para activar o verificar el 2FA
    @Column(length = 36, unique = true)
    private String token2fa;
    private LocalDateTime fechaToken2fa;

    // Códigos incorrectos con el token temporal actual
    private Integer intentos2fa = 0;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    public String getMunicipio() { return municipio; }
    public void setMunicipio(String municipio) { this.municipio = municipio; }

    public Double getLatitud() { return latitud; }
    public void setLatitud(Double latitud) { this.latitud = latitud; }

    public Double getLongitud() { return longitud; }
    public void setLongitud(Double longitud) { this.longitud = longitud; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getTipo() { return tipo == null ? AYUNTAMIENTO : tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public String getFirma() { return firma; }
    public void setFirma(String firma) { this.firma = firma; }

    public String getIdPagoRegistro() { return idPagoRegistro; }
    public void setIdPagoRegistro(String idPagoRegistro) { this.idPagoRegistro = idPagoRegistro; }

    public LocalDateTime getFechaPagoRegistro() { return fechaPagoRegistro; }
    public void setFechaPagoRegistro(LocalDateTime fechaPagoRegistro) { this.fechaPagoRegistro = fechaPagoRegistro; }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public LocalDateTime getFechaCreacionToken() { return fechaCreacionToken; }
    public void setFechaCreacionToken(LocalDateTime fechaCreacionToken) { this.fechaCreacionToken = fechaCreacionToken; }

    public LocalDateTime getFechaValidacion() { return fechaValidacion; }
    public void setFechaValidacion(LocalDateTime fechaValidacion) { this.fechaValidacion = fechaValidacion; }

    public boolean isActiva() { return fechaValidacion != null; }

    public String getTokenSesion() { return tokenSesion; }
    public void setTokenSesion(String tokenSesion) { this.tokenSesion = tokenSesion; }

    public LocalDateTime getHoraTokenSesion() { return horaTokenSesion; }
    public void setHoraTokenSesion(LocalDateTime horaTokenSesion) { this.horaTokenSesion = horaTokenSesion; }

    public String getTokenRecuperacion() { return tokenRecuperacion; }
    public void setTokenRecuperacion(String tokenRecuperacion) { this.tokenRecuperacion = tokenRecuperacion; }

    public LocalDateTime getFechaTokenRecuperacion() { return fechaTokenRecuperacion; }
    public void setFechaTokenRecuperacion(LocalDateTime fechaTokenRecuperacion) { this.fechaTokenRecuperacion = fechaTokenRecuperacion; }

    public String getSecretKey() { return secretKey; }
    public void setSecretKey(String secretKey) { this.secretKey = secretKey; }

    public boolean isFa2Activated() { return Boolean.TRUE.equals(fa2Activated); }
    public void setFa2Activated(Boolean fa2Activated) { this.fa2Activated = fa2Activated; }

    public String getToken2fa() { return token2fa; }
    public void setToken2fa(String token2fa) { this.token2fa = token2fa; }

    public LocalDateTime getFechaToken2fa() { return fechaToken2fa; }
    public void setFechaToken2fa(LocalDateTime fechaToken2fa) { this.fechaToken2fa = fechaToken2fa; }

    public int getIntentos2fa() { return intentos2fa == null ? 0 : intentos2fa; }
    public void setIntentos2fa(Integer intentos2fa) { this.intentos2fa = intentos2fa; }
}