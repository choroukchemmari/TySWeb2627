package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.AlquilerDao;
import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.AlquilerDto;
import edu.uclm.esi.tysweb.bealquileres.dto.BiciAlquilableDto;
import edu.uclm.esi.tysweb.bealquileres.dto.EstacionCercanaDto;
import edu.uclm.esi.tysweb.bealquileres.dto.SesionDto;
import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.EstadoVehiculo;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

/**
 * Caso de uso Alquilar (ciudadano).
 */
@Service
public class AlquilerService {

    private static final double RADIO_TIERRA_METROS = 6_371_000;

    private static final String CIUDADANO = "CIUDADANO";

    // Autonomía de una bicicleta con la batería al 100 %
    private static final double AUTONOMIA_METROS = 50_000;

    private static final Logger log = LoggerFactory.getLogger(AlquilerService.class);

    private final EstacionDao estacionDao;
    private final VehiculoDao vehiculoDao;
    private final AlquilerDao alquilerDao;
    private final SimuladorClient simuladorClient;

    public AlquilerService(EstacionDao estacionDao, VehiculoDao vehiculoDao, AlquilerDao alquilerDao,
            SimuladorClient simuladorClient) {
        this.estacionDao = estacionDao;
        this.vehiculoDao = vehiculoDao;
        this.alquilerDao = alquilerDao;
        this.simuladorClient = simuladorClient;
    }

    /**
     * Busca la estación más cercana a las coordenadas del ciudadano que tenga
     * al menos una bicicleta que se pueda alquilar, y devuelve esas bicicletas.
     */
    @Transactional(readOnly = true)
    public EstacionCercanaDto estacionCercana(Double latitud, Double longitud) {
        // 400: faltan datos
        if (latitud == null || longitud == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faltan las coordenadas");

        // 406: coordenadas imposibles
        if (latitud < -90 || latitud > 90 || longitud < -180 || longitud > 180)
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Coordenadas no válidas");

        Estacion mejor = null;
        List<Vehiculo> bicisMejor = List.of();
        double distanciaMejor = Double.MAX_VALUE;

        for (Estacion estacion : this.estacionDao.findAll()) {
            List<Vehiculo> libres = this.bicisAlquilables(estacion);
            if (libres.isEmpty())
                continue;

            Feature punto = estacion.getFeature();
            double distancia = distanciaMetros(latitud, longitud, punto.getLatitude(), punto.getLongitude());
            if (distancia < distanciaMejor) {
                mejor = estacion;
                bicisMejor = libres;
                distanciaMejor = distancia;
            }
        }

        // 404: no hay ninguna estación con bicicletas libres
        if (mejor == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No hay ninguna estación con bicicletas libres");

        Feature punto = mejor.getFeature();
        String direccion = punto.getName() + (punto.getNumber() != null ? " " + punto.getNumber() : "");
        // Batería real (con la carga acumulada en la estación)
        LocalDateTime ahora = LocalDateTime.now();
        List<BiciAlquilableDto> bicis = bicisMejor.stream()
                .map(v -> new BiciAlquilableDto(v.getId(), v.getMatricula(), v.bateriaActual(ahora)))
                .toList();

        return new EstacionCercanaDto(mejor.getId(), direccion, mejor.getMunicipio().getName(),
                punto.getLatitude(), punto.getLongitude(), Math.round(distanciaMejor), bicis);
    }

    /**
     * Alquilar: el ciudadano se lleva una bicicleta de una estación.
     * El correo, el tipo de cuenta y si pagó los 100 EUR salen de la sesión
     * certificada por beusu, nunca del cliente.
     */
    @Transactional
    public AlquilerDto alquilar(SesionDto sesion, Long vehiculoId) {
        // 400: faltan datos
        if (vehiculoId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hay que indicar la bicicleta");

        // 403: solo los ciudadanos alquilan
        if (!CIUDADANO.equals(sesion.tipo()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo los ciudadanos pueden alquilar bicicletas");

        // 402: tiene que haber pagado los 100 EUR del registro
        if (!sesion.pagado())
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "No consta el pago de los 100 € del registro");

        // 409: no puede deber ninguna bicicleta
        if (this.alquilerDao.findFirstByCorreoAndFechaFinIsNull(sesion.correo()).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya tienes una bicicleta alquilada: déjala en una estación antes de alquilar otra");

        // 404: la bicicleta no existe (se bloquea su fila hasta el final de la transacción)
        Vehiculo vehiculo = this.vehiculoDao.findByIdForUpdate(vehiculoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La bicicleta no existe"));

        // 409: la bicicleta no está en una estación o no se puede alquilar (averiada, ya alquilada...)
        Estacion estacion = vehiculo.getEstacion();
        if (estacion == null || !esAlquilable(vehiculo))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esa bicicleta no está disponible");

        // 409: tiene que haber otra estación del municipio con hueco a la que llevarla
        Estacion destino = this.elegirDestino(estacion);

        // Se libera la bicicleta: deja de estar en la estación y queda ALQUILADA
        // (así el ayuntamiento no puede ubicarla ni cambiarle el estado mientras tanto)
        // Antes de salir se guarda la batería ya cargada (fuera de la estación no se carga)
        vehiculo.consolidarCarga(LocalDateTime.now());
        vehiculo.setEstacion(null);
        vehiculo.setEstado(EstadoVehiculo.ALQUILADA);
        this.vehiculoDao.save(vehiculo);

        Alquiler alquiler = new Alquiler();
        alquiler.setVehiculo(vehiculo);
        alquiler.setEstacionOrigen(estacion);
        alquiler.setEstacionDestino(destino);
        alquiler.empezar(sesion.correo(), LocalDateTime.now());

        // 409: si a la vez entró otra petición del mismo ciudadano, la restricción
        // UNIQUE de correo_activo rechaza esta y se deshace todo (también la bici)
        try {
            this.alquilerDao.saveAndFlush(alquiler);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya tienes una bicicleta alquilada: déjala en una estación antes de alquilar otra");
        }

        // Se avisa al simulador solo cuando el alquiler ya está guardado (después del commit)
        this.avisarSimuladorAlTerminar(vehiculo.getId(), estacion.getMunicipio().getName(),
                estacion.getFeature().getId(), destino.getFeature().getId());

        return toDto(alquiler);
    }

    /**
     * Dejar: el simulador avisa de que la bicicleta ha llegado a la estación de destino.
     * Se cierra el alquiler, la bicicleta queda DISPONIBLE en esa estación (con sus
     * coordenadas) y se le resta batería según los metros recorridos.
     */
    @Transactional
    public void dejar(Long vehiculoId, Double metros) {
        // 400: faltan datos
        if (vehiculoId == null || metros == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hay que indicar la bicicleta y los metros recorridos");

        // 406: metros imposibles
        if (metros < 0 || metros.isNaN() || metros.isInfinite())
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "Los metros recorridos no son válidos");

        // 404: la bicicleta no existe (se bloquea su fila hasta el final de la transacción)
        Vehiculo vehiculo = this.vehiculoDao.findByIdForUpdate(vehiculoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La bicicleta no existe"));

        // 409: la bicicleta no está alquilada, o su alquiler no tiene estación de destino
        Alquiler alquiler = this.alquilerDao.findFirstByVehiculoIdAndFechaFinIsNull(vehiculoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "La bicicleta no está alquilada"));
        Estacion destino = alquiler.getEstacionDestino();
        if (destino == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El alquiler no tiene estación de destino");

        // El ciudadano deja de deber la bicicleta (y se libera el hueco reservado en el destino)
        alquiler.terminar(LocalDateTime.now());
        this.alquilerDao.save(alquiler);

        // La bicicleta queda aparcada y disponible en la estación de destino
        Feature punto = destino.getFeature();
        vehiculo.setEstacion(destino);
        vehiculo.setLatitud(punto.getLatitude());
        vehiculo.setLongitud(punto.getLongitude());
        vehiculo.setEstado(EstadoVehiculo.DISPONIBLE);

        // Batería: 50 km de autonomía al 100 %, nunca por debajo de 0. Se guarda ya
        // descontada con la hora de ahora: desde aquí empieza a cargarse en la estación
        double bateria = vehiculo.getBateria() == null ? 100.0 : vehiculo.getBateria();
        vehiculo.fijarBateria(bateria - metros * 100.0 / AUTONOMIA_METROS, LocalDateTime.now());
        double distancia = vehiculo.getDistanciaTotal() == null ? 0.0 : vehiculo.getDistanciaTotal();
        vehiculo.setDistanciaTotal(distancia + metros);
        this.vehiculoDao.save(vehiculo);

        log.info("[dejar] Bicicleta {} dejada en {} tras {} m (batería {} %)", vehiculoId,
                direccion(destino), Math.round(metros), Math.round(vehiculo.getBateria() * 10) / 10.0);
    }

    /**
     * Elige al azar otra estación del mismo municipio que tenga hueco libre.
     * Hueco = capacidad - bicicletas aparcadas - bicicletas alquiladas que ya van hacia ella.
     * La estación elegida se bloquea (FOR UPDATE) y se vuelve a contar, para que dos
     * alquileres simultáneos no se queden con el mismo último hueco.
     */
    private Estacion elegirDestino(Estacion origen) {
        List<Estacion> candidatas = new ArrayList<>(this.estacionDao.findAll().stream()
                .filter(e -> e.getMunicipio().getId().equals(origen.getMunicipio().getId()))
                .filter(e -> !e.getId().equals(origen.getId()))
                .toList());
        Collections.shuffle(candidatas);

        for (Estacion candidata : candidatas) {
            Estacion bloqueada = this.estacionDao.findByIdForUpdate(candidata.getId()).orElse(null);
            if (bloqueada != null && this.huecosLibres(bloqueada) > 0)
                return bloqueada;
        }

        throw new ResponseStatusException(HttpStatus.CONFLICT,
                "No hay ninguna otra estación con hueco donde dejar la bicicleta");
    }

    private long huecosLibres(Estacion estacion) {
        return estacion.getCapacidad()
                - this.vehiculoDao.countByEstacion(estacion)
                - this.alquilerDao.countByEstacionDestinoAndFechaFinIsNull(estacion);
    }

    /**
     * Registra el aviso al simulador para cuando la transacción se confirme. Si el
     * simulador no responde, el alquiler sigue siendo válido: solo se anota en el log.
     */
    private void avisarSimuladorAlTerminar(long matricula, String municipio, String featureOrigenId,
            String featureDestinoId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    simuladorClient.avisarAlquiler(matricula, municipio, featureOrigenId, featureDestinoId);
                } catch (Exception e) {
                    log.warn("No se ha podido avisar al simulador del alquiler de la bicicleta {}", matricula);
                }
            }
        });
    }

    /**
     * Alquiler en curso del ciudadano de la sesión, o null si no debe ninguna bicicleta.
     */
    @Transactional(readOnly = true)
    public AlquilerDto alquilerActual(SesionDto sesion) {
        return this.alquilerDao.findFirstByCorreoAndFechaFinIsNull(sesion.correo())
                .map(AlquilerService::toDto)
                .orElse(null);
    }

    private static AlquilerDto toDto(Alquiler alquiler) {
        Vehiculo v = alquiler.getVehiculo();
        return new AlquilerDto(alquiler.getId(), v.getId(), v.getMatricula(), v.getBateria(),
                direccion(alquiler.getEstacionOrigen()), direccion(alquiler.getEstacionDestino()),
                alquiler.getFechaInicio());
    }

    private static String direccion(Estacion estacion) {
        if (estacion == null)
            return null;
        Feature f = estacion.getFeature();
        return f.getName() + (f.getNumber() != null ? " " + f.getNumber() : "");
    }

    // Disponible, activa y comprada de forma definitiva (sin prerreserva pendiente)
    private static boolean esAlquilable(Vehiculo v) {
        return v.getEstado() == EstadoVehiculo.DISPONIBLE
                && Boolean.TRUE.equals(v.getActivo())
                && v.getPrerreservaExpira() == null;
    }

    /**
     * Bicicletas de la estación que se pueden alquilar. Las de más batería, primero.
     */
    private List<Vehiculo> bicisAlquilables(Estacion estacion) {
        return this.vehiculoDao.findByEstacion(estacion).stream()
                .filter(AlquilerService::esAlquilable)
                .sorted(Comparator.comparingDouble((Vehiculo v) -> v.bateriaActual(LocalDateTime.now())).reversed())
                .toList();
    }

    // Distancia en metros entre dos puntos (fórmula del haversine)
    private static double distanciaMetros(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * RADIO_TIERRA_METROS * Math.asin(Math.sqrt(a));
    }
}
