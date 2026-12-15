# Integraciones, ejecución y operación

## Requisitos

- Java 21;
- Maven, preferiblemente usando `backend/mvnw.cmd`;
- Docker Desktop o Docker Engine;
- PostgreSQL 17;
- Redis 7;
- Kafka compatible;
- SMTP o MailHog;
- opcional: cuenta Cloudinary.

## Infraestructura Docker

`docker-compose.yml` define:

| Servicio | Puerto local predeterminado | Uso |
|---|---|---|
| PostgreSQL | `5432` o `POSTGRES_PORT` | Base de datos |
| pgAdmin | `5050` o `PGADMIN_PORT` | Administración PostgreSQL |
| Redis | `6379` o `REDIS_PORT` | Caché/Sesiones |
| Kafka | `9092` o `KAFKA_PORT` | Eventos |
| MailHog | `1025` SMTP y `8025` UI | Correos locales |

El perfil local de Spring usa PostgreSQL en `localhost:${POSTGRES_PORT:5433}`, por lo que debe coincidir el puerto definido en el entorno.

## Variables principales

No debe escribir secretos reales en el repositorio. Manténgalos en el `.env` o en variables del entorno de despliegue.

### Base de datos

| Variable | Uso |
|---|---|
| `POSTGRES_PORT` | Puerto publicado y nombre usado por la configuración local |
| `POSTGRES_USER` | Usuario de PostgreSQL |
| `POSTGRES_PASSWORD` | Contraseña de PostgreSQL |
| `POSTGRES_DB` | Base de datos |
| `PGADMIN_EMAIL` | Usuario inicial de pgAdmin |
| `PGADMIN_PASSWORD` | Contraseña inicial de pgAdmin |

### Seguridad

| Variable | Uso |
|---|---|
| `JWT_SECRET` | Clave Base64 HMAC de al menos 32 bytes |
| `JWT_ACCESS_TOKEN_MS` | Vigencia del access token |
| `JWT_REFRESH_IDLE_MS` | Tiempo máximo de inactividad del refresh token |
| `JWT_REFRESH_ABSOLUTE_MS` | Vigencia absoluta del refresh token |
| `AUTH_REFRESH_COOKIE_SECURE` | Activa cookie segura |
| `AUTH_REFRESH_COOKIE_SAME_SITE` | SameSite de la cookie |

### Bloqueo de login

| Variable | Uso |
|---|---|
| `LOGIN_MAX_INTENTOS` | Fallos antes del bloqueo |
| `LOGIN_VENTANA_MINUTOS` | Ventana de conteo |

### Aplicación

| Variable | Uso |
|---|---|
| `SERVER_PORT` | Puerto HTTP; predeterminado `8081` |
| `APP_FRONTEND_URL` | URL base del frontend |
| `SPRINGDOC_ENABLED` | Habilita Swagger/OpenAPI |
| `MAX_TICKETS_POR_TECNICO` | Límite de carga técnica; `0` sin límite |

### RR. HH.

| Variable | Uso |
|---|---|
| `KAFKA_BOOTSTRAP_SERVERS` | Broker Kafka compartido; predeterminado local `localhost:9092` |
| `RRHH_KAFKA_TOPIC` | Tópico de empleados; `rrhh.empleados.v1` por defecto |
| `RRHH_KAFKA_REQUEST_TOPIC` | Tópico de solicitudes de snapshot; `rrhh.empleados.snapshot-request.v1` por defecto |
| `RRHH_KAFKA_GROUP_ID` | Grupo de Tickets; mantener estable para conservar offsets |
| `RRHH_SYNC_INTERVAL_MS` | Intervalo de comprobación para solicitar un snapshot completo cuando avanza la versión; `300000` ms (5 minutos) por defecto |
| `RRHH_SYNC_ARCHIVE_DIR` | Directorio persistente de JSON; predeterminado `data/rrhh-sync` bajo el directorio de ejecución |
| `RRHH_SYNC_ARCHIVE_RETENTION_DAYS` | Retención de manifiestos, bitácoras y archivos; predeterminado 90 días |
| `RRHH_SYNC_ARCHIVE_RETENTION_CRON` | Hora diaria de limpieza; predeterminado `0 30 3 * * *` |
| `RRHH_PROVISIONAMIENTO_INTERVAL_MS` | Intervalo interno de aprovisionamiento |

Los archivos de sincronización contienen datos personales. En ejecución local, restringir permisos del directorio. En despliegues containerizados, configurar `RRHH_SYNC_ARCHIVE_DIR` sobre un volumen persistente con acceso limitado; la descarga por API requiere rol Administrador o Superadmin.

### Adjuntos

| Variable | Uso |
|---|---|
| `ALMACENAMIENTO_PROVEEDOR` | `local` o `cloudinary` |
| `ALMACENAMIENTO_LOCAL_RUTA` | Directorio local |
| `ADJUNTOS_RETENCION_MESES` | Retención; `0` conserva |
| `CLOUDINARY_CARPETA` | Carpeta Cloudinary |
| `CLOUDINARY_CLOUD_NAME` | Cloud name |
| `CLOUDINARY_API_KEY` | API key |
| `CLOUDINARY_API_SECRET` | API secret |

### SMTP

| Variable | Uso |
|---|---|
| `MAIL_HOST` | Servidor SMTP |
| `MAIL_PORT` | Puerto SMTP |
| `MAIL_USERNAME` | Usuario SMTP |
| `MAIL_PASSWORD` | Contraseña SMTP |
| `MAIL_SMTP_AUTH` | Habilita autenticación |
| `MAIL_SMTP_STARTTLS` | Habilita STARTTLS |
| `MAIL_FROM` | Remitente |

## Ejecución local

Iniciar dependencias:

```powershell
docker compose up -d
```

Ejecutar:

```powershell
cd backend
.\run-local.ps1
```

El script carga el `.env` de la raíz y requiere secretos críticos.

Compilación directa:

```powershell
cd backend
.\mvnw.cmd clean package
```

Ejecutar sin script:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

## Migraciones

Flyway ejecuta las migraciones al iniciar.

- Ubicación: `backend/src/main/resources/db/migration`;
- modo JPA: `validate`;
- baseline habilitado;
- no crear ni modificar tablas manualmente si una migración puede representar el cambio.

Cambiar el esquema requiere una nueva versión `V<number>__descripcion.sql`. No modificar migraciones ya aplicadas en un entorno compartido.

## Pruebas

Ejecutar todas las pruebas:

```powershell
cd backend
.\mvnw.cmd test
```

Cobertura actual visible en el repositorio:

- carga de contexto;
- consumo del snapshot Kafka y cambios incrementales de RR. HH.;
- creación y evolución de tickets;
- aprovisionamiento masivo;
- gestión de cuentas.

Agregar pruebas cuando se cambie:

- una transición de estado;
- una regla de SLA;
- la jerarquía de roles;
- el contrato RR. HH.;
- el refresco/rotación de sesiones;
- el comportamiento de adjuntos.

## Almacenamiento local

Con `almacenamiento.proveedor=local`, las rutas se generan bajo `ALMACENAMIENTO_LOCAL_RUTA`, predeterminada `./uploads`.

En la base solo se conserva:

- nombre lógico;
- publicId/ruta;
- URL;
- MIME;
- tamaño;
- usuario;
- fecha.

No se guarda el contenido binario en PostgreSQL.

## Almacenamiento Cloudinary

Con `cloudinary`, cada archivo se identifica con un `publicId` y se elimina mediante ese identificador.

Los nombres exportados por el sistema deben estar protegidos frente a caracteres no válidos o rutas adversarias. La implementación usa validación de archivos antes del almacenamiento.

## Kafka y correo

El productor publica eventos sin esperar una confirmación de entrega del correo.

Tópicos:

- `rrhh.empleados.v1` (una partición, broker compartido con RR. HH.);
- `ticket.creado`;
- `ticket.estado_cambiado`;
- `ticket.escalado`;
- `ticket.respuesta_area`;
- `ticket.reabierto`.

Las notificaciones de tickets usan el grupo `tickets-group`; la réplica de RR. HH. usa `tickets-rrhh-sync`.

MailHog permite inspeccionar correos locales sin entregar a destinatarios reales.

## Diagnóstico básico

### PostgreSQL no disponible

Verificar contenedores y puerto:

```powershell
docker compose ps
docker compose logs postgres
```

### Redis no disponible

```powershell
docker compose logs redis
docker compose exec redis redis-cli ping
```

### Kafka no disponible

Revisar `spring.kafka.bootstrap-servers` y los logs del contenedor Kafka.

### El backend arranca pero rechaza JWT

Comprobar `JWT_SECRET`:

- debe existir;
- debe contener Base64 válido;
- debe representar al menos 256 bits.

### Swagger no aparece

Comprobar que el perfil activo sea `local` o que `SPRINGDOC_ENABLED=true`.

### La API devuelve 401 o 403

Comprobar:

- header `Authorization: Bearer ...`;
- vigencia del access token;
- estado activo y activado de la cuenta;
- rol actual en base de datos;
- contraseña temporal pendiente;
- restricciones de `@PreAuthorize`.
