package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.EstadoPedido;
import co.edu.uts.timonweb.model.PedidoCliente;
import co.edu.uts.timonweb.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PedidoClienteRepository extends JpaRepository<PedidoCliente, Long> {

    List<PedidoCliente> findByClienteOrderByFechaCreacionDesc(Usuario cliente);

    List<PedidoCliente> findByEstadoOrderByFechaRecogidaAscIdPedidoAsc(EstadoPedido estado);

    List<PedidoCliente> findTop50ByOrderByFechaCreacionDesc();

    long countByEstado(EstadoPedido estado);

    long countByEstadoAndFechaRecogida(EstadoPedido estado, java.time.LocalDate fecha);
}
