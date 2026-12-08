# Posterior — Endurecimiento y operación

Estado: implementado lo aplicable al repositorio; el despliegue real requiere
configuración del entorno. Fecha: 2026-12-08.

## B-15 — Endurecimiento de producción

### CORS

- `FRONTEND_ORIGIN` se separa por comas y se recorta cada valor.
- Se rechaza `*` al arrancar cuando `allowCredentials=true`.
- Cada origen debe comenzar con `http://` o `https://`.
- `OriginCheckFilter` responde `403 { "error": "Origen no permitido" }` para
  cualquier `Origin` no configurado, antes de que `CorsFilter` escriba texto
  plano.
- Si falta `Origin`, los métodos inseguros validan `Referer`. Un
  `Sec-Fetch-Site: cross-site` sin origen confiable también se rechaza.
- `POST /api/v1/auth/refresh` y `/api/v1/auth/logout` exigen un `Origin` o
  `Referer` confiable; sin él responden
  `403 { "error": "Origen requerido" }`.

### Cookies, CSRF y cabeceras

- La cookie `gas_refresh` sigue siendo `HttpOnly`, `Path=/api/v1/auth` y
  `SameSite` configurable.
- `COOKIE_SECURE` sigue siendo configurable para desarrollo local; el perfil
  `prod` exige `true`.
- `refresh` y `logout` quedan cubiertos por el filtro global de `Origin` y
  `Referer`; se permite el mismo origen del backend para no romper Swagger
  local.
- Se envía HSTS (`max-age=31536000`, `includeSubDomains`) por Spring Security.
  El navegador solo lo respeta sobre HTTPS.
- CSRF sigue deshabilitado; no se agregó token `X-XSRF-TOKEN` porque el
  frontend no lo envía. La mitigación es `SameSite` + validación estricta de
  `Origin`/`Referer` + cookie `HttpOnly`. Si el frontend y el backend quedan en
  sitios distintos, usar `SameSite=None`, `Secure=true` y HTTPS.

### Swagger

- En modo estricto (`app.security.strict=true`, activo con el perfil `prod`),
  `/swagger-ui/**` y `/v3/api-docs/**` requieren `ADMIN`.
- En desarrollo siguen públicos.

### Arranque seguro

Con `SPRING_PROFILES_ACTIVE=prod` (o `SECURITY_STRICT=true`), `StartupChecks`
falla al arrancar si:

- `DB_PASSWORD` está vacío.
- `DB_USER` es `root`.
- `COOKIE_SECURE` es `false`.

Además, `SecurityConfig` falla si `JWT_SECRET_BASE64` no es Base64 de al menos
32 bytes.

### Variables recomendadas en producción

```env
SPRING_PROFILES_ACTIVE=prod
DB_USER=gas_app
DB_PASSWORD=<secreto>
JWT_SECRET_BASE64=<32 bytes aleatorios en Base64>
FRONTEND_ORIGIN=https://tu-dominio-frontend
COOKIE_SECURE=true
COOKIE_SAME_SITE=None
SERVER_ADDRESS=127.0.0.1
CONTACT_RATE_LIMIT_MAX=5
CONTACT_RATE_LIMIT_WINDOW=PT15M
REGISTER_RATE_LIMIT_MAX=5
REGISTER_RATE_LIMIT_WINDOW=PT1H
NVD_API_KEY=<clave para dependency-check en CI>
```

No se deben subir estos valores al repositorio.

## B-21 — Rate limiting de login, registro y contacto

- Todo se implementa en memoria y por instancia.
- La IP se obtiene de `getRemoteAddr()`, que con
  `server.forward-headers-strategy=framework` ya refleja la IP del cliente
  procesada por Tailscale Funnel. No se leen cabeceras sin validar.
- Login: límite por `correo + IP`; 5 fallos en 15 minutos. El siguiente intento
  responde
  `429 { "error": "Demasiados intentos de inicio de sesión. Intenta más tarde" }`.
  Se limpia al autenticar correctamente.
- Registro: 5 intentos por IP en 1 hora, incluidos los intentos inválidos. El
  exceso responde `429` con
  `Demasiados registros. Intenta más tarde`.
- Contacto: 5 consultas por IP en 15 minutos, incluidos los intentos inválidos.
  El exceso responde `429` con
  `Demasiadas consultas de contacto. Intenta más tarde`.
- Los límites de registro y contacto se ajustan con
  `REGISTER_RATE_LIMIT_MAX`/`REGISTER_RATE_LIMIT_WINDOW` y
  `CONTACT_RATE_LIMIT_MAX`/`CONTACT_RATE_LIMIT_WINDOW`.
- Limitación: en un despliegue con varias instancias el límite es por instancia.
  Para producción distribuida se recomienda un almacén compartido (Redis) o un
  WAF.

## B-22 — Sesiones refresh

- Se purgan las sesiones vencidas en cada emisión de tokens.
- Tope de 10 sesiones activas por usuario; se eliminan las más antiguas.
- Al eliminar un usuario se eliminan sus sesiones.
- Cambiar contraseña, correo o rol elimina las sesiones refresh del usuario.
  El access token anterior sigue válido hasta 15 minutos.
- Limitación: el tope es por usuario, no por dispositivo; no hay revocación
  global de access tokens.

## Política de contraseñas — deuda técnica

- La regla vigente es de **4 a 10 caracteres** en registro, login y
  administración de usuarios. Se mantiene por compatibilidad con el contrato
  v2, los usuarios sembrados y las pruebas existentes.
- Es una política débil frente a estándares actuales: no exige longitud mínima
  de 8, complejidad ni bloqueo de contraseñas comprometidas.
- Endurecerla no es un cambio estructural: exige coordinar el contrato del
  frontend, actualizar `RegisterRequest`, `LoginRequest`, `AdminUserRequest`,
  `InitialData`, pruebas y documentación, y definir una estrategia para
  usuarios existentes con contraseñas fuera del nuevo rango.
- Queda fuera de esta refactorización de DTO para no alterar el contrato HTTP.

## Riesgos residuales

- No hay HTTPS configurado en la aplicación; debe terminar en un proxy o
  balanceador con TLS.
- No hay métricas/Actuator ni auditoría de login o pedidos.
- No hay paginación por decisión de contrato.
- dependency-check depende de la clave NVD en CI.
- El rate limit es local a la instancia.
- No hay token CSRF; la protección depende de `SameSite`, `Origin`/`Referer` y
  `Sec-Fetch-Site`. Los clientes que no envíen ninguno de esos encabezados no
  podrán usar `refresh` ni `logout`.
- La política de contraseñas es débil (4 a 10 caracteres); se mantiene por
  compatibilidad con el contrato v2 y queda como deuda técnica.
- Las entidades conservan campos públicos y no usan `@Version`; es convención
  del proyecto y queda como deuda técnica.

## Activación local del perfil estricto

```bash
SPRING_PROFILES_ACTIVE=prod \
DB_USER=gas_app \
DB_PASSWORD='<secreto>' \
JWT_SECRET_BASE64='<base64>' \
COOKIE_SECURE=true \
mvn spring-boot:run
```
