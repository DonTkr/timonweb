package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.SeguridadConfig;
import co.edu.uts.timonweb.model.Categoria;
import co.edu.uts.timonweb.model.EstadoCompra;
import co.edu.uts.timonweb.model.EstadoPedido;
import co.edu.uts.timonweb.model.EstadoTurno;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.CompraRepository;
import co.edu.uts.timonweb.repository.PedidoClienteRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ProductoVendido;
import co.edu.uts.timonweb.repository.ResumenVentas;
import co.edu.uts.timonweb.repository.TurnoCajaRepository;
import co.edu.uts.timonweb.repository.VentaDia;
import co.edu.uts.timonweb.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Dashboard gerencial (SDD-28): cada tarjeta muestra lo que devuelven las consultas agregadas. */
@WebMvcTest(controllers = DashboardController.class)
@Import(SeguridadConfig.class)
class DashboardControllerTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private VentaRepository ventas;
    @MockitoBean private ProductoRepository productos;
    @MockitoBean private PedidoClienteRepository pedidos;
    @MockitoBean private TurnoCajaRepository turnos;
    @MockitoBean private CompraRepository compras;
    @MockitoBean private co.edu.uts.timonweb.repository.UsuarioRepository usuarios; // lo pide SeguridadConfig

    private final LocalDate hoy = LocalDate.now();

    @BeforeEach
    void preparar() {
        LocalDateTime inicioHoy = hoy.atStartOfDay(), finHoy = hoy.plusDays(1).atStartOfDay();
        when(ventas.resumen(any(), any())).thenReturn(new ResumenVentas(0L, BigDecimal.ZERO));
        when(ventas.resumen(inicioHoy, finHoy)).thenReturn(new ResumenVentas(4L, new BigDecimal("86000")));
        when(ventas.resumen(inicioHoy.minusDays(1), inicioHoy)).thenReturn(new ResumenVentas(5L, new BigDecimal("80000")));
        when(ventas.unidadesVendidas(inicioHoy, finHoy)).thenReturn(19L);
        when(ventas.porDia(any(), any())).thenReturn(List.of(
                new VentaDia(hoy.minusDays(1), 5L, new BigDecimal("80000")),
                new VentaDia(hoy, 4L, new BigDecimal("86000"))));
        when(ventas.masVendidos(any(), any())).thenReturn(List.of(
                new ProductoVendido("Arroz blanco 500 g", 12L, new BigDecimal("38400"), new BigDecimal("26880"))));

        Producto lenteja = new Producto();
        lenteja.setCodigo("7709001");
        lenteja.setNombre("Lenteja 500 g");
        lenteja.setCategoria(new Categoria("Granos"));
        lenteja.setPrecioVenta(new BigDecimal("4500"));
        lenteja.setStockActual(3);
        lenteja.setStockMinimo(10);
        when(productos.findConStockBajo()).thenReturn(List.of(lenteja));

        when(pedidos.countByEstado(EstadoPedido.PENDIENTE)).thenReturn(2L);
        when(pedidos.countByEstadoAndFechaRecogida(EstadoPedido.PENDIENTE, hoy)).thenReturn(1L);

        Usuario cajero = new Usuario();
        cajero.setNombreCompleto("Sofía Ardila");
        cajero.setCorreo("cajero@elancla.test");
        cajero.setRol(new Rol(Rol.CAJERO, "Cajero"));
        when(turnos.findByEstadoOrderByFechaAperturaAsc(EstadoTurno.ABIERTO))
                .thenReturn(List.of(new TurnoCaja(cajero, new BigDecimal("100000"))));
        when(compras.countByEstadoIn(eq(java.util.EnumSet.of(EstadoCompra.CONFIRMADA, EstadoCompra.PARCIAL)))).thenReturn(3L);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("SDD-28: el dashboard muestra ventas del día, stock bajo, pedidos pendientes y turnos abiertos")
    void tarjetas() throws Exception {
        String html = mvc.perform(get("/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("panel/admin"))
                .andExpect(model().attribute("unidadesHoy", 19L))
                .andExpect(model().attribute("pedidosPendientes", 2L))
                .andExpect(model().attribute("pedidosHoy", 1L))
                .andExpect(model().attribute("comprasPorRecibir", 3L))
                .andExpect(model().attribute("ticketHoy", new BigDecimal("21500"))) // 86.000 / 4
                .andExpect(model().attribute("comparacion", "8 % más que ayer"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("86.000", "Lenteja 500 g", "Sofía Ardila", "Arroz blanco 500 g");
    }

    @Test
    @DisplayName("SDD-28: la gráfica siempre tiene 7 barras y la del día más alto mide 100 %")
    void sieteBarras() {
        List<DashboardController.Barra> barras = DashboardController.barras(List.of(
                new VentaDia(hoy.minusDays(3), 2L, new BigDecimal("50000")),
                new VentaDia(hoy, 4L, new BigDecimal("100000"))), hoy);

        assertThat(barras).hasSize(7);
        assertThat(barras.get(6).esHoy()).isTrue();
        assertThat(barras.get(6).etiqueta()).isEqualTo("Hoy");
        assertThat(barras.get(6).altura()).isEqualTo(100);
        assertThat(barras.get(3).altura()).isEqualTo(50);
        assertThat(barras.get(0).altura()).isZero(); // día sin ventas
    }

    @Test
    @DisplayName("SDD-28: la comparación contra ayer se escribe en palabras")
    void comparacion() {
        assertThat(DashboardController.comparacion(new BigDecimal("90"), new BigDecimal("100"))).isEqualTo("10 % menos que ayer");
        assertThat(DashboardController.comparacion(new BigDecimal("100"), new BigDecimal("100"))).isEqualTo("Igual que ayer");
        assertThat(DashboardController.comparacion(new BigDecimal("100"), BigDecimal.ZERO)).isEqualTo("Ayer no hubo ventas");
        assertThat(DashboardController.comparacion(BigDecimal.ZERO, BigDecimal.ZERO)).isEqualTo("Sin ventas ayer ni hoy");
    }

    @Test
    @WithMockUser(roles = "CAJERO")
    @DisplayName("SDD-28: solo el Administrador ve el dashboard")
    void soloAdmin() throws Exception {
        mvc.perform(get("/admin/dashboard")).andExpect(status().isForbidden());
    }
}
