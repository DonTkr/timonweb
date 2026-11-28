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
import java.time.LocalDateTime;

/**
 * Turno de caja de un cajero (SDD-17). Sin turno abierto no se puede vender ni devolver.
 * Al cerrarlo se compara el efectivo contado con el esperado.
 */
@Entity
@Table(name = "turnos_caja")
public class TurnoCaja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idTurno;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_cajero", nullable = false)
    private Usuario cajero;

    @Column(nullable = false)
    private LocalDateTime fechaApertura = LocalDateTime.now();

    /** Efectivo con el que arranca la caja (para dar cambio). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal baseInicial;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoTurno estado = EstadoTurno.ABIERTO;

    private LocalDateTime fechaCierre;

    @Column(precision = 12, scale = 2)
    private BigDecimal efectivoEsperado;

    @Column(precision = 12, scale = 2)
    private BigDecimal efectivoContado;

    /** SDD-24: explicación obligatoria cuando el contado no cuadra con el esperado. */
    @Column(length = 300)
    private String nota;

    protected TurnoCaja() {
    }

    public TurnoCaja(Usuario cajero, BigDecimal baseInicial) {
        this.cajero = cajero;
        this.baseInicial = baseInicial;
    }

    public void cerrar(BigDecimal esperado, BigDecimal contado, String nota) {
        if (contado.compareTo(esperado) != 0 && (nota == null || nota.isBlank())) {
            throw new ReglaNegocioException("La caja no cuadra: escribe una nota que explique la diferencia.");
        }
        estado = EstadoTurno.CERRADO;
        fechaCierre = LocalDateTime.now();
        efectivoEsperado = esperado;
        efectivoContado = contado;
        this.nota = nota == null || nota.isBlank() ? null : nota.trim();
    }

    public String getNota() { return nota; }

    public boolean isAbierto() { return estado == EstadoTurno.ABIERTO; }

    /** Sobrante (positivo) o faltante (negativo) al cerrar. */
    public BigDecimal getDiferencia() {
        return efectivoContado == null || efectivoEsperado == null ? null : efectivoContado.subtract(efectivoEsperado);
    }

    public Long getIdTurno() { return idTurno; }
    public Usuario getCajero() { return cajero; }
    public LocalDateTime getFechaApertura() { return fechaApertura; }
    public BigDecimal getBaseInicial() { return baseInicial; }
    public EstadoTurno getEstado() { return estado; }
    public LocalDateTime getFechaCierre() { return fechaCierre; }
    public BigDecimal getEfectivoEsperado() { return efectivoEsperado; }
    public BigDecimal getEfectivoContado() { return efectivoContado; }
}
