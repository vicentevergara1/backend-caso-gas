# Fase 6 — Migraciones, pruebas y documentación

Estado: completada. Fecha: 2026-12-05.

## Alcance

- B-12: migraciones versionadas con Flyway.
- B-13: perfil de pruebas, Testcontainers, SpotBugs y dependency-check.
- B-14: anotaciones OpenAPI para los endpoints nuevos.

## B-12 — Flyway

- `spring.jpa.hibernate.ddl-auto` por defecto es `validate`.
- `spring.flyway.enabled=true` y `baseline-on-migrate=true` con
  `baseline-version=1`.
- Migraciones:
  - `V1__baseline.sql`: esquema anterior a los cambios v2.
  - `V2__perfil_precio_codigo_contacto.sql`: perfil de usuario, código y stock
    crítico, dinero decimal, longitudes de pedido, índices y contacto.
- Una base vacía aplica V1 y V2.
- Una base con el esquema anterior recibe baseline 1 y solo aplica V2; los
  usuarios existentes reciben un RUN derivado del id y `first_name`/`last_name`
  a partir de `name`; los productos existentes reciben `code` derivado del id y
  `critical_stock=10`.
- Antes de reducir columnas, V2 recorta textos que exceden el contrato v2 y
  reemplaza imágenes data URL por cadena vacía. Es una pérdida deliberada de
  datos históricos para que la migración no falle y para cumplir B-09.
- La validación de Hibernate se verificó contra MySQL 8.4, tanto en base vacía
  como en base heredada. Los enums usan `@JdbcTypeCode(SqlTypes.VARCHAR)` para
  mantener columnas `VARCHAR` estables entre MySQL y H2.

### Rollback

Flyway Community no incluye `undo`. Para revertir V2 en un entorno controlado:

1. Hacer respaldo de la base.
2. Eliminar `mensaje_contacto` y los índices `idx_boleta_created_at`,
   `idx_boleta_usuario`, `idx_detalle_boleta`, `idx_sesion_refresh_usuario`.
3. Quitar `uk_producto_code`, `uk_usuario_run`, `code`, `critical_stock`,
   `run`, `first_name`, `last_name`, `birth_date`, `region`, `commune` y
   `address`.
4. Restaurar los tipos anteriores de `price`, `total`, `unit_price`,
   `description`, `image` y las longitudes de `boleta`.
5. Eliminar la fila de V2 en `flyway_schema_history` solo si se revierte el
   esquema completo.

El rollback pierde decimales y columnas nuevas; no debe ejecutarse en
producción sin respaldo y ventana de mantenimiento.

## B-13 — Pruebas y calidad

- `src/test/resources/application-test.properties` sustituye al antiguo
  `application.properties` de pruebas. Así los tests heredan
  `open-in-view=false` y el resto de la configuración principal, y solo
  sobrescriben datasource, Flyway y credenciales.
- Perfil `mysql-test`:
  - Testcontainers con `mysql:8.4`.
  - Flyway y `ddl-auto=validate` reales.
  - Se omite automáticamente si Docker no está disponible.
- `api.version=1.41` se fija en Surefire para que docker-java negocie con
  Docker moderno sin romper versiones anteriores.
- SpotBugs configurado con `config/spotbugs-exclude.xml`; las exclusiones solo
  cubren la inyección de dependencias de Spring y los campos públicos de las
  entidades JPA, que son convención del proyecto.
- OWASP dependency-check configurado en `pom.xml` con `failBuildOnCVSS=7`; CI
  lo ejecuta como paso separado cuando existe el secret `NVD_API_KEY`. Sin la
  clave se omite con un aviso para no fallar por el rate limit de NVD.

### Resultados locales

```text
mvn -B -Dtest='!MySqlFlywayIntegrationTest' test
Tests run: 48, Failures: 0, Errors: 0, Skipped: 0

mvn -B -Dtest=MySqlFlywayIntegrationTest test
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0

mvn -B spotbugs:check
BUILD SUCCESS
```

La migración heredada se verificó además contra MySQL local:
`baseline 1 → V2`, backfill de RUN/nombres/código, `price=1000.00`,
`critical_stock=10` y catálogo respondiendo `200`.

No se ejecutó dependency-check localmente porque requiere descargar la base
NVD; queda configurado para CI con `NVD_API_KEY`.

## B-14 — OpenAPI

- `OpenApiConfig` mantiene el esquema `bearerAuth`.
- Controladores anotados con `@Tag`, `@Operation` y respuestas relevantes:
  autenticación, usuarios, productos, pedidos y contacto.
- `/v3/api-docs` incluye los endpoints nuevos y los esquemas `UserView`,
  `ProductView`, `OrderView`, `ContactView`, `AdminUserRequest` y
  `OrderStatusRequest`.

## Archivos

- `src/main/resources/application.properties`
- `src/main/resources/application-prod.properties`
- `src/main/resources/db/migration/V1__baseline.sql`
- `src/main/resources/db/migration/V2__perfil_precio_codigo_contacto.sql`
- `src/test/resources/application-test.properties`
- `src/test/resources/application-mysql-test.properties`
- `src/test/java/cl/duoc/gaselvolcan/MySqlFlywayIntegrationTest.java`
- `pom.xml`
- `config/spotbugs-exclude.xml`
- `.github/workflows/backend-ci.yml`
