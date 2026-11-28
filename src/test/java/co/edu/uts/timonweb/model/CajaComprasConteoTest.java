package co.edu.uts.timonweb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static co.edu.uts.timonweb.model.Datos.pesos;
import static co.edu.uts.timonweb.model.Datos.producto;
import static co.edu.uts.timonweb.model.Datos.turno;
import static co.edu.uts.timonweb.model.Datos.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Turno de caja (SDD-17/24), órdenes de compra y recepción (SDD-14/15) y conteo físico (SDD-26). */
class CajaComprasConteoTest {

    @Nested
    @DisplayName("Cierre del turno de caja")
    class CierreDeCaja {

        @Test
        @DisplayName("Si el efectivo cuadra, el turno se cierra sin nota")
        void cuadra() {
            TurnoCaja t = turno();
            t.cerrar(pesos("80000"), pesos("80000"), "  ");

            assertThat(t.getEstado()).isEqualTo(EstadoTurno.CERRADO);
            assertThat(t.getDiferencia()).isEqualByComparingTo("0");
            assertThat(t.getNota()).isNull();
            assertThat(t.getFechaCierre()).isNotNull();
        }

        @Test
        @DisplayName("Si no cuadra, la nota es obligatoria y el turno sigue abierto")
        void noCuadraSinNota() {
            TurnoCaja t = turno();

            assertThatThrownBy(() -> t.cerrar(pesos("80000"), pesos("79000"), null))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("La caja no cuadra");
            assertThat(t.getEstado()).isEqualTo(EstadoTurno.ABIERTO);
        }

        @Test
        @DisplayName("Si no cuadra y hay nota, se cierra y guarda la diferencia")
        void noCuadraConNota() {
            TurnoCaja t = turno();
            t.cerrar(pesos("80000"), pesos("79000"), " Faltó un billete de mil ");

            assertThat(t.getDiferencia()).isEqualByComparingTo("-1000");
            assertThat(t.getNota()).isEqualTo("Faltó un billete de mil");
        }
    }

    @Nested
    @DisplayName("Orden de compra y recepción")
    class OrdenDeCompra {

        private Compra orden() {
            Compra c = new Compra();
            c.agregar(new CompraDetalle(producto(1, "Arroz 500 g", "3200", "0", 0), 10, pesos("2500")));
            c.agregar(new CompraDetalle(producto(2, "Aceite 1 L", "9800", "19", 0), 4, pesos("7000")));
            return c;
        }

        @Test
        @DisplayName("El total de la orden es la suma de cantidad por costo")
        void total() {
            assertThat(orden().getTotal()).isEqualByComparingTo("53000");
        }

        @Test
        @DisplayName("Recibir una parte deja la orden PARCIAL; recibir todo la deja RECIBIDA")
        void estados() {
            Compra c = orden();
            assertThat(c.getEstado()).isEqualTo(EstadoCompra.CONFIRMADA);

            c.getDetalles().get(0).recibir(6);
            c.actualizarEstado();
            assertThat(c.getEstado()).isEqualTo(EstadoCompra.PARCIAL);
            assertThat(c.isPorRecibir()).isTrue();

            c.getDetalles().get(0).recibir(4);
            c.getDetalles().get(1).recibir(4);
            c.actualizarEstado();
            assertThat(c.getEstado()).isEqualTo(EstadoCompra.RECIBIDA);
            assertThat(c.isPorRecibir()).isFalse();
        }

        @Test
        @DisplayName("No se recibe más de lo pendiente ni cantidades negativas")
        void recibirDeMas() {
            CompraDetalle arroz = orden().getDetalles().get(0);
            arroz.recibir(7);

            assertThatThrownBy(() -> arroz.recibir(4))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("faltan por recibir 3");
            assertThatThrownBy(() -> arroz.recibir(-1)).isInstanceOf(ReglaNegocioException.class);
            assertThat(arroz.getCantidadRecibida()).isEqualTo(7);
        }
    }

    @Nested
    @DisplayName("Conteo físico")
    class Conteo {

        @Test
        @DisplayName("La diferencia es positiva si sobra y negativa si falta")
        void diferencias() {
            ConteoFisico cf = new ConteoFisico(new Categoria("Despensa"), usuario(Rol.BODEGUERO), null);
            cf.agregar(new ConteoDetalle(producto(1, "Arroz", "3200", "0", 40), 40, 42));
            cf.agregar(new ConteoDetalle(producto(2, "Aceite", "9800", "19", 18), 18, 15));
            cf.agregar(new ConteoDetalle(producto(3, "Sal", "1500", "0", 4), 4, 4));

            assertThat(cf.getDetalles()).extracting(ConteoDetalle::getDiferencia).containsExactly(2, -3, 0);
            assertThat(cf.getConDiferencia()).isEqualTo(2);
        }

        @Test
        @DisplayName("No se acepta una cantidad contada negativa")
        void contadaNegativa() {
            assertThatThrownBy(() -> new ConteoDetalle(producto(1, "Arroz", "3200", "0", 40), 40, -1))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("no puede ser negativa");
        }
    }
}
