package co.edu.uts.timonweb.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Devolución sobre una venta (SDD-20). Solo las unidades en buen estado vuelven al stock;
 * el reembolso se paga en efectivo desde el turno abierto del cajero.
 */
@Entity
@Table(name = "devoluciones")
public class Devolucion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idDevolucion;

    /** Código visible, p. ej. DV-00003. */
    @Column(unique = true, length = 20)
    private String codigo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_venta", nullable = false)
    private Venta venta;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_turno", nullable = false)
    private TurnoCaja turno;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    @Column(nullable = false, length = 300)
    private String motivo;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal reembolso = BigDecimal.ZERO;

    @OneToMany(mappedBy = "devolucion", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("idDetalle")
    private List<DevolucionDetalle> detalles = new ArrayList<>();

    protected Devolucion() {
    }

    public Devolucion(Venta venta, TurnoCaja turno, Usuario usuario, String motivo) {
        this.venta = venta;
        this.turno = turno;
        this.usuario = usuario;
        this.motivo = motivo;
    }

    public void agregar(DevolucionDetalle d) {
        d.setDevolucion(this);
        detalles.add(d);
        reembolso = reembolso.add(d.getReembolso());
    }

    public int getUnidades() { return detalles.stream().mapToInt(DevolucionDetalle::getTotal).sum(); }

    public Long getIdDevolucion() { return idDevolucion; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public Venta getVenta() { return venta; }
    public TurnoCaja getTurno() { return turno; }
    public Usuario getUsuario() { return usuario; }
    public LocalDateTime getFecha() { return fecha; }
    public String getMotivo() { return motivo; }
    public BigDecimal getReembolso() { return reembolso; }
    public List<DevolucionDetalle> getDetalles() { return detalles; }
}
