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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Orden de compra a un proveedor (SDD-14). Crearla no cambia existencias:
 * el stock sube cuando el Bodeguero registra la recepción (SDD-15).
 */
@Entity
@Table(name = "compras")
public class Compra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idCompra;

    /** Código visible, p. ej. OC-00012. */
    @Column(unique = true, length = 20)
    private String codigo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_proveedor", nullable = false)
    private Proveedor proveedor;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_creado_por", nullable = false)
    private Usuario creadoPor;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoCompra estado = EstadoCompra.CONFIRMADA;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(length = 300)
    private String observacion;

    @OneToMany(mappedBy = "compra", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("idDetalle")
    private List<CompraDetalle> detalles = new ArrayList<>();

    public Compra() {
    }

    public void agregar(CompraDetalle d) {
        d.setCompra(this);
        detalles.add(d);
        total = total.add(d.getSubtotal());
    }

    /** Después de una recepción: PARCIAL si falta algo por llegar, RECIBIDA si llegó todo. */
    public void actualizarEstado() {
        boolean todo = detalles.stream().allMatch(d -> d.getPendiente() == 0);
        boolean algo = detalles.stream().anyMatch(d -> d.getCantidadRecibida() > 0);
        estado = todo ? EstadoCompra.RECIBIDA : (algo ? EstadoCompra.PARCIAL : EstadoCompra.CONFIRMADA);
    }

    public boolean isPorRecibir() {
        return estado != EstadoCompra.RECIBIDA;
    }

    public int getUnidadesPedidas() { return detalles.stream().mapToInt(CompraDetalle::getCantidadPedida).sum(); }
    public int getUnidadesRecibidas() { return detalles.stream().mapToInt(CompraDetalle::getCantidadRecibida).sum(); }

    public Long getIdCompra() { return idCompra; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public Proveedor getProveedor() { return proveedor; }
    public void setProveedor(Proveedor proveedor) { this.proveedor = proveedor; }
    public Usuario getCreadoPor() { return creadoPor; }
    public void setCreadoPor(Usuario creadoPor) { this.creadoPor = creadoPor; }
    public LocalDateTime getFecha() { return fecha; }
    public EstadoCompra getEstado() { return estado; }
    public BigDecimal getTotal() { return total; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
    public List<CompraDetalle> getDetalles() { return detalles; }
}
