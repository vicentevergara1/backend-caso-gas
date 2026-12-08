# Documentación del backend — Gas El Volcán

Este directorio registra, por fase del plan de frontend, los cambios aplicados
al backend para cumplir el contrato v2. La fuente de verdad funcional sigue
siendo `docs/api-contract.md` del repositorio del frontend
(`CASO-GAS/docs/api-contract.md`).

- Fecha de cierre de esta implementación: 2026-12-05.
- Rama: `benja`.
- API: `/api/v1`.
- Stack: Spring Boot 3.2.4, Java 17, MySQL 8.4, H2 para pruebas, Flyway, JWT.

## Índice

| Documento | Fase | Contenido |
| --- | --- | --- |
| [Fase 2](fase-02-autenticacion-y-errores.md) | Autenticación y roles | B-01, B-02, B-05, B-16 a B-22 |
| [Fase 3](fase-03-checkout-y-stock.md) | Checkout y stock | B-06, B-10, B-18, B-23 |
| [Fase 4](fase-04-admin-productos-y-usuarios.md) | Admin de productos y usuarios | B-03, B-04, B-06 a B-09 |
| [Fase 5](fase-05-contacto.md) | Contacto | B-11, formulario y bandeja admin |
| [Fase 6](fase-06-migraciones-pruebas-y-documentacion.md) | Cierre | B-12, B-13, B-14 |
| [Posterior](posterior-endurecimiento.md) | Despliegue seguro | B-15, B-21, B-22 |
| [Plan de corrección](plan-correccion-backend.md) | Correcciones | C-01 a C-28 y estado de la rama |
| [Despliegue](despliegue-backend.md) | Operación | Runbook MySQL Docker, systemd, Funnel y GitHub Pages |

## Decisiones transversales

- **Dinero:** `BigDecimal` con `DECIMAL(12,2)` en entidades, DTOs y cálculos.
  El total del pedido siempre lo calcula el backend.
- **Usuario:** `UserView` sigue el contrato v2 (`id`, `run` opcional, `firstName`,
  `lastName`, `email`, `birthDate`, `region`, `commune`, `address`, `role`).
  La entidad conserva `name` como campo derivado(`firstName + lastName`) para
  compatibilidad interna y de base de datos.
- **Imágenes:** el MVP acepta solo nombres de archivo de
  `public/assets/images`; las data URLs se rechazan con `400`. Es una decisión
  deliberada de B-09 aunque el contrato v2 las permitía como opción.
- **Paginación:** el contrato v2 define listados como arreglos sin envoltorio y
  sin paginación. B-23 se limita a eliminar el N+1 de pedidos; la paginación
  queda para una futura versión del contrato. La bandeja administrativa de
  contacto es una excepción nueva y usa `Page` de Spring.
- **Estados de pedido:** `PENDIENTE → EN_PREPARACION → ENVIADO → ENTREGADO`;
  `CANCELADO` se permite desde `PENDIENTE` y `EN_PREPARACION`. Repetir el mismo
  estado es idempotente. Cancelar repone el stock descontado.
- **Migraciones:** Flyway es la única vía para crear o modificar el esquema en
  runtime (`ddl-auto=validate`). H2 usa `create-drop` en pruebas.
- **Errores:** todos los errores usan `{ "error": "..." }`, incluidos `401`,
  `403` por origen y las validaciones.
- **DTO:** separados por funcionalidad en `dto/auth`, `dto/user`,
  `dto/product`, `dto/order`, `dto/contact` y `dto/common`. Los patrones
  compartidos viven en `ValidationPatterns`; los `from()` simples se mantienen
  dentro de cada `View`.
- **Contraseñas:** la política de 4 a 10 caracteres se conserva por
  compatibilidad con el contrato v2 y queda registrada como deuda técnica.

## Verificación global

```bash
mvn -B test                 # H2 + Testcontainers MySQL (si hay Docker)
mvn -B spotbugs:check       # análisis estático
mvn -B verify               # empaquetado y pruebas
```

Resultado local al cierre: **71 pruebas, 0 fallos** (70 H2 + 1 MySQL real),
SpotBugs sin hallazgos y Flyway validado sobre MySQL 8.4 tanto en base vacía
como en una base con el esquema anterior.
