# Despliegue EFT en AWS EC2

El backend principal escucha en `127.0.0.1:8080`, despachos en `127.0.0.1:8081` y Caddy recibe HTTPS. Los servicios usan esquemas MariaDB separados, `gas_el_volcan` y `gas_despachos`. Caddy elimina el prefijo `/dispatch` al reenviar al segundo servicio. La sincronización de estado usa el backend principal por loopback.

En las rutas de despachos, Caddy fija `X-Forwarded-Prefix` a `/dispatch`. Spring usa ese prefijo y el origen HTTPS de Caddy para generar los enlaces de Swagger. Para la defensa, verifica `/swagger-ui.html` y `/dispatch/swagger-ui.html` en el entorno de ensayo con `APP_PUBLIC_DOCS=true`. El ejemplo de producción mantiene Swagger protegido.

## Diagnóstico y respaldo

1. En la consola EC2 verifica el estado de la instancia, la asociación de la Elastic IP y el acceso SSH o Systems Manager. Conserva la IP y confirma los puertos 80 y 443. Restringe el acceso administrativo al canal autorizado.
2. Ejecuta `bash despliegue/01-diagnostico-ec2.sh` en la instancia. Revisa memoria, disco, estados y puertos. Contrasta cualquier PID de Maven con los procesos de la instancia.
3. Desde una sesión administrativa, crea un directorio privado de respaldo y guarda allí el JAR activo, el Caddyfile, las unidades systemd y los archivos de entorno vigentes. Respalda primero el esquema que existe.

```bash
sudo install -d -m 0700 /var/backups/gas-el-volcan
sudo sh -c 'umask 077; mariadb-dump --single-transaction --routines --events --databases gas_el_volcan > /var/backups/gas-el-volcan/gas_el_volcan-$(date +%F-%H%M%S).sql'
```

Si `gas_despachos` ya existe, aplica el mismo respaldo para ese esquema. Verifica que los respaldos sean legibles y tengan datos antes de seguir.

## Preparación y puesta en servicio

1. Descarga `jar-principal` y `jar-despachos` del workflow exitoso **Backend Spring Boot** para el commit aprobado. Compila en GitHub Actions o en el equipo de trabajo.
2. Crea `gas_despachos` con `02-crear-bd-despachos.sql`. En la sesión administrativa de MariaDB, concede acceso únicamente sobre `gas_despachos.*` a la cuenta elegida para ese servicio. Verifica usuario y host efectivos con la prueba de conexión. Si se necesita crear una cuenta, genera y guarda su contraseña por el canal autorizado.
3. Ajusta `backend.env.example` y `dispatch.env.example` como archivos privados, con permisos 0600 y fuera de Git. Conserva `JWT_SECRET_BASE64` del principal y copia su valor al servicio de despachos. Usa el mismo `DISPATCH_INTERNAL_TOKEN` en ambos. Configura `APP_PUBLIC_CATALOG=false`, `APP_PUBLIC_DOCS=false`, el origen exacto de GitHub Pages y las opciones de cookie de la plantilla.
4. Antes de reemplazar el principal, verifica el JAR nuevo y su configuración en un entorno de ensayo. Si el principal ya está desplegado, comprueba localmente que expone el contrato exacto de la versión de despachos. Para actualizar, usa una ventana de mantenimiento, mantén el JAR y entorno previos disponibles y verifica el arranque.
5. Instala `despachos.jar` con permisos legibles para el usuario del servicio. Ajusta el usuario y las rutas de `gas-el-volcan-despachos.service.example` al sistema y guárdalo en `/etc/systemd/system/gas-el-volcan-despachos.service`.

```bash
sudo systemd-analyze verify /etc/systemd/system/gas-el-volcan-despachos.service
sudo systemctl daemon-reload
sudo systemctl enable --now gas-el-volcan-despachos
sudo systemctl --no-pager status gas-el-volcan-despachos
curl -sS -o /dev/null -w '%{http_code}\n' http://127.0.0.1:8081/api/v1/deliveries
```

6. Incorpora las rutas del ejemplo al Caddyfile vigente y conserva las otras configuraciones activas. Valida y recarga.

```bash
sudo caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile
sudo systemctl reload caddy
bash despliegue/COMPROBAR_DESPUES_DE_DESPLEGAR.sh
```

7. Valida con las cuentas de prueba autorizadas. El cliente registra el pedido y comprueba stock, la operadora asigna un repartidor, el repartidor comparte GPS y confirma pago, y el cliente revisa el mapa y el estado. Recarga para verificar la sesión. Si el despliegue falla, restaura el JAR, unidad, entorno o Caddyfile respaldado según el componente afectado y comprueba el servicio anterior. Conserva los respaldos y revisa la base antes de cualquier restauración de datos.
