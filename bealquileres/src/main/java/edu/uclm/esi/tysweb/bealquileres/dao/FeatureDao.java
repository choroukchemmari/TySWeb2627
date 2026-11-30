package edu.uclm.esi.tysweb.bealquileres.dao;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

public interface FeatureDao extends JpaRepository<Feature, String> {

    boolean existsByMunicipio(Municipio municipio);

    List<Feature> findTop20ByMunicipioAndNameContainingIgnoreCaseOrderByNameAscNumberAsc(Municipio municipio,
            String name);

}