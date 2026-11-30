package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dao.FeatureDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.EstacionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.EstacionListaDto;
import edu.uclm.esi.tysweb.bealquileres.dto.PuntoDto;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

@Service
public class EstacionService {

    private final EstacionDao estacionDao;
    private final FeatureDao featureDao;
    private final MunicipioDao municipioDao;
    private final VehiculoDao vehiculoDao;

    public EstacionService(EstacionDao estacionDao, FeatureDao featureDao, MunicipioDao municipioDao,
            VehiculoDao vehiculoDao) {
        this.estacionDao = estacionDao;
        this.featureDao = featureDao;
        this.municipioDao = municipioDao;
        this.vehiculoDao = vehiculoDao;
    }

    /**
     * Ubicar estación. El municipio viene de la sesión certificada por beusu,
     * nunca del cliente (requisito 9.1).
     */
    @Transactional
    public EstacionDto ubicar(String nombreMunicipio, String featureId, Integer capacidad) {
        // 400: faltan datos
        if (featureId == null || featureId.isBlank() || capacidad == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hay que indicar el punto de interés y la capacidad");

        // 406: capacidad no válida
        if (capacidad < 1)
            throw new ResponseStatusException(HttpStatus.NOT_ACCEPTABLE, "La capacidad debe ser al menos 1");

        // 409: precondición: los puntos de interés del municipio deben estar cargados
        Municipio municipio = this.municipioDao.findByName(nombreMunicipio);
        if (municipio == null || !this.featureDao.existsByMunicipio(municipio))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Los puntos de interés del municipio no están cargados");

        // 404: el punto de interés no existe
        Feature feature = this.featureDao.findById(featureId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El punto de interés no existe"));

        // 403: el punto de interés es de otro municipio
        if (!feature.getMunicipio().getId().equals(municipio.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El punto de interés no pertenece a su municipio");

        // 409: ya hay una estación en ese punto
        if (this.estacionDao.existsByFeature(feature))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya hay una estación en ese punto de interés");

        Estacion estacion = new Estacion();
        estacion.setFeature(feature);
        estacion.setMunicipio(municipio);
        estacion.setCapacidad(capacidad);
        this.estacionDao.save(estacion);

        return new EstacionDto(estacion.getId(), feature.getId(), feature.getLatitude(), feature.getLongitude(),
                estacion.getCapacidad());
    }

    /**
     * Busca puntos de interés del municipio del funcionario cuyo nombre contenga el texto.
     */
    @Transactional(readOnly = true)
    public List<PuntoDto> buscarPuntos(String nombreMunicipio, String texto) {
        // 400: texto demasiado corto
        if (texto == null || texto.trim().length() < 3)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escriba al menos 3 letras para buscar");

        // 409: los puntos de interés del municipio deben estar cargados
        Municipio municipio = this.municipioDao.findByName(nombreMunicipio);
        if (municipio == null || !this.featureDao.existsByMunicipio(municipio))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Los puntos de interés del municipio no están cargados");

        return this.featureDao
                .findTop20ByMunicipioAndNameContainingIgnoreCaseOrderByNameAscNumberAsc(municipio, texto.trim())
                .stream()
                .map(f -> new PuntoDto(f.getId(), f.getName(), f.getNumber(), f.getZipCode(),
                        f.getLatitude(), f.getLongitude(), this.estacionDao.existsByFeature(f)))
                .toList();
    }

    /**
     * Lista las estaciones del municipio del funcionario, con su ocupación.
     */
    @Transactional(readOnly = true)
    public List<EstacionListaDto> listar(String nombreMunicipio) {
        // 409: el municipio debe estar cargado
        Municipio municipio = this.municipioDao.findByName(nombreMunicipio);
        if (municipio == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El municipio no está cargado");

        return this.estacionDao.findAll().stream()
                .filter(e -> e.getMunicipio().getId().equals(municipio.getId()))
                .map(e -> {
                    Feature f = e.getFeature();
                    String direccion = f.getName() + (f.getNumber() != null ? " " + f.getNumber() : "");
                    return new EstacionListaDto(e.getId(), direccion, f.getLatitude(), f.getLongitude(),
                            e.getCapacidad(), this.vehiculoDao.countByEstacion(e));
                })
                .toList();
    }
}