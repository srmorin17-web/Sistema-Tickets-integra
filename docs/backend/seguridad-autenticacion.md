# Seguridad, autenticación y auditoría

## Seguridad HTTP

`SecurityConfig` configura:

- CSRF deshabilitado porque la API usa bearer tokens y el refresh cookie está protegido por reglas específicas;
- sesión HTTP en modo `STATELESS`;
- filtro JWT antes de `UsernamePasswordAuthenticationFilter`;
- rutas públicas de autenticación, OpenAPI y errores;
- cualquier otra ruta autenticada;
- CORS para los orígenes permitidos.

Métodos administrativos también usan `@PreAuthorize`.

## JWT de acceso

`JwtService`:

- usa una clave HMAC Base64 configurada mediante `JWT_SECRET`;
- firma con HS256;
- agrega el rol como claim;
- usa un asunto igual al correo corporativo;
- define la vigencia mediante `auth.access-token.expiration-ms`;
- rechaza su configuración si no existe una clave válida o la vigencia no es positiva.

Valor predeterminado de duración: 15 minutos.

El filtro JWT no confía completamente en el rol del token:

1. extrae el correo;
2. consulta el estado actual de la cuenta;
3. rechaza cuentas inexistentes, inactivas o no activadas;
4. impide cualquier operación salvo cambiar contraseña si es temporal;
5. lee el rol de base de datos;
6. asigna las autoridades `ROLE_<nombre>`.

Esto permite desactivar una cuenta o cambiarle el rol aunque tenga un token emitido previamente.

El rol `Director` recibe además la autoridad `ROLE_Superadmin`. Es una decisión temporal documentada en el filtro.

## Refresh session

El login devuelve:

- access token en el cuerpo;
- refresh token en una cookie HTTP-only llamada `refresh_token`.

La cookie usa la ruta `/api/v1/auth`, el mismo-site configurado y HTTPS opcional según `auth.refresh-cookie.secure`.

El refresh token:

- se genera con 32 bytes aleatorios;
- se guarda en PostgreSQL como SHA-256;
- nunca se almacena directamente;
- puede pertenecer a una familia rotativa;
- se rota en cada renovación;
- se revoca si vence por inactividad o supera el tiempo absoluto;
- revoca toda la familia ante reinicios de sesión o detección de reutilización.

El backend valida el header `X-Auth-Refresh: 1` en renovación y logout.

## Bloqueo por intentos fallidos

`AuthService` bloquea temporalmente inicios de sesión repetidos:

- máximo: `seguridad.login.max-intentos`, valor predeterminado `5`;
- ventana: `seguridad.login.ventana-minutos`, valor predeterminado `15`;
- un acceso exitoso reinicia la referencia usada para contar fallos;
- los intentos realizados durante un bloqueo se registran como `BLOQUEADO`;
- el bloqueo no crece indefinidamente por esos intentos.

El login usa un hash BCrypt ficticio cuando el correo no existe para mantener un tiempo de respuesta comparable y no revelar si una cuenta existe.

Las cuentas fallidas presentan el mismo resultado ante:

- correo inexistente;
- cuenta inactiva;
- cuenta no activada;
- contraseña incorrecta.

## Activación y contraseña temporal

Una cuenta nueva puede recibir un enlace o token de activación.

`CuentaActivacionService`:

- valida el token;
- aplica la política de contraseña;
- activa la cuenta;
- elimina o invalida el mecanismo de activación.

Mientras `debeCambiarContrasena` sea verdadero, `JwtAuthenticationFilter` permite únicamente:

```http
PUT /api/v1/cuenta/contrasena
```

El cambio exige contraseña actual, valida la nueva contra la política y revoca todas las refresh sessions del usuario.

## Roles utilizados

Los permisos declarados en los controladores usan estos roles:

| Rol | Alcance relevante |
|---|---|
| Solicitante | Crear y consultar sus tickets |
| Técnico TI | Atención, bandeja y cambios de estado |
| Representante de área | Responder tickets escalados a su área |
| Supervisor | Asignación, supervisión y reportes |
| Administrador | Catálogos, usuarios y sincronización RR. HH. |
| Superadmin | Administración completa y auditoría |
| Director | Superadmin adicional según `JwtAuthenticationFilter` |

## Auditoría

La aplicación registra:

- login exitoso, fallido o bloqueado;
- IP de origen;
- intentos de vistas no autorizadas;
- creación, actualización y restablecimiento de cuentas;
- acciones realizadas sobre tickets;
- cambios de estado y escalamientos;
- comentarios y reaperturas.

Los endpoints de consulta de auditoría requieren `Superadmin`:

```text
GET /api/v1/auditoria/accesos
GET /api/v1/auditoria/intentos
GET /api/v1/auditoria/usuarios
```
