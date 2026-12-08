# Fase 5 — Contacto

Estado: completada. Fecha: 2026-12-05.

## Alcance

- B-11: `POST /api/v1/contact` público, persistido y con bandeja admin de solo
  lectura; sin exponer el listado en la API pública.

## Contrato

```http
POST /api/v1/contact
Content-Type: application/json

{
  "name": "Juan Pérez",
  "email": "juan@gmail.com",
  "comment": "Consulta por cilindro de 15 kg"
}
```

Respuesta `201`:

```json
{
  "id": 7,
  "createdAt": "2026-12-05T03:00:00Z",
  "status": "NUEVO"
}
```

## Bandeja administrativa de solo lectura

```http
GET /api/v1/admin/contact?page=0&size=20
Authorization: Bearer <JWT de ADMIN>
```

Devuelve una página de Spring con los mensajes ordenados por fecha descendente:

```json
{
  "content": [
    {
      "id": 7,
      "name": "Juan Pérez",
      "email": "juan@gmail.com",
      "comment": "Consulta por cilindro de 15 kg",
      "createdAt": "2026-12-05T03:00:00Z",
      "status": "NUEVO"
    }
  ],
  "number": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

- Solo `ADMIN`.
- Sin crear, responder, editar ni eliminar mensajes.
- Sin cambios de esquema ni migración nueva.

## Validaciones

- `name`: requerido, máximo 100.
- `email`: requerido, máximo 100 y dominios `@duoc.cl`,
  `@profesor.duoc.cl` o `@gmail.com`.
- `comment`: requerido, máximo 500.
- No se permite listar los mensajes desde la API pública.
- El correo se normaliza a minúsculas y los textos se recortan.
- `POST /contact` acepta 5 consultas por IP cada 15 minutos. Al superar el
  límite responde `429`. Los límites se ajustan con `CONTACT_RATE_LIMIT_MAX` y
  `CONTACT_RATE_LIMIT_WINDOW`; son en memoria y por instancia.
- Los intentos inválidos también cuentan para el límite.

## Persistencia

Tabla `mensaje_contacto`:

| Columna | Tipo |
| --- | --- |
| `id` | `BIGINT` autoincremental |
| `name` | `VARCHAR(100)` |
| `email` | `VARCHAR(100)` |
| `comment` | `VARCHAR(500)` |
| `created_at` | `DATETIME(6)` |
| `status` | `VARCHAR(20)` (`NUEVO`) |

## Archivos

- `src/main/java/cl/duoc/gaselvolcan/model/ContactMessage.java`
- `src/main/java/cl/duoc/gaselvolcan/repository/ContactRepository.java`
- `src/main/java/cl/duoc/gaselvolcan/services/ContactService.java`
- `src/main/java/cl/duoc/gaselvolcan/controller/ContactController.java`
- `src/main/java/cl/duoc/gaselvolcan/controller/AdminContactController.java`
- `src/main/java/cl/duoc/gaselvolcan/dto/contact/AdminContactView.java`
- `src/main/resources/db/migration/V2__perfil_precio_codigo_contacto.sql`

## Pruebas

- `ContactIntegrationTest`: consulta válida, dominio inválido, comentario de 501
  caracteres, nombre vacío, listado admin, paginación, acceso anónimo y acceso
  de cliente rechazado.
- `RateLimitIntegrationTest`: límite de contacto por IP, separación entre
  clientes y conteo de intentos inválidos.

## Evidencia

```text
mvn -B -Dtest=ContactIntegrationTest test
Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
```
