# Frontend

Interfaz web del Sistema de Tickets, construida con React y Vite.

## Requisitos

- Node.js y npm.
- Backend disponible en `http://localhost:8081` para usar el proxy local de Vite.

## Configuración local

Desde esta carpeta:

```powershell
npm ci
Copy-Item .env.example .env.local
npm run dev
```

Vite sirve la aplicación en `http://localhost:5174` y reenvía las solicitudes `/api` a `http://localhost:8081`. `VITE_API_URL=/api/v1` es el valor predeterminado; cámbialo solo si el backend está en otra ubicación.

## Verificación

```powershell
npm run lint
npm run build
```

No agregues `.env` ni `.env.local` al repositorio; usa `.env.example` como plantilla.
