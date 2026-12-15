# Contrato Kafka de integración RR. HH. → Tickets (v1)

Estado: la integración de empleados utiliza Kafka. Tickets ya no consulta la API REST de RR. HH.; consume el flujo y conserva una réplica local para sus operaciones.

## Transporte

- Tópico: `rrhh.empleados.v1` (configurable con `RRHH_KAFKA_TOPIC`).
- El tópico debe tener **una partición**: el snapshot y las versiones incrementales requieren orden global.
- Clave: UUID del empleado en eventos de empleado; UUID del snapshot en marcadores.
- El valor es JSON UTF-8 y no depende de clases Java compartidas.
- RR. HH. confirma cada publicación al broker antes de avanzar. Tickets confirma el offset solo después de aplicar el evento en su transacción de base de datos.
- El grupo de consumo predeterminado es `tickets-rrhh-sync`. Mantenerlo estable para conservar offsets.
- Ejecutar un solo publicador de RR. HH. por entorno; la selección de liderazgo entre varias instancias no forma parte de este contrato.
- Las solicitudes manuales usan el tópico `rrhh.empleados.snapshot-request.v1` (configurable con `RRHH_KAFKA_REQUEST_TOPIC`), con una partición.

## Solicitud manual de snapshot

Administradores y Superadmins pueden usar `POST /api/v1/admin/rrhh-sync` en Tickets. El backend conserva la solicitud en su base de datos y la reintenta hasta que Kafka confirme el comando. El cooldown manual de diez minutos se aplica en el backend y persiste entre reinicios; no se aceptan solicitudes manuales duplicadas mientras otra solicitud manual esté pendiente o aplicándose.

En la interfaz de Tickets, la acción está en **Administración → Integración RR. HH. → Sincronizar ahora**. Solicita un snapshot completo; no es necesario solicitarlo para recibir los cambios incrementales, que RR. HH. publica automáticamente por Kafka. El cooldown entre solicitudes manuales es de diez minutos.

Tickets revisa cada cinco minutos por defecto si necesita un snapshot completo y lo solicita por el mismo tópico solo si la versión incremental avanzó desde el último snapshot aplicado (o aún no existe un snapshot completo). Este intervalo se configura con `RRHH_SYNC_INTERVAL_MS`; las solicitudes automáticas no consumen ni reinician el cooldown manual y no se encolan si ya hay una solicitud de snapshot pendiente o enviada. Los cambios individuales siguen propagándose inmediatamente como eventos incrementales. **Sincronizar ahora** siempre fuerza una solicitud manual, aunque la versión no haya cambiado.

El comando tiene la forma:

```json
{
  "schemaVersion": 1,
  "solicitudId": "c01e8a26-6b0a-4473-9bc5-47f0b2123456"
}
```

RR. HH. publica un snapshot normal con `solicitudId` en `SNAPSHOT_INICIO` y `SNAPSHOT_FIN`. Tickets correlaciona el cierre y reporta `COMPLETADA` solo después de aplicar el snapshot en la misma transacción de su estado. Las solicitudes duplicadas se deduplican por UUID en RR. HH.

## Manifiestos, bitácora y archivos

Tickets conserva un manifiesto por snapshot completo con identificadores, versión, estado, fechas, cantidad de empleados, nombre del archivo y checksum SHA-256. Un manifiesto representa la foto del momento en que se aplicó ese snapshot y no cambia con los eventos incrementales posteriores. Para obtener un manifiesto actualizado, se solicita otro snapshot completo desde **Administración → Integración RR. HH. → Sincronizar ahora**.

La bitácora registra solicitudes, inicio/aplicación/error de snapshots y cambios incrementales, sin copiar datos personales a PostgreSQL. La bitácora reciente incluye los `UPSERT` y `DELETE` incrementales; la bitácora de un snapshot solo muestra eventos correlacionados con ese snapshot y su solicitud, por lo que no incluye los cambios incrementales posteriores.

- `GET /api/v1/admin/rrhh-sync/snapshots?limite=5&desde=0`: página de manifiestos recientes (`desde` es el desplazamiento).
- `GET /api/v1/admin/rrhh-sync/bitacora?limite=30&desde=0`: página de eventos recientes, incluidos los cambios incrementales por versión (`desde` es el desplazamiento).
- `GET /api/v1/admin/rrhh-sync/snapshots/{snapshotId}/bitacora`: eventos correlacionados con ese snapshot y solicitud.
- `GET /api/v1/admin/rrhh-sync/snapshots/{snapshotId}/archivo`: descarga protegida del JSON completo aplicado.

El archivo incluye los metadatos de snapshot y los empleados recibidos. Se almacena en `RRHH_SYNC_ARCHIVE_DIR` (por defecto, `data/rrhh-sync` bajo el directorio de ejecución) y se elimina junto con el manifiesto después de 90 días. En ejecución dentro de contenedores, montar esa ruta sobre un volumen persistente con acceso restringido; solo Administradores y Superadmins pueden consultar y descargar los archivos.

## Envoltorio de evento

```json
{
  "schemaVersion": 1,
  "tipo": "UPSERT",
  "snapshotId": null,
  "solicitudId": null,
  "version": 42,
  "idEmpleado": "7d5f8f0e-1111-4222-8333-944455556666",
  "empleado": {
    "id": "7d5f8f0e-1111-4222-8333-944455556666",
    "nombres": "María",
    "apellidos": "Pérez",
    "correoCorporativo": "maria.perez@empresa.org",
    "estadoLaboral": "ACTIVO"
  }
}
```

`empleado` conserva los campos del objeto de integración existente: nombres, apellidos, correo corporativo y personal, tipo y número de documento, cargo, estado laboral, departamento, fecha de ingreso, líder y fecha de modificación. Los campos adicionales se ignoran por compatibilidad hacia adelante.

## Tipos de evento

### Snapshot

Cada inicio del publicador de RR. HH. toma una lectura consistente de los empleados que tienen correo corporativo y publica, en este orden:

1. `SNAPSHOT_INICIO`: `snapshotId` nuevo y `version` que fija el cursor de la lectura.
2. Un `SNAPSHOT_EMPLEADO` por empleado, con el mismo `snapshotId` y `version`.
3. `SNAPSHOT_FIN` con ese mismo identificador y versión.

En un snapshot solicitado por Tickets, manual o automáticamente, `solicitudId` aparece en los marcadores de inicio y fin. Los cambios incrementales llevan `snapshotId` y `solicitudId` nulos.

Tickets guarda los registros en staging y solo aplica el reemplazo al recibir el marcador final. Los empleados sincronizados previamente que no estén en el snapshot se marcan inactivos; no se borran, para preservar las claves foráneas e historial. Los registros locales que nunca fueron sincronizados desde RR. HH. no se alteran.

### Cambios incrementales

Después de publicar el snapshot completo, RR. HH. publica los registros del outbox `integracion.cambio_empleado`:

- `UPSERT`: incluye el empleado vigente.
- `DELETE`: incluye `idEmpleado` y deja `empleado` en `null`.

`version` es global, creciente y consecutiva. Tickets ignora duplicados ya aplicados y no avanza el cursor si detecta un salto; el consumidor reintenta el evento fallido para no perder orden ni datos.

## Reintentos y recuperación

- Los cambios de RR. HH. se escriben en PostgreSQL dentro de la misma transacción del cambio de negocio; Kafka puede estar temporalmente fuera de servicio sin perder el outbox.
- El publicador usa confirmación del broker. Si se reinicia mientras publica un snapshot, genera otro snapshot completo; si se reinicia después, vuelve a publicar un snapshot actual y continúa desde su versión.
- El consumidor aplica cambios y estado de cursor en una única transacción. Si el commit del offset se retrasa, la versión evita aplicar dos veces el mismo evento.
- El snapshot completo también reconstruye una réplica vacía siempre que el grupo nuevo pueda leerlo desde el principio. Si se pierde la base de Tickets pero se conserva el offset del grupo, restablecer `tickets-rrhh-sync` al inicio para reprocesar el tópico.

## Modelo de empleado

| Campo | Descripción |
|---|---|
| `id` | UUID estable y canónico de RR. HH. |
| `nombres`, `apellidos` | Nombre del empleado. |
| `correoCorporativo` | Identificador corporativo; es necesario para incluirlo en el snapshot. |
| `correoPersonal` | Opcional. |
| `tipoDocumento`, `numeroDocumento` | Documento laboral. |
| `cargo` | Puesto; Tickets muestra “No especificado” si está vacío. |
| `estadoLaboral` | `ACTIVO` identifica a un empleado activo (configurable en Tickets). |
| `idDepartamento`, `nombreDepartamento` | Departamento al que pertenece. |
| `fechaIngreso` | Fecha ISO-8601 `YYYY-MM-DD`. |
| `liderId`, `liderCorreo` | Jefe directo, si existe. |
| `fechaModificacion` | Fecha de la última modificación en RR. HH. |

Tickets resuelve búsquedas, jefatura, validación de solicitantes y datos de pantalla desde su réplica local. La sincronización es asíncrona; un cambio reciente puede tardar unos segundos en reflejarse.

## Puesta en marcha local

1. Arrancar primero el Compose de Tickets: crea Kafka y la red Docker externa `kafka-shared`.
2. Arrancar RR. HH. en esa red. El Compose de RR. HH. configura `KAFKA_BOOTSTRAP_SERVERS=kafka:29092`; para ejecutar los backends en el host, configurar `KAFKA_BOOTSTRAP_SERVERS=localhost:9092`.
3. Ambos backends deben usar el mismo broker y el mismo nombre de tópico. En producción, configurar el factor de replicación de acuerdo con el clúster (`RRHH_KAFKA_TOPIC_REPLICATION_FACTOR`).
4. Consultar el estado de sincronización de Tickets en `GET /api/v1/admin/rrhh-sync`.

El listener local de Docker usa `PLAINTEXT` solo para desarrollo. Para producción, usar un broker administrado/protegido con TLS/SASL, ajustar retención y replicación, y proteger la conectividad entre redes. No exponer el listener local públicamente.
