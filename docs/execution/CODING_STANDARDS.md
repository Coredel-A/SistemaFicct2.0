# CODING_STANDARDS.md
# Estándares Unificados de Código y Convenciones de Desarrollo

## 0. Aplicabilidad

Estos estándares fijan prácticas de calidad, no versiones ni librerías definitivas. El stack objetivo es React/TypeScript, backend Spring Boot/Java, PostgreSQL y un servicio especializado Python cuando corresponda; las versiones y dependencias se fijarán en decisiones aceptadas y manifiestos del proyecto. Ninguna regla de este documento autoriza asumir un flujo de negocio o permiso pendiente.

## 1. Convenciones Globales y Git Commits

### 1.1. Convención de Commits (Conventional Commits 1.0)
Todos los mensajes de confirmación en Git generados por desarrolladores o agentes de IA deben respetar el formato:
```text
<tipo>(<alcance>): <descripción corta en imperativo>
```
* `feat`: Nueva funcionalidad (ej. `feat(tramites): implementar transicion de estado en state machine`).
* `fix`: Corrección de bug (ej. `fix(ocr): corregir rotacion de matriz en deskewing`).
* `docs`: Cambios en especificaciones o documentación (ej. `docs(api): actualizar contrato de ocr`).
* `test`: Adición o refactorización de pruebas (ej. `test(auth): agregar prueba unitaria de transferencia`).
* `refactor`: Cambio de código sin alterar comportamiento (ej. `refactor(db): optimizar indices en bitacora`).

---

## 2. Estándares en Backend Java (`core-api`)

* **Guía Base:** Google Java Style Guide.
* **Nomenclatura:**
  * Clases e Interfaces: `UpperCamelCase` (`TramiteEstudiantilService`, `JwtTokenProvider`).
  * Métodos y Variables: `lowerCamelCase` (`calcularDeficitCupos`, `fechaRegistro`).
  * Constantes: `UPPER_SNAKE_CASE` (`MAX_LOGIN_ATTEMPTS`, `DEFAULT_PAGE_SIZE`).
* **Reglas Específicas de Spring Boot:**
  * Inyección de dependencias **exclusivamente por constructor** mediante `@RequiredArgsConstructor` de Lombok (nunca con `@Autowired` en campos).
  * Usar DTOs explícitos en contratos de API; seleccionar su forma según la versión de Java aprobada.
  * Prohibido el uso de `@Data` en entidades JPA; utilizar explícitamente `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor`, `@Builder`.
  * Definir límites transaccionales en los servicios que coordinan cambios relacionados; aplicar la política de rollback conforme al framework y al caso.

---

## 3. Estándares en Servicio Python (`ai-worker-api`)

* **Guía Base:** PEP-8 con formateador `Black` y linter `Ruff`.
* **Tipado:** Las anotaciones deben ser claras y compatibles con la versión de Python finalmente seleccionada:
  ```python
  def preprocess_image(image_bytes: bytes, dpi: int = 300) -> np.ndarray:
  ```
* **Nomenclatura:**
  * Módulos y funciones: `snake_case` (`extract_text_from_pdf`, `deskew_image`).
  * Clases: `PascalCase` (`OcrEngine`, `RandomForestTrainer`).
* **Trabajo intensivo:** Evitar bloquear el event loop o las solicitudes interactivas. Elegir ejecución en proceso, cola, pool u otro mecanismo según el trabajo; `asyncio.to_thread(...)` no es una exigencia universal.

---

## 4. Estándares en Frontend React / TypeScript (`web-client`)

* **Tipado Estricto:** Prohibido el uso de `any` (utilizar `unknown` con *type guards* si el tipo es dinámico).
* **Nomenclatura:**
  * Componentes y Páginas: `PascalCase` (`DualOcrViewer.tsx`, `TramiteDetailPage.tsx`).
  * Hooks personalizados: `camelCase` con prefijo `use` (`useTramitesQuery.ts`).
  * Stores: seguir el patrón de gestión de estado que se seleccione para el proyecto.
* **Estructura de Componentes:** Componentes funcionales pequeños con tipado explícito de `props`:
  ```tsx
  interface StatusBadgeProps {
    status: EstadoDelProceso;
  }
  export const StatusBadge = ({ status }: StatusBadgeProps) => { ... };
  ```

---

## 5. Estándares en Base de Datos PostgreSQL

* **Nomenclatura SQL:**
  * Tablas: `snake_case` en **plural** (`tramites_estudiantiles`, `procesos_ocr`).
  * Columnas: `snake_case` en **singular** (`id`, `codigo_expediente`, `fecha_creacion`).
  * Palabras clave de SQL en **MAYÚSCULAS** (`SELECT`, `INSERT`, `CREATE TABLE`, `WHERE`).
  * Llaves primarias: siempre llamadas `id` de tipo `BIGSERIAL` o `BIGINT`.
  * Claves foráneas: `<tabla_en_singular>_id` (ej. `estudiante_id`, `usuario_id`).
