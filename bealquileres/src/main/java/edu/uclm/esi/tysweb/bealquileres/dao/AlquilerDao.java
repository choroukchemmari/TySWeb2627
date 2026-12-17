package edu.uclm.esi.tysweb.bealquileres.dao;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;

public interface AlquilerDao extends JpaRepository<Alquiler, String> {

    // Alquiler sin terminar del ciudadano (la bicicleta que "debe")
    Optional<Alquiler> findFirstByCorreoAndFechaFinIsNull(String correo);
}
