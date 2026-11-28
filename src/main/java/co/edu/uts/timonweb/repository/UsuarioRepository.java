package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCorreoIgnoreCase(String correo);

    boolean existsByCorreoIgnoreCase(String correo);

    boolean existsByCorreoIgnoreCaseAndIdUsuarioNot(String correo, Long idUsuario);

    Optional<Usuario> findByTokenRecuperacion(String tokenRecuperacion);

    /** Listado del CRUD: texto en nombre/correo/documento, rol y estado opcionales. */
    @Query("""
           select u from Usuario u
           where (:texto = '' or lower(u.nombreCompleto) like concat('%', :texto, '%')
                  or lower(u.correo) like concat('%', :texto, '%')
                  or coalesce(u.documento, '') like concat('%', :texto, '%'))
             and (:rol = '' or u.rol.nombreRol = :rol)
             and (:activo is null or u.activo = :activo)
           order by u.activo desc, u.nombreCompleto
           """)
    List<Usuario> buscar(@Param("texto") String texto, @Param("rol") String rol,
                         @Param("activo") Boolean activo);
}
