package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.Proveedor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    List<Proveedor> findByActivoTrueOrderByNombre();

    /** Listado del CRUD: texto en nombre/NIT y estado opcional. */
    @Query("""
           select p from Proveedor p
           where (:texto = '' or lower(p.nombre) like concat('%', :texto, '%')
                  or coalesce(p.nit, '') like concat('%', :texto, '%'))
             and (:activo is null or p.activo = :activo)
           order by p.activo desc, p.nombre
           """)
    List<Proveedor> buscar(@Param("texto") String texto, @Param("activo") Boolean activo);
}
