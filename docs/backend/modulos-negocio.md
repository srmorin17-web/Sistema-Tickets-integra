# Módulos de negocio

## Autenticación y cuenta

### Rutas

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| POST | `/api/v1/auth/login` | Pública | Login con correo y contraseña |
| POST | `/api/v1/auth/refresh` | Pública | Rota y renueva la sesión refresh |
| POST | `/api/v1/auth/logout` | Pública | Revoca la sesión refresh |
| POST | `/api/v1/auth/activar-cuenta` | Pública | Activa una cuenta con token |
| PUT | `/api/v1/cuenta/contrasena` | Autenticada | Cambia la contraseña propia |

El login requiere que la cuenta esté activa y activada y que el empleado tenga estado laboral activo.

## Usuarios y administración

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| GET | `/api/v1/admin/usuarios/provisionamiento` | Administrador/Superadmin | Estado del aprovisionamiento |
| PUT | `/api/v1/admin/usuarios/provisionamiento` | Administrador/Superadmin | Habilita o deshabilita aprovisionamiento automático |
| POST | `/api/v1/admin/usuarios/provisionamiento/masivo` | Administrador/Superadmin | Encola empleados elegibles |
| GET | `/api/v1/admin/usuarios?q=...` | Administrador/Superadmin | Lista o busca cuentas |
| GET | `/api/v1/admin/roles` | Administrador/Superadmin | Lista roles disponibles |
| POST | `/api/v1/admin/usuarios` | Administrador/Superadmin | Crea una cuenta |
| POST | `/api/v1/admin/usuarios/{id}/reenviar-activacion` | Administrador/Superadmin | Reenvía activación |
| PUT | `/api/v1/admin/usuarios/{id}` | Administrador/Superadmin | Cambia rol o activo |
| POST | `/api/v1/admin/usuarios/{id}/restablecer-contrasena` | Administrador/Superadmin | Crea contraseña temporal |

`UsuarioAdminService` aplica las reglas de jerarquía entre administradores y superadministradores. El código evita que un administrador modifique cuentas fuera de su alcance.

## Catálogos

### Consulta pública autenticada

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| GET | `/api/v1/catalogos` | Cualquier usuario autenticado | Estados, prioridades y categorías |

### Administración

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| GET | `/api/v1/admin/catalogos` | Administrador/Superadmin | Todos los catálogos administrativos |
| POST | `/api/v1/admin/categorias` | Administrador/Superadmin | Crea categoría |
| PUT | `/api/v1/admin/categorias/{id}` | Administrador/Superadmin | Actualiza categoría |
| PUT | `/api/v1/admin/prioridades/{id}` | Administrador/Superadmin | Actualiza prioridad y SLA |
| POST | `/api/v1/admin/areas-escalamiento` | Administrador/Superadmin | Crea área de escalamiento |
| PUT | `/api/v1/admin/areas-escalamiento/{id}` | Administrador/Superadmin | Actualiza área |

Cada categoría puede tener una prioridad predeterminada. La prioridad predeterminada determina el SLA al crear el ticket y se guarda como snapshot en el ticket.

## Creación y consulta de tickets

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| POST | `/api/v1/tickets` | Autenticada | Crea un ticket |
| GET | `/api/v1/tickets/mis-tickets` | Autenticada | Lista tickets del solicitante |
| GET | `/api/v1/tickets/administracion` | Administrador/Superadmin | Lista todos los tickets |
| GET | `/api/v1/tickets/{id}` | Solicitante o personal TI según reglas | Obtiene detalle e historial |
| GET | `/api/v1/tickets/bandeja` | Técnico/Supervisor/Administrador/Superadmin | Bandeja técnica |

Al crear un ticket:

1. el correo autenticado se sincroniza y valida contra RR. HH.;
2. se rechazan empleados inactivos;
3. se impide tener otro ticket activo;
4. se valida la categoría activa;
5. se obtiene la prioridad predeterminada;
6. se asigna un técnico según la carga disponible;
7. se calcula la fecha de vencimiento laboral;
8. se guarda el snapshot de SLA;
9. se publica `ticket.creado`.

El código genera `TKT-yyyyMMdd-xxx` y no permite que el solicitante elija la prioridad.

## Estados y revisión

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| PUT | `/api/v1/tickets/{id}/estado` | Personal técnico autorizado | Cambia el estado |
| POST | `/api/v1/tickets/{id}/informacion` | Autenticada según servicio | Responde una solicitud de información |
| POST | `/api/v1/tickets/{id}/confirmar-cierre` | Solicitante | Confirma solución y cierra |
| POST | `/api/v1/tickets/{id}/revision` | Solicitante | Deja comentario de revisión |
| POST | `/api/v1/tickets/{id}/reabrir` | Solicitante | Solicita reapertura |

Cambiar a `Resuelto`, `Cancelado` o `Requiere información` exige comentario.

Al entrar en `Requiere información`, el ticket se pausa y registra el inicio de pausa. Al salir de estados pausados se suman únicamente los minutos laborales transcurridos a la fecha de vencimiento.

Cada cambio:

- actualiza el estado;
- genera un registro JSONB en el historial;
- conserva estado anterior y nuevo;
- registra IP y usuario cuando corresponde;
- invalida las métricas en caché.

Los tickets `Resueltos` se cierran automáticamente después de 72 horas sin respuesta del solicitante.

## Escalamiento y áreas

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| POST | `/api/v1/tickets/{id}/escalar` | Técnico/Supervisor/Administrador/Superadmin | Escala a un área |
| GET | `/api/v1/areas/mis-areas` | Usuario autenticado representante | Áreas representadas |
| GET | `/api/v1/tickets/mi-area` | Usuario autenticado representante | Tickets escalados al área |
| POST | `/api/v1/tickets/{id}/respuesta-area` | Representante del área | Devuelve respuesta al técnico |

El escalamiento requiere área y motivo. El representante no se determina solo por rol: `EscalamientoAreaService` verifica el contacto responsable en el área.

La respuesta del área:

1. registra comentario;
2. cambia el estado según la regla de servicio;
3. devuelve el ticket al técnico;
4. publica `ticket.respuesta_area`.

## Asignación y supervisión

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| GET | `/api/v1/tecnicos` | Supervisor/Administrador/Superadmin | Lista técnicos disponibles |
| GET | `/api/v1/tickets/supervision` | Supervisor/Administrador/Superadmin | Lista tickets activos |
| PUT | `/api/v1/tickets/{id}/asignacion` | Supervisor/Administrador/Superadmin | Reasigna técnico |

La asignación inicial usa `AsignacionService.elegirTecnico()`.

La configuración `tickets.asignacion.max-por-tecnico` limita la carga activa. El valor `0` indica sin límite.

La supervisión ordena los tickets por tiempo restante de SLA.

## Adjuntos

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| GET | `/api/v1/tickets/{id}/adjuntos` | Solicitante/TI/representante autorizado | Lista adjuntos |
| POST | `/api/v1/tickets/{id}/adjuntos` | Solicitante/TI/representante autorizado | Sube adjunto |
| GET | `/api/v1/adjuntos/{id}/descarga` | Solicitante/TI/representante autorizado | Descarga adjunto |
| DELETE | `/api/v1/adjuntos/{id}` | Según reglas del servicio | Elimina adjunto |

Las reglas reales están en `AdjuntoService`, no solo en las anotaciones HTTP.

Restricciones configuradas:

- máximo 5 MB por archivo;
- máximo 5 adjuntos por ticket;
- proveedor local o Cloudinary;
- descarga como adjunto con `X-Content-Type-Options: nosniff`;
- retención opcional mediante `ADJUNTOS_RETENCION_MESES`.

## RR. HH.

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| GET | `/api/v1/empleados?q=...&limite=...` | Administrador/Superadmin | Busca empleados |
| GET | `/api/v1/admin/rrhh-sync` | Administrador/Superadmin | Estado de sincronización |
| POST | `/api/v1/admin/rrhh-sync` | Administrador/Superadmin | Solicita snapshot manual (cooldown de 10 minutos) |
| GET | `/api/v1/admin/rrhh-sync/snapshots?limite=5&desde=0` | Administrador/Superadmin | Página manifiestos; admite desplazamiento |
| GET | `/api/v1/admin/rrhh-sync/bitacora?limite=30&desde=0` | Administrador/Superadmin | Página eventos recientes/versionados |
| GET | `/api/v1/admin/rrhh-sync/snapshots/{snapshotId}/bitacora` | Administrador/Superadmin | Consulta bitácora correlacionada |
| GET | `/api/v1/admin/rrhh-sync/snapshots/{snapshotId}/archivo` | Administrador/Superadmin | Descarga JSON del snapshot aplicado |

Tickets mantiene una réplica local de empleados que actualiza inmediatamente desde los eventos incrementales del tópico Kafka `rrhh.empleados.v1`; no consulta la API REST de RR. HH. Cada cinco minutos por defecto (`RRHH_SYNC_INTERVAL_MS`) comprueba si el cursor incremental avanzó desde el último snapshot aplicado y solo solicita un snapshot automático si hay una versión nueva. La solicitud manual usa el tópico `rrhh.empleados.snapshot-request.v1`; el control se encuentra en **Administración → Integración RR. HH. → Sincronizar ahora**, siempre fuerza un snapshot y conserva el cooldown de diez minutos, independiente del ciclo automático. Un manifiesto corresponde a un snapshot completo; los cambios incrementales aparecen en la bitácora reciente sin alterar manifiestos anteriores.

La documentación específica del contrato se encuentra en [contrato-rrhh-v1.md](../contrato-rrhh-v1.md).

## Métricas

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| GET | `/api/v1/metricas/dashboard?inicio=...&fin=...` | Cualquiera autenticado | Métricas de dashboard |

Las fechas usan formato ISO-8601 `LocalDateTime`.

Las operaciones de ticket eliminan la caché `dashboard` para evitar datos obsoletos.

## Reportes

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| GET | `/api/v1/reportes/tickets?inicio=...&fin=...` | Supervisor/Administrador/Superadmin | Reporte JSON |
| GET | `/api/v1/reportes/tickets/excel?inicio=...&fin=...` | Supervisor/Administrador/Superadmin | Descarga Excel |
| GET | `/api/v1/reportes/tickets/pdf?inicio=...&fin=...` | Supervisor/Administrador/Superadmin | Descarga PDF |

Filtros opcionales:

- `tecnicoId`;
- `categoriaId`.

## Auditoría y seguridad

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| POST | `/api/v1/seguridad/intentos-acceso` | Cualquier autenticado | Reporta vista denegada |
| GET | `/api/v1/auditoria/accesos?limite=...` | Superadmin | Lista accesos |
| GET | `/api/v1/auditoria/intentos?limite=...` | Superadmin | Lista intentos |
| GET | `/api/v1/auditoria/usuarios?limite=...` | Superadmin | Lista gestión de usuarios |
