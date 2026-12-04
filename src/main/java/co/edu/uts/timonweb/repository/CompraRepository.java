package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.Compra;
import co.edu.uts.timonweb.model.EstadoCompra;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    List<Compra> findAllByOrderByFechaDesc();

    List<Compra> findByEstadoInOrderByFechaAsc(Collection<EstadoCompra> estados);

    long countByEstadoIn(Collection<EstadoCompra> estados);
}
