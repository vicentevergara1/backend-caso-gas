# Gas El Volcán — API Spring Boot

Backend Java 17+ / Spring Boot 3.2.4 para la tienda React. Incluye MySQL/JPA con
Flyway, REST CRUD, Swagger/OpenAPI, JWT, roles, sesiones refresh, pedidos con
detalle, estados de pedido, administración de usuarios y contacto.

El directorio `despachos/` contiene el segundo servicio Spring Boot. Atiende asignación, GPS, seguimiento y confirmación del pago. La documentación de los cambios por fase está en [`docs/`](docs/README.md).

## Defensa con datos locales

Usa Docker Compose y Node 22 o posterior para iniciar MySQL y ambos servicios. La primera ejecución crea los esquemas, aplica las migraciones de la tienda y carga el catálogo de ensayo.

~~~bash
node scripts/preparar-defensa.mjs
docker compose --env-file .env.defensa up -d --build
~~~

| Servicio | URL local |
| --- | --- |
| Tienda React | [localhost:5173/CASO-GAS/](http://localhost:5173/CASO-GAS/) |
| Swagger de la tienda | [localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) |
| Swagger de despachos | [localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html) |

El script crea `.env.defensa` con la cuenta administrativa, la configuración de la base y los secretos compartidos. Si ya existe, lo conserva. En la tienda usa `localhost` de forma consistente para que funcionen CORS y la cookie de renovación. Si un puerto está ocupado, modifica `BACKEND_HOST_PORT` o `DISPATCH_HOST_PORT` y ajusta esa URL en el frontend. [Arranque del frontend](https://github.com/vicentevergara1/CASO-GAS#defensa-con-datos-locales)

El catálogo y el envío de contacto son públicos por defecto. Para exigir sesión desde la entrada según Forma C, agrega APP_PUBLIC_STORE=false a .env.defensa y VITE_PUBLIC_STORE=false al .env del frontend. Vuelve a iniciar los servicios después de cambiar la configuración.

Para detener los servicios y conservar los datos, ejecuta `docker compose --env-file .env.defensa stop`.

### Iniciar con los JAR

Si ya dispones de Java 17 y Maven, puedes compilar ambos servicios antes de levantar la defensa:

~~~bash
mvn -B verify
mvn -B -f despachos/pom.xml verify
docker compose --env-file .env.defensa -f docker-compose.yml -f compose.jars.yml up -d --no-build
~~~

En este modo Compose monta los dos archivos JAR de `target/` y `despachos/target/`. Si falta Java o Maven local, usa el comando con `--build`.

## Arranque individual de la API de la tienda

1. Tener Java 17 o Java 21, Maven 3.9+ y MySQL 8.4. La forma recomendada en
   este repositorio es MySQL en Docker; también puedes usar una instancia
   nativa. Para el despliegue completo en un servidor, sigue
   [`docs/despliegue-backend.md`](docs/despliegue-backend.md).

2. Preparar MySQL:

   **Docker (recomendado):**

   ```bash
   sudo install -d -m 0755 /etc/gas-el-volcan
   sudo install -m 0600 deploy/mysql.env.example /etc/gas-el-volcan/mysql.env
   sudoedit /etc/gas-el-volcan/mysql.env
   sudo ./deploy/start-mysql.sh
   ```

   Completa `MYSQL_PASSWORD` y `MYSQL_ROOT_PASSWORD`. El contenedor crea la
   base vacía `gas_el_volcan` y el usuario `gas_app`; Flyway crea las tablas al
   arrancar el backend. No ejecutes `down -v` si quieres conservar los datos.

   **MySQL nativo:** inicia MySQL 8 y crea la base:

   ```sql
   CREATE DATABASE IF NOT EXISTS gas_el_volcan
     CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

3. Configurar variables de entorno según `.env.example`. **El archivo `.env` no
   se importa automáticamente por Spring Boot**: define estas variables en la
   terminal o en la configuración Run del IDE. Es imprescindible
   `JWT_SECRET_BASE64`, un secreto nuevo y aleatorio de 32 bytes codificado en
   Base64. En Windows puedes ejecutar
   `powershell -File scripts/windows/generar-secret.ps1` y copiar el resultado
   a `JWT_SECRET_BASE64` dentro de `.env`.

   Con MySQL en Docker, `DB_USER=gas_app` y `DB_PASSWORD` debe ser el mismo
   valor que `MYSQL_PASSWORD` del archivo de MySQL. Con MySQL nativo, ajusta
   `DB_USER` y `DB_PASSWORD` a un usuario con permisos sobre la base.

4. Para crear el usuario administrativo en la primera ejecución, define
   `ADMIN_EMAIL` y `ADMIN_PASSWORD` (entre 4 y 10 caracteres). De igual forma
   `SELLER_EMAIL` y `SELLER_PASSWORD` para vendedor. Los correos deben usar
   `@duoc.cl`, `@profesor.duoc.cl` o `@gmail.com`. No publiques esas claves ni
   las incluyas en capturas.
5. Iniciar desde la raíz de este repositorio:

   ```bash
   mvn spring-boot:run
   ```

   En Windows también puedes ejecutar `Copy-Item .env.example .env` desde
   PowerShell, completar los datos del nuevo `.env` y ejecutar
   `powershell -File scripts/windows/iniciar-backend.ps1`, que carga esas
   variables antes de iniciar Maven.

6. Abrir Swagger: `http://localhost:8080/swagger-ui/index.html`. En Authorize
   usa el **access token** devuelto por `/api/v1/auth/login` (Bearer JWT). La
   documentación describe también las rutas públicas.

### Despliegue en un servidor

El runbook [`docs/despliegue-backend.md`](docs/despliegue-backend.md) cubre el
despliegue completo: MySQL 8.4 en Docker, backend con systemd, Tailscale Funnel
y frontend en GitHub Pages. Incluye variables de producción, permisos de
archivos, backup, rollback y verificación.

### Migraciones de base de datos

Flyway es la fuente de verdad del esquema:

- `V1__baseline.sql`: esquema anterior a los cambios del contrato v2.
- `V2__perfil_precio_codigo_contacto.sql`: perfil de usuario, código y stock
  crítico, dinero decimal, estados de pedido y contacto.
- `V3__run_opcional.sql`: permite que el RUN quede NULL; el índice único se conserva.

Al arrancar, Flyway aplica las migraciones pendientes y Hibernate valida el
esquema (`spring.jpa.hibernate.ddl-auto=validate`). En una base existente sin
historial de Flyway se crea un baseline en la versión 1 y se aplican V2 y V3. Para
desarrollo local puedes forzar `DB_DDL_AUTO=update`, pero no se recomienda para
entregas ni producción. Los tests H2 usan `create-drop` y desactivan Flyway.

## Roles

| Rol | Acceso |
| --- | --- |
| ADMIN | CRUD de productos, CRUD de usuarios, lectura de mensajes de contacto, cambio de estado de pedidos, listados y tienda |
| VENDEDOR | Lectura de catálogo, listados y detalles de pedidos; cambio de estado; no puede modificar productos ni usuarios |
| CLIENTE | Catálogo, compra simulada, consulta de sus pedidos y perfil propio |
| Invitado | Consulta del catálogo, registro, login y formulario de contacto |

Los permisos se comprueban en **Spring Security**, incluso si alguien intenta
llamar a un endpoint directamente.

## Autenticación y seguridad

- `POST /api/v1/auth/register`: registra un cliente con `run` (opcional),
  `firstName`, `lastName` (opcional), `email`, `password`, `birthDate`
  (opcional), `region`, `commune` y `address` (opcionales). Devuelve `201` y
  abre sesión.
- `POST /api/v1/auth/login`: verifica la contraseña con BCrypt y devuelve JWT de
  15 minutos. Después de 5 fallos por correo+IP en 15 minutos responde `429`.
  La IP se toma de `getRemoteAddr()` ya procesado por forwarded headers, para no
  agrupar a todos los clientes del proxy.
- `POST /api/v1/auth/register`: limita a 5 registros por IP cada hora.
- `POST /api/v1/contact`: limita a 5 consultas por IP cada 15 minutos.
- `POST /api/v1/auth/refresh`: renueva la sesión (7 días) con cookie HttpOnly y
  rota el token de refresco almacenado como hash SHA-256. Se purgan las sesiones
  vencidas y se conservan como máximo 10 por usuario.
- `POST /api/v1/auth/logout`: invalida el token de renovación y expira la cookie.
- `GET /api/v1/auth/me`: consulta el perfil del usuario autenticado. Un token de
  un usuario eliminado responde `401`.
- Validaciones: correo de máximo 100 caracteres con dominio `@duoc.cl`,
  `@profesor.duoc.cl` o `@gmail.com`; contraseña de 4 a 10 caracteres; RUN
  opcional de 7 a 9 dígitos, sin puntos ni guion, único cuando se envía.
- `refresh` y `logout` requieren un `Origin` o `Referer` confiable del
  `FRONTEND_ORIGIN`; sin él responden `403 Origen requerido`. Los métodos
  inseguros con `Sec-Fetch-Site: cross-site` se rechazan.
- Los límites de contacto y registro se ajustan con
  `CONTACT_RATE_LIMIT_MAX`/`CONTACT_RATE_LIMIT_WINDOW` y
  `REGISTER_RATE_LIMIT_MAX`/`REGISTER_RATE_LIMIT_WINDOW`; son en memoria y por
  instancia.
- Los errores `400`, `401`, `403`, `404`, `405`, `409`, `429` y `500` usan el
  cuerpo `{ "error": "..." }`.

Para desarrollo local con Vite en `http://localhost:5173`, usa
`FRONTEND_ORIGIN=http://localhost:5173`, `COOKIE_SAME_SITE=Lax` y
`COOKIE_SECURE=false`. En una implementación HTTPS con frontend/backend en
sitios distintos, configura el origen exacto, `COOKIE_SAME_SITE=None`,
`COOKIE_SECURE=true`, `SERVER_ADDRESS=127.0.0.1` y HTTPS **antes de publicar**. No uses orígenes `*` con
credenciales.

### Modo estricto de producción

Con `SPRING_PROFILES_ACTIVE=prod` se activa `application-prod.properties`:

- Swagger requiere rol `ADMIN`.
- `COOKIE_SECURE=true`; `COOKIE_SAME_SITE` vale `Strict` por defecto, pero para
  GitHub Pages (sitio distinto) define `COOKIE_SAME_SITE=None`.
- La aplicación falla al arrancar si `DB_PASSWORD` está vacío, si `DB_USER` es
  `root` o si `COOKIE_SECURE=false`.
- `JWT_SECRET_BASE64` debe seguir siendo obligatorio y de al menos 32 bytes.

## Catálogo y productos

- `GET /api/v1/products` es público. `?criticalStock=true` filtra productos con
  `stock <= criticalStock`.
- `GET /api/v1/products/{id}` devuelve un producto o `404`.
- `POST`, `PUT` y `DELETE /api/v1/products` requieren `ADMIN`.
- `ProductView`: `id`, `code`, `name`, `category`, `categoryAnchor`, `price`
  (decimal), `stock`, `criticalStock`, `image`, `description`, `featured`.
- `code` es único, mínimo 3 caracteres; `price` usa `BigDecimal` y
  `DECIMAL(12,2)`; `stock` y `criticalStock` son enteros `>= 0`.
- `name` máximo 100; `description` opcional máximo 500; `image` opcional y solo
  acepta nombres de archivo de `public/assets/images` (`png`, `jpg`, `jpeg`,
  `webp`, `avif`). Las data URLs y URLs externas se rechazan con `400`.

## Pedidos

- `POST /api/v1/orders` (ADMIN o CLIENTE) registra un pedido, calcula precios y
  total con `BigDecimal`, valida stock y descuenta existencias dentro de una
  transacción. El request no envía precios.
- `GET /api/v1/orders` (ADMIN, VENDEDOR) lista todos los pedidos.
- `GET /api/v1/orders/mine` (ADMIN, CLIENTE) lista los del usuario autenticado.
- `GET /api/v1/orders/{id}` (ADMIN, VENDEDOR) devuelve el detalle.
- `PATCH /api/v1/orders/{id}/status` (ADMIN, VENDEDOR) cambia el estado:
  `PENDIENTE`, `EN_PREPARACION`, `ENVIADO`, `ENTREGADO`, `CANCELADO`.
  - `PENDIENTE → EN_PREPARACION | CANCELADO`
  - `EN_PREPARACION → ENVIADO | CANCELADO`
  - `ENVIADO → ENTREGADO`
  - `ENTREGADO` y `CANCELADO` son finales.
  - Repetir el mismo estado es idempotente; una transición inválida responde
    `409`.
- **No hay pasarela de pago.** `paymentMethod` solo registra la intención
  (`card`, `transfer`, `cash`); no se reciben ni guardan datos de tarjeta.
- Los listados cargan `items` con `@EntityGraph` y `@BatchSize` para evitar N+1.

## Administración de usuarios

Requiere `ADMIN`:

- `GET /api/v1/admin/users`
- `POST /api/v1/admin/users` con `role` `ADMIN`, `VENDEDOR` o `CLIENTE`.
- `PUT /api/v1/admin/users/{id}`; si se omite `password`, se conserva la actual.
- `DELETE /api/v1/admin/users/{id}`.

Reglas: correo único y RUN único cuando se envía (`409`), no se puede eliminar la propia cuenta, no
se puede eliminar ni degradar al último administrador y no se puede eliminar un
usuario con pedidos asociados (`409`).

## Contacto

`POST /api/v1/contact` es público y persiste una consulta con `name` (máx. 100),
`email` (máx. 100, dominios permitidos) y `comment` (máx. 500). Responde `201`
con `{ id, createdAt, status: "NUEVO" }`. No existe listado público.

`GET /api/v1/admin/contact?page=0&size=20` requiere `ADMIN` y devuelve una página
de mensajes ordenados por fecha descendente, con `name`, `email`, `comment`,
`createdAt` y `status`. Es una bandeja de solo lectura: no hay endpoint para
responder, editar ni eliminar mensajes.

## Estructura

```text
src/main/java/cl/duoc/gaselvolcan/
├── GasElVolcanApplication.java
├── config/
│   ├── InitialData.java
│   ├── OpenApiConfig.java
│   ├── OriginCheckFilter.java
│   ├── PublicRateLimitFilter.java
│   ├── SecurityConfig.java
│   └── StartupChecks.java
├── controller/
│   ├── AdminContactController.java
│   ├── AdminController.java
│   ├── AuthController.java
│   ├── CategoryController.java
│   ├── ContactController.java
│   ├── OrderController.java
│   └── ProductController.java
├── dto/
│   ├── auth/
│   │   ├── AuthResponse.java
│   │   ├── LoginRequest.java
│   │   └── RegisterRequest.java
│   ├── common/
│   │   ├── ErrorResponse.java
│   │   └── ValidationPatterns.java
│   ├── contact/
│   │   ├── AdminContactView.java
│   │   ├── ContactRequest.java
│   │   └── ContactView.java
│   ├── order/
│   │   ├── CartLine.java
│   │   ├── OrderLineView.java
│   │   ├── OrderRequest.java
│   │   ├── OrderStatusRequest.java
│   │   └── OrderView.java
│   ├── product/
│   │   ├── CategoryView.java
│   │   ├── ProductRequest.java
│   │   └── ProductView.java
│   └── user/
│       ├── AdminUserRequest.java
│       └── UserView.java
├── exception/
│   └── ApiErrors.java
├── model/
│   ├── Category.java
│   ├── ContactMessage.java
│   ├── OrderEntity.java
│   ├── OrderLine.java
│   ├── OrderStatus.java
│   ├── Product.java
│   ├── RefreshSession.java
│   └── UserAccount.java
├── repository/
│   ├── CategoryRepository.java
│   ├── ContactRepository.java
│   ├── OrderRepository.java
│   ├── ProductRepository.java
│   ├── RefreshSessionRepository.java
│   └── UserRepository.java
└── services/
    ├── AuthenticationService.java
    ├── ClientIpResolver.java
    ├── ContactService.java
    ├── LoginRateLimiter.java
    ├── OrderService.java
    ├── ProductService.java
    ├── RequestRateLimiter.java
    └── UserService.java

src/main/resources/
├── application.properties
├── application-prod.properties
└── db/migration/
    ├── V1__baseline.sql
    ├── V2__perfil_precio_codigo_contacto.sql
    └── V3__run_opcional.sql
```

- `model`: entidades JPA con campos públicos, convención del proyecto.
- `repository`: interfaces Spring Data JPA.
- `services`: lógica de negocio, autenticación, compras y límites.
- `controller`: endpoints REST que utiliza React.
- `dto`: datos de entrada y salida con Bean Validation.
- `exception`: respuestas consistentes ante errores.
- `config`: JWT, CORS, Swagger, datos iniciales, filtro de origen y
  verificaciones de arranque. `InitialData` crea categorías y 14 productos de
  ejemplo si la base está vacía.
- `deploy/`: `mysql-compose.yml` (MySQL 8.4.10), `mysql.env.example` y
  `start-mysql.sh` para levantar la base en Docker.
- `scripts/windows/`: utilidades PowerShell para generar el secreto y cargar
  `.env` en Windows.
- `docs/despliegue-backend.md`: runbook de operación en un servidor.

`GasElVolcanApplication` permanece en `cl.duoc.gaselvolcan` para que Spring Boot
descubra los componentes de todos los subpaquetes.

## Pruebas

```bash
mvn test
```

Incluye pruebas de integración con MockMvc/H2 y una prueba con Testcontainers
MySQL que valida Flyway y `ddl-auto=validate` sobre una base real. Si Docker no
está disponible, la prueba MySQL se omite automáticamente.

```bash
mvn spotbugs:check
mvn verify
```

La suite principal combina pruebas con H2 y MySQL. En CI también se ejecutan las pruebas de `despachos/`. Para el análisis de dependencias, OWASP dependency-check se ejecuta solo si existe el secret
`NVD_API_KEY`, necesario para descargar la base de vulnerabilidades. Sin ese
secret el paso se omite y el job muestra un aviso.

## Errores comunes

- `JWT_SECRET_BASE64`: generar un secreto real de 32 bytes y cargar la variable
  antes de iniciar.
- `Flyway`/`validate`: si el esquema local fue modificado a mano, respalda y
  recrea la base, o ejecuta las migraciones pendientes. No edites una migración
  ya aplicada.
- `Communications link failure`: revisar MySQL, `DB_URL`, `DB_USER` y
  `DB_PASSWORD`.
- `401`: iniciar sesión o renovar token.
- `403`: usuario autenticado, pero rol insuficiente u origen no permitido.
- `429`: demasiados intentos de login; esperar 15 minutos.
- CORS/cookies: comprobar el origen exacto, HTTP/HTTPS y `COOKIE_SAME_SITE`.
- Docker/Testcontainers: Docker debe estar iniciado; el proyecto fija
  `api.version=1.41` para compatible con Docker moderno.

## Crear un repositorio independiente en GitHub

Este repositorio contiene **solo el backend**. `pom.xml`, `src/`, `docs/`,
`.gitignore` y `README.md` están en la raíz.

1. En GitHub, crea un repositorio vacío, por ejemplo `CASO-GAS-BACKEND`. No
   selecciones README ni `.gitignore`, porque este proyecto ya los incluye.
2. Desde la raíz del proyecto:

   ```bash
   git init
   git add .
   git commit -m "Backend Spring Boot Gas El Volcan"
   git branch -M main
   git remote add origin https://github.com/<usuario>/CASO-GAS-BACKEND.git
   git push -u origin main
   ```

3. Comprueba que no se suban `.env`, credenciales ni `target/`.
4. El workflow `.github/workflows/backend-ci.yml` ejecuta pruebas y calidad en
   cada push/PR a `main`.
5. Usa el enlace público de este repositorio como **enlace del backend** en la
   entrega.

Si lo subes a un servicio de hosting, define allí las variables de entorno y
configura `FRONTEND_ORIGIN` con el origen exacto de tu web. GitHub Pages aloja
el frontend, pero no ejecuta una aplicación Java Spring Boot.
