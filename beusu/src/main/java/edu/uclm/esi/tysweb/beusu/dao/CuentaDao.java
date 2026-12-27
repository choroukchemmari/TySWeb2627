package edu.uclm.esi.tysweb.beusu.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.beusu.model.Cuenta;
import jakarta.persistence.LockModeType;

public interface CuentaDao extends JpaRepository<Cuenta, Long> {

    Cuenta findByCorreo(String correo);

    Cuenta findByToken(String token);

    Cuenta findByTokenSesion(String tokenSesion);

    Cuenta findByTokenRecuperacion(String tokenRecuperacion);

    // Bloquea la fila hasta el final de la transacción: así dos códigos enviados a la vez
    // no pueden saltarse el máximo de intentos del 2FA
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cuenta c where c.token2fa = :token2fa")
    Cuenta findByToken2faForUpdate(@Param("token2fa") String token2fa);

}