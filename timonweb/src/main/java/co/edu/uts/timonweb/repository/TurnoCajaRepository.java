package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.EstadoTurno;
import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TurnoCajaRepository extends JpaRepository<TurnoCaja, Long> {

    Optional<TurnoCaja> findFirstByCajeroAndEstado(Usuario cajero, EstadoTurno estado);

    List<TurnoCaja> findTop10ByCajeroOrderByFechaAperturaDesc(Usuario cajero);

    List<TurnoCaja> findByEstadoOrderByFechaAperturaAsc(EstadoTurno estado);
}
