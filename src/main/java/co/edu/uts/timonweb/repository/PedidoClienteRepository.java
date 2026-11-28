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

    /** Bloquea el pedido mientras se cobra su entrega, para no entregarlo dos veces. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from PedidoCliente p where p.idPedido = :id")
    java.util.Optional<PedidoCliente> findParaActualizar(@org.springframework.data.repository.query.Param("id") Long id);

    long countByEstadoAndFechaRecogida(EstadoPedido estado, java.time.LocalDate fecha);
}
