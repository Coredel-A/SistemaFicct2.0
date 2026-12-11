# ARCHITECTURE_REACT_TS.md
# Arquitectura del cliente web (`apps/web`)

**Estado:** describe el código real al 2026-12-11. Sustituye la propuesta heredada (`web-client` con Tailwind, shadcn/ui, Axios y JWT), que nunca se implementó y contradecía ADR-010 y ADR-011. La decisión de tecnología está en ADR-014 de [ARCHITECTURE_DECISION_RECORDS.md](../decisions/ARCHITECTURE_DECISION_RECORDS.md).

## 1. Propósito y principios

Interfaz interna para Director, Coordinación Académica y Secretaría/Auxiliar. No hay portal para estudiantes, docentes ni unidades externas (DEC-F-001).

1. **Organización por módulo de negocio**, con lo común separado.
2. **La API autoriza.** El cliente oculta lo no permitido para facilitar el uso, pero eso no es un control de seguridad (RNF-03).
3. **Supervisión humana.** Los resultados automáticos se presentan como candidatos y los confirma una persona (RNF-13).
4. **Calidad de interfaz exigible.** Toda pantalla sigue [FRONTEND_UI_UX_STANDARDS.md](../design/FRONTEND_UI_UX_STANDARDS.md), incluido su flujo obligatorio.

## 2. Tecnología

| Necesidad | Solución actual |
|---|---|
| Base | React 19, TypeScript estricto, Vite (ADR-010) |
| Estilos | CSS propio con tokens en `src/index.css` |
| Datos de la API | `fetch` mediante `src/api/cliente.ts`; estado local de React |
| Estado global | Solo la sesión, en `App.tsx`, pasada por props |
| Navegación | React Router (ADR-014): cada sección, registro y formulario tiene su dirección; filtros y página en la dirección; aviso de cambios sin registrar |
| Formularios | Validación del navegador y de la API |
| Pruebas | Vitest y Testing Library |

Versiones exactas: `apps/web/package.json`. **Zustand, React Query, Tailwind, shadcn/ui, Axios, Zod, Recharts y react-pdf no están instalados.** Añadir una dependencia requiere un ADR aceptado.

## 3. Estructura

```text
apps/web/src/
├── App.tsx                # Sesión y estado de la API
├── index.css              # Tokens y estilos
├── formato.ts             # Fechas y tamaños
├── api/                   # Cliente HTTP y un archivo por módulo, con sus tipos
└── componentes/
    ├── Panel.tsx          # Barra superior, barra lateral y sección activa
    ├── Cajon, Pestanas, Icono, Paginacion, MensajeError…  # Componentes comunes
    └── <modulo>/          # correspondencia, oferta, malla, mesas, docentes…
        ├── Modulo<Nombre>.tsx       # Entrada: elige lista, detalle o formulario
        ├── <piezas>.tsx
        ├── <logica>.ts              # Cálculos sin React, con pruebas
        └── *.test.tsx
```

Reglas:

- Un componente común vive en `componentes/`, no conoce un módulo concreto ni llama a la API.
- Un módulo no importa piezas internas de otro; lo compartido sube a `componentes/`.
- Un archivo de más de unas 400 líneas o con varias pantallas se divide al modificarlo.
- Los cálculos se separan de la presentación.
- Nombres de dominio en español.

## 4. Sesión, permisos y errores

- **Sesión:** cookie `HttpOnly` gestionada por el navegador; sin JWT ni credenciales guardadas (ADR-011). `cliente.ts` envía el token CSRF y lo renueva una vez si rotó.
- **Permisos:** la API los entrega con la sesión; se consultan con `tienePermiso` por permiso, no por nombre de perfil.
- **401:** sesión terminada, vuelve al inicio con aviso. **403:** falta de permiso, sin cerrar la sesión.
- **Errores:** `useManejoErrores` y `MensajeError` muestran el mensaje real de la API.
- **Respuestas tardías:** un efecto que consulta la API descarta la respuesta si la vista ya cambió.

## 5. Componentes especializados previstos

Forman parte del alcance objetivo; se presentan según los patrones indicados en los estándares.

| Componente | Patrón | Condición |
|---|---|---|
| Revisión OCR (original y texto) | P6 | Incremento 6. El texto se indexa solo tras validarlo, en el backend |
| Alertas y predicción | P7 | Incrementos 7 y 8. Consultivas; sin umbrales aprobados (DEC-T-006) |
| Trabajos largos (OCR, importación, RPA) | P1 | Estado y error sin bloquear; reintento solo autorizado (DEC-T-003, DEC-T-007) |
| Asistente por texto y voz | Por definir | Solo lectura, con enlaces a los registros; audio por definir (DEC-T-007) |

## 6. Verificación

En `apps/web`, antes de cerrar una tarea:

```bash
npm run lint
npm run format:check
npm run typecheck
npm test
npm run build
```

Estas comprobaciones no evalúan la calidad visual: se requiere además CA-16, con la lista de revisión de los estándares.

## 7. Límites conocidos

La navegación sin direcciones propias, la duplicación de estructuras y los tokens faltantes están en la sección 8 de los estándares.
