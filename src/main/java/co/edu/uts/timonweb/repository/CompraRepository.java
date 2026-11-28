package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.Compra;
import co.edu.uts.timonweb.model.EstadoCompra;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    List<Compra> findAllByOrderByFechaDesc();

    List<Compra> findByEstadoInOrderByFechaAsc(Collection<EstadoCompra> estados);

    long countByEstadoIn(Collection<EstadoCompra> estados);

    /** Bloquea la orden mientras se registra una recepción, para no recibir dos veces lo mismo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Compra c where c.idCompra = :id")
    Optional<Compra> findParaActualizar(@Param("id") Long id);
}
