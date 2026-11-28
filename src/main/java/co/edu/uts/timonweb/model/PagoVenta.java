package co.edu.uts.timonweb.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Pago de una venta con un medio. Una venta puede combinar varios medios. */
@Entity
@Table(name = "pagos_venta")
public class PagoVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idPago;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_venta", nullable = false)
    private Venta venta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private MedioPago medio;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    protected PagoVenta() {
    }

    PagoVenta(Venta venta, MedioPago medio, BigDecimal monto) {
        this.venta = venta;
        this.medio = medio;
        this.monto = monto;
    }

    public Long getIdPago() { return idPago; }
    public MedioPago getMedio() { return medio; }
    public BigDecimal getMonto() { return monto; }
}
