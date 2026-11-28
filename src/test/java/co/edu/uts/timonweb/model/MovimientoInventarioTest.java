package co.edu.uts.timonweb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static co.edu.uts.timonweb.model.Datos.producto;
import static co.edu.uts.timonweb.model.Datos.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Kardex (SDD-16): todo cambio de stock pasa por un movimiento y el saldo nunca queda negativo. */
class MovimientoInventarioTest {

    private final Usuario bodeguero = usuario(Rol.BODEGUERO);

    @Test
    @DisplayName("Una entrada suma al stock y guarda el saldo que dejó")
    void entradaSumaStock() {
        Producto arroz = producto(1, "Arroz 500 g", "3200", "0", 10);

        MovimientoInventario m = MovimientoInventario.registrar(arroz, TipoMovimiento.ENTRADA_RECEPCION, 15,
                bodeguero, "OC-00001", null);

        assertThat(arroz.getStockActual()).isEqualTo(25);
        assertThat(m.getSaldoResultante()).isEqualTo(25);
        assertThat(m.getCantidad()).isEqualTo(15);
        assertThat(m.getReferencia()).isEqualTo("OC-00001");
    }

    @Test
    @DisplayName("Una salida puede dejar el stock exactamente en cero")
    void salidaHastaCero() {
        Producto arroz = producto(1, "Arroz 500 g", "3200", "0", 4);

        MovimientoInventario.registrar(arroz, TipoMovimiento.SALIDA_VENTA, -4, bodeguero, "V-000001", null);

        assertThat(arroz.getStockActual()).isZero();
    }

    @Test
    @DisplayName("Una salida mayor que el stock se rechaza y el stock no cambia")
    void salidaSinStockSeRechaza() {
        Producto arroz = producto(1, "Arroz 500 g", "3200", "0", 4);

        assertThatThrownBy(() -> MovimientoInventario.registrar(arroz, TipoMovimiento.SALIDA_VENTA, -5,
                bodeguero, "V-000001", null))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("No hay suficiente stock de Arroz 500 g")
                .hasMessageContaining("hay 4 unidades y se necesitan 5");
        assertThat(arroz.getStockActual()).isEqualTo(4);
    }

    @Test
    @DisplayName("Una cantidad que desbordaría el entero se rechaza en vez de dar un saldo falso")
    void desbordeSeRechaza() {
        Producto arroz = producto(1, "Arroz 500 g", "3200", "0", 10);

        assertThatThrownBy(() -> MovimientoInventario.registrar(arroz, TipoMovimiento.ENTRADA_RECEPCION,
                Integer.MAX_VALUE, bodeguero, "OC-00001", null))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("supera el máximo permitido");
        assertThat(arroz.getStockActual()).isEqualTo(10);
    }

    @Test
    @DisplayName("El stock bajo se marca cuando llega al mínimo")
    void stockBajo() {
        Producto arroz = producto(1, "Arroz 500 g", "3200", "0", 6); // mínimo 5
        assertThat(arroz.isStockBajo()).isFalse();

        MovimientoInventario.registrar(arroz, TipoMovimiento.SALIDA_VENTA, -1, bodeguero, "V-000001", null);

        assertThat(arroz.isStockBajo()).isTrue();
    }
}
