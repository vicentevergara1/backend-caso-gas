# Configuración AWS EC2 — Gas El Volcán EFT

Esta carpeta contiene ejemplos, **no credenciales ni un despliegue automático**.

- El backend principal se ejecuta en el puerto local **8080**, con MariaDB `gas_el_volcan`.
- El segundo proyecto en `despachos/` se ejecuta en el puerto local **8081**, con MariaDB `gas_despachos`.
- Caddy recibe HTTPS en `100.48.150.111.nip.io`; `/dispatch/*` se envía a 8081 y las demás rutas a 8080.
- `backend.env.example` y `dispatch.env.example` son plantillas. No subir archivos reales con claves.
- `01-diagnostico-ec2.sh` solo consulta el estado de servicios y puertos.
- `02-crear-bd-despachos.sql` crea la base de datos adicional, sin borrar la existente.

**Antes de aplicar cambios:** respaldar MariaDB, el JAR anterior, los archivos de entorno y Caddyfile. Comprobar que ambos proyectos superen Maven y que los valores JWT internos coincidan. No instalar Docker/MySQL encima del MariaDB operativo ni reiniciar servicios a ciegas.

Para verificar servicios localmente desde este repositorio:
```bash
mvn -f pom.xml test
mvn -f despachos/pom.xml test
```

Pasar estas pruebas confirma compilación y tests de cada servicio; **no garantiza** la comunicación real en EC2, los permisos de base de datos ni el funcionamiento de las sesiones.
