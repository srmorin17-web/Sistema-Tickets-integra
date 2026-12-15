# Documentación del backend

Esta documentación describe la implementación actual del backend del Sistema de Tickets de la Fundación Calma.

- [Arquitectura y estructura del código](arquitectura.md)
- [Seguridad, autenticación y auditoría](seguridad-autenticacion.md)
- [Módulos de negocio](modulos-negocio.md)
- [Integraciones, ejecución y operación](operacion.md)

## Resumen técnico

| Componente | Tecnología |
|---|---|
| Lenguaje y plataforma | Java 21, Spring Boot 4.1.1 |
| Construcción | Maven Wrapper (`mvnw.cmd` en Windows) |
| API | REST, Spring MVC |
| Persistencia | PostgreSQL 17, Spring Data JPA, Flyway |
| Seguridad | Spring Security, JWT y refresh sessions |
| Caché y sesiones | Redis |
| Mensajería | Apache Kafka |
| Archivos | Sistema de archivos local o Cloudinary |
| Reportes | Apache POI para Excel y OpenPDF para PDF |
| Notificaciones | Spring Mail / SMTP |
| Documentación de API | SpringDoc OpenAPI y Swagger UI |

El backend expone servicios bajo `/api/v1`. Puerto local predeterminado: `8081`.

## Punto de entrada

`BackendApplication` inicia Spring Boot y habilita:

- `@EnableScheduling`, para tareas periódicas.
- `@EnableCaching`, para cachés administradas por Spring.

La resolución de dependencias sigue la arquitectura de paquetes por dominio:

```text
backend/src/main/java/com/fundacioncalma/tickets/backend/
├── admin/
├── almacenamiento/
├── metricas/
├── notification/
├── reportes/
├── rrhh/
├── seguridad/
├── shared/
├── ticket/
└── usuario/
```

## Inicio rápido

1. Configurar el archivo `.env` en la raíz del repositorio.
2. Iniciar infraestructura:

   ```powershell
   docker compose up -d
   ```

3. Ejecutar el backend:

   ```powershell
   cd backend
   .\run-local.ps1
   ```

El script de desarrollo valida que exista `JWT_SECRET`; si se configura `ALMACENAMIENTO_PROVEEDOR=cloudinary`, también requiere las tres credenciales de Cloudinary. Si SMTP usa autenticación, requiere `MAIL_PASSWORD`.

Swagger y OpenAPI están habilitados en el perfil local. Por defecto se encuentran en:

- Swagger UI: `http://localhost:8081/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8081/v3/api-docs`

## Inventario general de API

Todas las rutas salvo las indicadas requieren una sesión autenticada mediante `Authorization: Bearer <access-token>`.

| Dominio | Métodos principales |
|---|---|
| Autenticación | Login, renovación, logout y activación |
| Cuenta propia | Cambio de contraseña |
| Usuarios y roles | Listado, creación, actualización y restablecimiento |
| Tickets | Creación, consulta, estados, escalamiento y revisión |
| Adjuntos | Listado, subida, descarga y eliminación |
| Asignación | Técnicos, supervisión y reasignación |
| Áreas | Áreas representadas y respuesta a escalamientos |
| Catálogos | Categorías, prioridades, estados y áreas |
| Administración | Catálogos administrativos y sincronización RR. HH. |
| Métricas y reportes | Dashboard y exportaciones JSON, Excel y PDF |
| Auditoría | Inicios de sesión, intentos denegados y gestión de usuarios |

Las rutas completas, métodos HTTP, permisos y responsabilidades están en [Módulos de negocio](modulos-negocio.md).
