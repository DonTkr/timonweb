package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.Producto;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByCodigo(String codigo);

    /**
     * Carga el producto bloqueando su fila hasta que termine la transacción (SELECT ... FOR UPDATE).
     * Así dos cajas que venden el mismo producto a la vez no pueden dejar el stock en negativo.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.idProducto = :id")
    Optional<Producto> findParaActualizar(@Param("id") Long id);

    Optional<Producto> findByCodigoAndActivoTrue(String codigo);

    /** Productos que se pueden pedir o vender: activos y con precio. */
    @Query("select p from Producto p where p.activo = true and p.precioVenta > 0 order by p.categoria.nombre, p.nombre")
    List<Producto> findVendibles();

    boolean existsByCodigoAndIdProductoNot(String codigo, Long idProducto);

    List<Producto> findByActivoTrueOrderByNombre();

    List<Producto> findByCategoriaIdCategoriaAndActivoTrueOrderByNombre(Long idCategoria);

    @Query("select p from Producto p where p.activo = true and p.stockActual <= p.stockMinimo order by p.nombre")
    List<Producto> findConStockBajo();

    /** Listado del CRUD: texto en nombre/código, categoría y estado opcionales. */
    @Query("""
           select p from Producto p
           where (:texto = '' or lower(p.nombre) like concat('%', :texto, '%')
                  or lower(p.codigo) like concat('%', :texto, '%'))
             and (:idCategoria is null or p.categoria.idCategoria = :idCategoria)
             and (:activo is null or p.activo = :activo)
           order by p.activo desc, p.nombre
           """)
    List<Producto> buscar(@Param("texto") String texto, @Param("idCategoria") Long idCategoria,
                          @Param("activo") Boolean activo);
}
