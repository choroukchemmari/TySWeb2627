package edu.uclm.esi.tysweb.bealquileres.model;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Alquiler de una bicicleta por un ciudadano. Mientras fechaFin sea null,
 * el ciudadano "debe" la bicicleta y no puede alquilar otra.
 */
@Entity
@Table(indexes = @Index(columnList = "correo"),
       uniqueConstraints = @UniqueConstraint(name = "uk_alquiler_correo_activo", columnNames = "correo_activo"))
public class Alquiler {

    @Id @Column(length = 36)
    private String id;

    // Correo del ciudadano (sale de la sesión certificada por beusu)
    @Column(nullable = false)
    private String correo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehiculo_id", nullable = false)
    private Vehiculo vehiculo;

    // Estación de la que salió la bicicleta
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estacion_origen_id", nullable = false)
    private Estacion estacionOrigen;

    // Estación a la que va la bicicleta (la elige bealquileres al alquilar: otra
    // estación del municipio con hueco). Su hueco queda reservado mientras dure el alquiler
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "estacion_destino_id")
    private Estacion estacionDestino;

    @Column(nullable = false)
    private LocalDateTime fechaInicio;

    // null mientras la bicicleta no se haya dejado en una estación (caso Dejar)
    private LocalDateTime fechaFin;

    // Igual que correo mientras el alquiler está en curso, y null cuando termina.
    // Es UNIQUE: la base de datos impide que un ciudadano tenga dos alquileres
    // en curso aunque lleguen dos peticiones a la vez (MySQL admite varios null)
    @Column(name = "correo_activo")
    private String correoActivo;

    public Alquiler() {
        this.id = UUID.randomUUID().toString();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    public Vehiculo getVehiculo() { return vehiculo; }
    public void setVehiculo(Vehiculo vehiculo) { this.vehiculo = vehiculo; }

    public Estacion getEstacionOrigen() { return estacionOrigen; }
    public void setEstacionOrigen(Estacion estacionOrigen) { this.estacionOrigen = estacionOrigen; }

    public Estacion getEstacionDestino() { return estacionDestino; }
    public void setEstacionDestino(Estacion estacionDestino) { this.estacionDestino = estacionDestino; }

    public LocalDateTime getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDateTime fechaInicio) { this.fechaInicio = fechaInicio; }

    public LocalDateTime getFechaFin() { return fechaFin; }

    public String getCorreoActivo() { return correoActivo; }

    // Empieza el alquiler: el ciudadano pasa a "deber" la bicicleta
    public void empezar(String correo, LocalDateTime fecha) {
        this.correo = correo;
        this.correoActivo = correo;
        this.fechaInicio = fecha;
        this.fechaFin = null;
    }

    // Termina el alquiler (caso Dejar): deja de deberla y puede alquilar otra
    public void terminar(LocalDateTime fecha) {
        this.fechaFin = fecha;
        this.correoActivo = null;
    }
}
