# Arquitectura y estructura del código

## Patrones principales

El backend usa una organización por paquetes de dominio y una separación habitual en capas:

```text
Controller -> Service -> Repository -> JPA / PostgreSQL
     |            |
     |            +-> Proveedores externos, Kafka, Redis y almacenamiento
     |
     +-> DTO, validaciones y seguridad
```

- **Controller**: adapta HTTP, recibe DTO o parámetros y devuelve `ResponseEntity` o DTO.
- **Service**: contiene reglas de negocio, transacciones y coordinación entre repositorios.
- **Repository**: operaciones JPA o consultas SQL; algunas consultas se implementan con `JdbcTemplate`.
- **Model**: entidades JPA.
- **DTO**: contratos de entrada y salida independientes de las entidades.
- **Config**: configuración de seguridad, caché, Jackson, OpenAPI e integración RR. HH.

## Paquetes

### `usuario`

Contiene login, sesiones refresh, cuentas, activación, cambio de contraseña y administración de usuarios.

Puntos principales:

- `AuthController` y `AuthService`: autenticación y sesiones.
- `CuentaController`: cambio de contraseña propio.
- `UsuarioAdminController` y `UsuarioAdminService`: gestión administrativa.
- `ProvisionamientoCuentasService`: creación masiva o automática de cuentas.
- `RefreshSession`: control rotativo de refresh tokens.

### `ticket`

Contiene el dominio central del sistema.

Puntos principales:

- creación y modificación de tickets;
- asignación y supervisión;
- SLA y pausas;
- adjuntos;
- escalamiento a áreas;
- cierre automático;
- revisión y reapertura;
- eventos de Kafka.

Las entidades principales son `Ticket`, `Estado`, `Categoria`, `Prioridad`, `AreaEscalamiento`, `Adjunto` y `HistorialAuditoria`.

### `rrhh`

Mantiene la réplica local de empleados a partir de eventos Kafka de RR. HH.

Puntos principales:

- `RrhhSincronizador`: sincroniza entidades locales;
- `RrhhKafkaSyncService`: consume snapshots y cambios incrementales de Kafka;
- `RrhhSyncStateStore`: mantiene cursor y estado de sincronización;
- `ProvisionamientoCuentasService`: conecta empleados nuevos con cuentas.

### `seguridad`

Contiene registros de accesos, intentos denegados y auditoría administrativa.

Las entidades y repositorios del dominio permiten consultar:

- accesos/login;
- vistas o rutas denegadas;
- gestión de usuarios;
- intentos fallidos usados para el bloqueo temporal.

### `shared`

Contiene infraestructura transversal:

- `SecurityConfig`;
- filtro JWT;
- servicio de creación y lectura de JWT;
- configuración CORS;
- caché;
- serialización JSON;
- OpenAPI.

### `almacenamiento`

Abstrae el almacenamiento de adjuntos mediante `AlmacenamientoArchivos`.

Implementaciones:

- `LocalAlmacenamiento`;
- `CloudinaryAlmacenamiento`.

La configuración activa se selecciona con `almacenamiento.proveedor`.

### `admin`, `metricas`, `reportes` y `notification`

- `admin`: mantenimiento administrativo de categorías, prioridades y áreas.
- `metricas`: consultas agregadas para el dashboard.
- `reportes`: consultas, Excel y PDF.
- `notification`: construcción y envío de correos electrónicos.

## Persistencia

La base de datos usa esquemas separados:

| Esquema | Responsabilidad |
|---|---|
| `permiso` | Roles y permisos |
| `organigrama` | Áreas y departamentos |
| `empleado` | Datos sincronizados de RR. HH. |
| `usuario` | Cuentas y sesiones |
| `ticket` | Estados, tickets, adjuntos y auditoría |

Flyway administra las migraciones desde `backend/src/main/resources/db/migration`. Las entidades usan `ddl-auto: validate`; el DDL no se genera automáticamente.

Las migraciones contienen evolución de tablas y datos, incluidos:

- estados y categorías iniciales;
- adjuntos;
- SLA y pausa;
- auditoría;
- refresh sessions;
- sincronización RR. HH.;
- aprovisionamiento automático de cuentas;
- datos demo locales.

## Modelo de dominio de tickets

Un ticket relaciona:

- solicitante empleado;
- técnico asignado opcional;
- categoría;
- prioridad;
- estado;
- área escalada opcional;
- adjuntos;
- historial de auditoría.

El flujo básico es:

```text
Recibido -> En revisión / Requiere información
         -> Escalado -> respuesta de área -> En revisión
         -> Resuelto -> confirmación/revisión
         -> Cerrado
```

Los estados finales y el significado exacto están definidos en base de datos y no deben quedar codificados solo en el frontend.

## Transacciones

Los servicios críticos usan `@Transactional`, por ejemplo:

- creación de tickets;
- cambios de estado;
- asignación/reasignación;
- activación y gestión de cuentas;
- sincronización y aprovisionamiento.

La transacción evita estados intermedios inconsistentes. Ejemplo: el cierre automático actualiza el ticket e inserta el historial de auditoría en una sola transacción SQL. Si el historial falla, el cierre se revierte.

## Caché

Las métricas se cachean con la clave/área `dashboard`. Cada operación que modifica datos utilizados por el dashboard elimina las entradas correspondientes.

Configuración base en `CacheConfig` y `application.yml`. Redis actúa como infraestructura de caché y almacenamiento relacionado con Spring Session.

## Tareas programadas

| Clase | Frecuencia | Función |
|---|---|---|
| `TicketAutoCloseScheduler` | Cada hora | Cierra tickets Resueltos después de 72 horas |
| `AdjuntosRetencionScheduler` | Configurada con Spring | Elimina adjuntos vencidos según retención |
| `RrhhKafkaSyncService` | Listener Kafka | Actualiza la réplica y cursor de RR. HH. |

## Eventos de Kafka

Topicos conocidos en el backend:

- `ticket.creado`;
- `ticket.estado_cambiado`;
- `ticket.escalado`;
- `ticket.respuesta_area`;
- `ticket.reabierto`.
- `rrhh.empleados.v1` (snapshot y cambios de empleados; una partición para conservar el orden global).

Los eventos de tickets alimentan las notificaciones. El flujo `rrhh.empleados.v1` lo publica RR. HH.; Tickets procesa cada evento en una transacción con su cursor, y usa la réplica local en las solicitudes. El contrato y los pasos de infraestructura están en `docs/contrato-rrhh-v1.md`.
