package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

    private final EstacionDao estacionDao;
    private final VehiculoDao vehiculoDao;
    private final AlquilerDao alquilerDao;

    public AlquilerService(EstacionDao estacionDao, VehiculoDao vehiculoDao, AlquilerDao alquilerDao) {
        this.estacionDao = estacionDao;
        this.vehiculoDao = vehiculoDao;
        this.alquilerDao = alquilerDao;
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
        List<BiciAlquilableDto> bicis = bicisMejor.stream()
                .map(v -> new BiciAlquilableDto(v.getId(), v.getMatricula(), v.getBateria()))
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

        // Se libera la bicicleta: deja de estar en la estación y queda ALQUILADA
        // (así el ayuntamiento no puede ubicarla ni cambiarle el estado mientras tanto)
        vehiculo.setEstacion(null);
        vehiculo.setEstado(EstadoVehiculo.ALQUILADA);
        this.vehiculoDao.save(vehiculo);

        Alquiler alquiler = new Alquiler();
        alquiler.setVehiculo(vehiculo);
        alquiler.setEstacionOrigen(estacion);
        alquiler.empezar(sesion.correo(), LocalDateTime.now());

        // 409: si a la vez entró otra petición del mismo ciudadano, la restricción
        // UNIQUE de correo_activo rechaza esta y se deshace todo (también la bici)
        try {
            this.alquilerDao.saveAndFlush(alquiler);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya tienes una bicicleta alquilada: déjala en una estación antes de alquilar otra");
        }

        return toDto(alquiler);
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
        Feature origen = alquiler.getEstacionOrigen().getFeature();
        String direccion = origen.getName() + (origen.getNumber() != null ? " " + origen.getNumber() : "");
        return new AlquilerDto(alquiler.getId(), v.getId(), v.getMatricula(), v.getBateria(),
                direccion, alquiler.getFechaInicio());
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
                .sorted(Comparator.comparing(Vehiculo::getBateria, Comparator.nullsLast(Comparator.reverseOrder())))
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
