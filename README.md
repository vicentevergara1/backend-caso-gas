# Gas El Volcán — Backend del Examen Final Transversal

Proyecto académico **DSY1104 · Desarrollo Fullstack II · Duoc UC**.

Esta versión incluye **dos proyectos Spring Boot independientes**, organizados en un solo repositorio:

| Carpeta | Función | Puerto |
| --- | --- | --- |
| Raíz: `pom.xml` + `src/` | Autenticación, productos, categorías, usuarios, pedidos | 8080 |
| `despachos/` | Repartidores, asignación, GPS, estados y seguimiento | 8081 |
| `despliegue/` | Plantillas de Caddy, MariaDB y diagnóstico EC2 | — |

El **frontend React** está en el repositorio [CASO-GAS](https://github.com/vicentevergara1/CASO-GAS).

## Arquitectura que puedes mostrar en la defensa

```text
React / GitHub Pages
   | HTTPS + JSON + JWT
   v
Caddy (en EC2:443)
   |-- /api/*                  → Spring Boot principal (:8080)
   |-- /dispatch/api/*         → Spring Boot despachos (:8081)
                                      | peticiones REST internas
                                      v
                             Spring Boot principal (:8080)

Spring Boot principal:  Controller → Service → Repository/JPA → MariaDB gas_el_volcan
Spring Boot despachos: Controller → Service → Repository/JPA → MariaDB gas_despachos
```

Cada proyecto tiene su propio `pom.xml`, clase `Application`, controladores, configuración de seguridad, modelos y base de datos. Son **dos aplicaciones separadas**, no dos Controllers dentro de la misma aplicación.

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

| Acción | Ruta principal | Acceso |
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
| Asignar despacho | `POST /dispatch/api/v1/deliveries/assign` | OPERADORA o ADMIN |
| Mis repartos | `GET /dispatch/api/v1/deliveries/mine` | REPARTIDOR o ADMIN |
| GPS de reparto | `PATCH /dispatch/api/v1/deliveries/{id}/location` | REPARTIDOR asignado |
| Actualizar estado | `PATCH /dispatch/api/v1/deliveries/{id}/status` | REPARTIDOR asignado, OPERADORA o ADMIN |
| Seguimiento | `GET /dispatch/api/v1/deliveries/order/{orderId}` | Usuario autorizado |

Los roles usados en esta implementación son `ADMIN`, `OPERADORA`, `REPARTIDOR`, `CLIENTE` y `VENDEDOR`; el código de seguridad usa sus autoridades `ROLE_...`.

Los JWT de acceso expiran tras 15 minutos. El token de renovación se entrega en una cookie `HttpOnly` (particionada en configuración HTTPS entre sitios), rota en cada renovación y tiene una duración máxima de 7 días. Las contraseñas se almacenan mediante BCrypt. **No hay pasarela de pago real**: se registra un pedido y el pago contra entrega se confirma en el flujo de despacho.

## Cómo probar en Windows

Requisitos: Java 17 o 21, Maven 3.9+, y dos terminales cuando se ejecuten ambos proyectos.

Desde la raíz del repositorio, en PowerShell:

```powershell
mvn -f pom.xml test
mvn -f despachos/pom.xml test
mvn -f pom.xml package
mvn -f despachos/pom.xml package
```

Las pruebas usan **H2**, una base en memoria que no modifica la base real de EC2. GitHub Actions ejecuta pruebas Maven separadas para ambos proyectos. Las pruebas de despachos incluyen autorizaciones, reglas de estado, GPS y comunicación HTTP simulada con el backend principal. Superar estas pruebas no sustituye las pruebas de integración con AWS.

Para ejecutar los servicios de manera local hace falta configurar variables de entorno reales, como `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET_BASE64`, `FRONTEND_ORIGIN`, `DISPATCH_DB_URL`, `MAIN_API_BASE` y `DISPATCH_INTERNAL_TOKEN`. Revisar las plantillas `despliegue/backend.env.example` y `despliegue/dispatch.env.example`.

**Nunca subas contraseñas, archivos de entorno reales o el secreto JWT a GitHub.** Ambos servicios deben compartir el mismo `JWT_SECRET_BASE64` para que despachos valide los tokens emitidos por el principal.

## Swagger para la defensa

- Backend principal: `http://localhost:8080/swagger-ui/index.html`
- Despachos: `http://localhost:8081/swagger-ui/index.html`

Por seguridad, Swagger no es público por defecto (`APP_PUBLIC_DOCS=false`). Para visualizarlo **solo durante una demostración local**, puedes iniciar la aplicación con `APP_PUBLIC_DOCS=true`; esto habilita la interfaz Swagger sin exponer claves. No actives esa opción permanentemente en EC2 pública. Los endpoints protegidos siguen necesitando JWT en el botón **Authorize** de Swagger.

## AWS EC2

Las configuraciones de despliegue están en [despliegue/](despliegue/). Las rutas de Caddy usan `100.48.150.111.nip.io` como host de ejemplo.

**Un `git push` no instala un nuevo JAR en EC2.** Antes de reemplazar el servicio actual, respalda MariaDB, los JAR, el Caddyfile y los archivos de entorno. No ejecutes un nuevo MySQL/Docker sobre la base que ya está operativa sin un plan de migración.

## Diferencias entre las fuentes del examen

El Anexo 1 general incorpora validaciones y roles de ejemplo para la tienda, pero el caso específico **Gas El Volcán — Forma C** incluye roles de repartidor y operadora, acceso protegido y seguimiento. Algunas validaciones históricas no están alineadas entre sí: precio desde 0 o con decimales frente al precio entero positivo de la implementación, campos opcionales y reglas de correo/contraseña. No es correcto declarar esos apartados cumplidos sin resolver la contradicción con el profesor; cambiar tipos de datos de la base sin migración puede romper pedidos existentes.

## Pendientes de validar

- Dos servicios levantados de verdad en EC2 y conectados a MariaDB.
- Endpoints de Swagger, JWT, CORS y persistencia de cookie desde el navegador publicado.
- Flujo completo con usuarios reales: crear pedido, asignar, mover repartidor, entregar y verificar estado.
- Evidencias de la rúbrica: capturas reales y documentación con resultados verificados.

La compilación Maven confirma la validez del código probado, **no** que esas tareas de producción ya estén completas.
