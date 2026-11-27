package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    List<Categoria> findByActivoTrueOrderByNombre();

    List<Categoria> findAllByOrderByActivoDescNombreAsc();

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdCategoriaNot(String nombre, Long idCategoria);

    /** Cuántos productos activos usan la categoría: no se inactiva una categoría en uso. */
    @Query("select count(p) from Producto p where p.categoria.idCategoria = :idCategoria and p.activo = true")
    long contarProductosActivos(@Param("idCategoria") Long idCategoria);
}
