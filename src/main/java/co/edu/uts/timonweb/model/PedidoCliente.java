package co.edu.uts.timonweb.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Pedido web para recoger en tienda (SDD-11 a SDD-13). No reserva stock: al crearlo
 * se valida la disponibilidad del momento. Nunca se borra: se cancela con motivo.
 */
@Entity
@Table(name = "pedidos_cliente")
public class PedidoCliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idPedido;

    /** Código que ve el cliente, p. ej. PW-00027. Se asigna al guardar por primera vez. */
    @Column(unique = true, length = 20)
    private String codigo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_cliente", nullable = false)
    private Usuario cliente;

    @Column(nullable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDate fechaRecogida;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoPedido estado = EstadoPedido.PENDIENTE;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalEstimado = BigDecimal.ZERO;

    @Column(length = 300)
    private String motivoCancelacion;

    private LocalDateTime fechaCancelacion;

    @ManyToOne
    @JoinColumn(name = "id_cancelado_por")
    private Usuario canceladoPor;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("idDetalle")
    private List<PedidoDetalle> detalles = new ArrayList<>();

    public PedidoCliente() {
    }

    public boolean isModificable() {
        return estado == EstadoPedido.PENDIENTE;
    }

    /** Reemplaza las líneas y recalcula el total estimado con los precios vigentes. */
    public void reemplazarLineas(List<PedidoDetalle> nuevas) {
        detalles.clear();
        for (PedidoDetalle d : nuevas) {
            d.setPedido(this);
            detalles.add(d);
        }
        totalEstimado = detalles.stream().map(PedidoDetalle::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void cancelar(String motivo, Usuario quien) {
        estado = EstadoPedido.CANCELADO;
        motivoCancelacion = motivo;
        canceladoPor = quien;
        fechaCancelacion = LocalDateTime.now();
    }

    public int getTotalUnidades() {
        return detalles.stream().mapToInt(PedidoDetalle::getCantidad).sum();
    }

    public Long getIdPedido() { return idPedido; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public Usuario getCliente() { return cliente; }
    public void setCliente(Usuario cliente) { this.cliente = cliente; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDate getFechaRecogida() { return fechaRecogida; }
    public void setFechaRecogida(LocalDate fechaRecogida) { this.fechaRecogida = fechaRecogida; }
    public EstadoPedido getEstado() { return estado; }
    public void setEstado(EstadoPedido estado) { this.estado = estado; }
    public BigDecimal getTotalEstimado() { return totalEstimado; }
    public String getMotivoCancelacion() { return motivoCancelacion; }
    public LocalDateTime getFechaCancelacion() { return fechaCancelacion; }
    public Usuario getCanceladoPor() { return canceladoPor; }
    public List<PedidoDetalle> getDetalles() { return detalles; }
}
