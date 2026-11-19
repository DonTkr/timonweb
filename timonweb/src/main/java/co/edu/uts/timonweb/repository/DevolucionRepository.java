package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.Devolucion;
import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.model.Venta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DevolucionRepository extends JpaRepository<Devolucion, Long> {

    List<Devolucion> findByTurnoOrderByFechaDesc(TurnoCaja turno);

    List<Devolucion> findByVentaOrderByFechaDesc(Venta venta);
}
