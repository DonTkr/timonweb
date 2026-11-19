package co.edu.uts.timonweb.form;

import co.edu.uts.timonweb.model.Datos;
import co.edu.uts.timonweb.model.Producto;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Validaciones de los formularios (Bean Validation) y el carrito del POS guardado en sesión. */
class FormulariosTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void crearValidador() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    private static RegistroForm registroValido() {
        RegistroForm f = new RegistroForm();
        f.setNombreCompleto("Laura Méndez");
        f.setDocumento("1098765432");
        f.setTelefono("");
        f.setCorreo("laura@correo.test");
        f.setClave("Ancla2026");
        f.setConfirmarClave("Ancla2026");
        return f;
    }

    private static Set<String> mensajes(Object form) {
        return validador.validate(form).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }

    @Test
    @DisplayName("SDD-01: un registro completo y correcto no tiene errores")
    void registroValidoSinErrores() {
        assertThat(validador.validate(registroValido())).isEmpty();
    }

    @Test
    @DisplayName("SDD-01: el correo se guarda sin espacios y en minúsculas")
    void correoNormalizado() {
        RegistroForm f = registroValido();
        f.setCorreo("  Laura@Correo.TEST ");
        assertThat(f.getCorreo()).isEqualTo("laura@correo.test");
    }

    @Test
    @DisplayName("SDD-01: la clave necesita 8 caracteres con letra y número, y debe coincidir")
    void reglasDeClave() {
        RegistroForm corta = registroValido();
        corta.setClave("abc12");
        corta.setConfirmarClave("abc12");
        assertThat(mensajes(corta)).contains("La contraseña debe tener entre 8 y 72 caracteres.");

        RegistroForm sinNumero = registroValido();
        sinNumero.setClave("SoloLetras");
        sinNumero.setConfirmarClave("SoloLetras");
        assertThat(mensajes(sinNumero)).contains("La contraseña debe tener al menos una letra y un número.");

        RegistroForm distinta = registroValido();
        distinta.setConfirmarClave("Otra2026");
        assertThat(mensajes(distinta)).containsExactly("Las contraseñas no coinciden.");
    }

    @Test
    @DisplayName("SDD-01: documento y teléfono solo con dígitos; correo con formato válido")
    void documentoTelefonoCorreo() {
        RegistroForm f = registroValido();
        f.setDocumento("10-98");
        f.setTelefono("300 123");
        f.setCorreo("no-es-correo");

        assertThat(mensajes(f)).containsExactlyInAnyOrder(
                "El documento debe tener solo números, entre 5 y 20 dígitos.",
                "El teléfono debe tener solo números, entre 7 y 15 dígitos.",
                "Escribe un correo válido, por ejemplo nombre@correo.com.");
    }

    @Test
    @DisplayName("SDD-09: el producto exige código válido, categoría y precio mayor que cero")
    void productoInvalido() {
        ProductoForm f = new ProductoForm();
        f.setCodigo("ARZ 500"); // el espacio no se permite
        f.setNombre("Arroz");
        f.setPrecioVenta(BigDecimal.ZERO);
        f.setStockMinimo(-1);

        assertThat(mensajes(f)).containsExactlyInAnyOrder(
                "El código solo admite letras, números y guiones (máximo 30).",
                "Elige la categoría.",
                "El precio debe ser mayor que cero.",
                "El stock mínimo no puede ser negativo.");
    }

    @Test
    @DisplayName("SDD-18: el carrito acumula cantidades del mismo producto y calcula el total")
    void carritoAcumula() {
        Producto arroz = Datos.producto(1, "Arroz 500 g", "3200", "0", 40);
        Producto aceite = Datos.producto(2, "Aceite 1 L", "9800", "19", 18);
        CarritoVenta c = new CarritoVenta();

        assertThat(c.agregar(arroz, 2)).isEqualTo(2);
        assertThat(c.agregar(arroz, 3)).isEqualTo(5);
        c.agregar(aceite, 1);

        assertThat(c.getLineas()).hasSize(2);
        assertThat(c.cantidadDe(1L)).isEqualTo(5);
        assertThat(c.getUnidades()).isEqualTo(6);
        assertThat(c.getTotal()).isEqualByComparingTo("25800");

        c.quitar(1L);
        assertThat(c.cantidadDe(1L)).isZero();
        assertThat(c.getTotal()).isEqualByComparingTo("9800");

        c.vaciar();
        assertThat(c.isVacio()).isTrue();
    }
}
