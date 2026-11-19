package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.model.Venta;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VentaRepository extends JpaRepository<Venta, Long> {

    List<Venta> findByTurnoOrderByFechaDesc(TurnoCaja turno);

    Optional<Venta> findByNumeroIgnoreCase(String numero);

    /** Bloquea la venta mientras se registra una devolución, para no devolver dos veces lo mismo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Venta v where v.idVenta = :id")
    Optional<Venta> findParaActualizar(@Param("id") Long id);
}
