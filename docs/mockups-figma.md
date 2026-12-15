# Inventario de mockups para Figma

Este documento describe las pantallas que deben reproducirse en Figma a partir del prototipo React + Vite existente.

## Alcance

- Proyecto: Fundación CALMA - Mesa de Ayuda.
- Plataforma: aplicación web responsive.
- Perfiles: solicitante, técnico, supervisor, administrador y usuarios especiales.
- Dispositivo principal de diseño:
  - Desktop: 1440 x 1024.
  - Tablet: 768 x 1024.
  - Mobile: 390 x 844.

## Sistema visual base

### Colores

| Uso | Color aproximado |
|---|---|
| Primario | Sky 600 - `#0284C7` |
| Primario oscuro | Sky 700 - `#0369A1` |
| Fondo de aplicación | Slate 50 - `#F8FAFC` |
| Superficie | Blanco - `#FFFFFF` |
| Texto principal | Slate 900 - `#0F172A` |
| Texto secundario | Slate 500 - `#64748B` |
| Bordes | Slate 200 - `#E2E8F0` |
| Éxito | Emerald 600/700 |
| Advertencia | Amber 600/700 |
| Error | Rose 600/700 |
| Destacado/violeta | Violet 600/700 |

El encabezado es Cyan 600; la barra lateral es Cyan 50 con navegación activa Cyan 600.

### Tipografía

- Familia: UI Sans Serif / Inter / Segoe UI.
- Título de página: 24 px, peso 600.
- Título de sección: 16-18 px, peso 600.
- Texto normal: 14 px.
- Texto secundario: 12 px.
- Código de ticket: monospace, 12 px.

### Espaciado y superficies

- Contenedor máximo de contenido: 1280 px.
- Padding desktop: 32 px horizontal.
- Padding mobile: 16 px horizontal.
- Separación principal entre bloques: 24 px.
- Bordes: 1 px Slate 200.
- Tarjetas: radius 12 px.
- Inputs y botones: radius 8 px.
- Modales: radius 16 px.
- Sombras: solo overlays, drawer y menú de usuario.

### Componentes mínimos en Figma

Crear componentes con variantes para:

- Botones: Primary, Outline, Ghost, Danger y Secondary; tamaños SM, MD y LG.
- Inputs: Default, Focus, Error y Disabled.
- Select.
- Textarea.
- Card.
- Empty State.
- Spinner.
- Stat Card.
- Badge de estado.
- Badge de prioridad.
- Barra de SLA.
- Avatar.
- Tabs.
- Tabla.
- Drawer lateral.
- Modal centrado.
- Alerta de éxito, error, advertencia e información.
- Sidebar.
- Header superior.
- Fila de ticket.

## Navegación y permisos

| Perfil | Ruta inicial | Navegación |
|---|---|---|
| Empleado/Solicitante | `/mis-tickets` | Mis tickets, Nuevo ticket |
| Técnico TI | `/bandeja` | Bandeja |
| Supervisor | `/dashboard` | Dashboard, Bandeja, Asignación, Reportes |
| Administrador/Superadmin/Director | `/dashboard` | Dashboard, Todos los tickets, Asignación, Reportes, Administración |
| Representante de área | No cambia la ruta inicial | Se añade Escalados a mi área |
| Superadmin y Director | No cambia la ruta inicial | Se añade Auditoría |

El menú lateral desaparece en mobile y se abre mediante el botón de menú. Debe incluir overlay oscuro y cerrar al seleccionar una opción.

## Inventario de pantallas

### 1. Inicio de sesión

**Ruta:** `/login`

- Desktop: panel visual cyan a la izquierda y formulario a la derecha.
- Mobile: solo el formulario; logotipo y nombre CALMA arriba.
- Campos: correo institucional y contraseña.
- Estados:
  - Normal.
  - Ingresando.
  - Credenciales incorrectas.
  - Mensaje de contraseña cambiada correctamente.
- Acción principal: Ingresar.

### 2. Activar cuenta

**Ruta:** `/activar-cuenta?token=...`

- Tarjeta central con icono de llave.
- Estados:
  - Falta token.
  - Token válido; creación de contraseña.
  - Contraseña no válida.
  - Contraseña activada.
- Mostrar requisitos de contraseña con indicador cumplido/no cumplido.

### 3. Cambiar contraseña

**Ruta:** `/cambiar-contrasena`

- Dos modalidades:
  - Cambio obligatorio mediante contraseña temporal.
  - Cambio voluntario desde el menú de usuario.
- Campos: contraseña actual/temporal, nueva contraseña y repetición.
- Estados de coincidencia y validación.
- Al guardar: cerrar sesión y mostrar mensaje de confirmación en Login.

### 4. Mis tickets

**Ruta:** `/mis-tickets`

- Acciones: Actualizar y Nuevo ticket.
- Cuatro métricas: Total, En curso, Esperan su respuesta y Finalizados.
- Buscador por código, asunto o categoría.
- Filtros: Todos, En curso y Finalizados.
- Lista con código, estado, prioridad, asunto, categoría, antigüedad y técnico asignado.
- Estados: cargando, sin tickets, sin coincidencias y error.
- Al seleccionar una fila: abrir Drawer de detalle.

### 5. Nuevo ticket

**Ruta:** `/nuevo-ticket`

- Campo Asunto con contador de máximo 200 caracteres.
- Select de Categoría.
- Al elegir categoría: mensaje informativo con prioridad y SLA.
- Textarea Descripción con mínimo 10 y máximo 4000 caracteres.
- Adjuntos opcionales: máximo definido por el sistema, máximo 5 MB por archivo.
- Estados:
  - Catálogos cargando.
  - Error al cargar catálogos.
  - Validación incompleta.
  - Enviando y subiendo adjuntos.
  - Error de creación.
- Pantalla de éxito: código generado, prioridad, adjuntos cargados y tickets parcialmente fallidos.
- Acciones: Ver mis tickets y Registrar otro ticket.

### 6. Bandeja de tickets

**Ruta:** `/bandeja`

- Visible para técnico y supervisor.
- Acciones: Actualizar.
- Métricas: Asignados, prioridad crítica, SLA vencido y SLA en pausa.
- Buscador por código, asunto o solicitante.
- Filtros dinámicos por estado.
- Lista con código, estado, prioridad, asunto, solicitante y barra SLA.
- Estados: cargando, sin asignaciones, sin coincidencias y error.
- Al seleccionar: Drawer de detalle con acciones técnicas.

### 7. Drawer de detalle de ticket

Se abre desde todas las listas de tickets.

Crear un único frame reusable con variantes:

- Vista solicitante.
- Vista técnica.
- Vista administrador/solo lectura.
- Vista representante de área.

Contenido:

- Encabezado: código y asunto.
- Badges de estado y prioridad.
- Acuerdo SLA o atención estimada.
- Descripción.
- Adjuntos.
- Metadatos: solicitante, técnico, categoría, área escalada, fechas.
- Historial cronológico.
- Avisos de éxito o error.

Acciones por perfil y estado:

| Estado actual | Acción disponible |
|---|---|
| Recibido | Iniciar revisión |
| En revisión | Solicitar información, Marcar como resuelto, Escalar |
| Requiere información | Reanudar revisión |
| Escalado | Reanudar revisión, Marcar como resuelto; área responde |
| Resuelto | Solicitar cierre/reapertura/comentario según rol |
| Cerrado | Solo lectura |

Modales del Drawer:

- Solicitar información.
- Marcar como resuelto.
- Escalar a área.
- Reasignar.
- Confirmar cierre.
- Solicitar reapertura.

### 8. Dashboard

**Ruta:** `/dashboard`

- Visible para supervisor y administrador.
- Acciones: Actualizar.
- Filtros de período: 7, 30, 90 días y personalizado.
- Métricas:
  - Tickets abiertos.
  - Resueltos.
  - Escalados.
  - Porcentaje de SLA cumplido.
- Gráficos:
  - Tickets por estado.
  - Tickets por categoría.
  - Tickets por prioridad.
  - Carga por técnico.
- Estados de rango inválido, cargando y error.

### 9. Todos los tickets

**Ruta:** `/todos-tickets`

- Visible para administrador.
- Métricas: Total, Activos y Finalizados.
- Buscador por código, asunto, solicitante, correo, técnico o categoría.
- Filtro por estado.
- Lista con fecha de creación.
- Drawer en modo solo lectura.

### 10. Asignación de tickets

**Ruta:** `/asignacion`

- Visible para supervisor y administrador.
- Métricas: Tickets activos, Sin asignar, Técnicos y límite por técnico.
- Panel de carga por técnico con barra de progreso.
- Aviso visible si existen tickets sin asignar.
- Buscador por código, asunto, solicitante o técnico.
- Filtros: Todos y Sin asignar.
- Cada fila incluye acción de Asignar o Reasignar.
- Modal:
  - Información del ticket.
  - Técnico actual.
  - Select de nuevo técnico con carga actual.
  - Motivo opcional.
  - Advertencia si el técnico alcanzó el límite.

### 11. Escalados a mi área

**Ruta:** `/mi-area`

- Visible para cualquier usuario designado representante de área.
- Métricas: Pendientes de respuesta y área(s) representadas.
- Lista con código, prioridad, área, tiempo desde el escalamiento, asunto, motivo, solicitante y técnico.
- Estados sin representación y sin tickets escalados.
- Drawer con formulario de Responder al técnico.

### 12. Reportes

**Ruta:** `/reportes`

- Visible para supervisor y administrador.
- Filtros: Desde, Hasta, Categoría y Técnico.
- Opciones de descarga: Excel y PDF.
- Tabla detallada con:
  - Código.
  - Asunto.
  - Solicitante.
  - Técnico.
  - Categoría.
  - Prioridad.
  - Estado.
  - Fechas.
  - Tiempo de resolución.
  - SLA cumplido.
- Estados: rango inválido, generando, descarga exitosa y error.

### 13. Administración

**Ruta:** `/administracion`

- Visible para administrador.
- Tabs:
  - Categorías.
  - Prioridades y SLA.
  - Áreas de escalamiento.
  - Usuarios.
  - Integración RR. HH.
- La sección Integración RR. HH. muestra el estado, la última conexión/sincronización, manifiestos, descarga JSON y bitácora reciente o por snapshot.
- Se comprueba cada 5 minutos si hay una nueva versión; solo en ese caso se solicita un snapshot automático. El botón Sincronizar ahora fuerza un snapshot (cooldown manual independiente de 10 minutos).
- Los manifiestos se muestran de cinco en cinco con navegación entre páginas.
- Los cambios incrementales se reflejan inmediatamente en la bitácora reciente sin alterar manifiestos anteriores.

#### Categorías

- Tabla con nombre, descripción, prioridad por defecto y estado.
- Crear o editar categoría.
- Campos: nombre, descripción, prioridad y activo.

#### Prioridades y SLA

- Tabla con nombre, horas de SLA, nivel y estado.
- Crear o editar prioridad.
- Campos: nombre, horas, activo y regla aplicable.

#### Áreas de escalamiento

- Tabla con nombre, representante, estado y datos relacionados.
- Crear o editar área.
- Seleccionar representante.

#### Usuarios

- Buscador y tabla de cuentas.
- Acciones:
  - Nuevo usuario.
  - Aprovisionamiento masivo.
  - Cambiar rol.
  - Restablecer contraseña.
  - Activar/desactivar cuenta.
- Modales correspondientes y pantalla de contraseña temporal.

### 14. Auditoría

**Ruta:** `/auditoria`

- Visible solo para Superadmin y Director.
- Tabs:
  - Inicios de sesión.
  - Accesos denegados.
  - Gestión de usuarios.
- Tablas de solo lectura con fecha, usuario, acción/ruta, resultado e IP.
- Mostrar máximo 200 registros.

## Estados visuales compartidos

### Estados de ticket

| Estado | Color |
|---|---|
| Recibido | Slate |
| En revisión | Sky |
| Requiere información | Amber |
| Escalado | Violet |
| Resuelto | Emerald |
| Cerrado | Slate |

### Prioridades

| Prioridad | Color |
|---|---|
| Crítica | Rose |
| Alta | Orange |
| Media | Amber |
| Baja | Cyan |

### Estados SLA

- Ok: Emerald.
- Alerta: Amber.
- Crítico: Rose.
- Vencido: Rose oscuro.
- Pausado: Slate.

## Interacciones mínimas a representar

- Hover de filas y botones.
- Estados activo, seleccionado y presionado.
- Focus visible para navegación por teclado.
- Botón deshabilitado.
- Menú de usuario abierto.
- Sidebar mobile abierto.
- Drawer abierto.
- Modal centrado sobre drawer.
- Buscador con texto.
- Filtros seleccionados.
- Tabs seleccionadas.
- Loading skeleton/Spinner.
- Empty State.
- Mensajes de éxito y error.
- Confirmaciones destructivas o sensibles.

## Organización recomendada del archivo Figma

```text
00 - Portada
01 - Sistema de diseño
02 - Navegación por roles
03 - Flujos de solicitante
04 - Flujo de técnico
05 - Flujo de supervisor
06 - Flujo de administrador
07 - Componentes y estados
08 - Responsive
```

## Flujo de presentación recomendado

1. Inicio de sesión.
2. Perfil solicitante: Mis tickets > Nuevo ticket > Confirmación.
3. Perfil solicitante: detalle > requiere información > cierre.
4. Perfil técnico: Bandeja > detalle > resolver/escalar.
5. Supervisor: Dashboard > Asignación > reasignar.
6. Representante de área: Escalados > respuesta.
7. Administrador: Administración > categorías/usuarios.
8. Administrador: Reportes y Dashboard RR. HH.
9. Superadmin/Director: Auditoría.

## Referencia del código

- Rutas: `frontend/src/App.jsx`
- Navegación por roles: `frontend/src/lib/roles.js`
- Shell y navegación: `frontend/src/components/AppShell.jsx`
- Componentes visuales: `frontend/src/components/ui.jsx`
- Overlay y drawer: `frontend/src/components/Overlay.jsx`
- Estados y prioridad: `frontend/src/lib/ui.js`
- Flujo de estados: `frontend/src/lib/flow.js`
