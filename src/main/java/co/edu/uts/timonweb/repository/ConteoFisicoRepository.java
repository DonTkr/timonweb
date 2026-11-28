package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.ConteoFisico;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConteoFisicoRepository extends JpaRepository<ConteoFisico, Long> {

    List<ConteoFisico> findTop30ByOrderByFechaDesc();
}
