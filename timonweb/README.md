# TimónWeb

Sistema web de inventario y punto de venta para Minimercado El Ancla.

Java 21, Spring Boot 4 (MVC), Thymeleaf, Bootstrap 5, Spring Data JPA y PostgreSQL.

## Reglas de arquitectura

- Los `@Controller` llaman directamente a los repositorios JPA. No hay capa `@Service`.
- Nada de REST: ni `@RestController`, ni `@ResponseBody` con JSON, ni AJAX/fetch, ni clientes HTTP externos.
- Solo PostgreSQL. Nada de H2, SQLite ni bases NoSQL.
- Los formularios siguen el patrón Post/Redirect/Get.

## Cómo arrancarlo

La base de datos es PostgreSQL en la nube (Supabase), así que no hay que instalar nada.

1. En el proyecto de Supabase, pulsa **Connect**, abre la pestaña **Connection String**, elige el tipo **JDBC** y el método **Session pooler**.
2. Copia `secretos.properties.ejemplo` como `secretos.properties` y llena `DB_URL`, `DB_USER` (`postgres.<id-del-proyecto>`) y `DB_PASSWORD`.
3. No uses la conexión directa, que solo funciona con IPv6, ni el Transaction pooler del puerto 6543.
4. Arranca la aplicación:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
5. Abre http://localhost:8080. Las tablas se crean solas y, si la base está vacía, se cargan los datos semilla.

El plan gratuito de Supabase pausa el proyecto si pasa 7 días sin uso. Se reactiva desde el dashboard. Revísalo antes de cada demo.

## Usuarios de prueba

Todos tienen la clave `Ancla2026*`.

| Rol | Correo |
| --- | --- |
| Administrador | admin@elancla.test |
| Cajero POS | cajero@elancla.test |
| Bodeguero | bodega@elancla.test |
| Jefe de Compras | compras@elancla.test |
| Cliente | cliente@elancla.test |

## Correo SMTP

La recuperación de contraseña usa `JavaMailSender`. Llena `MAIL_USER` y `MAIL_PASSWORD` en `secretos.properties`. Con Gmail, usa una contraseña de aplicación.

## Estructura

```
src/main/java/co/edu/uts/timonweb/
  config/       seguridad por rol y datos semilla
  controller/   controladores MVC
  model/        entidades JPA
  repository/   interfaces JpaRepository
src/main/resources/
  templates/    vistas Thymeleaf (fragments/ = layout compartido)
  static/css/   estilos propios sobre Bootstrap
```
