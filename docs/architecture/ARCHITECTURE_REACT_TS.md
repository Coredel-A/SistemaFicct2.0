# ARCHITECTURE_REACT_TS.md
# Arquitectura Objetivo y Estándares Técnicos del Frontend Web (`web-client`)

## 1. Propósito y Filosofía del Componente
El componente `web-client` es la **interfaz de usuario web institucional** del *Sistema Web de Gestión Administrativa con OCR, Alertas Predictivas, RPA y Asistente Inteligente para la Dirección de Carrera de Ingeniería en Sistemas (FICCT - UAGRM)*. La interfaz contempla todos los componentes solicitados en la arquitectura objetivo, aunque su construcción se realice de forma incremental.

### Principios Rectores:
1. **Sistema de Uso Interno Exclusivo (Intranet Directiva):** No existe portal público para estudiantes. La interfaz está diseñada para optimizar los flujos de trabajo administrativos de tres tipos de funcionarios: **Director de Carrera**, **Coordinador Académico** y **Auxiliar de Ventanilla/Secretaría**.
2. **Arquitectura Orientada a Características (Feature-Driven Architecture):** Los componentes, hooks, esquemas y páginas se organizan por módulos de negocio, permitiendo un desarrollo desacoplado y escalable.
3. **Separación Estricta de Estados:**
   * **Estado del Servidor (Server State):** Gestionado exclusivamente con `@tanstack/react-query` (caché, reintentos, refetching e invalidación tras mutaciones).
   * **Estado de la Aplicación Cliente (Client State):** Gestionado de forma liviana con `zustand` (estado de sesión no persistente, datos de usuario y permisos recibidos del backend, estado de la barra lateral y preferencias del visor).
4. **Soberanía Humana y Ergonomía Visual:** Las decisiones críticas (validación de texto OCR, resolución de alertas predictivas y transiciones de trámites) disponen de interfaces visuales especializadas (visor dual comparativo, semáforos de criticidad y modales de dictamen con confirmación).

---

## 2. Stack Tecnológico Propuesto

* **Core:** React, TypeScript y Vite. Seleccionar versiones mantenidas y compatibles al iniciar la implementación.
* **Estilos y Componentes Primitivos:**
  * `tailwindcss` (estilos utilitarios y diseño responsivo institucional).
  * `shadcn/ui` (componentes accesibles basados en Radix UI: Dialog, Table, Form, Badge, Tabs, Dropdown, etc.).
  * `lucide-react` (iconografía limpia, moderna e institucional).
* **Gestión de Estado y Servidor:**
  * `@tanstack/react-query` (v5) para fetching y caché reactiva.
  * `zustand` para el estado global del cliente.
* **Formularios y Validación:**
  * `react-hook-form` + `@hookform/resolvers/zod` + `zod` (validaciones cliente sincronizadas con los DTOs de Spring Boot).
* **Visualización y Tablas:**
  * `@tanstack/react-table` (tablas avanzadas con paginación, filtros por columna y ordenamiento).
  * `recharts` (gráficos ejecutivos de demanda vs. cupos, KPIs y avance del POA).
* **Visor Especializado Dual OCR:**
  * `react-pdf` (renderizado nativo de documentos PDF en el navegador).
  * `react-zoom-pan-pinch` (zoom, arrastre y rotación fluida de documentos digitalizados).
* **Cliente HTTP:** un cliente API común para autenticación, errores y expiración de sesión. JWT puede utilizarse si el mecanismo de sesión seleccionado lo requiere.

---

## 3. Estructura de Directorios Estricta

```text
web-client/src/
│
├── assets/                                # Identidad institucional (logos UAGRM, FICCT, sellos)
├── components/
│   ├── ui/                                # Componentes base de shadcn/ui (Button, Dialog, Input...)
│   └── shared/                            # Componentes transversales reutilizables
│       ├── Header.tsx                     # Barra superior con datos del funcionario autenticado
│       ├── Sidebar.tsx                    # Menú lateral dinámico filtrado según RBAC
│       ├── StatusBadge.tsx                # Pastilla de estado de trámites y alertas con semáforo
│       ├── DataTable.tsx                  # Envoltorio genérico de TanStack Table con paginación
│       └── ConfirmDialog.tsx              # Modal de confirmación para acciones destructivas/críticas
│
├── layouts/                               # Plantillas de estructura de pantalla
│   ├── AuthLayout.tsx                     # Pantalla de inicio de sesión interno
│   └── DashboardLayout.tsx                # Contenedor principal con Sidebar, Header y Breadcrumbs
│
├── routes/                                # Sistema de navegación y guardas de seguridad
│   ├── AppRoutes.tsx                      # Definición central de rutas con React Router
│   └── RoleGuard.tsx                      # Filtro de navegación según permisos recibidos del backend
│
├── stores/                                # Estados globales livianos con Zustand
│   ├── useAuthStore.ts                    # Estado de sesión, datos de usuario y cierre de sesión
│   ├── useUiStore.ts                      # Colapso de barra lateral, temas y notificaciones
│   └── useOcrViewerStore.ts               # Nivel de zoom, rotación y coordenadas del visor OCR
│
├── lib/                                   # Utilidades e instancias globales
│   ├── axios.ts                           # Instancia Axios con interceptores de Auth
│   ├── queryClient.ts                     # Configuración global de React Query (tiempos de caché)
│   └── utils.ts                           # Utilidad cn() para combinación de clases Tailwind
│
└── features/                              # Módulos Funcionales del Negocio (Feature-Driven)
    ├── auth/                              # Inicio de sesión y administración de acceso interno
    ├── documental/                        # Correspondencia recibida/emitida y subida de archivos
    ├── tramites/                          # Expedientes, requisitos y Máquina de Estados
    ├── ocr/                               # Visor Comparativo Dual y validación humana
    ├── academico/                         # Planificación, oferta presencial/virtual, grupos, cupos y mallas
    ├── analitica/                         # Dashboard, alertas operativas y resultados predictivos
    ├── institucional/                     # Titulados, currículums, investigación, POA, eventos y certificados
    ├── asistente/                         # Consultas de texto/voz mediante operaciones autorizadas
    └── automatizacion/                    # Borradores, resultados y monitor de ejecuciones RPA
```

### Estructura de referencia por feature:
Dentro de cada módulo en `features/` se puede adoptar una estructura como la siguiente y simplificarla cuando el tamaño de la función no requiera todas las capas:

```text
features/tramites/
├── api/                  # Hooks personalizados de React Query (queries y mutaciones)
│   ├── useTramitesQuery.ts
│   └── useTransicionMutation.ts
├── components/           # Componentes exclusivos de este módulo
│   ├── TramiteTimeline.tsx       # Renderizado visual del Stepper de la State Machine
│   ├── TransicionModal.tsx       # Modal dinámico con transiciones válidas según rol
│   └── RequisitosChecklist.tsx   # Lista de requisitos con estado CONFORME/OBSERVADO
├── schemas/              # Esquemas Zod y tipos TypeScript
│   └── tramiteSchemas.ts
└── pages/                # Pantallas completas enlazadas a las rutas
    ├── TramitesListPage.tsx
    └── TramiteDetailPage.tsx
```

---

## 4. Control de Acceso Basado en Roles (RBAC en el Frontend)

Las pantallas y elementos de navegación se adaptan al rol y a los permisos comunicados por el backend (`ROLE_DIRECTOR`, `ROLE_COORDINADOR`, `ROLE_AUXILIAR`). El `RoleGuard` puede filtrar rutas para la experiencia de usuario, pero no sustituye la autorización obligatoria en Spring Boot. La matriz exacta de permisos por acción queda pendiente de validación.

### Componente de Protección de Rutas (`RoleGuard.tsx`):
```tsx
import { Navigate, Outlet } from "react-router-dom";
import { useAuthStore } from "@/stores/useAuthStore";

interface RoleGuardProps {
  allowedRoles: Array<"ROLE_DIRECTOR" | "ROLE_COORDINADOR" | "ROLE_AUXILIAR">;
}

export const RoleGuard = ({ allowedRoles }: RoleGuardProps) => {
  const { isAuthenticated, user } = useAuthStore();

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />;
  }

  if (!allowedRoles.includes(user.rol)) {
    return <Navigate to="/unauthorized" replace />;
  }

  return <Outlet />;
};
```

---

## 5. Especificación de Componentes Críticos Especializados

### 5.1. Visor Comparativo Dual OCR (`features/ocr/components/DualOcrViewer.tsx`)
Este componente materializa el principio de **Soberanía Humana Obligatoria**:
* **Distribución de Pantalla:** Disposición dividida 50% / 50% (pantalla partida en escritorio):
  * **Panel Izquierdo (Documento Original):**
    * Renderizado nativo del PDF o imagen con `react-pdf`.
    * Barra de herramientas con: Zoom (+ / - / Reset), Ajuste al ancho, Rotación (90° a la derecha) y Navegación entre páginas (`react-zoom-pan-pinch`).
  * **Panel Derecho (Editor de Validación Humana):**
    * Encabezado con el nivel de confianza y los segmentos dudosos que devuelva el motor OCR; indicar claramente el alcance de la métrica.
    * Editor de texto enriquecido o textarea autoajustable con el texto extraído (`textoExtraidoCrudo`).
    * Resaltado visual de palabras o segmentos de baja confianza.
    * Botón para validar el texto corregido. La indexación para búsqueda solo ocurre tras la validación del usuario y se gestiona en el backend; la interfaz no depende de un trigger específico de base de datos.

---

### 5.2. Línea de Tiempo de la Máquina de Estados (`TramiteTimeline.tsx`)
* Representa las actuaciones y transiciones correspondientes al tipo de expediente; no impone una única secuencia a todos los trámites.
* Muestra claramente:
  * El estado actual con indicador pulsante.
  * Quién registró cada actuación, fecha/hora, comentario y si el resultado fue una decisión interna o una respuesta externa.
  * Acciones disponibles según los permisos entregados por el backend. La interfaz no inferirá por sí sola que una aprobación corresponde exclusivamente a un rol mientras esa matriz no se valide.

---

### 5.3. Dashboard Predictivo y Semáforos de Cupos (`features/analitica/`)
* **Tarjetas KPI Superiores:** Total de trámites activos, alertas operativas pendientes, correspondencia sin responder y seguimiento del POA según permisos.
* **Tabla de Proyección Semestral de Cupos:**
  * Muestra por materia: Cupos planificados, demanda estimada por Machine Learning y déficit proyectado.
  * Cuando exista un modelo validado, mostrar estimación, periodo de referencia, explicación y limitaciones. Los umbrales visuales se definirán tras validar el modelo y no se tratarán como reglas administrativas.
  * Las medidas derivadas de una alerta requieren decisión humana y permisos correspondientes; la alerta no cambia cupos ni abre grupos por sí misma.
* **Alertas operativas:** Mostrar vencimientos, trámites pendientes, datos de capacidad y topes vigentes como avisos internos con enlace al registro relacionado.

### 5.4. Trabajos especializados y automatización

La interfaz mostrará el estado de los trabajos de OCR, análisis predictivo, importación de informes y RPA (pendiente, en proceso, completado o fallido), junto con el resultado y los errores presentables. Permitirá revisar y validar resultados cuando corresponda, y reintentar únicamente acciones autorizadas y seguras frente a duplicados.

El asistente contempla consultas por texto y voz como capacidad objetivo. La captura/procesamiento de audio y su política de almacenamiento o eliminación quedan pendientes de definición; el reconocimiento no eludirá permisos y las respuestas mostrarán enlaces a los registros consultados.

---

## 6. Cliente HTTP y Gestión de Sesión (`lib/axios.ts`)

* **Configuración del cliente HTTP:**
  * Si se utiliza JWT, adjuntarlo únicamente desde el mecanismo de sesión elegido. No guardar un token de larga duración en almacenamiento persistente del navegador.
  * Manejar `401 Unauthorized` como sesión inválida y `403 Forbidden` como falta de autorización sin cerrar automáticamente una sesión válida.
  * La decisión entre token en memoria, cookie segura y renovación de sesión debe alinearse con el despliegue. Si se usan cookies, definir protección CSRF.

```typescript
import axios from "axios";
import { useAuthStore } from "@/stores/useAuthStore";

export const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "/api/v1",
  headers: {
    "Content-Type": "application/json",
  },
});

apiClient.interceptors.request.use((config) => {
  const token = useAuthStore.getState().token;
  if (token && config.headers) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      useAuthStore.getState().logout();
      window.location.href = "/login";
    }
    return Promise.reject(error);
  }
);
```

---

## 7. Paleta Institucional y Guía de Estilos

Para reflejar la identidad formal de la **Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones (FICCT - UAGRM)**:
* **Color Primario (Azul Institucional):** `#0f2942` (Dark Blue) / `#1e3a8a` (Blue 900) para barras laterales, botones principales y encabezados.
* **Color Secundario (Acento):** `#dc2626` (Rojo UAGRM) para insignias de alerta crítica, cancelaciones o acciones de alta atención.
* **Fondos y Paneles:** `#f8fafc` (Slate 50) para áreas de trabajo y `#ffffff` para tarjetas con bordes suaves (`border-slate-200`).
* **Tipografía:** Inter o Roboto con pesos visuales claros (`font-medium` y `font-semibold`).

---

## 8. Pruebas y Control de Calidad Obligatorio
Antes de dar por completado un módulo en `web-client`, la IA debe verificar:
1. **Tipado Estricto de TypeScript:** Compilación con 0 errores de tipo (`tsc --noEmit`).
2. **Pruebas de Componentes (Vitest + React Testing Library):** Renderizado correcto de tablas, validaciones de formularios Zod y protección de rutas `RoleGuard`.
3. **Comando de Verificación:**  
   `npm run build` (debe generar el bundle de producción sin advertencias críticas ni fallos de compilación).
