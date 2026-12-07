# Fase 5 — Contacto

Estado: completada. Fecha: 2026-12-05.

## Alcance

- B-11: `POST /api/v1/contact` público, persistido y sin exponer el listado.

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

## Validaciones

- `name`: requerido, máximo 100.
- `email`: requerido, máximo 100 y dominios `@duoc.cl`,
  `@profesor.duoc.cl` o `@gmail.com`.
- `comment`: requerido, máximo 500.
- No se permite listar los mensajes desde la API pública.
- El correo se normaliza a minúsculas y los textos se recortan.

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
- `src/main/resources/db/migration/V2__perfil_precio_codigo_contacto.sql`

## Pruebas

- `ContactIntegrationTest`: consulta válida, dominio inválido, comentario de 501
  caracteres y nombre vacío.

## Evidencia

```text
mvn -B -Dtest=ContactIntegrationTest test
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
```
