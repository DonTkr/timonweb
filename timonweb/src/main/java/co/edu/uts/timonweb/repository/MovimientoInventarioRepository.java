package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.MovimientoInventario;
import co.edu.uts.timonweb.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Long> {

    /** Kardex de un producto, del más reciente al más antiguo. */
    List<MovimientoInventario> findByProductoOrderByFechaDescIdMovimientoDesc(Producto producto);

    List<MovimientoInventario> findTop40ByOrderByFechaDescIdMovimientoDesc();
}
