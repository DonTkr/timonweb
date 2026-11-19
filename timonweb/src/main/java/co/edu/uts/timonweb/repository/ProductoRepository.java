package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByCodigo(String codigo);

    boolean existsByCodigoAndIdProductoNot(String codigo, Long idProducto);

    List<Producto> findByActivoTrueOrderByNombre();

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
