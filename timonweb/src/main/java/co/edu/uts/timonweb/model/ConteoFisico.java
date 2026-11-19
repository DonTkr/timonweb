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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Conteo físico de una categoría (SDD-26). Guarda lo que decía el sistema y lo que se contó;
 * las diferencias se ajustan en el kardex en la misma transacción y quedan en el acta.
 */
@Entity
@Table(name = "conteos_fisicos")
public class ConteoFisico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idConteo;

    /** Código visible, p. ej. CF-00004. */
    @Column(unique = true, length = 20)
    private String codigo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_categoria", nullable = false)
    private Categoria categoria;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_responsable", nullable = false)
    private Usuario responsable;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    @Column(length = 300)
    private String observacion;

    @OneToMany(mappedBy = "conteo", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("idDetalle")
    private List<ConteoDetalle> detalles = new ArrayList<>();

    protected ConteoFisico() {
    }

    public ConteoFisico(Categoria categoria, Usuario responsable, String observacion) {
        this.categoria = categoria;
        this.responsable = responsable;
        this.observacion = observacion;
    }

    public void agregar(ConteoDetalle d) {
        d.setConteo(this);
        detalles.add(d);
    }

    public long getConDiferencia() { return detalles.stream().filter(d -> d.getDiferencia() != 0).count(); }

    public Long getIdConteo() { return idConteo; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public Categoria getCategoria() { return categoria; }
    public Usuario getResponsable() { return responsable; }
    public LocalDateTime getFecha() { return fecha; }
    public String getObservacion() { return observacion; }
    public List<ConteoDetalle> getDetalles() { return detalles; }
}
