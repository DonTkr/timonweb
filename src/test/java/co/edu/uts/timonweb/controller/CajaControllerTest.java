package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.SeguridadConfig;
import co.edu.uts.timonweb.model.EstadoTurno;
import co.edu.uts.timonweb.model.MovimientoInventario;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.TipoMovimiento;
import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.model.Venta;
import co.edu.uts.timonweb.model.VentaDetalle;
import co.edu.uts.timonweb.repository.DevolucionRepository;
import co.edu.uts.timonweb.repository.MovimientoInventarioRepository;
import co.edu.uts.timonweb.repository.PedidoClienteRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.TurnoCajaRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import co.edu.uts.timonweb.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/**
 * Caja: apertura de turno (SDD-17), anulación con reversión (SDD-29) y búsqueda en el POS
 * con texto malicioso (SDD-30). Repositorios simulados, sin base de datos.
 */
@WebMvcTest(controllers = CajaController.class)
@Import(SeguridadConfig.class)
class CajaControllerTest {

    private static final String CAJERO = "cajero@elancla.test";
    private static final String ADMIN = "admin@elancla.test";

    @Autowired private MockMvc mvc;

    @MockitoBean private TurnoCajaRepository turnos;
    @MockitoBean private VentaRepository ventas;
    @MockitoBean private DevolucionRepository devoluciones;
    @MockitoBean private ProductoRepository productos;
    @MockitoBean private MovimientoInventarioRepository movimientos;
    @MockitoBean private PedidoClienteRepository pedidos;
    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private TransactionTemplate tx;

    private Usuario cajero;
    private Usuario admin;

    @BeforeEach
    void preparar() {
        cajero = usuario(CAJERO, "Cajero de turno", Rol.CAJERO);
        admin = usuario(ADMIN, "Administración", Rol.ADMIN);
        when(usuarios.findByCorreoIgnoreCase(CAJERO)).thenReturn(Optional.of(cajero));
        when(usuarios.findByCorreoIgnoreCase(ADMIN)).thenReturn(Optional.of(admin));
        when(turnos.findFirstByCajeroAndEstado(cajero, EstadoTurno.ABIERTO)).thenReturn(Optional.empty());
        when(tx.execute(any())).thenAnswer(inv -> inv.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
    }

    private static Usuario usuario(String correo, String nombre, String rol) {
        Usuario u = new Usuario();
        u.setCorreo(correo);
        u.setNombreCompleto(nombre);
        u.setRol(new Rol(rol, rol));
        return u;
    }

    private static Producto producto(long id, String nombre, String precio, int stock) {
        Producto p = new Producto();
        ReflectionTestUtils.setField(p, "idProducto", id);
        p.setCodigo("770900" + id);
        p.setNombre(nombre);
        p.setCategoria(new co.edu.uts.timonweb.model.Categoria("Despensa"));
        p.setPrecioVenta(new BigDecimal(precio));
        p.setPorcentajeIva(BigDecimal.ZERO);
        p.setStockActual(stock);
        p.setStockMinimo(5);
        return p;
    }

    // ---------- SDD-17 ----------

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-17: sin turno abierto el POS no deja vender y pide abrir caja")
    void sinTurnoNoSeVende() throws Exception {
        mvc.perform(get("/caja/venta"))
                .andExpect(redirectedUrl("/caja"))
                .andExpect(flash().attribute("error", "Para vender, primero abre tu turno de caja con la base de efectivo."));
    }

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-17: al abrir con base de $100.000 queda un turno ABIERTO del cajero")
    void abreTurno() throws Exception {
        mvc.perform(post("/caja/turno/abrir").with(csrf()).param("base", "100000"))
                .andExpect(redirectedUrl("/caja"))
                .andExpect(flash().attribute("aviso", "Turno abierto con base de $100.000. Ya puedes vender."));

        ArgumentCaptor<TurnoCaja> guardado = ArgumentCaptor.forClass(TurnoCaja.class);
        verify(turnos).save(guardado.capture());
        TurnoCaja t = guardado.getValue();
        assertThat(t.getEstado()).isEqualTo(EstadoTurno.ABIERTO);
        assertThat(t.getCajero()).isSameAs(cajero);
        assertThat(t.getBaseInicial()).isEqualByComparingTo("100000");
    }

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-17: con turno abierto el POS sí carga")
    void conTurnoSeVende() throws Exception {
        when(turnos.findFirstByCajeroAndEstado(cajero, EstadoTurno.ABIERTO))
                .thenReturn(Optional.of(new TurnoCaja(cajero, new BigDecimal("100000"))));

        mvc.perform(get("/caja/venta"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.view().name("caja/venta"));
    }

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-17: un cajero no puede tener dos turnos abiertos")
    void unSoloTurno() throws Exception {
        when(turnos.findFirstByCajeroAndEstado(cajero, EstadoTurno.ABIERTO))
                .thenReturn(Optional.of(new TurnoCaja(cajero, new BigDecimal("50000"))));

        mvc.perform(post("/caja/turno/abrir").with(csrf()).param("base", "100000"))
                .andExpect(flash().attribute("error", "Ya tienes un turno abierto."));

        verify(turnos, never()).save(any());
    }

    @ParameterizedTest(name = "base \"{0}\"")
    @ValueSource(strings = {"-1", "5000001", "cien mil"})
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-17: la base debe estar entre $0 y $5.000.000")
    void baseInvalida(String base) throws Exception {
        mvc.perform(post("/caja/turno/abrir").with(csrf()).param("base", base))
                .andExpect(flash().attribute("error", "La base debe ser un valor entre $0 y $5.000.000."));

        verify(turnos, never()).save(any());
    }

    // ---------- SDD-29 ----------

    @Test
    @WithMockUser(username = ADMIN, roles = "ADMIN")
    @DisplayName("SDD-29: anular una venta de 3 unidades devuelve el stock y deja la REVERSION en el kardex")
    void anulaConReversion() throws Exception {
        Producto arroz = producto(1L, "Arroz blanco 500 g", "3200", 37);
        Venta v = new Venta(new TurnoCaja(cajero, new BigDecimal("100000")), cajero);
        v.setNumero("V-000042");
        v.agregarLinea(new VentaDetalle(arroz, 3));
        v.pagar(new BigDecimal("10000"), null, null);
        when(ventas.findParaActualizar(42L)).thenReturn(Optional.of(v));
        when(productos.findParaActualizar(1L)).thenReturn(Optional.of(arroz));

        mvc.perform(post("/admin/ventas/42/anular").with(csrf()).param("motivo", "Cobro duplicado por error"))
                .andExpect(redirectedUrl("/caja/ventas/42"))
                .andExpect(flash().attribute("aviso",
                        "Venta V-000042 anulada. Las 3 unidades volvieron al inventario y la reversión quedó en el kardex."));

        assertThat(v.isAnulada()).isTrue();
        assertThat(v.getMotivoAnulacion()).isEqualTo("Cobro duplicado por error");
        assertThat(arroz.getStockActual()).isEqualTo(40);
        ArgumentCaptor<MovimientoInventario> mov = ArgumentCaptor.forClass(MovimientoInventario.class);
        verify(movimientos).save(mov.capture());
        assertThat(mov.getValue().getTipo()).isEqualTo(TipoMovimiento.REVERSION_VENTA);
        assertThat(mov.getValue().getCantidad()).isEqualTo(3);
        assertThat(mov.getValue().getReferencia()).isEqualTo("V-000042");
    }

    @Test
    @WithMockUser(username = ADMIN, roles = "ADMIN")
    @DisplayName("SDD-29: sin motivo no se anula nada")
    void anulaSinMotivo() throws Exception {
        mvc.perform(post("/admin/ventas/42/anular").with(csrf()).param("motivo", " "))
                .andExpect(flash().attribute("error", "Escribe el motivo de la anulación (entre 5 y 300 caracteres)."));

        verify(ventas, never()).findParaActualizar(any());
        verify(movimientos, never()).save(any());
    }

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-29: el Cajero no puede anular ventas")
    void cajeroNoAnula() throws Exception {
        mvc.perform(post("/admin/ventas/42/anular").with(csrf()).param("motivo", "Cobro duplicado"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());

        verify(ventas, never()).findParaActualizar(any());
    }

    // ---------- SDD-30 ----------

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-30: un código malicioso en el buscador del POS llega a JPA como un parámetro más")
    void codigoMalicioso() throws Exception {
        String ataque = "' OR '1'='1'; DROP TABLE productos; --";
        when(productos.findByCodigoAndActivoTrue(ataque)).thenReturn(Optional.empty());

        mvc.perform(post("/caja/venta/agregar").with(csrf()).param("codigo", ataque).param("cantidad", "1"))
                .andExpect(redirectedUrl("/caja/venta"))
                .andExpect(flash().attribute("error", "No hay un producto activo con el código " + ataque + "."));

        verify(productos).findByCodigoAndActivoTrue(ataque); // el texto viaja intacto como valor, nunca como SQL
    }
}
