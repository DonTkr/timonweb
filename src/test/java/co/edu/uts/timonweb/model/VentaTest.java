package co.edu.uts.timonweb.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static co.edu.uts.timonweb.model.Datos.pesos;
import static co.edu.uts.timonweb.model.Datos.producto;
import static co.edu.uts.timonweb.model.Datos.turno;
import static co.edu.uts.timonweb.model.Datos.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Venta POS (SDD-18), pagos mixtos (SDD-19), devoluciones (SDD-20) y anulación (SDD-29). */
class VentaTest {

    private Venta venta;
    private VentaDetalle lineaArroz;

    /** Total $10.000: 2 arroces de $3.200 (IVA 0 %) y 1 gaseosa de $3.600 (IVA 19 %). */
    @BeforeEach
    void armarVenta() {
        venta = new Venta(turno(), usuario(Rol.CAJERO));
        lineaArroz = new VentaDetalle(producto(1, "Arroz 500 g", "3200", "0", 40), 2);
        venta.agregarLinea(lineaArroz);
        venta.agregarLinea(new VentaDetalle(producto(2, "Gaseosa 400 ml", "3600", "19", 18), 1));
    }

    @Test
    @DisplayName("El total suma el subtotal de cada línea")
    void totalDeLaVenta() {
        assertThat(venta.getTotal()).isEqualByComparingTo("10000");
        assertThat(venta.getTotalUnidades()).isEqualTo(3);
    }

    @Test
    @DisplayName("El IVA se calcula línea por línea según su tarifa y ya va incluido en el precio")
    void ivaIncluido() {
        // 3600 − 3600 / 1,19 = 3600 − 3025,21 = 574,79. El arroz (0 %) no aporta IVA.
        assertThat(venta.getIva()).isEqualByComparingTo("574.79");
        assertThat(venta.getBase()).isEqualByComparingTo("9425.21");
    }

    @Test
    @DisplayName("Pago en efectivo con billete grande: se calcula el cambio")
    void cambioEnEfectivo() {
        venta.pagar(pesos("20000"), null, null);

        assertThat(venta.getRecibido()).isEqualByComparingTo("20000");
        assertThat(venta.getCambio()).isEqualByComparingTo("10000");
        assertThat(venta.getEfectivoNeto()).isEqualByComparingTo("10000");
        assertThat(venta.getPagos()).hasSize(1);
    }

    @Test
    @DisplayName("Pago mixto: solo se registran los medios mayores que cero")
    void pagoMixto() {
        venta.pagar(pesos("5000"), pesos("3000"), pesos("2000"));

        assertThat(venta.getCambio()).isEqualByComparingTo("0");
        assertThat(venta.pagadoCon(MedioPago.EFECTIVO)).isEqualByComparingTo("5000");
        assertThat(venta.pagadoCon(MedioPago.TARJETA)).isEqualByComparingTo("3000");
        assertThat(venta.pagadoCon(MedioPago.TRANSFERENCIA)).isEqualByComparingTo("2000");

        Venta soloTarjeta = new Venta(turno(), usuario(Rol.CAJERO));
        soloTarjeta.agregarLinea(new VentaDetalle(producto(3, "Leche", "4000", "0", 10), 1));
        soloTarjeta.pagar(pesos("0"), pesos("4000"), null);
        assertThat(soloTarjeta.getPagos()).extracting(PagoVenta::getMedio).containsExactly(MedioPago.TARJETA);
    }

    @Test
    @DisplayName("Si los pagos no cubren el total, la venta se rechaza y dice cuánto falta")
    void pagoInsuficiente() {
        assertThatThrownBy(() -> venta.pagar(pesos("6000"), pesos("1000"), null))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("faltan");
        assertThat(venta.getPagos()).isEmpty();
    }

    @Test
    @DisplayName("Tarjeta y transferencia no pueden pasar del total: el cambio solo sale del efectivo")
    void cambioSoloEnEfectivo() {
        assertThatThrownBy(() -> venta.pagar(null, pesos("12000"), null))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("el cambio solo se entrega en efectivo");
    }

    @Test
    @DisplayName("No se devuelven más unidades de las vendidas, contando devoluciones anteriores")
    void devolucionLimitada() {
        lineaArroz.devolver(1);
        assertThat(lineaArroz.getDevolvible()).isEqualTo(1);
        assertThat(lineaArroz.getCantidadNeta()).isEqualTo(1);

        assertThatThrownBy(() -> lineaArroz.devolver(2))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("solo queda 1 por devolver");
        assertThatThrownBy(() -> lineaArroz.devolver(0))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("debe ser mayor que cero");
    }

    @Test
    @DisplayName("Una venta se anula una sola vez y queda registrado quién y por qué")
    void anulacion() {
        Usuario admin = usuario(Rol.ADMIN);
        venta.anular("Cobro duplicado", admin);

        assertThat(venta.isAnulada()).isTrue();
        assertThat(venta.getMotivoAnulacion()).isEqualTo("Cobro duplicado");
        assertThat(venta.getAnuladaPor()).isSameAs(admin);
        assertThat(venta.getFechaAnulacion()).isNotNull();

        assertThatThrownBy(() -> venta.anular("Otra vez", admin))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("ya está anulada");
    }

    @Test
    @DisplayName("Una venta con devoluciones no se puede anular")
    void noSeAnulaConDevoluciones() {
        lineaArroz.devolver(1);

        assertThatThrownBy(() -> venta.anular("Error", usuario(Rol.ADMIN)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("tiene devoluciones");
        assertThat(venta.isAnulada()).isFalse();
    }

    @Test
    @DisplayName("El reembolso de una devolución usa el precio de la venta, no el precio actual")
    void reembolsoConPrecioDeLaVenta() {
        lineaArroz.getProducto().setPrecioVenta(pesos("9999")); // el precio cambió después de vender

        Devolucion dv = new Devolucion(venta, turno(), usuario(Rol.CAJERO), "Empaque roto");
        dv.agregar(new DevolucionDetalle(lineaArroz, 1, 1));

        assertThat(dv.getReembolso()).isEqualByComparingTo("6400");
        assertThat(dv.getUnidades()).isEqualTo(2);
        assertThatThrownBy(() -> new DevolucionDetalle(lineaArroz, -1, 0))
                .isInstanceOf(ReglaNegocioException.class);
    }
}
