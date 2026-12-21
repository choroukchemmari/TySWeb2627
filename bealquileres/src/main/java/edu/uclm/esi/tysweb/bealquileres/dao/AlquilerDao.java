package edu.uclm.esi.tysweb.bealquileres.dao;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;

public interface AlquilerDao extends JpaRepository<Alquiler, String> {

    // Alquiler sin terminar del ciudadano (la bicicleta que "debe")
    Optional<Alquiler> findFirstByCorreoAndFechaFinIsNull(String correo);

    // Alquiler sin terminar de una bicicleta
    Optional<Alquiler> findFirstByVehiculoIdAndFechaFinIsNull(Long vehiculoId);

    // Bicicletas alquiladas que van ahora mismo hacia esa estación (tienen su hueco reservado)
    long countByEstacionDestinoAndFechaFinIsNull(Estacion estacionDestino);
}
