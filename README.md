# Sistema de Tickets

Aplicación web para registrar, asignar y dar seguimiento a solicitudes de soporte. Incluye administración de usuarios y catálogos, métricas, reportes e integración de empleados con RR. HH.

## Funcionalidades

- Registro, consulta, asignación, escalamiento, revisión y cierre de tickets.
- Seguimiento de SLA, auditoría de cambios y adjuntos.
- Administración de cuentas, roles y activación por correo.
- Dashboard y exportación de reportes.
- Sincronización de empleados desde RR. HH. mediante Kafka, con snapshots y bitácora.

## Tecnologías

- Backend: Java 21, Spring Boot, PostgreSQL, Flyway, Redis y Kafka.
- Frontend: React, Vite y Tailwind CSS.
- Servicios locales: Docker Compose, PostgreSQL, Redis, Kafka y MailHog.

## Requisitos

- Docker Desktop con Docker Compose.
- Java 21.
- Node.js y npm.
- PowerShell en Windows.

## Inicio local en Windows

1. Copia `.env.example` a `.env` en la raíz y completa los valores indicados.
2. Genera un `JWT_SECRET` aleatorio Base64 de 32 bytes:

   ```powershell
   $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   $bytes = New-Object byte[] 32
   $rng.GetBytes($bytes)
   $rng.Dispose()
   [Convert]::ToBase64String($bytes)
   ```

3. Inicia los servicios desde la raíz:

   ```powershell
   docker compose up -d
   ```

4. Inicia el backend:

   ```powershell
   Set-Location backend
   .\run-local.ps1
   ```

5. En otra terminal, inicia el frontend:

   ```powershell
   Set-Location frontend
   npm ci
   npm run dev
   ```

La aplicación queda disponible en `http://localhost:5174`; el backend escucha en `http://localhost:8081`. La configuración de Vite reenvía `/api` al backend.

Para correos de prueba, usa MailHog en `http://localhost:8025`. La documentación OpenAPI local se encuentra en `http://localhost:8081/swagger-ui.html`.

## Configuración y seguridad

- `.env.example` y `frontend/.env.example` contienen solo valores de muestra.
- No compartas `.env`, `frontend/.env` ni secretos reales. Para entregar el proyecto, comparte únicamente los archivos `.env.example`.
- El ejemplo está pensado para desarrollo local, no para producción. Configura credenciales y secretos propios antes de cualquier despliegue compartido.
- Los adjuntos locales se guardan en `backend/uploads/`; los archivos de sincronización RR. HH. se guardan bajo `data/rrhh-sync`. Ambos directorios son datos locales y no deben compartirse como parte del código.
- Para almacenamiento Cloudinary, configura `ALMACENAMIENTO_PROVEEDOR=cloudinary` y completa sus credenciales en `.env`.

## Validación

```powershell
Set-Location frontend
npm run lint
npm run build

Set-Location ../backend
.\mvnw.cmd test
```

`BackendApplicationTests` necesita PostgreSQL disponible en el puerto configurado. Si la infraestructura está detenida, inicia Docker Compose antes de ejecutar todas las pruebas.

## Documentación

- [Operación e integraciones](docs/backend/operacion.md)
- [Arquitectura](docs/backend/arquitectura.md)
- [Módulos de negocio y API](docs/backend/modulos-negocio.md)
- [Seguridad y autenticación](docs/backend/seguridad-autenticacion.md)
- [Contrato de integración RR. HH.](docs/contrato-rrhh-v1.md)
- [Sesiones y autenticación](docs/sesiones-autenticacion.md)
