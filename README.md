# Gas El Volcán — Backend del Examen Final Transversal

Proyecto académico **DSY1104 · Desarrollo Fullstack II · Duoc UC**.

Esta versión incluye **dos proyectos Spring Boot independientes**, organizados en un solo repositorio:

| Carpeta | Función | Puerto |
| --- | --- | --- |
| Raíz: `pom.xml` + `src/` | Autenticación, productos, categorías, usuarios, pedidos | 8080 |
| `despachos/` | Repartidores, asignación, GPS, estados y seguimiento | 8081 |
| `despliegue/` | Plantillas de Caddy, MariaDB y diagnóstico EC2 | — |

El **frontend React** está en el repositorio [CASO-GAS](https://github.com/vicentevergara1/CASO-GAS).

## Defensa con datos locales

Necesitas Docker con Compose 2.24.4 o posterior y Node.js 22 LTS. Con Docker iniciado, ejecuta estos comandos desde la raíz del backend.

~~~bash
node scripts/preparar-defensa.mjs
docker compose -p gas-volcan-defensa --env-file .env.defensa up -d --build
docker compose -p gas-volcan-defensa --env-file .env.defensa ps
~~~

El primer arranque descarga las imágenes, compila los servicios y crea los esquemas MariaDB gas_el_volcan y gas_despachos. El backend carga el catálogo y crea la cuenta de administración. Consulta ADMIN_EMAIL y ADMIN_PASSWORD en .env.defensa. Los pedidos y cambios de inventario se conservan en el volumen del proyecto.

Arranca React con las [instrucciones del frontend](https://github.com/vicentevergara1/CASO-GAS#defensa-con-datos-locales). Usa localhost en el navegador y en ambas URLs de API para que el origen y la cookie de renovación coincidan.

| Servicio | Dirección local |
|---|---|
| Tienda React | [localhost:5173/CASO-GAS/](http://localhost:5173/CASO-GAS/) |
| Swagger principal | [localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) |
| Swagger despachos | [localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html) |

Cuando carguen los dos Swagger, ingresa a React como administrador y crea cuentas de operadora y repartidor en **Usuarios**. Registra un cliente desde **Crear cuenta** para recorrer el pedido con datos de ensayo.

Para detener el entorno y conservar sus datos, usa el siguiente comando.

~~~bash
docker compose -p gas-volcan-defensa --env-file .env.defensa stop
~~~

Si un puerto de API está ocupado, agrega BACKEND_HOST_PORT o DISPATCH_HOST_PORT a .env.defensa y usa el mismo puerto en la configuración local del frontend.

### Iniciar con los JAR compilados

Puedes preparar ambos JAR antes de la defensa. Si usas Java 17 y Maven, ejecuta `mvn -B -f pom.xml verify` y `mvn -B -f despachos/pom.xml verify`. Si usas [GitHub Actions](https://github.com/vicentevergara1/backend-caso-gas/actions/workflows/backend-ci.yml), descarga los artefactos del commit entregado y extrae `jar-principal` en `target/` y `jar-despachos` en `despachos/target/`. Los nombres esperados son `gas-el-volcan-api-1.0.0.jar` y `gas-volcan-despachos-1.0.0.jar`, respectivamente.

Con los dos archivos y .env.defensa preparados, arranca sobre las imágenes de ejecución.

~~~bash
docker compose -f docker-compose.yml -f compose.jars.yml -p gas-volcan-defensa --env-file .env.defensa up -d --no-build
~~~

## Arquitectura de la defensa local

~~~text
React (localhost:5173)
  ├─ REST + JWT → Spring Boot principal (localhost:8080) → MariaDB gas_el_volcan
  └─ REST + JWT → Spring Boot despachos (localhost:8081) → MariaDB gas_despachos
                       └─ REST interno → Spring Boot principal (backend:8080)
~~~

Cada proyecto tiene su propio `pom.xml`, clase `Application`, controladores, configuración de seguridad, modelos y base de datos. Cada aplicación expone su propia API y se ejecuta en un proceso independiente.

## Responsabilidades

- `controller/`: recibe las rutas y los métodos HTTP.
- `services/`: valida operaciones y ejecuta la lógica de negocio.
- `repository/`: consultas y persistencia mediante Spring Data JPA.
- `model/`: entidades relacionadas con tablas de base de datos.
- `dto/`: datos que entran o salen de la API y sus validaciones.
- `config/SecurityConfig.java`: JWT, roles, CORS y accesos permitidos.
- `config/OpenApiConfig.java`: documentación Swagger.
- `despachos/src/main/java/.../dispatch/`: estados de entregas, coordenadas y comunicación entre servicios.

## Seguridad y endpoints

| Acción | Ruta local | Acceso |
| --- | --- | --- |
| Registrar cliente | `POST /api/v1/auth/register` | Sin JWT |
| Iniciar sesión | `POST /api/v1/auth/login` | Sin JWT |
| Renovar sesión | `POST /api/v1/auth/refresh` | Cookie de renovación |
| Cerrar sesión | `POST /api/v1/auth/logout` | Cookie de renovación |
| Perfil | `GET /api/v1/auth/me` | JWT válido |
| Productos | `GET /api/v1/products` | ADMIN, CLIENTE, VENDEDOR por defecto |
| CRUD de productos | `POST/PUT/DELETE /api/v1/products` | ADMIN |
| Categorías | `GET /api/v1/categories[/{id}]` | ADMIN, CLIENTE, VENDEDOR por defecto |
| Escritura de categorías | `POST /api/v1/categories`, `PUT/DELETE /api/v1/categories/{id}` | ADMIN |
| Detalle de pedido | `GET /api/v1/orders/{id}` | ADMIN, OPERADORA, VENDEDOR o CLIENTE propietario |
| Crear pedido | `POST /api/v1/orders` | CLIENTE o ADMIN |
| Mis pedidos | `GET /api/v1/orders/mine` | CLIENTE o ADMIN |
| Administración de usuarios | `/api/v1/admin/users` | ADMIN |
| Asignar despacho | `POST /api/v1/deliveries/assign` | OPERADORA o ADMIN |
| Mis repartos | `GET /api/v1/deliveries/mine` | REPARTIDOR o ADMIN |
| GPS de reparto | `PATCH /api/v1/deliveries/{id}/location` | REPARTIDOR asignado |
| Actualizar estado | `PATCH /api/v1/deliveries/{id}/status` | REPARTIDOR asignado, OPERADORA o ADMIN |
| Seguimiento | `GET /api/v1/deliveries/order/{orderId}` | Usuario autorizado |

Los roles usados en esta implementación son `ADMIN`, `OPERADORA`, `REPARTIDOR`, `CLIENTE` y `VENDEDOR`; el código de seguridad usa sus autoridades `ROLE_...`.

Los JWT de acceso expiran tras 15 minutos. El token de renovación se entrega en una cookie `HttpOnly` (particionada en configuración HTTPS entre sitios), rota en cada renovación y tiene una duración máxima de 7 días. Las contraseñas se almacenan mediante BCrypt. El pago en efectivo contra entrega se registra en el flujo de despacho.

## Cómo probar en Windows

Requisitos: Java 17 o 21, Maven 3.9+, y dos terminales cuando se ejecuten ambos proyectos.

Desde la raíz del repositorio, en PowerShell:

```powershell
mvn -f pom.xml test
mvn -f despachos/pom.xml test
mvn -f pom.xml package
mvn -f despachos/pom.xml package
```

Las pruebas Maven usan **H2** en memoria. GitHub Actions ejecuta ambas suites y genera dos JAR. Las pruebas de despachos incluyen autorizaciones, estados, GPS y comunicación HTTP simulada con el principal. La demostración local usa MariaDB persistente.

Para ejecutar los servicios de manera local hace falta configurar variables de entorno reales, como `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET_BASE64`, `FRONTEND_ORIGIN`, `DISPATCH_DB_URL`, `MAIN_API_BASE` y `DISPATCH_INTERNAL_TOKEN`. Revisar las plantillas `despliegue/backend.env.example` y `despliegue/dispatch.env.example`.

**Nunca subas contraseñas, archivos de entorno reales o el secreto JWT a GitHub.** Ambos servicios deben compartir el mismo `JWT_SECRET_BASE64` para que despachos valide los tokens emitidos por el principal.

## Swagger para la defensa

- Backend principal: `http://localhost:8080/swagger-ui/index.html`
- Despachos: `http://localhost:8081/swagger-ui/index.html`

Por seguridad, Swagger no es público por defecto (`APP_PUBLIC_DOCS=false`). Para visualizarlo **solo durante una demostración local**, puedes iniciar la aplicación con `APP_PUBLIC_DOCS=true`; esto habilita la interfaz Swagger sin exponer claves. No actives esa opción permanentemente en EC2 pública. Los endpoints protegidos siguen necesitando JWT en el botón **Authorize** de Swagger.

## Referencia del despliegue en AWS

Las configuraciones de despliegue están en [despliegue/](despliegue/). El ejemplo de Caddy publica despachos bajo `/dispatch` y usa `100.48.150.111.nip.io` como host.

**Un `git push` no instala un nuevo JAR en EC2.** Antes de reemplazar el servicio actual, respalda MariaDB, los JAR, el Caddyfile y los archivos de entorno. No ejecutes un nuevo MySQL/Docker sobre la base que ya está operativa sin un plan de migración.

## Diferencias entre las fuentes del examen

El Anexo 1 general incorpora validaciones y roles de ejemplo para la tienda, pero el caso específico **Gas El Volcán — Forma C** incluye roles de repartidor y operadora, acceso protegido y seguimiento. Algunas validaciones históricas no están alineadas entre sí: precio desde 0 o con decimales frente al precio entero positivo de la implementación, campos opcionales y reglas de correo/contraseña. No es correcto declarar esos apartados cumplidos sin resolver la contradicción con el profesor; cambiar tipos de datos de la base sin migración puede romper pedidos existentes.

[Evidencia de la defensa local y entregables](https://github.com/vicentevergara1/CASO-GAS/tree/main/docs/entrega)
