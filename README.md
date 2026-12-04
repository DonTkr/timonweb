# TimónWeb: inventario y punto de venta para tiendas

Sistema web de inventario y punto de venta que lleva en un solo lugar el inventario, las compras a proveedores, la caja y los pedidos de los clientes. Cada compra, venta, devolución o ajuste queda registrada en el kardex, así que en todo momento se sabe qué hay en la estantería, qué se vendió y qué falta pedir. Sirve para cualquier tienda; los datos de ejemplo son de un negocio inventado, **Minimercado El Ancla**.

**Pruébalo en línea:** [timonweb.onrender.com](https://timonweb.onrender.com). Está en el plan gratuito de Render, así que si nadie lo ha abierto en un rato puede tardar cerca de un minuto en despertar.

Hecho con **Java 21, Spring Boot 4 (MVC), Thymeleaf, Bootstrap 5, Spring Data JPA y PostgreSQL**.

En este proyecto se trabajan **controladores MVC que usan los repositorios JPA directamente, consultas JPQL con parámetros nombrados, seguridad por roles con Spring Security y exportación a Excel, PDF y Word.**

## Interfaz

![Portada](capturas/01-portada.png)

| | |
| --- | --- |
| ![Inicio de sesión](capturas/02-login.png) | ![Panel del administrador](capturas/03-panel-administrador.png) |
| ![Turno de caja](capturas/04-caja.png) | ![Productos](capturas/06-productos.png) |
| ![Kardex](capturas/07-kardex.png) | ![Órdenes de compra](capturas/08-ordenes-de-compra.png) |
| ![Reportes](capturas/09-reportes.png) | ![Pedido web del cliente](capturas/10-pedido-web.png) |

## Cinco roles, cinco pantallas

Cada usuario entra con su rol y solo ve lo que le corresponde.

| Rol | Qué hace |
| --- | --- |
| Administrador | Ve el panel general con las ventas de la semana, maneja usuarios y descarga los reportes. |
| Cajero POS | Abre y cierra su turno, vende, hace devoluciones y entrega los pedidos web. |
| Bodeguero | Crea productos y categorías, recibe mercancía, hace ajustes y conteos físicos, y consulta el kardex. |
| Jefe de Compras | Maneja proveedores y órdenes de compra. |
| Cliente | Se registra, mira el catálogo y hace pedidos para recoger en la tienda. |

Los permisos se definen en un solo lugar, por ruta:

```java
.requestMatchers("/admin/**").hasRole(Rol.ADMIN)
.requestMatchers("/caja/**").hasAnyRole(Rol.CAJERO, Rol.ADMIN)
.requestMatchers("/bodega/**").hasAnyRole(Rol.BODEGUERO, Rol.ADMIN)
.requestMatchers("/compras/**").hasAnyRole(Rol.COMPRAS, Rol.ADMIN)
.requestMatchers("/cliente/**").hasRole(Rol.CLIENTE)
```

## Controladores que usan los repositorios directamente

No hay capa de servicios: cada `@Controller` recibe sus repositorios por constructor y aplica ahí las reglas del negocio. Los formularios siguen el patrón **Post/Redirect/Get**, así que recargar la página nunca guarda dos veces.

```java
@Controller
@RequestMapping("/bodega/categorias")
public class CategoriaController {

    private final CategoriaRepository categorias;

    public CategoriaController(CategoriaRepository categorias) {
        this.categorias = categorias;
    }

    @PostMapping("/{id}/inactivar")
    public String inactivar(@PathVariable Long id, RedirectAttributes aviso) {
        Categoria c = buscar(id);
        long enUso = categorias.contarProductosActivos(id);
        if (enUso > 0) {
            aviso.addFlashAttribute("error", "No se puede inactivar " + c.getNombre() + ": tiene "
                    + enUso + (enUso == 1 ? " producto activo" : " productos activos")
                    + ". Cámbialos de categoría o inactívalos primero.");
            return "redirect:/bodega/categorias";
        }
        c.setActivo(false);
        categorias.save(c);
        aviso.addFlashAttribute("aviso", "Categoría inactivada: " + c.getNombre());
        return "redirect:/bodega/categorias";
    }
}
```

## Consultas JPQL con parámetros nombrados

Todas las consultas son JPQL con parámetros nombrados (`:id`), nunca texto concatenado. Así se evita la inyección SQL.

```java
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    @Query("select count(p) from Producto p where p.categoria.idCategoria = :idCategoria and p.activo = true")
    long contarProductosActivos(@Param("idCategoria") Long idCategoria);
}
```

## Kardex: cada movimiento deja rastro

Cada entrada o salida de mercancía crea un `MovimientoInventario` con el tipo, la cantidad, el saldo que queda, la fecha, el usuario y el documento que lo originó (venta, recepción, devolución, ajuste o conteo).

```java
@Entity
public class MovimientoInventario {

    @ManyToOne(optional = false)
    private Producto producto;

    @Enumerated(EnumType.STRING)
    private TipoMovimiento tipo;

    private int cantidad;
    private int saldoResultante;
    private LocalDateTime fecha;

    @ManyToOne(optional = false)
    private Usuario usuario;

    private String referencia;
    private String detalle;
}
```

## Reglas del negocio

- El bodeguero no ve precios. Un producto nuevo queda inactivo hasta que se le pone precio.
- IVA de 0 %, 5 % o 19 % por producto.
- Una categoría con productos activos no se puede inactivar.
- Los pedidos web se recogen desde mañana hasta 30 días después, con un máximo de 99 unidades por producto.
- El cambio se da solo en efectivo, y las devoluciones se reembolsan en efectivo con el turno abierto.
- Una venta con devoluciones no se puede anular, y las ventas anuladas no suman en los reportes.
- Si la caja no cuadra al cerrar el turno, la nota es obligatoria.

## Reportes y documentos

| Documento | Formato | Librería |
| --- | --- | --- |
| Ventas e inventario | Excel | Apache POI 5.5.1 |
| Factura de venta y arqueo de caja | PDF | OpenPDF 3.0.5 |
| Orden de compra, conteo físico y reporte ejecutivo | Word | Apache POI 5.5.1 |

## Cómo ejecutarlo

La base de datos es PostgreSQL en la nube (Supabase), así que no hay que instalar ningún motor de base de datos.

1. En el proyecto de Supabase, pulsa **Connect**, abre la pestaña **Connection String**, elige el tipo **JDBC** y el método **Session pooler**.
2. Copia `secretos.properties.ejemplo` como `secretos.properties` y llena `DB_URL`, `DB_USER` (`postgres.<id-del-proyecto>`) y `DB_PASSWORD`. No uses la conexión directa (solo funciona con IPv6) ni el Transaction pooler del puerto 6543.
3. Para la recuperación de contraseña, llena `MAIL_USER` y `MAIL_PASSWORD`. Con Gmail, usa una contraseña de aplicación.
4. Arranca la aplicación:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
5. Abre http://localhost:8100. Las tablas se crean solas y, si la base está vacía, se cargan los datos iniciales.

El plan gratuito de Supabase pausa el proyecto si pasa 7 días sin uso. Se reactiva desde el dashboard.

### Despliegue en Render

La versión en línea ([timonweb.onrender.com](https://timonweb.onrender.com)) se construye con el `Dockerfile` del repositorio. El archivo `render.yaml` define el servicio: en Render se crea con **New › Blueprint** y se llenan las mismas variables de `secretos.properties`, más `APP_URL_BASE` con la dirección pública.

### Usuarios de prueba

Todos tienen la clave `Ancla2026*`.

| Rol | Correo |
| --- | --- |
| Administrador | admin@elancla.test |
| Cajero POS | cajero@elancla.test |
| Bodeguero | bodega@elancla.test |
| Jefe de Compras | compras@elancla.test |
| Cliente | cliente@elancla.test |

## Pruebas

141 pruebas con JUnit 5 y MockMvc, al menos una por cada una de las 30 historias de usuario. No necesitan base de datos.

```powershell
.\mvnw.cmd test
```

La prueba de integración contra la base real solo corre si se pide: `.\mvnw.cmd test -Dintegracion=true`.

## Estructura del proyecto

```
src/main/java/co/edu/uts/timonweb/
  config/        seguridad por rol y datos iniciales
  controller/    controladores MVC (uno por módulo)
  exportacion/   generación de Excel, PDF y Word
  model/         entidades JPA y enums
  repository/    interfaces JpaRepository con consultas JPQL
src/main/resources/
  templates/     vistas Thymeleaf (fragments/ = partes compartidas)
  static/css/    estilos propios sobre Bootstrap
src/test/java/   pruebas JUnit y MockMvc
capturas/        imágenes de la interfaz
```

---

Proyecto final de **Programación en Java**, Institución Universitaria Tecnológica de Santander, 2026.
