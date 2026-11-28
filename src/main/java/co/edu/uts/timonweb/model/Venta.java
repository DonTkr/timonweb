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
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Venta del punto de venta (SDD-18). Se guarda junto con sus líneas, pagos y los
 * movimientos SALIDA_VENTA en una sola transacción: o queda todo o no queda nada.
 */
@Entity
@Table(name = "ventas")
public class Venta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idVenta;

    /** Número del tiquete, p. ej. V-000045. */
    @Column(unique = true, length = 20)
    private String numero;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_turno", nullable = false)
    private TurnoCaja turno;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_cajero", nullable = false)
    private Usuario cajero;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    /** Suma de todos los pagos recibidos. */
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal recibido = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal cambio = BigDecimal.ZERO;

    /** SDD-29: una venta anulada se conserva; su stock vuelve con movimientos REVERSION_VENTA. */
    @Column(nullable = false)
    private boolean anulada = false;

    @Column(length = 300)
    private String motivoAnulacion;

    private LocalDateTime fechaAnulacion;

    @ManyToOne
    @JoinColumn(name = "id_anulada_por")
    private Usuario anuladaPor;

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("idDetalle")
    private List<VentaDetalle> detalles = new ArrayList<>();

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("idPago")
    private List<PagoVenta> pagos = new ArrayList<>();

    protected Venta() {
    }

    public Venta(TurnoCaja turno, Usuario cajero) {
        this.turno = turno;
        this.cajero = cajero;
    }

    public void agregarLinea(VentaDetalle d) {
        d.setVenta(this);
        detalles.add(d);
        total = total.add(d.getSubtotal());
    }

    /**
     * Registra los pagos (solo los mayores que cero) y calcula el cambio.
     * Reglas: los pagos deben cubrir el total y el cambio solo puede salir del efectivo.
     */
    public void pagar(BigDecimal efectivo, BigDecimal tarjeta, BigDecimal transferencia) {
        BigDecimal ef = cero(efectivo), ta = cero(tarjeta), tr = cero(transferencia);
        BigDecimal suma = ef.add(ta).add(tr);
        if (suma.compareTo(total) < 0) {
            throw new ReglaNegocioException("El pago no cubre el total: faltan $" + pesos(total.subtract(suma)) + ".");
        }
        if (ta.add(tr).compareTo(total) > 0) {
            throw new ReglaNegocioException("Tarjeta y transferencia no pueden superar el total: "
                    + "el cambio solo se entrega en efectivo.");
        }
        agregarPago(MedioPago.EFECTIVO, ef);
        agregarPago(MedioPago.TARJETA, ta);
        agregarPago(MedioPago.TRANSFERENCIA, tr);
        recibido = suma;
        cambio = suma.subtract(total);
    }

    private void agregarPago(MedioPago medio, BigDecimal monto) {
        if (monto.signum() > 0) {
            pagos.add(new PagoVenta(this, medio, monto));
        }
    }

    /** Efectivo que realmente queda en la caja: lo pagado en efectivo menos el cambio. */
    public BigDecimal getEfectivoNeto() {
        BigDecimal ef = pagos.stream().filter(p -> p.getMedio() == MedioPago.EFECTIVO)
                .map(PagoVenta::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);
        return ef.subtract(cambio);
    }

    public int getTotalUnidades() { return detalles.stream().mapToInt(VentaDetalle::getCantidad).sum(); }

    /** Pagos de un medio (0 si no se usó). */
    public BigDecimal pagadoCon(MedioPago medio) {
        return pagos.stream().filter(p -> p.getMedio() == medio).map(PagoVenta::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Base gravable e IVA incluidos en el total, sumados línea por línea según su tarifa. */
    public BigDecimal getIva() {
        return detalles.stream().map(VentaDetalle::getIva).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getBase() { return total.subtract(getIva()); }

    public boolean isConDevoluciones() {
        return detalles.stream().anyMatch(d -> d.getCantidadDevuelta() > 0);
    }

    public void anular(String motivo, Usuario quien) {
        if (anulada) {
            throw new ReglaNegocioException("La venta " + numero + " ya está anulada.");
        }
        if (isConDevoluciones()) {
            throw new ReglaNegocioException("La venta " + numero + " tiene devoluciones: no se puede anular. "
                    + "Registra la devolución de lo que falta.");
        }
        anulada = true;
        motivoAnulacion = motivo;
        fechaAnulacion = LocalDateTime.now();
        anuladaPor = quien;
    }

    public boolean isAnulada() { return anulada; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
    public LocalDateTime getFechaAnulacion() { return fechaAnulacion; }
    public Usuario getAnuladaPor() { return anuladaPor; }

    private static BigDecimal cero(BigDecimal v) { return v == null || v.signum() < 0 ? BigDecimal.ZERO : v; }

    static String pesos(BigDecimal v) {
        return String.format(java.util.Locale.forLanguageTag("es-CO"), "%,d", v.setScale(0, RoundingMode.HALF_UP).longValue());
    }

    public Long getIdVenta() { return idVenta; }
    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }
    public TurnoCaja getTurno() { return turno; }
    public Usuario getCajero() { return cajero; }
    public LocalDateTime getFecha() { return fecha; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getRecibido() { return recibido; }
    public BigDecimal getCambio() { return cambio; }
    public List<VentaDetalle> getDetalles() { return detalles; }
    public List<PagoVenta> getPagos() { return pagos; }
}
