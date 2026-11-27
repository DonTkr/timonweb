package co.edu.uts.timonweb.config;

import co.edu.uts.timonweb.model.Categoria;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Proveedor;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.CategoriaRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import co.edu.uts.timonweb.repository.RolRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Datos de prueba al arrancar (SDD-10): se cargan solo sobre una base vacía. */
class DatosInicialesTest {

    private final RolRepository roles = mock(RolRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final CategoriaRepository categorias = mock(CategoriaRepository.class);
    private final ProveedorRepository proveedores = mock(ProveedorRepository.class);
    private final ProductoRepository productos = mock(ProductoRepository.class);
    private final PasswordEncoder codificador = new BCryptPasswordEncoder();

    private CommandLineRunner cargador;

    @BeforeEach
    void preparar() {
        when(roles.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(categorias.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(proveedores.save(any())).thenAnswer(inv -> inv.getArgument(0));
        cargador = new DatosIniciales().cargarDatosSemilla(roles, usuarios, categorias, proveedores, productos, codificador);
    }

    @Test
    @DisplayName("SDD-10: sobre una base vacía carga los 5 roles y un usuario de prueba por rol")
    void rolesYUsuarios() throws Exception {
        when(roles.count()).thenReturn(0L);
        cargador.run();

        ArgumentCaptor<Rol> rol = ArgumentCaptor.forClass(Rol.class);
        verify(roles, times(5)).save(rol.capture());
        assertThat(rol.getAllValues()).extracting(Rol::getNombreRol)
                .containsExactly(Rol.ADMIN, Rol.CAJERO, Rol.BODEGUERO, Rol.COMPRAS, Rol.CLIENTE);

        ArgumentCaptor<Usuario> usuario = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios, times(5)).save(usuario.capture());
        List<Usuario> cargados = usuario.getAllValues();
        assertThat(cargados).extracting(u -> u.getRol().getNombreRol())
                .containsExactly(Rol.ADMIN, Rol.CAJERO, Rol.BODEGUERO, Rol.COMPRAS, Rol.CLIENTE);
        assertThat(cargados).extracting(Usuario::getCorreo)
                .containsExactlyElementsOf(DatosIniciales.CUENTAS_DEMO.stream().map(DatosIniciales.CuentaDemo::correo).toList())
                .allMatch(c -> c.endsWith(".test"));
        for (Usuario u : cargados) {
            assertThat(u.isActivo()).isTrue();
            assertThat(codificador.matches(DatosIniciales.CLAVE_DEMO, u.getPasswordHash())).isTrue();
        }
    }

    @Test
    @DisplayName("SDD-10: carga categorías, un proveedor y productos de ejemplo coherentes")
    void catalogo() throws Exception {
        when(roles.count()).thenReturn(0L);
        cargador.run();

        ArgumentCaptor<Categoria> categoria = ArgumentCaptor.forClass(Categoria.class);
        verify(categorias, times(5)).save(categoria.capture());
        assertThat(categoria.getAllValues()).extracting(Categoria::getNombre).doesNotHaveDuplicates();
        verify(proveedores).save(any(Proveedor.class));

        ArgumentCaptor<Producto> producto = ArgumentCaptor.forClass(Producto.class);
        verify(productos, times(3)).save(producto.capture());
        List<Producto> cargados = producto.getAllValues();
        assertThat(cargados).extracting(Producto::getCodigo).doesNotHaveDuplicates();
        for (Producto p : cargados) {
            assertThat(p.getCategoria()).isNotNull();
            assertThat(p.getProveedor()).isNotNull();
            assertThat(p.getStockActual()).isNotNegative();
            assertThat(p.getPrecioVenta()).isPositive();
            assertThat(p.getPrecioVenta()).isGreaterThan(p.getCostoReferencia());
        }
        // Al menos un producto arranca bajo el mínimo, para que el tablero tenga una alerta que mostrar
        assertThat(cargados).anyMatch(Producto::isStockBajo);
    }

    @Test
    @DisplayName("SDD-10: si la base ya tiene datos no carga nada ni duplica")
    void baseConDatos() throws Exception {
        when(roles.count()).thenReturn(5L);
        cargador.run();

        verify(roles, never()).save(any());
        verify(usuarios, never()).save(any());
        verify(categorias, never()).save(any());
        verify(proveedores, never()).save(any());
        verify(productos, never()).save(any());
    }
}
