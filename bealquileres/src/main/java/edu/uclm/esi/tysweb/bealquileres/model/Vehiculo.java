package edu.uclm.esi.tysweb.bealquileres.model;

import java.time.Duration;
import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity 
public class Vehiculo {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Double latitud;
    private Double longitud;

    private Double distanciaTotal = 0.0;
    // Batería guardada (%) y hora en que se guardó. Mientras la bicicleta está
    // aparcada en una estación se carga: ver bateriaActual()
    private Double bateria = 100.0;

    private LocalDateTime bateriaActualizada;

    private Boolean activo = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "municipio_id", nullable = true)
    private Municipio municipio;

    // Estación de recarga en la que está la bicicleta (null si no está en ninguna)
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "estacion_id", nullable = true)
    private Estacion estacion;

    // Estado de la bicicleta y observaciones del funcionario (pinchada, robada...)
    // Se guarda como texto (no como ENUM de MySQL) para poder añadir estados nuevos
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private EstadoVehiculo estado = EstadoVehiculo.DISPONIBLE;

    @Column(length = 500)
    private String observaciones;

    // Prerreserva de compra: mientras no caduque, la bicicleta no está libre.
    // Cuando el pago se confirma, prerreservaExpira pasa a null y la asignación es definitiva.
    @Column(length = 36)
    private String reservaId;

    private LocalDateTime prerreservaExpira;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Double getLatitud() {
        return latitud;
    }

    public void setLatitud(Double latitud) {
        this.latitud = latitud;
    }

    public Double getLongitud() {
        return longitud;
    }

    public void setLongitud(Double longitud) {
        this.longitud = longitud;
    }

    public Double getDistanciaTotal() {
        return distanciaTotal;
    }

    public void setDistanciaTotal(Double distanciaTotal) {
        this.distanciaTotal = distanciaTotal;
    }

    public Double getBateria() {
        return bateria;
    }

    public void setBateria(Double bateria) {
        this.bateria = bateria;
    }

    public LocalDateTime getBateriaActualizada() {
        return bateriaActualizada;
    }

    // Puntos de batería que gana por hora aparcada en una estación (carga completa en 4 h)
    public static final double CARGA_POR_HORA = 25.0;

    /**
     * Batería real en el momento "ahora": si está aparcada en una estación, la
     * guardada + 25 puntos por hora desde que se guardó, con tope 100.
     * Si no está en ninguna estación (por ejemplo, alquilada), no se carga.
     */
    public double bateriaActual(LocalDateTime ahora) {
        double base = this.bateria == null ? 100.0 : this.bateria;
        if (this.estacion == null || this.bateriaActualizada == null || ahora.isBefore(this.bateriaActualizada))
            return base;
        double horas = Duration.between(this.bateriaActualizada, ahora).toMillis() / 3_600_000.0;
        return Math.min(100.0, base + CARGA_POR_HORA * horas);
    }

    // Guarda la batería y la hora (a partir de aquí cuenta la carga si está aparcada)
    public void fijarBateria(double valor, LocalDateTime ahora) {
        this.bateria = Math.max(0.0, Math.min(100.0, valor));
        this.bateriaActualizada = ahora;
    }

    // Guarda la carga acumulada hasta "ahora" (antes de que la bicicleta cambie de sitio)
    public void consolidarCarga(LocalDateTime ahora) {
        this.fijarBateria(this.bateriaActual(ahora), ahora);
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    public String getMatricula() {
        return String.format("%04d", this.id);
    }

    public Municipio getMunicipio() {
        return municipio;
    }

    public void setMunicipio(Municipio municipio) {
        this.municipio = municipio;
    }

    public Estacion getEstacion() {
        return estacion;
    }

    public void setEstacion(Estacion estacion) {
        this.estacion = estacion;
    }

    public EstadoVehiculo getEstado() {
        // Las bicicletas creadas antes de existir este campo no tienen estado guardado
        return this.estado != null ? this.estado : EstadoVehiculo.DISPONIBLE;
    }

    public void setEstado(EstadoVehiculo estado) {
        this.estado = estado;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }

    public String getReservaId() {
        return reservaId;
    }

    public void setReservaId(String reservaId) {
        this.reservaId = reservaId;
    }

    public LocalDateTime getPrerreservaExpira() {
        return prerreservaExpira;
    }

    public void setPrerreservaExpira(LocalDateTime prerreservaExpira) {
        this.prerreservaExpira = prerreservaExpira;
    }
}