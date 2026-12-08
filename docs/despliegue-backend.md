# Runbook de despliegue del backend — Gas El Volcán

- **Estado:** runbook operativo para la entrega EFT.
- **Fecha:** 2026-12-08.
- **Rama:** `main`.
- **Alcance:** backend Spring Boot en un servidor Fedora, MySQL 8.4 en Docker,
  Tailscale Funnel y frontend estático en GitHub Pages.

> Este documento se versiona en `docs/` y **no** debe agregarse a `.gitignore`.
> No contiene secretos: las contraseñas viven en `/etc/gas-el-volcan/*.env`
> con permisos `0600`, fuera del repositorio.

---

## 1. Arquitectura y decisiones

```text
GitHub Pages
https://vicentevergara1.github.io/CASO-GAS/
        │  HTTPS + CORS + cookie de refresh
        ▼
Tailscale Funnel
https://<host>.<tailnet>.ts.net
        │  HTTPS terminado por Tailscale
        ▼
Servidor Fedora
  Spring Boot 127.0.0.1:8080
        │  JDBC 127.0.0.1:3306
        ▼
  MySQL 8.4.10 en Docker
  volumen gas_mysql_data
```

Decisiones cerradas:

- MySQL **8.4.10 en Docker**, no instalación nativa.
- Contenedor con volumen persistente y `restart: unless-stopped`.
- MySQL escucha solo en `127.0.0.1:3306`; no se publica a Internet.
- La base `gas_el_volcan` se crea vacía con la variable `MYSQL_DATABASE` del
  contenedor. Flyway aplica `V1`, `V2` y `V3`.
- Backend como servicio systemd, escuchando solo en `127.0.0.1:8080`.
- Tailscale Funnel publica únicamente el puerto 8080.
- Frontend en GitHub Pages, usuario `vicentevergara1`, base `/CASO-GAS/`.
- CORS: `FRONTEND_ORIGIN=https://vicentevergara1.github.io` (sin barra final y
  sin la ruta `/CASO-GAS/`).
- Cookies cross-site: `COOKIE_SECURE=true` y `COOKIE_SAME_SITE=None`.
- **Fuera de alcance por ahora:** apagar/encender el servidor desde el celular
  o el PC. El servidor debe permanecer encendido y con conexión estable durante
  la demo.

---

## 2. Prerrequisitos

En el servidor Fedora:

- Fedora actualizado y con conexión a Internet.
- Docker Engine y plugin `docker compose` 2.17+ (por `up --wait`).
- Java 17 o superior (`java -version`).
- Maven 3.9+ para construir el JAR.
- Tailscale instalado, conectado y con Funnel habilitado para el nodo.
- Usuario con `sudo`.
- Reloj sincronizado (`timedatectl`), porque JWT y TLS dependen de la hora.
- Suspensión automática y ahorro de energía desactivados.

Comandos de comprobación:

```bash
docker --version
docker compose version
java -version
mvn -version
tailscale status
timedatectl
```

---

## 3. Estructura de archivos

```text
/opt/gas-el-volcan/
├── app/
│   └── gas-el-volcan-api-1.0.0.jar
└── deploy/
    └── mysql-compose.yml

/etc/gas-el-volcan/
├── backend.env          # 0600, secretos del backend
└── mysql.env            # 0600, secretos de MySQL

/var/backups/gas-el-volcan/
```

Crear usuario y directorios:

```bash
sudo useradd --system --home /opt/gas-el-volcan \
  --shell /usr/sbin/nologin gaselvolcan || true
sudo install -d -o gaselvolcan -g gaselvolcan -m 0755 /opt/gas-el-volcan
sudo install -d -o gaselvolcan -g gaselvolcan -m 0755 /opt/gas-el-volcan/app
sudo install -d -o root -g root -m 0750 /opt/gas-el-volcan/deploy
sudo install -d -o root -g root -m 0750 /etc/gas-el-volcan
sudo install -d -o root -g root -m 0700 /var/backups/gas-el-volcan
```

---

## 4. Crear MySQL en Docker

El compose está versionado en `deploy/mysql-compose.yml`. En el servidor:

```bash
sudo install -o root -g root -m 0640 \
  deploy/mysql-compose.yml \
  /opt/gas-el-volcan/deploy/mysql-compose.yml
```

Contenido de referencia (idéntico al archivo versionado):

```yaml
services:
  mysql:
    image: mysql:8.4.10
    container_name: gas-el-volcan-mysql
    restart: unless-stopped
    environment:
      MYSQL_DATABASE: gas_el_volcan
      MYSQL_USER: gas_app
      MYSQL_PASSWORD: ${MYSQL_PASSWORD:?define MYSQL_PASSWORD}
      MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PASSWORD:?define MYSQL_ROOT_PASSWORD}
      TZ: America/Santiago
    ports:
      - "127.0.0.1:3306:3306"
    volumes:
      - gas_mysql_data:/var/lib/mysql
    healthcheck:
      test: ["CMD-SHELL", "mysqladmin ping -h 127.0.0.1 -uroot -p$$MYSQL_ROOT_PASSWORD --silent"]
      interval: 10s
      timeout: 5s
      retries: 12
      start_period: 40s

volumes:
  gas_mysql_data:
```

Crear `/etc/gas-el-volcan/mysql.env` con `sudoedit`, usando
`deploy/mysql.env.example` como plantilla:

```bash
sudo install -d -o root -g root -m 0750 /etc/gas-el-volcan
sudoedit /etc/gas-el-volcan/mysql.env
```

```dotenv
MYSQL_PASSWORD=<contraseña-larga-y-aleatoria>
MYSQL_ROOT_PASSWORD=<otra-contraseña-larga-y-aleatoria>
```

```bash
sudo chown root:root /etc/gas-el-volcan/mysql.env
sudo chmod 0600 /etc/gas-el-volcan/mysql.env
```

Validar y levantar el contenedor:

```bash
sudo docker compose \
  --env-file /etc/gas-el-volcan/mysql.env \
  -f /opt/gas-el-volcan/deploy/mysql-compose.yml \
  config --quiet

sudo docker compose \
  --env-file /etc/gas-el-volcan/mysql.env \
  -f /opt/gas-el-volcan/deploy/mysql-compose.yml \
  up -d --wait

sudo docker compose \
  --env-file /etc/gas-el-volcan/mysql.env \
  -f /opt/gas-el-volcan/deploy/mysql-compose.yml \
  ps
```

Verificar que solo escucha en loopback:

```bash
ss -ltnp | grep 3306
# debe mostrar 127.0.0.1:3306, no 0.0.0.0:3306
```

La base `gas_el_volcan` queda creada vacía. **No** se ejecuta ningún script
`sql/`; fue eliminado. Flyway creará las tablas al arrancar el backend.

> Reset destructivo solo para una demo nueva:
>
> ```bash
> sudo docker compose \
>   --env-file /etc/gas-el-volcan/mysql.env \
>   -f /opt/gas-el-volcan/deploy/mysql-compose.yml \
>   down -v
> ```
>
> `-v` borra el volumen y todos los datos. Para detener el contenedor sin
> borrar la base, ejecuta el mismo comando sin `-v`. No usar `-v` en la base de
> entrega sin respaldo.

---

## 5. Construir e instalar el backend

En el repositorio:

```bash
mvn -B clean verify
```

Verificar que el JAR exista:

```bash
ls -lh target/gas-el-volcan-api-1.0.0.jar
```

Copiarlo e instalar permisos:

```bash
sudo install -o gaselvolcan -g gaselvolcan -m 0644 \
  target/gas-el-volcan-api-1.0.0.jar \
  /opt/gas-el-volcan/app/gas-el-volcan-api-1.0.0.jar
```

### 5.1 Variables del backend

Crear `/etc/gas-el-volcan/backend.env` con `sudoedit`:

```dotenv
SPRING_PROFILES_ACTIVE=prod
PORT=8080
SERVER_ADDRESS=127.0.0.1

DB_URL="jdbc:mysql://127.0.0.1:3306/gas_el_volcan?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
DB_USER=gas_app
DB_PASSWORD=<mismo-MYSQL_PASSWORD>
DB_DDL_AUTO=validate

JWT_SECRET_BASE64=<32-bytes-aleatorios-en-Base64>
FRONTEND_ORIGIN=https://vicentevergara1.github.io
COOKIE_SECURE=true
COOKIE_SAME_SITE=None

CONTACT_RATE_LIMIT_MAX=5
CONTACT_RATE_LIMIT_WINDOW=PT15M
REGISTER_RATE_LIMIT_MAX=5
REGISTER_RATE_LIMIT_WINDOW=PT1H

ADMIN_EMAIL=<correo-admin>
ADMIN_PASSWORD=<contraseña-admin-4-a-10>
SELLER_EMAIL=<correo-vendedor>
SELLER_PASSWORD=<contraseña-vendedor-4-a-10>
```

Notas críticas:

- `DB_URL` debe ir **entre comillas** porque contiene `&`. Sin comillas, el
  arranque puede partir la variable y terminar usando la base equivocada.
- `ADMIN_PASSWORD` debe medir entre 4 y 10 caracteres. Si mide 11 o más,
  `InitialData` no crea el admin y solo deja un aviso en el log.
- El admin sembrado usa el RUN fijo `11111111`. Si ya está ocupado, no se crea.
- Si ya existe un admin, el seed no lo reemplaza.
- `JWT_SECRET_BASE64` debe ser distinto de cualquier otro servicio y de al menos
  32 bytes aleatorios.
- Los límites de registro y contacto son por IP y viven en memoria. Varios
  dispositivos detrás de una misma red pública comparten cupo; ajusta
  `REGISTER_RATE_LIMIT_MAX` o `CONTACT_RATE_LIMIT_MAX` si la demo lo necesita.
- No copiar estas variables al repositorio ni a la documentación.

Ajustar permisos:

```bash
sudo chown root:root /etc/gas-el-volcan/backend.env
sudo chmod 0600 /etc/gas-el-volcan/backend.env
```

### 5.2 Servicio systemd

Crear `/etc/systemd/system/gas-el-volcan-api.service`:

```ini
[Unit]
Description=Gas El Volcan API
After=network-online.target docker.service
Wants=network-online.target
Requires=docker.service

[Service]
Type=simple
User=gaselvolcan
Group=gaselvolcan
WorkingDirectory=/opt/gas-el-volcan
EnvironmentFile=/etc/gas-el-volcan/backend.env
ExecStartPre=+/usr/bin/docker compose --env-file /etc/gas-el-volcan/mysql.env -f /opt/gas-el-volcan/deploy/mysql-compose.yml up -d --wait
ExecStart=/usr/bin/java -jar /opt/gas-el-volcan/app/gas-el-volcan-api-1.0.0.jar
Restart=on-failure
RestartSec=10
SuccessExitStatus=143
TimeoutStopSec=30
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=full
ProtectHome=true

[Install]
WantedBy=multi-user.target
```

Activar:

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now gas-el-volcan-api
sudo systemctl status gas-el-volcan-api --no-pager
```

Logs:

```bash
sudo journalctl -u gas-el-volcan-api -f
sudo docker compose --env-file /etc/gas-el-volcan/mysql.env \
  -f /opt/gas-el-volcan/deploy/mysql-compose.yml logs -f mysql
```

---

## 6. Tailscale Funnel

Comprobar el nodo y el nombre público:

```bash
tailscale status
tailscale funnel status
```

Habilitar Funnel hacia el backend local:

```bash
sudo tailscale funnel --bg 8080
tailscale funnel status
```

La URL tendrá la forma `https://<host>.<tailnet>.ts.net`. Esa URL es la que
se usará como `VITE_API_URL` del frontend. No usar `http://`, no agregar
`/api/v1` y no agregar barra final.

Si Funnel requiere otro puerto HTTPS:

```bash
sudo tailscale funnel --bg --https=8443 8080
```

Comprobación desde otra red (datos móviles o PC):

```bash
curl -i https://<host>.<tailnet>.ts.net/api/v1/products
```

Debe responder `200` y no debe exponer MySQL ni SSH.

---

## 7. Frontend en GitHub Pages

Repositorio frontend: `CASO-GAS`  
Usuario/organización: `vicentevergara1`  
URL esperada: `https://vicentevergara1.github.io/CASO-GAS/`

Variables de build:

```dotenv
VITE_API_MODE=real
VITE_API_URL=https://<host>.<tailnet>.ts.net
```

Pasos:

```bash
npm ci
npm run test:evaluacion
npm run build
```

Antes de publicar, confirmar que el build no quedó en modo mock y que la base
path es `/CASO-GAS/`.

Publicar `dist/` con el workflow de GitHub Pages del repositorio. El build debe
incluir `404.html` para las rutas profundas del router.

En GitHub Pages, el origen real es `https://vicentevergara1.github.io`, no
`https://vicentevergara1.github.io/CASO-GAS/`. Por eso:

```dotenv
FRONTEND_ORIGIN=https://vicentevergara1.github.io
```

---

## 8. Verificación end-to-end

### 8.1 API local

```bash
curl -i http://127.0.0.1:8080/api/v1/products
curl -i https://<host>.<tailnet>.ts.net/api/v1/products
```

### 8.2 CORS

```bash
curl -i -H "Origin: https://vicentevergara1.github.io" \
  https://<host>.<tailnet>.ts.net/api/v1/products
```

Debe aparecer `Access-Control-Allow-Origin` con el origen exacto y
`Access-Control-Allow-Credentials: true`.

### 8.3 Base de datos y Flyway

```bash
sudo docker exec -it gas-el-volcan-mysql \
  mysql -ugas_app -p gas_el_volcan \
  -e "SELECT installed_rank, version, description, success FROM flyway_schema_history ORDER BY installed_rank;"
```

Deben aparecer `V1`, `V2` y `V3` con `success = 1`. La validación de Hibernate
debe haber arrancado con `ddl-auto=validate`.

### 8.4 Flujo funcional

1. Abrir `https://vicentevergara1.github.io/CASO-GAS/`.
2. Login admin con las credenciales de entorno.
3. Abrir `/admin/productos` y verificar el catálogo.
4. Registrar un cliente desde la UI. El RUN es opcional; solo nombre, email y
   contraseña son obligatorios.
5. Agregar un producto, abrir el carrito, completar checkout y confirmar el
   pedido.
6. Verificar `/orders/mine` y el listado admin por API.
7. Recargar la página y confirmar que la sesión se mantiene.
8. Repetir desde el celular con datos móviles.

La UI de usuarios admin es solo lectura y la de pedidos es un placeholder; para
validar esos endpoints, usar la API con un token de admin.

---

## 9. Respaldo y restauración

Crear respaldo:

```bash
sudo docker exec gas-el-volcan-mysql sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --routines --triggers gas_el_volcan' | gzip | sudo tee /var/backups/gas-el-volcan/gas_el_volcan-$(date +%F-%H%M).sql.gz >/dev/null
sudo chmod 0600 /var/backups/gas-el-volcan/*.sql.gz
```

Probar la restauración en una base separada, nunca directamente sobre la base
de la demo:

```bash
sudo docker exec gas-el-volcan-mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "CREATE DATABASE gas_el_volcan_restore"'
gunzip -c /var/backups/gas-el-volcan/<archivo>.sql.gz | \
  sudo docker exec -i gas-el-volcan-mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" gas_el_volcan_restore'
```

---

## 10. Reinicio del servidor

```bash
sudo systemctl enable docker
sudo systemctl enable gas-el-volcan-api
sudo reboot
```

Después del reinicio:

```bash
sudo systemctl status gas-el-volcan-api --no-pager
sudo docker compose --env-file /etc/gas-el-volcan/mysql.env \
  -f /opt/gas-el-volcan/deploy/mysql-compose.yml ps
curl -fsS http://127.0.0.1:8080/api/v1/products >/dev/null && echo API_OK
curl -fsS https://<host>.<tailnet>.ts.net/api/v1/products >/dev/null && echo FUNNEL_OK
```

El contenedor debe volver por `restart: unless-stopped`; el backend por
`systemctl enable`.

---

## 11. Rollback

1. Guardar el JAR anterior antes de reemplazarlo.
2. Hacer respaldo de la base antes de aplicar cambios.
3. Si el nuevo JAR falla: `sudo systemctl stop gas-el-volcan-api`, restaurar el
   JAR anterior y `sudo systemctl start gas-el-volcan-api`.
4. Si falla una migración: no editar `V1`/`V2`/`V3`; restaurar el respaldo y
   preparar una migración nueva.
5. Si Funnel falla: revisar `tailscale funnel status` y la ACL de Tailscale.

---

## 12. Problemas conocidos y diagnóstico

| Síntoma | Revisar |
| --- | --- |
| `Schema-validation: wrong column type` | La base no fue creada limpia por Flyway; revisar `flyway_schema_history` y usar la base de la demo |
| `Communications link failure` | Contenedor MySQL detenido o puerto incorrecto |
| `Access denied for user 'gas_app'` | `DB_PASSWORD` no coincide con `MYSQL_PASSWORD` |
| `ADMIN_EMAIL` configurado pero no hay admin | Contraseña fuera de 4–10 o RUN `11111111` ocupado; revisar log |
| `403 Origen no permitido` | `FRONTEND_ORIGIN` con path/barra o distinto del origen real |
| Login funciona y luego pierde sesión | `COOKIE_SECURE`/`COOKIE_SAME_SITE`; probar en Chrome y revisar cookies de terceros |
| `502`/`503` desde Funnel | Backend no escucha en 8080 o Funnel apunta a otro puerto |
| MySQL visible en `0.0.0.0` | Corregir el mapeo a `127.0.0.1:3306:3306` |
| Flyway checksum mismatch | Se editó una migración aplicada; restaurar y crear una nueva |

Comandos útiles:

```bash
sudo systemctl status gas-el-volcan-api --no-pager
sudo journalctl -u gas-el-volcan-api -n 100 --no-pager
sudo docker compose --env-file /etc/gas-el-volcan/mysql.env \
  -f /opt/gas-el-volcan/deploy/mysql-compose.yml ps
sudo docker logs --tail 100 gas-el-volcan-mysql
ss -ltnp | grep -E ':(3306|8080)'
tailscale funnel status
```

---

## 13. Checklist de entrega

- [ ] MySQL Docker arriba con volumen persistente.
- [ ] MySQL escucha solo en `127.0.0.1:3306`.
- [ ] Flyway aplicó `V1`, `V2` y `V3` sobre base limpia.
- [ ] Backend systemd activo y habilitado.
- [ ] `SERVER_ADDRESS=127.0.0.1`.
- [ ] `FRONTEND_ORIGIN` exacto y sin path.
- [ ] Cookies `Secure` y `SameSite=None` probadas desde GitHub Pages.
- [ ] Funnel responde por HTTPS.
- [ ] Frontend construido con `VITE_API_MODE=real`.
- [ ] Registro sin RUN, login, carrito, checkout y pedido probados.
- [ ] Sesión sobrevive a recarga.
- [ ] Respaldo de base creado y restauración probada en base separada.
- [ ] Reinicio del servidor probado.
- [ ] Sin secretos en el repositorio.
- [ ] Apagado/encendido remoto por celular/PC **fuera de alcance** por ahora.
