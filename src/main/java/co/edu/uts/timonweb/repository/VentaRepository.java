package co.edu.uts.timonweb.repository;

import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.model.Venta;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Ventas. Todas las consultas usan parámetros nombrados (:desde, :hasta): los valores viajan
 * aparte del texto JPQL y nunca se concatenan, así que no hay inyección SQL posible (SDD-30).
 */
public interface VentaRepository extends JpaRepository<Venta, Long> {

    List<Venta> findByTurnoOrderByFechaDesc(TurnoCaja turno);

    Optional<Venta> findByNumeroIgnoreCase(String numero);

    /** Bloquea la venta mientras se registra una devolución o una anulación. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Venta v where v.idVenta = :id")
    Optional<Venta> findParaActualizar(@Param("id") Long id);

    /** Ventas de un rango [desde, hasta), incluidas las anuladas (los reportes las muestran marcadas). */
    @Query("select v from Venta v where v.fecha >= :desde and v.fecha < :hasta order by v.fecha desc")
    List<Venta> enRango(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    /** Cantidad y total de ventas válidas (no anuladas) del rango. */
    @Query("""
           select new co.edu.uts.timonweb.repository.ResumenVentas(count(v), sum(v.total))
           from Venta v where v.anulada = false and v.fecha >= :desde and v.fecha < :hasta
           """)
    ResumenVentas resumen(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    /** Unidades vendidas netas (descontando devoluciones) en ventas válidas del rango. */
    @Query("""
           select coalesce(sum(d.cantidad - d.cantidadDevuelta), 0) from VentaDetalle d
           where d.venta.anulada = false and d.venta.fecha >= :desde and d.venta.fecha < :hasta
           """)
    Long unidadesVendidas(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    /** Reembolsos por devoluciones hechas en el rango. */
    @Query("select coalesce(sum(d.reembolso), 0) from Devolucion d where d.fecha >= :desde and d.fecha < :hasta")
    BigDecimal reembolsos(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    /** Ranking de productos por unidades netas vendidas, con ingresos y costo para el margen. */
    @Query("""
           select new co.edu.uts.timonweb.repository.ProductoVendido(
               d.producto.nombre,
               sum(d.cantidad - d.cantidadDevuelta),
               sum(d.precioUnitario * (d.cantidad - d.cantidadDevuelta)),
               sum(coalesce(d.costoUnitario, 0) * (d.cantidad - d.cantidadDevuelta)))
           from VentaDetalle d
           where d.venta.anulada = false and d.venta.fecha >= :desde and d.venta.fecha < :hasta
           group by d.producto.nombre
           having sum(d.cantidad - d.cantidadDevuelta) > 0
           order by sum(d.cantidad - d.cantidadDevuelta) desc, d.producto.nombre
           """)
    List<ProductoVendido> masVendidos(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    /** Ventas válidas agrupadas por día. */
    @Query("""
           select new co.edu.uts.timonweb.repository.VentaDia(cast(v.fecha as LocalDate), count(v), sum(v.total))
           from Venta v where v.anulada = false and v.fecha >= :desde and v.fecha < :hasta
           group by cast(v.fecha as LocalDate) order by cast(v.fecha as LocalDate)
           """)
    List<VentaDia> porDia(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);
}
