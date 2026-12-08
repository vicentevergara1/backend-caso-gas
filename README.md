# Gas El Volcán · Backend

Proyecto de DSY1104, Desarrollo Fullstack II. El servicio principal recibe los pedidos de la tienda. El segundo asigna repartos y registra el estado de las entregas. Los dos corren por separado con Spring Boot.

| Carpeta | Función | Puerto |
| --- | --- | --- |
| `pom.xml` y `src/` en la raíz | Autenticación, productos, categorías, usuarios, pedidos | 8080 |
| `despachos/` | Repartidores, asignación, GPS, estados y seguimiento | 8081 |
| `despliegue/` | Plantillas de Caddy, MariaDB y diagnóstico EC2 | — |

La tienda React vive en el repositorio del frontend. [CASO-GAS](https://github.com/vicentevergara1/CASO-GAS)

## Defensa con datos locales

Abre Docker y una terminal en esta carpeta. Se requiere Compose 2.24.4 o posterior y Node.js 22 LTS.

~~~bash
node scripts/preparar-defensa.mjs
docker compose -p gas-volcan-defensa --env-file .env.defensa up -d --build
docker compose -p gas-volcan-defensa --env-file .env.defensa ps
~~~

La primera vez, Docker descarga las imágenes y compila los servicios. MariaDB crea `gas_el_volcan` y `gas_despachos`. El catálogo inicial y la cuenta de administrador se cargan al arrancar. Lee `ADMIN_EMAIL` y `ADMIN_PASSWORD` en `.env.defensa`. Los pedidos y el stock quedan guardados en el volumen de MariaDB.

Usa `localhost` en el navegador y en las dos URLs de la API para que funcionen CORS y la cookie de sesión. [Arranque de React](https://github.com/vicentevergara1/CASO-GAS#defensa-con-datos-locales)

| Servicio | Dirección local |
|---|---|
| Tienda React | [localhost:5173/CASO-GAS/](http://localhost:5173/CASO-GAS/) |
| Swagger principal | [localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) |
| Swagger despachos | [localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html) |

Cuando abran los dos Swagger, entra a la tienda como administrador. En **Usuarios**, crea una cuenta para la operadora y otra para el repartidor. Registra un cliente desde **Crear cuenta** y usa esas tres cuentas para probar el pedido.

Detén los servicios con `stop`. Los datos quedan en MariaDB.

~~~bash
docker compose -p gas-volcan-defensa --env-file .env.defensa stop
~~~

Si un puerto está ocupado, define `BACKEND_HOST_PORT` o `DISPATCH_HOST_PORT` en `.env.defensa` y ajusta esa URL en el frontend.

### Iniciar con los JAR compilados

Puedes preparar ambos JAR antes de la defensa. Si usas Java 17 y Maven, ejecuta `mvn -B -f pom.xml verify` y `mvn -B -f despachos/pom.xml verify`. Si usas [GitHub Actions](https://github.com/vicentevergara1/backend-caso-gas/actions/workflows/backend-ci.yml), descarga los artefactos del commit entregado y extrae `jar-principal` en `target/` y `jar-despachos` en `despachos/target/`. Los nombres esperados son `gas-el-volcan-api-1.0.0.jar` y `gas-volcan-despachos-1.0.0.jar`, respectivamente.

Con los JAR en sus carpetas y `.env.defensa` listo, ejecuta el siguiente comando.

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

Cada servicio tiene su propio `pom.xml`, su clase de arranque y su API. El principal guarda los pedidos y el inventario. Despachos guarda la asignación, las coordenadas y la confirmación del pago.

## Dónde está el código

- `controller/` recibe las peticiones HTTP.
- `services/` aplica las reglas del negocio, como el descuento de stock.
- `repository/` consulta y guarda datos con Spring Data JPA.
- `model/` contiene las entidades que corresponden a las tablas.
- `dto/` define los datos de entrada y salida y las validaciones.
- `config/SecurityConfig.java` define JWT, roles y CORS.
- `config/OpenApiConfig.java` configura Swagger.
- `despachos/src/main/java/.../dispatch/` maneja las entregas, el GPS y las llamadas al servicio principal.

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

Los perfiles son `ADMIN`, `OPERADORA`, `REPARTIDOR`, `CLIENTE` y `VENDEDOR`. Spring Security los maneja como autoridades con el prefijo `ROLE_`.

El JWT de acceso dura 15 minutos. La cookie `HttpOnly` de renovación dura hasta siete días y cambia cada vez que se usa. Entre sitios publicados por HTTPS, esa cookie se configura como particionada. Las contraseñas se guardan con BCrypt.

## Pruebas

Con Java 17 o 21 y Maven 3.9+, ejecuta estos comandos desde la raíz del backend.

```powershell
mvn -f pom.xml test
mvn -f despachos/pom.xml test
mvn -f pom.xml package
mvn -f despachos/pom.xml package
```

Maven usa H2 en memoria para las pruebas. Los casos de despachos cubren permisos, estados y GPS, con respuestas simuladas del principal. GitHub Actions ejecuta las dos suites y genera los JAR. La tienda local usa MariaDB.

Si levantas los procesos fuera de Compose, usa las plantillas para definir la conexión a MariaDB, el origen del frontend y la URL interna del principal. [Principal](despliegue/backend.env.example) · [Despachos](despliegue/dispatch.env.example)

Guarda las credenciales y los archivos de entorno fuera de Git. Los dos servicios comparten `JWT_SECRET_BASE64` para validar los JWT del principal.

## Swagger para la defensa

- [Swagger del principal](http://localhost:8080/swagger-ui/index.html)
- [Swagger de despachos](http://localhost:8081/swagger-ui/index.html)

El generador local activa `APP_PUBLIC_DOCS=true` para abrir Swagger. Usa **Authorize** con un JWT para probar las rutas protegidas. En la configuración pública, usa `APP_PUBLIC_DOCS=false`.

## Referencia del despliegue en AWS

Las configuraciones de despliegue están en [despliegue/](despliegue/). El ejemplo de Caddy publica despachos bajo `/dispatch` y usa `100.48.150.111.nip.io` como host.

Publicar un commit en GitHub y actualizar un JAR en EC2 son pasos separados. Antes de actualizar la instancia, respalda MariaDB, los JAR, el Caddyfile y la configuración. Para cambiar el motor o mover la base, prepara una migración.

## Diferencias entre las fuentes del examen

Forma C exige proteger el catálogo e incluir los perfiles de operadora y repartidor. El ERS explica cómo se aplicó esa regla y cómo se manejan los campos, las contraseñas y los precios. [Diferencias con el Anexo 1](https://github.com/vicentevergara1/CASO-GAS/blob/main/docs/entrega/ERS.md#diferencias-entre-documentos)

[Evidencia de la defensa local y entregables](https://github.com/vicentevergara1/CASO-GAS/tree/main/docs/entrega)
