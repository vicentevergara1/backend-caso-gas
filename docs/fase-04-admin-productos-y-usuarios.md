# Fase 4 — Administración de productos y usuarios

Estado: completada. Fecha: 2026-12-05.

## Alcance

- B-03: perfil de usuario (RUN, nombres, nacimiento, región, comuna, dirección).
- B-04: CRUD `/api/v1/admin/users` y alta por rol.
- B-06: precio decimal (compartido con Fase 3).
- B-07: `code` único y `criticalStock` en productos.
- B-08: validaciones y campos opcionales del EFT.
- B-09: imágenes como nombre de archivo, sin base64 en la base de datos.

## Usuarios

`UserView` devuelve `id`, `run`, `firstName`, `lastName`, `email`, `birthDate`,
`region`, `commune`, `address` y `role` (sin prefijo `ROLE_`). La entidad
conserva `name` como campo derivado para compatibilidad, pero no se expone.

### Endpoints

| Método | Ruta | Acceso | Respuesta |
| --- | --- | --- | --- |
| `GET` | `/api/v1/admin/users` | `ADMIN` | `200` lista |
| `POST` | `/api/v1/admin/users` | `ADMIN` | `201` `UserView` |
| `PUT` | `/api/v1/admin/users/{id}` | `ADMIN` | `200` `UserView` |
| `DELETE` | `/api/v1/admin/users/{id}` | `ADMIN` | `204` |

### Reglas

- `role` acepta `ADMIN`, `VENDEDOR` o `CLIENTE`; el registro público siempre
  crea `CLIENTE`.
- `password` es obligatoria al crear y opcional al actualizar; si se omite se
  conserva el hash actual.
- Correo y RUN son únicos; un duplicado responde `409`.
- No se puede eliminar la propia cuenta (`409`).
- No se puede eliminar ni degradar al último `ADMIN` (`409`).
- Un usuario con pedidos asociados no se puede eliminar (`409`).
- Al eliminar un usuario se eliminan sus sesiones refresh.
- Cambiar el correo invalida el uso de `/auth/me` con el token anterior hasta
  que el usuario vuelva a iniciar sesión.

## Productos

`ProductView` devuelve `id`, `code`, `name`, `category`, `categoryAnchor`,
`price`, `stock`, `criticalStock`, `image`, `description` y `featured`.

- `code`: requerido, mínimo 3 y máximo 50, único sin distinguir mayúsculas.
- `name`: requerido, máximo 100.
- `price`: requerido, `>= 0`, hasta 10 enteros y 2 decimales.
- `stock`: requerido, entero `>= 0`.
- `criticalStock`: requerido, entero `>= 0`.
- `category`: requerido y debe existir.
- `image`: opcional; solo nombre de archivo
  `[A-Za-z0-9._-]{1,100}.(png|jpg|jpeg|webp|avif)`. Una URL, un data URL o un
  nombre inválido responde `400`.
- `description`: opcional, máximo 500; se guarda como cadena vacía si se omite.
- `featured`: opcional, por defecto `false`.
- El catálogo acepta `GET /api/v1/products?criticalStock=true` para listar
  productos con `stock <= criticalStock`.
- El borrado usa el `findById` + `delete` para distinguir `404` de un error de
  persistencia.

## Base de datos

- `usuario`: `run`, `first_name`, `last_name`, `birth_date`, `region`,
  `commune`, `address`.
- `producto`: `code`, `critical_stock`; `price` pasa a `DECIMAL(12,2)`;
  `image` pasa a `VARCHAR(120)` y `description` a `VARCHAR(500)`.
- `boleta`: longitudes alineadas al contrato y `total` decimal.
- `detalle_boleta`: `unit_price` decimal y `product_name` de 100.
- `mensaje_contacto`: nueva tabla de la Fase 5.

## Archivos principales

- `src/main/java/cl/duoc/gaselvolcan/model/UserAccount.java`
- `src/main/java/cl/duoc/gaselvolcan/model/Product.java`
- `src/main/java/cl/duoc/gaselvolcan/services/UserService.java`
- `src/main/java/cl/duoc/gaselvolcan/services/ProductService.java`
- `src/main/java/cl/duoc/gaselvolcan/controller/AdminController.java`
- `src/main/java/cl/duoc/gaselvolcan/controller/ProductController.java`
- `src/main/resources/db/migration/V2__perfil_precio_codigo_contacto.sql`

## Pruebas

- `UserAdminIntegrationTest`: CRUD, contraseña conservada, duplicados, auto
  eliminación, último administrador, usuario con pedidos y `403` de cliente.
- `ProductIntegrationTest`: código decimal, código duplicado, imagen inválida,
  tres decimales, precio cero, filtro de stock crítico y `403` de cliente.

## Evidencia

```text
mvn -B -Dtest=UserAdminIntegrationTest,ProductIntegrationTest test
Tests run: 13, Failures: 0, Errors: 0, Skipped: 0
```
