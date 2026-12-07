# ARCHITECTURE_SPRING_BOOT.md
# Arquitectura Objetivo y Estándares Técnicos del Backend Transaccional (`core-api`)

## 1. Propósito y Filosofía del Componente
El componente `core-api` es el **núcleo transaccional, orquestador y guardián de las reglas de negocio** del *Sistema Web de Gestión Administrativa con OCR, Alertas Predictivas, RPA y Asistente Inteligente para la Dirección de Carrera de Ingeniería en Sistemas (FICCT - UAGRM)*. Todos estos componentes forman parte de la arquitectura objetivo; su implementación se organizará por incrementos sin excluirlos del alcance.

### Principios Rectores:
1. **Monolito Modular por Dominio (DDD-Lite / Package-by-Feature):** Cada módulo funcional encapsula sus controladores, servicios, repositorios, entidades, DTOs y mappers.
2. **Topología en Estrella:** Es el único servicio que interactúa con PostgreSQL y el cliente web (`web-client`). Orquesta solicitudes a `ai-worker-api` y controla los permisos y datos que se le entregan.
3. **Cero Exposición de Entidades:** Ningún controlador REST expone entidades JPA directamente. Todo intercambio de datos se realiza mediante objetos de transferencia inmutables (`DTO` basados en `record` de Java 17).
4. **Soberanía Humana y Trazabilidad:** Los cambios críticos y resultados externos quedan auditados. AOP puede reducir código repetitivo, pero no sustituye eventos de dominio ni controles de acceso a la bitácora.

---

## 2. Stack Tecnológico Propuesto

* **Lenguaje:** Java LTS compatible con la versión de Spring Boot seleccionada; Java 17 es la línea base mínima propuesta.
* **Framework:** Spring Boot 3.x o versión estable compatible que se seleccione al iniciar la implementación. No fijar Spring Boot 3.2 como versión definitiva sin revisar su soporte vigente.
* **Persistencia:** Spring Data JPA / Hibernate 6.x.
* **Control de Versiones de BD:** Flyway (migraciones versionadas en `src/main/resources/db/migration`).
* **Seguridad:** Spring Security 6.x + `jjwt` (Java JWT 0.12+).
* **Mapeo:** MapStruct 1.5+.
* **Reducción de Boilerplate:** Lombok.
* **Cliente HTTP Interno:** `WebClient` o `RestClient`, según la versión elegida; el backend principal no necesita adoptar el modelo reactivo completo.
* **Documentación API:** SpringDoc OpenAPI 2.x (Swagger UI v3).
* **Validación:** Jakarta Bean Validation (`hibernate-validator`).

Las versiones concretas de Spring Security, JWT, Hibernate, MapStruct, SpringDoc y Flyway deben comprobarse como conjunto compatible cuando se cree el proyecto.

---

## 3. Estructura de Directorios Propuesta

Todo el código fuente debe ubicarse bajo el paquete base:  
`bo.edu.uagrm.ficct.sistemas.gestion`

```text
src/main/java/bo/edu/uagrm/ficct/sistemas/gestion/
│
├── config/                                # Configuraciones globales de Spring
│   ├── security/                          # SecurityFilterChain, JwtFilter, PasswordEncoder
│   ├── web/                               # WebMvcConfigurer, CORS, interceptores
│   ├── webclient/                         # Configuración WebClient para ai-worker-api
│   ├── swagger/                           # Configuración OpenAPI 3.0 / Swagger
│   └── async/                             # ThreadPoolTaskExecutor para tareas asíncronas
│
├── common/                                # Componentes transversales compartidos
│   ├── aop/                               # Anotación @Auditable y AuditoriaAspect
│   ├── dto/                               # ApiResponse<T>, PageResponse<T>, ErrorResponse
│   ├── exception/                         # GlobalExceptionHandler, excepciones personalizadas
│   └── util/                              # Clases de utilidad (fechas, hashing SHA-256)
│
└── modules/                               # Módulos Funcionales (Package-by-Feature)
    ├── auth/                              # Autenticación, usuarios, roles, permisos y bitácora
    ├── documental/                        # Correspondencia, documentos, expedientes y estados
    ├── academico/                         # Periodos, oferta presencial/virtual, grupos, cupos, docentes y mallas
    ├── institucional/                     # Titulados, investigaciones, POA, eventos y certificados
    ├── inteligencia/                      # Orquestador OCR, Búsqueda Avanzada/Semántica, Asistente
    ├── analitica/                         # Dashboard y alertas operativas/predictivas
    └── automatizacion/                    # Orquestación y monitor de ejecuciones RPA
```

`core-api` conserva los datos y la autorización. OCR, predicción, asistente y RPA se integran mediante contratos internos controlados; el asistente recibe únicamente datos que el usuario autenticado está autorizado a consultar. Los trabajos largos se registran y consultan por identificador. El mecanismo de cola y el almacenamiento documental aún deben seleccionarse.

La búsqueda estructurada y de texto completo puede comenzar en PostgreSQL. La búsqueda semántica puede incorporarse como parte del asistente mediante un índice vectorial (por ejemplo, `pgvector`) si una evaluación demuestra que mejora las búsquedas; motor, modelo de embeddings y política de actualización quedan por definir. El texto OCR solo se indexa después de su validación humana.

### Estructura de referencia por módulo:
La siguiente jerarquía es una convención para módulos que la necesiten; evitar crear capas o interfaces vacías en funciones pequeñas:

```text
modules/documental/
├── controller/       # Clases @RestController con prefijo de ruta /api/v1/...
├── service/          # Interfaces de servicio (contratos de lógica de negocio)
│   └── impl/         # Implementaciones @Service con demarcación @Transactional
├── repository/       # Interfaces Spring Data JPA (@Repository)
├── model/            # Entidades de base de datos (@Entity)
├── dto/              # Java 17 records para Request y Response
│   ├── request/      # DTOs de entrada con anotaciones Jakarta Validation
│   └── response/     # DTOs de salida inmutables
└── mapper/           # Interfaces MapStruct (@Mapper(componentModel = "spring"))
```

---

## 4. Estándares Detallados por Capa

### 4.1. Capa de Controladores (`controller`)
* Todo controlador debe llevar las anotaciones:
  * `@RestController`
  * `@RequestMapping("/api/v1/<recurso>")`
  * `@Tag(name = "...", description = "...")` para Swagger.
  * `@RequiredArgsConstructor` (inyección de dependencias por constructor).
* **Firma de Métodos:** Deben devolver siempre `ResponseEntity<ApiResponse<T>>`.
* **Validación Obligatoria:** Los DTOs de entrada deben validarse con `@Valid`.
* **Prohibición:** Ningún controlador debe inyectar repositorios directamente ni contener lógica de bifurcación de negocio (ifs, cálculos o mutaciones de estado).

```java
@RestController
@RequestMapping("/api/v1/tramites")
@RequiredArgsConstructor
@Tag(name = "Trámites Estudiantiles", description = "Gestión de expedientes y Máquina de Estados")
public class TramiteEstudiantilController {

    private final TramiteEstudiantilService tramiteService;

    @PostMapping("/{id}/transicion")
    @PreAuthorize("hasAnyAuthority('ROLE_DIRECTOR', 'ROLE_COORDINADOR', 'ROLE_AUXILIAR')")
    @Operation(summary = "Ejecutar transición de estado sobre un expediente")
    public ResponseEntity<ApiResponse<TramiteDetalleResponse>> ejecutarTransicion(
            @PathVariable Long id,
            @Valid @RequestBody TransicionTramiteRequest request,
            Authentication authentication) {

        UsuarioAutenticado usuario = (UsuarioAutenticado) authentication.getPrincipal();
        TramiteDetalleResponse response = tramiteService.ejecutarTransicion(id, request, usuario);
        
        return ResponseEntity.ok(ApiResponse.success("Transición ejecutada correctamente", response));
    }
}
```

La autorización debe verificarse tanto en el endpoint como en la operación de negocio. La lista de roles del ejemplo no sustituye la validación del permiso para una transición específica.

---

### 4.2. Capa de Transferencia de Datos (`dto`)
* **Uso exclusivo de `record` de Java 17:** Proporciona inmutabilidad nativa, getters automáticos, `equals`, `hashCode` y `toString` limpios.
* **Separación de Intenciones:** Siempre separar los modelos en `XRequest` y `XResponse`.
* **Anotaciones Jakarta Validation:** Todo request debe validar tipos y restricciones obligatorias.

```java
// DTO de Entrada (Request)
public record TransicionTramiteRequest(
    @NotBlank(message = "El estado destino es obligatorio")
    String estadoDestino,

    @NotBlank(message = "El comentario o dictamen es obligatorio")
    @Size(min = 10, max = 2000, message = "El comentario debe contener entre 10 y 2000 caracteres")
    String comentarioODictamen,

    Long documentoRespaldoId
) {}

// DTO de Salida (Response)
public record TramiteDetalleResponse(
    Long id,
    String codigoExpediente,
    String nombreEstudiante,
    String registroUniversitario,
    String tipoTramite,
    String estadoActual,
    OffsetDateTime fechaIngreso,
    LocalDate fechaSeguimiento,
    List<RequisitoPresentadoResponse> requisitos,
    List<HistorialEstadoResponse> historialTransiciones
) {}
```

Los valores admitidos para `estadoDestino` se validan contra el flujo configurado para el tipo de trámite y el actor autenticado, no contra una lista universal de estados. Las respuestas recibidas del campus, CPD u otra unidad se registran como actuaciones externas y no como decisiones internas del funcionario.

---

### 4.3. Capa de Servicios (`service` / `service.impl`)
* Las interfaces residen en `service/` y sus implementaciones en `service/impl/`.
* **Límites Transaccionales (`@Transactional`):**
  * La clase de implementación se anota con `@Transactional(readOnly = true)`.
  * Los métodos que ejecutan operaciones de escritura (`CREATE`, `UPDATE`, `DELETE`) se sobreescriben explícitamente con `@Transactional(rollbackFor = Exception.class)`.
* **Soberanía y flujos de estado:** Las reglas de negocio, permisos por acción y transiciones del proceso se verifican en esta capa. Cada tipo de trámite puede tener un flujo distinto y las respuestas externas se registran como tales.

```java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class TramiteEstudiantilServiceImpl implements TramiteEstudiantilService {

    private final TramiteEstudiantilRepository tramiteRepository;
    private final HistorialEstadosTramiteRepository historialRepository;
    private final TramiteMapper tramiteMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Auditable(modulo = "TRAMITES", accion = "STATE_CHANGE", entidad = "TramiteEstudiantil")
    public TramiteDetalleResponse ejecutarTransicion(Long tramiteId, TransicionTramiteRequest request, UsuarioAutenticado actor) {
        TramiteEstudiantil tramite = tramiteRepository.findById(tramiteId)
            .orElseThrow(() -> new ResourceNotFoundException("Trámite no encontrado con ID: " + tramiteId));

        String actual = tramite.getEstadoActual();
        String destino = request.estadoDestino();

        // Validar el flujo del tipo de trámite y el permiso específico del actor
        validarTransicion(tramite.getTipoTramite(), actual, destino, actor);

        // Actualizar estado del trámite
        tramite.setEstadoActual(destino);
        if (esEstadoTerminal(tramite.getTipoTramite(), destino)) {
            tramite.setFechaCierre(OffsetDateTime.now());
        }
        tramiteRepository.save(tramite);

        // Guardar historial inmutable de la transición
        HistorialEstadosTramite historial = HistorialEstadosTramite.builder()
            .tramite(tramite)
            .estadoAnterior(actual)
            .estadoNuevo(destino)
            .comentarioODictamen(request.comentarioODictamen())
            .usuarioId(actor.getId())
            .rolEnMomento(actor.getRol())
            .fechaTransicion(OffsetDateTime.now())
            .build();
        historialRepository.save(historial);

        return tramiteMapper.toDetalleResponse(tramite);
    }
}
```

---

### 4.4. Capa de Persistencia y Modelos (`model` / `repository`)
* **Entidades JPA:**
  * Uso de `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor` y `@Builder` de Lombok.
  * **PROHIBICIÓN ESTRICTA:** No usar `@Data` ni `@EqualsAndHashCode` en entidades JPA, ya que provocan bucles recursivos en relaciones bidireccionales y rompen el contrato de identidad de Hibernate.
  * Claves foráneas modeladas con `@ManyToOne(fetch = FetchType.LAZY)`.
* **Repositorios Spring Data:**
  * Extienden `JpaRepository<Entity, Long>` y `JpaSpecificationExecutor<Entity>` para filtros dinámicos.
  * Consultas personalizadas usan JPQL o `@Query(nativeQuery = true)` cuando se aprovechen extensiones nativas de PostgreSQL (como búsquedas `tsvector` o índices parciales).

```java
@Entity
@Table(name = "tramites_estudiantiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TramiteEstudiantil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo_expediente", nullable = false, unique = true, length = 50)
    private String codigoExpediente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Estudiante estudiante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tipo_tramite_id", nullable = false)
    private TipoTramite tipoTramite;

    @Column(name = "periodo_academico_codigo", nullable = false, length = 20)
    private String periodoAcademicoCodigo;

    @Column(name = "motivo_solicitud", nullable = false, columnDefinition = "TEXT")
    private String motivoSolicitud;

    @Column(name = "estado_actual", nullable = false, length = 30)
    private String estadoActual;

    @Column(name = "fecha_ingreso", nullable = false)
    private OffsetDateTime fechaIngreso;

    @Column(name = "fecha_seguimiento")
    private LocalDate fechaSeguimiento;

    @Column(name = "fecha_cierre")
    private OffsetDateTime fechaCierre;

    @Column(name = "registrado_por_usuario_id", nullable = false)
    private Long registradoPorUsuarioId;
}
```

---

### 4.5. Capa de Mapeo (`mapper`)
* Se utiliza **MapStruct** para evitar el copiado manual de propiedades:
```java
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface TramiteMapper {

    @Mapping(target = "nombreEstudiante", source = "estudiante.nombreCompleto")
    @Mapping(target = "registroUniversitario", source = "estudiante.registroUniversitario")
    @Mapping(target = "tipoTramite", source = "tipoTramite.nombre")
    TramiteDetalleResponse toDetalleResponse(TramiteEstudiantil entity);
}
```

---

## 5. Aspectos Transversales (`common/`)

### 5.1. Auditoría de operaciones (`@Auditable`)
Para registrar operaciones de forma consistente, se puede implementar una anotación y un aspecto AOP. La bitácora será de solo anexado para el uso ordinario de la aplicación; la inmutabilidad absoluta no se presume.

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {
    String modulo();
    String accion();
    String entidad();
}
```

El aspecto `AuditoriaAspect` captura automáticamente:
1. La IP del cliente (`HttpServletRequest`).
2. El usuario autenticado en el `SecurityContext`.
3. Los campos permitidos del estado anterior y nuevo; evitar serializar entidades completas que puedan incluir información personal o sensible.
4. Persiste en `bitacora_auditoria` los campos permitidos explícitamente, evitando contraseñas, tokens y contenido sensible innecesario.

La auditoría debe ser de solo anexado para las operaciones ordinarias de la aplicación y tener permisos de base de datos restringidos. `REQUIRES_NEW` puede ayudar a conservar ciertos intentos fallidos, pero no garantiza por sí solo inmutabilidad absoluta. Deben distinguirse intentos, operaciones exitosas y resultados externos recibidos.

### 5.2. Manejo Global de Excepciones (`GlobalExceptionHandler`)
Los errores esperables se convierten en respuestas API consistentes mediante una clase anotada con `@RestControllerAdvice`. Los errores inesperados se registran con un identificador de correlación y una respuesta genérica, sin exponer trazas ni datos internos:

```java
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(MethodArgumentNotValidException ex) {
        List<ErrorItem> errors = ex.getBindingResult().getFieldErrors().stream()
            .map(err -> new ErrorItem(err.getField(), err.getDefaultMessage()))
            .toList();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.validationError("Error de validación en la solicitud", errors));
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessRule(BusinessRuleException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error(ex.getMessage(), HttpStatus.CONFLICT.value()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error(ex.getMessage(), HttpStatus.NOT_FOUND.value()));
    }
}
```

---

## 6. Cliente HTTP Interno (`WebClient` hacia `ai-worker-api`)

Para comunicarse con los servicios especializados de Python:
* Se configura un cliente HTTP interno para contratos controlados de OCR, predicción, asistente y RPA.
* La autenticación de servicio y los secretos se gestionan de forma segura. Una cabecera compartida puede ser defensa adicional, no el único control de acceso.
* **Timeouts:** Las llamadas interactivas tendrán límites adecuados a consultas breves. Los trabajos largos devolverán un identificador y se consultará su estado por separado.
* **Manejo de Reintentos:** Reintentar solo errores transitorios cuando la operación sea idempotente o use una clave de idempotencia; no duplicar trámites ni ejecuciones.
* **Trabajos:** El registro, estado, resultado y error de los trabajos se expondrán a través del backend. La tecnología de cola y la forma de desplegar los workers quedan por definir.

---

## 7. Pruebas y Control de Calidad Obligatorio
Antes de dar por completado un módulo en `core-api`, la IA debe verificar:
1. **Pruebas Unitarias (JUnit 5 + Mockito):** Cobertura de la lógica de negocio y validación de transiciones de estado en la capa `service`.
2. **Pruebas de Integración (MockMvc + Testcontainers PostgreSQL):** Pruebas de endpoints REST asegurados con roles JWT y persistencia real.
3. **Comando de Verificación:**  
   `./mvnw clean test` (debe compilar y pasar con 0 fallos).
