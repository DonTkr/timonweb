package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.SeguridadConfig;
import co.edu.uts.timonweb.model.EstadoPedido;
import co.edu.uts.timonweb.model.PedidoCliente;
import co.edu.uts.timonweb.model.PedidoDetalle;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.PedidoClienteRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Pedidos web para recoger en tienda (SDD-11, SDD-12 y SDD-13), con repositorios simulados. */
@WebMvcTest(controllers = PedidoController.class)
@Import(SeguridadConfig.class)
class PedidoControllerTest {

    private static final String CLIENTE = "mariana@correo.test";
    private static final String CAJERO = "cajero@elancla.test";

    @Autowired private MockMvc mvc;

    @MockitoBean private PedidoClienteRepository pedidos;
    @MockitoBean private ProductoRepository productos;
    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private TransactionTemplate tx;

    private Usuario cliente;
    private Usuario cajero;
    private Producto aceite;
    private Producto leche;

    @BeforeEach
    void preparar() {
        cliente = usuario(CLIENTE, "Mariana Quintero", Rol.CLIENTE);
        cajero = usuario(CAJERO, "Cajero de turno", Rol.CAJERO);
        when(usuarios.findByCorreoIgnoreCase(CLIENTE)).thenReturn(Optional.of(cliente));
        when(usuarios.findByCorreoIgnoreCase(CAJERO)).thenReturn(Optional.of(cajero));

        aceite = producto(1L, "Aceite de girasol 1 L", "9800", 20);
        leche = producto(2L, "Leche entera 1 L", "4200", 30);
        when(productos.findById(1L)).thenReturn(Optional.of(aceite));
        when(productos.findById(2L)).thenReturn(Optional.of(leche));
        when(productos.findVendibles()).thenReturn(List.of(aceite, leche));

        // La transacción se ejecuta en línea; al guardar, la "base" asigna el id 27.
        when(tx.execute(any())).thenAnswer(inv -> inv.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
        when(pedidos.save(any(PedidoCliente.class))).thenAnswer(inv -> {
            PedidoCliente p = inv.getArgument(0);
            if (p.getIdPedido() == null) ReflectionTestUtils.setField(p, "idPedido", 27L);
            return p;
        });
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

    /** Pedido pendiente de Mariana con 3 leches, guardado con id 5. */
    private PedidoCliente pedidoExistente(EstadoPedido estado) {
        PedidoCliente p = new PedidoCliente();
        ReflectionTestUtils.setField(p, "idPedido", 5L);
        p.setCodigo("PW-00005");
        p.setCliente(cliente);
        p.setFechaRecogida(LocalDate.now().plusDays(2));
        p.reemplazarLineas(List.of(new PedidoDetalle(leche, 3)));
        p.setEstado(estado);
        when(pedidos.findById(5L)).thenReturn(Optional.of(p));
        return p;
    }

    private static String manana() {
        return LocalDate.now().plusDays(1).toString();
    }

    // ---------- SDD-11 ----------

    @Test
    @WithMockUser(username = CLIENTE, roles = "CLIENTE")
    @DisplayName("SDD-11: el Cliente crea un pedido PENDIENTE con código único y total estimado")
    void creaPedido() throws Exception {
        mvc.perform(post("/cliente/pedidos/guardar").with(csrf())
                        .param("fechaRecogida", manana())
                        .param("cant_1", "2")
                        .param("cant_2", "3"))
                .andExpect(redirectedUrl("/cliente/pedidos/27"))
                .andExpect(flash().attribute("aviso", startsWith("Pedido PW-00027 creado")));

        ArgumentCaptor<PedidoCliente> guardado = ArgumentCaptor.forClass(PedidoCliente.class);
        verify(pedidos).save(guardado.capture());
        PedidoCliente p = guardado.getValue();
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(p.getCliente()).isSameAs(cliente);
        assertThat(p.getCodigo()).isEqualTo("PW-00027");
        assertThat(p.getTotalUnidades()).isEqualTo(5);
        assertThat(p.getTotalEstimado()).isEqualByComparingTo("32200"); // 2 × 9.800 + 3 × 4.200
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "recogida hoy                     | 0  | 2   | La fecha de recogida debe ser a partir de mañana.",
            "recogida a 31 días               | 31 | 2   | La fecha de recogida no puede pasar de 30 días.",
            "más de 99 unidades de un producto| 1  | 100 | Las cantidades deben estar entre 0 y 99.",
            "más unidades que el stock        | 1  | 25  | Aceite de girasol 1 L: pediste 25 y hay 20 disponibles.",
            "ningún producto                  | 1  | 0   | Agrega al menos un producto con cantidad mayor que cero."
    })
    @WithMockUser(username = CLIENTE, roles = "CLIENTE")
    @DisplayName("SDD-11: un pedido con datos inválidos vuelve al formulario y no se guarda")
    void pedidoInvalido(String caso, int dias, String cantidad, String error) throws Exception {
        mvc.perform(post("/cliente/pedidos/guardar").with(csrf())
                        .param("fechaRecogida", LocalDate.now().plusDays(dias).toString())
                        .param("cant_1", cantidad))
                .andExpect(status().isOk())
                .andExpect(view().name("pedidos/formulario"))
                .andExpect(model().attribute("errores", hasItem(error)));

        verify(pedidos, never()).save(any());
    }

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-11: el Cajero no crea pedidos a nombre de nadie")
    void cajeroNoCreaPedidos() throws Exception {
        mvc.perform(post("/caja/pedidos/guardar").with(csrf())
                        .param("fechaRecogida", manana())
                        .param("cant_1", "1"))
                .andExpect(status().isNotFound());

        verify(pedidos, never()).save(any());
    }

    // ---------- SDD-12 ----------

    @Test
    @WithMockUser(username = CLIENTE, roles = "CLIENTE")
    @DisplayName("SDD-12: al cambiar la leche de 3 a 5 se recalcula el total y se actualiza el mismo pedido")
    void modificaPendiente() throws Exception {
        PedidoCliente p = pedidoExistente(EstadoPedido.PENDIENTE);

        mvc.perform(post("/cliente/pedidos/guardar").with(csrf())
                        .param("idPedido", "5")
                        .param("fechaRecogida", manana())
                        .param("cant_2", "5"))
                .andExpect(redirectedUrl("/cliente/pedidos/5"))
                .andExpect(flash().attribute("aviso", "Pedido PW-00005 actualizado. El total estimado se recalculó."));

        verify(pedidos).save(p);
        assertThat(p.getCodigo()).isEqualTo("PW-00005");
        assertThat(p.getTotalUnidades()).isEqualTo(5);
        assertThat(p.getTotalEstimado()).isEqualByComparingTo("21000");
    }

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-12: el Cajero también puede modificar un pedido pendiente")
    void cajeroModifica() throws Exception {
        PedidoCliente p = pedidoExistente(EstadoPedido.PENDIENTE);

        mvc.perform(post("/caja/pedidos/guardar").with(csrf())
                        .param("idPedido", "5")
                        .param("fechaRecogida", manana())
                        .param("cant_1", "1"))
                .andExpect(redirectedUrl("/caja/pedidos/5"));

        assertThat(p.getCliente()).isSameAs(cliente); // el pedido sigue siendo del cliente
        assertThat(p.getTotalEstimado()).isEqualByComparingTo("9800");
    }

    @Test
    @WithMockUser(username = CLIENTE, roles = "CLIENTE")
    @DisplayName("SDD-12: un pedido cancelado ya no se puede editar")
    void canceladoNoSeEdita() throws Exception {
        pedidoExistente(EstadoPedido.CANCELADO);

        mvc.perform(get("/cliente/pedidos/5/editar"))
                .andExpect(redirectedUrl("/cliente/pedidos/5"))
                .andExpect(flash().attribute("error", "El pedido PW-00005 está cancelado y ya no se puede modificar."));

        mvc.perform(post("/cliente/pedidos/guardar").with(csrf())
                        .param("idPedido", "5")
                        .param("fechaRecogida", manana())
                        .param("cant_2", "1"))
                .andExpect(view().name("pedidos/formulario"))
                .andExpect(model().attribute("errores", hasItem("El pedido ya está cancelado y no se puede modificar.")));

        verify(pedidos, never()).save(any());
    }

    @Test
    @WithMockUser(username = "otro@correo.test", roles = "CLIENTE")
    @DisplayName("SDD-12: un cliente no puede ver ni tocar el pedido de otro (responde 404)")
    void pedidoAjeno() throws Exception {
        pedidoExistente(EstadoPedido.PENDIENTE);

        mvc.perform(get("/cliente/pedidos/5")).andExpect(status().isNotFound());
        mvc.perform(post("/cliente/pedidos/5/cancelar").with(csrf()).param("motivo", "No lo necesito"))
                .andExpect(status().isNotFound());

        verify(pedidos, never()).save(any());
    }

    // ---------- SDD-13 ----------

    @Test
    @WithMockUser(username = CLIENTE, roles = "CLIENTE")
    @DisplayName("SDD-13: cancelar con motivo deja el pedido CANCELADO sin borrarlo")
    void cancelaConMotivo() throws Exception {
        PedidoCliente p = pedidoExistente(EstadoPedido.PENDIENTE);

        mvc.perform(post("/cliente/pedidos/5/cancelar").with(csrf()).param("motivo", "  Ya compré en otro lado  "))
                .andExpect(redirectedUrl("/cliente/pedidos/5"))
                .andExpect(flash().attribute("aviso", "Pedido PW-00005 cancelado. Sigue visible en el historial."));

        assertThat(p.getEstado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(p.getMotivoCancelacion()).isEqualTo("Ya compré en otro lado");
        assertThat(p.getCanceladoPor()).isSameAs(cliente);
        assertThat(p.getFechaCancelacion()).isNotNull();
        verify(pedidos).save(p);
        verify(pedidos, never()).delete(any());
        verify(pedidos, never()).deleteById(any());
    }

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-13: sin un motivo de al menos 5 caracteres no se cancela")
    void cancelaSinMotivo() throws Exception {
        PedidoCliente p = pedidoExistente(EstadoPedido.PENDIENTE);

        mvc.perform(post("/caja/pedidos/5/cancelar").with(csrf()).param("motivo", "no"))
                .andExpect(redirectedUrl("/caja/pedidos/5"))
                .andExpect(flash().attribute("error", "Escribe el motivo de la cancelación (entre 5 y 300 caracteres)."));

        assertThat(p.getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
        verify(pedidos, never()).save(any());
    }

    @Test
    @WithMockUser(username = CAJERO, roles = "CAJERO")
    @DisplayName("SDD-13: un pedido entregado no se puede cancelar")
    void entregadoNoSeCancela() throws Exception {
        PedidoCliente p = pedidoExistente(EstadoPedido.ENTREGADO);

        mvc.perform(post("/caja/pedidos/5/cancelar").with(csrf()).param("motivo", "El cliente se arrepintió"))
                .andExpect(flash().attribute("error", "El pedido ya está entregado."));

        assertThat(p.getEstado()).isEqualTo(EstadoPedido.ENTREGADO);
        verify(pedidos, never()).save(any());
    }
}
