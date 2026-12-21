package edu.uclm.esi.tysweb.bealquileres;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ajustes de la base de datos que ddl-auto=update no hace solo. Se ejecuta en
 * cada arranque y no pasa nada por repetirlo.
 */
@Component
public class MigracionBaseDatos implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    public MigracionBaseDatos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Hibernate creó "estado" como ENUM de MySQL con los valores de entonces;
        // como texto admite estados nuevos (ALQUILADA) sin volver a tocar la tabla
        this.jdbc.execute("ALTER TABLE vehiculo MODIFY estado VARCHAR(20) NULL");

        // Bicicletas con un alquiler sin terminar alquiladas antes de existir el estado ALQUILADA
        this.jdbc.update("UPDATE vehiculo SET estado = 'ALQUILADA' "
                + "WHERE id IN (SELECT vehiculo_id FROM alquiler WHERE fecha_fin IS NULL)");

        // Bicicletas aparcadas sin hora de batería (de antes de existir la carga): empiezan a cargarse ahora
        this.jdbc.update("UPDATE vehiculo SET bateria_actualizada = NOW() "
                + "WHERE estacion_id IS NOT NULL AND bateria_actualizada IS NULL");

        // Alquileres en curso creados antes de existir la columna correo_activo
        this.jdbc.update("UPDATE alquiler SET correo_activo = correo "
                + "WHERE fecha_fin IS NULL AND correo_activo IS NULL");
    }
}
