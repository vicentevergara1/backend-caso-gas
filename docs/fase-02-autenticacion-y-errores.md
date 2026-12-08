# Fase 2 — Autenticación, roles y errores

Estado: completada. Fecha: 2026-12-05.

## Alcance

- B-01: dominios de correo permitidos y máximo 100 caracteres.
- B-02: contraseña de 4 a 10 caracteres.
- B-05: respuestas JSON uniformes para `401`, `403`, `404`, `405`, `500`.
- B-16: errores de cliente (JSON malformado, path no numérico) devuelven `400`.
- B-17: límites de longitud de nombre y apellidos.
- B-19: `GET /auth/me` con usuario eliminado devuelve `401`.
- B-20: carrera de registro por correo o RUN (cuando se envía) devuelve `409`.
- B-21: límite de intentos fallidos de login.
- B-22: purga y tope de sesiones refresh por usuario.

## Contrato aplicado

- `POST /api/v1/auth/register` recibe `run` (opcional), `firstName`, `lastName`
  (opcional), `email`, `password`, `birthDate` (opcional), `region`, `commune`
  y `address` (opcionales). Devuelve `201` con `AuthResponse`.
- `POST /api/v1/auth/login` recibe `email` y `password`; devuelve `200` con
  `AuthResponse` y cookie `gas_refresh`.
- `GET /api/v1/auth/me` devuelve `UserView` con el perfil completo.
- Correos permitidos: `@duoc.cl`, `@profesor.duoc.cl` y `@gmail.com`.
- Contraseñas: mínimo 4, máximo 10.
- RUN: opcional, 7 a 9 dígitos, sin puntos ni guion. Único cuando se envía.
- `birthDate` no puede ser futura.

## Errores y seguridad

- `ApiErrors` mantiene el contrato `{ "error": "..." }` y traduce
  `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`,
  `NoResourceFoundException` y `HttpRequestMethodNotSupportedException`.
- `SecurityConfig` devuelve JSON en `401`/`403` de Spring Security.
- `OriginCheckFilter` rechaza orígenes no configurados con `403` JSON antes de
  que `CorsFilter` responda texto plano. Si falta `Origin`, valida `Referer`.
- `POST /auth/refresh` y `/auth/logout` exigen un `Origin` o `Referer`
  confiable; sin él responden `403 Origen requerido`. Los métodos inseguros con
  `Sec-Fetch-Site: cross-site` se rechazan.
- Login: 5 intentos fallidos por correo + IP en 15 minutos; el sexto devuelve
  `429`. La IP se resuelve con forwarded headers para no usar la IP del proxy.
  El contador se limpia al autenticar correctamente y se poda para no crecer sin
  límite.
- Registro: 5 intentos por IP cada hora; al superar el límite devuelve `429`.
  `PublicRateLimitFilter` aplica el límite antes de la validación del cuerpo,
  así que los intentos inválidos también cuentan. El límite es en memoria y por
  instancia.
- Refresh: se eliminan sesiones vencidas y se conservan como máximo 10 por
  usuario; al superar el tope se eliminan las más antiguas.
- `GET /auth/me` con un JWT válido de un usuario inexistente devuelve
  `401 { "error": "Usuario no válido" }`.
- Registro: `saveAndFlush` traduce la violación de unicidad a `409`; el
  prechequeo de correo y RUN sigue entregando mensajes específicos.

## Archivos principales

- `src/main/java/cl/duoc/gaselvolcan/dto/auth/RegisterRequest.java`
- `src/main/java/cl/duoc/gaselvolcan/dto/auth/LoginRequest.java`
- `src/main/java/cl/duoc/gaselvolcan/dto/auth/AuthResponse.java`
- `src/main/java/cl/duoc/gaselvolcan/dto/user/UserView.java`
- `src/main/java/cl/duoc/gaselvolcan/dto/common/ErrorResponse.java`
- `src/main/java/cl/duoc/gaselvolcan/controller/AuthController.java`
- `src/main/java/cl/duoc/gaselvolcan/services/AuthenticationService.java`
- `src/main/java/cl/duoc/gaselvolcan/services/LoginRateLimiter.java`
- `src/main/java/cl/duoc/gaselvolcan/services/RequestRateLimiter.java`
- `src/main/java/cl/duoc/gaselvolcan/services/ClientIpResolver.java`
- `src/main/java/cl/duoc/gaselvolcan/config/SecurityConfig.java`
- `src/main/java/cl/duoc/gaselvolcan/config/OriginCheckFilter.java`
- `src/main/java/cl/duoc/gaselvolcan/config/PublicRateLimitFilter.java`
- `src/main/java/cl/duoc/gaselvolcan/exception/ApiErrors.java`
- `src/main/java/cl/duoc/gaselvolcan/repository/RefreshSessionRepository.java`

## Pruebas

- `AuthFlowIntegrationTest`: rotación de refresh, rechazo del token anterior,
  logout, origen no permitido, refresh sin `Origin`, `Referer` válido,
  `Sec-Fetch-Site` cruzado, usuario eliminado, rate limit de login con
  `X-Forwarded-For`, tope de sesiones, duplicados de correo/RUN y perfil sin
  campo `name`.
- `RateLimitIntegrationTest`: límites de registro y contacto por IP, incluidos
  los intentos con datos inválidos.
- `AuthenticationServiceTest`: carrera de registro con
  `DataIntegrityViolationException`.
- `ApiIntegrationTest`: dominios, contraseña, RUN opcional/validación y errores uniformes.
- `ErrorHandlingIntegrationTest`: JSON malformado, path inválido y nombre
  sobredimensionado.

## Evidencia

```text
mvn -B test
Tests run: 71, Failures: 0, Errors: 0, Skipped: 0

mvn -B spotbugs:check
BUILD SUCCESS
```
