# Estándares de interfaz y experiencia de uso (UI/UX)

**Estado:** vigente desde el 2026-12-11 por instrucción del responsable del proyecto.
**Alcance:** obligatorio en todo cambio de `apps/web` que afecte lo que la persona ve o usa.
**Requisitos:** RNF-01, RNF-02, RNF-13 y RNF-15. **Criterio de aceptación:** CA-16 de [ACCEPTANCE_CRITERIA.md](../execution/ACCEPTANCE_CRITERIA.md).

Este documento define cómo se presenta cada función; no crea funciones, permisos, estados ni reglas de negocio. Si contradice la especificación consolidada o el registro de decisiones, prevalecen estos. La barra lateral y la estructura general están en [NAVIGATION_AND_LAYOUT.md](./NAVIGATION_AND_LAYOUT.md); la tecnología, en [ARCHITECTURE_REACT_TS.md](../architecture/ARCHITECTURE_REACT_TS.md).

En los estándares, **debe** es exigible y **se recomienda** admite una excepción justificada en la ficha de la función.

## 1. Flujo obligatorio para implementar una interfaz

Ningún paso se omite aunque la solicitud no mencione el diseño. En un cambio menor (un texto, un error puntual), los pasos 2 a 4 pueden resolverse en una frase.

| Paso | Qué se hace | Evidencia |
|---|---|---|
| 1. Función | Leer los RF/CU, la ficha y las decisiones aplicables | RF/CU identificados |
| 2. Estándares | Leer este documento y los de diseño relacionados | Patrón elegido (sección 5) |
| 3. Experiencia | Responder: quién la usa, para qué tarea, cuántos registros hay, qué necesita ver primero y qué puede salir mal | Sección «Interfaz» de la ficha |
| 4. Estructura | Definir regiones, acción principal, navegación y estados **antes de programar** | Sección «Interfaz» de la ficha |
| 5. Componentes | Usar los componentes comunes (sección 4). Crear uno solo si ninguno sirve | Componentes listados |
| 6. Implementación | Programar respetando los contratos de la API y los permisos | Código y pruebas |
| 7. Comprobación visual | Abrir la pantalla en un navegador y recorrer la lista de la sección 7 | Resultado en el tracker |
| 8. Aceptación | Verificar los criterios funcionales y CA-16 | Tarea cerrada |

**Una tarea de interfaz no está terminada solo porque funcione.** Si el paso 7 no pudo hacerse, se informa y la tarea queda `En progreso`.

### Sección «Interfaz» de una ficha

Toda ficha que incluya pantallas debe contener:

```text
## Interfaz
- Usuario y tarea principal:
- Volumen esperado: (registros en uso normal y máximo conocido; «por confirmar» si no se sabe)
- Patrón: (P1 a P7, o la razón para apartarse)
- Estructura: (regiones en orden de importancia)
- Acción principal y acciones secundarias:
- Estados propios: (además de los comunes de la sección 4.6)
- Componentes comunes usados o nuevos:
- Excepciones a los estándares: (con su razón)
```

## 2. Principios

1. **La tarea decide la forma.** Un listado, un expediente y un horario no comparten estructura.
2. **Primero lo que requiere atención**; el detalle, cuando se pide.
3. **Un registro se edita a la vez.** No se abren varios formularios repetidos en una página.
4. **Consultar y modificar se distinguen.** Los formularios se abren al elegir una acción; no quedan abiertos en una vista de consulta.
5. **Nada se pierde en silencio.** Lo que falta guardar se señala y se confirma antes de descartarlo.
6. **Lenguaje de la oficina.** No se muestran códigos internos (`DEC-…`, `RF-…`) ni nombres técnicos.
7. **Sobriedad.** Color, sombra y animación comunican algo o no se usan.

## 3. Identidad visual

Los valores son tokens CSS en `:root` de `apps/web/src/index.css`. Un componente **no debe** escribir colores, tamaños de letra ni espaciados sueltos.

### 3.1. Color

| Token | Valor | Uso |
|---|---|---|
| `--azul-marino` | `#0f2747` | Barra superior, títulos |
| `--azul-marino-2` | `#173660` | Barra lateral |
| `--azul`, `--azul-hover` | `#1f56b3`, `#17458f` | Acción principal, enlaces, selección |
| `--azul-suave` | `#e8effa` | Fondo informativo o seleccionado |
| `--fondo`, `--superficie` | `#f3f6fa`, `#ffffff` | Página, tarjetas |
| `--borde` | `#d6dde8` | Separadores decorativos |
| `--borde-fuerte` | `#b7c2d3` (por oscurecer) | Borde de campos: debe llegar a 3:1; hoy da 1,8:1 |
| `--texto`, `--texto-suave` | `#18212f`, `#4a5668` | Texto, metadatos |
| `--exito`, `--aviso`, `--error` | `#126b3c`, `#8a4b06`, `#b3261e` | Estados, con su variante `-fondo` |
| `--foco` | `#f2b01e` | Foco sobre fondo oscuro |

- Rojo, ámbar y verde se reservan para estados, siempre con texto o icono.
- Los colores que distinguen materias o grupos en un horario son categóricos y no usan los de estado.
- No se usa un logotipo institucional mientras no se entregue uno autorizado.

### 3.2. Tipografía

Segoe UI y fuentes del sistema, sin descargas. Solo estos tamaños:

| Token | Tamaño | Uso |
|---|---|---|
| `--letra-xs` | 12 px | Etiquetas, encabezados de tabla |
| `--letra-s` | 13 px | Metadatos, ayudas |
| `--letra-m` | 14 px | Tablas, controles compactos |
| `--letra-base` | 16 px | Texto, campos |
| `--letra-l` | 20 px | Títulos de sección y de panel (`h2`) |
| `--letra-xl` | 24 px | Título de la pantalla (`h1`) |

El subtítulo `h3` usa 16 px en seminegrita. El documento imprimible tiene sus propias medidas.

### 3.3. Espacio, bordes y sombra

- **Espaciado:** `--esp-1` a `--esp-6` = 4, 8, 12, 16, 24 y 32 px. 8–12 px entre elementos relacionados, 24 px entre secciones.
- **Radios:** 6 px en controles y 10 px en tarjetas. Las etiquetas son redondeadas.
- **Sombra:** suave en tarjetas; marcada solo en lo que flota (panel lateral, sugerencias, menú).
- **Animación:** hasta 200 ms, y ninguna con `prefers-reduced-motion`.

### 3.4. Iconos

Un solo juego de línea: `componentes/Icono.tsx`. Acompañan al texto; un botón de solo icono debe tener nombre accesible.

## 4. Componentes

### 4.1. Catálogo

| Componente | Uso | Estado |
|---|---|---|
| `Cajon` | Panel lateral de edición o detalle | Disponible |
| `Pestanas` | Vistas de un mismo registro | Disponible |
| `Icono` | Iconos del sistema | Disponible |
| `Paginacion` | Listados paginados | Disponible |
| `MensajeError` | Error de la API con detalles | Disponible |
| `BuscadorDocentes` | Elegir docentes del directorio | Disponible |
| `Indicador` | Cifras de resumen, con enlace al listado que las explica | Disponible (`comunes.tsx`) |
| `EncabezadoPagina` | Título, contexto, volver y acción principal | Disponible |
| `TablaDatos` | Tabla con todos sus estados | Disponible |
| `BarraFiltros` | Búsqueda, filtros y filtros aplicados | Disponible |
| `EstadoVacio` | Sin registros o sin resultados | Disponible |
| `Etiqueta` | Estado con color y texto | Disponible |
| `Confirmacion` | Acciones irreversibles; reemplaza `window.confirm` | Disponible |
| `Notificacion` | Resultado de una operación | Disponible |
| `LineaDeTiempo` | Historial de actuaciones | Disponible |
| `Campo` | Etiqueta, control, ayuda y error | Disponible |
| `Datos` | Datos de consulta «etiqueta: valor» | Disponible |
| `CajonFormulario` | Acción de un registro en panel lateral, con aviso al descartar | Disponible |
| `useAvisoCambios`, `useFiltrosUrl`, `useNavegacionModulo` | Aviso de cambios sin registrar, filtros en la dirección y enlaces dentro del módulo | Disponible (`navegacion.tsx`) |

Un componente «por crear» se crea la primera vez que una pantalla lo necesite, con esta forma, y se marca aquí como disponible. **No debe** copiarse la estructura de otro módulo.

Un componente común debe: tener nombre y props en español con tipos explícitos; no conocer un módulo concreto ni llamar a la API; funcionar con teclado; contemplar sus estados, y tener prueba si tiene comportamiento.

### 4.2. Botones

- Un solo botón primario por vista o panel. «Buscar» y «Filtrar» son secundarios.
- El texto nombra la acción y el objeto: «Registrar oficio», no «Aceptar».
- El botón peligroso (rojo) es solo para anular, dar de baja o quitar, con confirmación si no puede deshacerse.
- Un botón deshabilitado explica la razón cerca. Mientras se envía, indica el progreso y no admite un segundo clic.

### 4.3. Formularios

- Hasta seis campos: panel lateral. Más campos o listas: página propia, por secciones.
- Dos columnas como máximo; el ancho corresponde al dato (una fecha no ocupa toda la fila).
- Todo campo tiene etiqueta visible; el texto de ejemplo no la reemplaza. Se marca lo opcional.
- El error se muestra junto a su campo y se conserva lo escrito. Los errores de la API se muestran sin suavizar.
- Si un valor ya existe en el sistema, se elige de una lista o buscador; no se vuelve a escribir.
- Las acciones quedan a la vista en formularios largos: primero la principal y después «Cancelar».
- Salir con cambios sin registrar pide confirmación.

### 4.4. Tablas y listados

- Filas de unos 44 px; una segunda línea solo si aporta.
- Encabezado fijo si la tabla se desplaza; números a la derecha; columnas vacías en todos los registros se omiten.
- Todo listado que pueda superar 20 registros se pagina y muestra el total.
- La búsqueda queda a la vista; con más de tres filtros, el resto se despliega. Los filtros aplicados se ven y se quitan de a uno.
- El nombre o el asunto abre el registro. Al volver se conservan filtro y página.

### 4.5. Tarjetas, paneles y modales

- **Tarjeta:** agrupa contenido relacionado. **No debe** usarse una por cada registro editable ni tarjetas dentro de tarjetas.
- **Panel lateral (`Cajon`):** crear o editar un elemento sin perder el contexto.
- **Modal centrado:** solo confirmaciones breves.
- Paneles y modales atrapan el foco, cierran con Escape y devuelven el foco al origen.

### 4.6. Estados comunes

Toda vista con datos debe contemplar:

| Estado | Presentación |
|---|---|
| Cargando | Indicador en el lugar del contenido, sin saltos |
| Vacío | Qué falta y, si tiene permiso, la acción para empezar |
| Sin resultados | Que el filtro no coincide y cómo quitarlo |
| Error | Mensaje real de la API y forma de reintentar |
| Sin permiso | No se ofrece la acción; si la API la rechaza, se explica |
| Solo lectura | Misma vista sin controles de edición |
| En proceso | Para trabajos largos (RNF-15): estado y resultado sin bloquear |

### 4.7. Notificaciones y avisos

- **Éxito:** breve, sin interrumpir, anunciado con `role="status"`.
- **Error:** permanece hasta resolverse, con `role="alert"`.
- **Aviso:** ámbar, con enlace a lo que lo causa.
- **Aclaración permanente** (por ejemplo, que el registro no es oficial): una línea discreta, una vez por pantalla. No se elimina al rediseñar: advierte sobre una decisión pendiente.

### 4.8. Gráficos

Solo si responden una pregunta mejor que una cifra o una tabla. Deben indicar periodo y fuente, distinguir dato real de estimación (RNF-13), no depender solo del color y tener una tabla equivalente.

### 4.9. Formatos

Fecha `dd/mm/aaaa`, hora de 24 horas `hh:mm`, y `—` para un dato ausente. Se usa `formato.ts`; no se formatea en cada módulo.

## 5. Patrones por tipo de tarea

| Patrón | Para | Estructura |
|---|---|---|
| **P1. Bandeja** | Encontrar y priorizar registros | Encabezado con acción, resumen de pendientes, filtros, tabla densa |
| **P2. Expediente** | Seguir un caso en el tiempo | Cabecera con indicadores y acciones; línea de tiempo al centro; datos, responsables y documentos al lado; acciones en panel lateral |
| **P3. Centro de planificación** | Administrar muchos elementos relacionados | Indicadores, explorador con filtros, edición de a uno en panel, vistas alternas en pestañas |
| **P4. Diagrama** | Explorar relaciones | Lienzo amplio; detalle al seleccionar; tabla equivalente en otra pestaña |
| **P5. Inicio** | Saber qué requiere atención | Pendientes por prioridad con enlace al registro, según los permisos |
| **P6. Revisión asistida** | Validar un resultado automático | Original y resultado lado a lado, con segmentos dudosos, corrección y confirmación humana |
| **P7. Alertas** | Atender avisos y estimaciones | Lista por prioridad, detalle con explicación, periodo y límites; registro de la atención humana |

### Aplicación por área

| Área | Patrón | Precisiones |
|---|---|---|
| Correspondencia (MOD-02, MOD-03) | P1, P2 | El historial es el contenido principal. Los indicadores se derivan; no hay una secuencia de estados aprobada |
| Solicitudes y casos especiales (MOD-04, MOD-05) | P1, P2 | La respuesta externa se distingue de la decisión interna. Cada temporada es una bandeja; el orden por PPA informa y no marca quién entra |
| Malla (MOD-08) | P1, P3, P4 | Sin interpretar las flechas ni las electivas |
| Oferta (MOD-06) | P3 | Implementación de referencia |
| Mesas y cursos (MOD-07) | P1, P3 | Sesiones en lista, editadas de a una; la vista previa acompaña al registro |
| Docentes y cobertura (MOD-09) | P1, P2 | Primero la situación y los grupos; la baja es una acción |
| Postulantes (MOD-10) | P1, P2 | CV solo para Dirección; sin puntuar ni ordenar por mérito |
| Cuentas (MOD-01) | P1 | Alta en panel; desactivación con confirmación |
| Inicio | P5 | Solo datos que la API ya entrega; un indicador nuevo requiere su RF |
| POA (MOD-11) | P1, P2, P6 | El análisis entre gestiones es la entrada. Lo leído se comprueba junto al PDF. Montos solo para Dirección; sin pronósticos |
| Memoria institucional (MOD-12) | P1, P2 | Pestañas por área; ver su ficha |
| OCR, importación y búsqueda (MOD-13, MOD-14) | P6, P1 | Original con zoom y giro. Confianza tal como la entregue el motor: **los umbrales y colores no están aprobados** |
| Tablero y reportes (MOD-16) | P5, P1 | Cada cifra con periodo, fuente y fecha. Un dato ausente dice «Sin datos», nunca cero. Cada área carga y falla por separado |
| Alertas y analítica (MOD-15, MOD-16) | P7 | Consultivas, de la más antigua a la más reciente. **No hay modelo, umbral ni semáforo aprobado** (DEC-T-006) |
| RPA (MOD-17) | P1, P6 | Ejecuciones con estado y errores; nada se publica sin revisión (DEC-T-007) |

Un patrón no habilita una función: el módulo se implementa cuando lo permiten el roadmap y las decisiones.

## 6. Adaptación y accesibilidad

### Pantallas

- **Deben** verse bien a 1366×768, 1600×900 y 1920×1080.
- **Deben** poder usarse a 420 px sin desplazamiento horizontal de la página. Una tabla o un diagrama puede desplazarse dentro de su recuadro.
- Se evita una doble barra de desplazamiento en la misma dirección.

### Accesibilidad (WCAG 2.1 AA)

- Contraste de 4,5:1 en texto y de 3:1 en bordes de campos, iconos y foco.
- Todo se usa con teclado, con foco visible y orden lógico. Al cambiar de pantalla, el foco pasa al título.
- Un solo `h1` por pantalla, sin saltar niveles.
- El color nunca es el único indicio. Los objetivos de clic miden al menos 24 px, salvo los enlaces dentro de un texto.
- Se usa HTML nativo antes que ARIA; unas pestañas son pestañas, no botones que lo parecen.

## 7. Lista de revisión visual (CA-16)

Se recorre en un navegador, con datos ficticios o de desarrollo autorizados y con cada perfil que use la pantalla. Cada punto queda **cumple**, **no aplica** o **pendiente**.

**Estructura**
- [ ] V1. Sigue el patrón definido en la ficha.
- [ ] V2. Se entiende qué requiere atención y cuál es la acción principal sin desplazarse, a 1366×768.
- [ ] V3. Un único `h1` y un único botón primario por vista.
- [ ] V4. No hay formularios repetidos ni abiertos en una vista de consulta.
- [ ] V5. Funciona con el volumen esperado: listas largas paginadas y con búsqueda.

**Interacción**
- [ ] V6. Estados de la sección 4.6 comprobados.
- [ ] V7. Salir con cambios sin registrar pide confirmación.
- [ ] V8. Las acciones irreversibles piden confirmación y todo resultado se comunica.
- [ ] V9. Volver conserva filtros y página.

**Consistencia**
- [ ] V10. Usa tokens y componentes comunes, sin estilos ni copias propias.
- [ ] V11. Fechas, textos y etiquetas según este documento; sin códigos internos.

**Adaptación y accesibilidad**
- [ ] V12. 1366, 1600, 1920 y 420 px sin desbordes.
- [ ] V13. Recorrido completo con teclado.
- [ ] V14. Contraste y nombres accesibles.

Una tarea con puntos pendientes no está `Lista`. El resultado se anota en el tracker (por ejemplo: «CA-16: V1–V14 cumplen; V9 no aplica»).

## 8. Deuda conocida y excepciones

Las pantallas anteriores al 2026-12-11 no se diseñaron con estos estándares. Al modificar una, se corrige lo que se toca y no se agrega deuda; su rediseño completo sigue el orden del [roadmap](../execution/IMPLEMENTATION_ROADMAP.md). **Una pantalla antigua no es modelo para una nueva.** Las referencias son Correspondencia (P1 y P2) y Oferta académica (P3).

Pendiente en la base común:

- **Resuelto el 2026-12-11:** direcciones propias, foco al título al cambiar de pantalla, aviso de cambios sin registrar (V7), tokens de letra y espaciado, `--borde-fuerte` con 3:1, y tablas, etiquetas y filtros comunes en los listados adaptados.
- **Pantallas con rediseño parcial:** Mesas y cursos conserva la edición de sesiones dentro del formulario (P3 propone tabla y edición de a una en panel lateral); Postulantes conserva su encabezado, tablas y botones «Ver»; Cartas de estudiantes y el estado del plan (`EstadoDelPlan`) mantienen su estructura. Tienen direcciones, migas donde se tocaron y aviso de cambios en los formularios de alta.
- **Malla (resuelto el 2026-12-12):** rediseñada con pestañas, edición de a una materia en panel lateral y diagrama a todo el ancho. El diagrama conserva su propio desplazamiento, como excepción justificada en la ficha FEAT-ACAD-001: nueve semestres no entran en pantalla con letra legible.
- **Solicitudes (resuelto el 2026-12-12):** rediseñada con las direcciones, tablas, filtros y paneles comunes.
- **Duplicación:** las etiquetas `etiqueta--activa/inactiva/alerta…` y la estructura de tabla manual siguen en las pantallas no adaptadas.

Una excepción se justifica en la ficha. Si se repite, se revisa este documento en lugar de acumular excepciones.
