-- Incremento 3 (primer recorrido): solicitudes estudiantiles (MOD-04) y casos especiales académicos
-- (MOD-05). FEAT-SOL-001; RF-09, RF-10, RF-11 (parcial), RF-14, RF-15, RF-16 (parcial), RF-24;
-- CU-09, CU-12, CU-13 (parcial), CU-14, CU-15, CU-16 (parcial), CU-34.
--
-- Migración aditiva: solo crea tablas, funciones y datos iniciales; no toca tablas existentes.
--
-- Criterios aplicados (no son reglas institucionales):
-- * Las solicitudes las registra el personal interno; no hay cuentas de estudiantes (DEC-F-001).
-- * Nada se borra físicamente. Solicitud, historial, materias, adjuntos, versiones de requisitos,
--   historial de parámetros y cupos de referencia son de solo inserción. Las reglas de corrección
--   de una solicitud no están definidas, por lo que sus datos no se modifican.
-- * Cada solicitud guarda la versión del catálogo de requisitos aplicable a su fecha de recepción
--   (DEC-F-006) y el valor del límite de materias vigente al registrarla (DEC-F-003); ninguna de las
--   dos se reescribe después.
-- * No hay estados manuales ni transiciones (DEC-T-005 pendiente): el historial guarda hechos.
-- * Derivaciones y respuestas externas (CPD/campus) son eventos con unidad externa, fecha y
--   evidencia opcional; el resultado comunicado se guarda como texto literal, sin interpretarlo
--   como decisión de la Dirección ni del sistema (DEC-F-007 pendiente).
-- * Ninguna columna decide admisión, rechazo ni prioridad. El PPA es solo un dato de referencia
--   (DEC-F-002, DEC-F-016).

-- Tipos de trámite: etiquetas provisionales tomadas de la especificación (sección 3.3); los
-- nombres oficiales siguen pendientes de confirmación. Solo se cambian con una migración revisada.
CREATE TABLE tipo_tramite (
    codigo        VARCHAR(40)   PRIMARY KEY,
    nombre        VARCHAR(200)  NOT NULL,
    caso_especial BOOLEAN       NOT NULL DEFAULT FALSE,
    habilitado    BOOLEAN       NOT NULL,
    nota          VARCHAR(1000)
);

INSERT INTO tipo_tramite (codigo, nombre, caso_especial, habilitado, nota) VALUES
    ('CAMBIO_CARRERA', 'Cambio de carrera', FALSE, TRUE,
     'Etiqueta provisional; requisitos y pasos por validar (DEC-F-006).'),
    ('CARRERA_PARALELA', 'Carrera paralela', FALSE, TRUE,
     'Etiqueta provisional; requisitos y pasos por validar (DEC-F-006).'),
    ('CAMBIO_RESIDENCIA', 'Cambio de residencia', FALSE, TRUE,
     'Etiqueta provisional; requisitos y pasos por validar (DEC-F-006).'),
    ('TRASPASO', 'Traspaso', FALSE, TRUE,
     'Etiqueta provisional; requisitos y pasos por validar (DEC-F-006).'),
    ('CASO_ESPECIAL_ACADEMICO', 'Caso especial académico', TRUE, TRUE,
     'Se reciben todas las solicitudes; la comparación por PPA y cupos es solo apoyo (DEC-F-016).'),
    ('EXENCION_CUP_PSA', 'Exención de pruebas de ingreso CUP/PSA', FALSE, FALSE,
     'No habilitado: falta validar formulario vigente, elegibilidad, documentos y autoridad (DEC-F-008).');

-- Catálogo versionado de requisitos por tipo de trámite (RF-10, CU-13). Una versión es inmutable:
-- un cambio se registra como versión nueva. Distingue requisito base (universitario) y local; la
-- obligatoriedad y quién puede omitir un requisito siguen pendientes (DEC-F-006), por lo que no
-- se registran ni se aplican.
CREATE TABLE requisitos_version (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo_tramite      VARCHAR(40)   NOT NULL REFERENCES tipo_tramite (codigo),
    numero            INTEGER       NOT NULL CHECK (numero > 0),
    fuente            VARCHAR(500)  NOT NULL,
    vigente_desde     DATE          NOT NULL,
    observacion       VARCHAR(1000),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id),
    CONSTRAINT uq_requisitos_version UNIQUE (tipo_tramite, numero)
);

CREATE TABLE requisito (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id  BIGINT        NOT NULL REFERENCES requisitos_version (id),
    orden       INTEGER       NOT NULL CHECK (orden > 0),
    descripcion VARCHAR(1000) NOT NULL,
    origen      VARCHAR(10)   NOT NULL CHECK (origen IN ('BASE', 'LOCAL')),
    CONSTRAINT uq_requisito_orden UNIQUE (version_id, orden)
);

-- Solicitud registrada por el personal interno (RF-09, CU-09). Persona: solo nombre y registro
-- universitario (opcional), lo mínimo para identificarla. El periodo es texto libre porque aún no
-- existe el catálogo de periodos (Incremento 4).
CREATE TABLE solicitud (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo_tramite            VARCHAR(40)   NOT NULL REFERENCES tipo_tramite (codigo),
    estudiante_nombre       VARCHAR(300)  NOT NULL,
    estudiante_registro     VARCHAR(30),
    periodo                 VARCHAR(20)   NOT NULL,
    fecha_recepcion         DATE          NOT NULL,
    descripcion             VARCHAR(4000),
    requisitos_version_id   BIGINT REFERENCES requisitos_version (id),
    -- Solo casos especiales: PPA de referencia (escala técnica 0–100) y límite aplicado al registrar.
    ppa                     NUMERIC(5, 2) CHECK (ppa IS NULL OR (ppa >= 0 AND ppa <= 100)),
    limite_materias_id      BIGINT,
    creado_en               TIMESTAMPTZ   NOT NULL,
    creado_por_id           BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX idx_solicitud_creado_en ON solicitud (creado_en DESC);
CREATE INDEX idx_solicitud_tipo_periodo ON solicitud (tipo_tramite, periodo);

-- Materias solicitadas en un caso especial (texto; aún no hay catálogo de materias).
CREATE TABLE solicitud_materia (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    solicitud_id BIGINT       NOT NULL REFERENCES solicitud (id),
    orden        INTEGER      NOT NULL CHECK (orden > 0),
    materia      VARCHAR(100) NOT NULL,
    grupo        VARCHAR(20),
    CONSTRAINT uq_solicitud_materia_orden UNIQUE (solicitud_id, orden)
);

CREATE INDEX idx_solicitud_materia ON solicitud_materia (solicitud_id);

CREATE TABLE solicitud_adjunto (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    solicitud_id         BIGINT       NOT NULL REFERENCES solicitud (id),
    nombre_original      VARCHAR(255) NOT NULL,
    formato              VARCHAR(10)  NOT NULL,
    tipo_contenido       VARCHAR(150) NOT NULL,
    tamano_bytes         BIGINT       NOT NULL CHECK (tamano_bytes > 0),
    sha256               CHAR(64)     NOT NULL,
    clave_almacenamiento VARCHAR(200) NOT NULL UNIQUE,
    cargado_en           TIMESTAMPTZ  NOT NULL,
    cargado_por_id       BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX idx_solicitud_adjunto ON solicitud_adjunto (solicitud_id);

-- Historial de la solicitud. unidad_externa es el destino de una derivación o el origen de una
-- respuesta externa; resultado_comunicado es el texto tal como lo comunicó esa unidad.
CREATE TABLE solicitud_actuacion (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    solicitud_id         BIGINT        NOT NULL REFERENCES solicitud (id),
    tipo                 VARCHAR(40)   NOT NULL CHECK (tipo IN (
                             'REGISTRO', 'OBSERVACION', 'ACTUACION', 'DOCUMENTO_AGREGADO',
                             'DERIVACION_EXTERNA', 'RESPUESTA_EXTERNA')),
    fecha_evento         DATE,
    descripcion          VARCHAR(4000),
    unidad_externa       VARCHAR(300),
    resultado_comunicado VARCHAR(1000),
    derivacion_id        BIGINT REFERENCES solicitud_actuacion (id),
    adjunto_id           BIGINT REFERENCES solicitud_adjunto (id),
    correspondencia_id   BIGINT REFERENCES correspondencia (id),
    registrado_en        TIMESTAMPTZ   NOT NULL,
    registrado_por_id    BIGINT        NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_solicitud_evento_externo CHECK (
        tipo NOT IN ('DERIVACION_EXTERNA', 'RESPUESTA_EXTERNA')
        OR (unidad_externa IS NOT NULL AND fecha_evento IS NOT NULL)),
    CONSTRAINT ck_solicitud_resultado_solo_respuesta CHECK (
        (resultado_comunicado IS NULL AND derivacion_id IS NULL) OR tipo = 'RESPUESTA_EXTERNA')
);

CREATE INDEX idx_solicitud_actuacion ON solicitud_actuacion (solicitud_id, id);

-- Historial de parámetros configurables (RF-14, CU-14). Cada cambio es una fila nueva con valor,
-- vigencia, motivo, actor y fecha; el valor vigente es el de mayor vigente_desde ya alcanzado.
CREATE TABLE parametro_historial (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    clave             VARCHAR(60)   NOT NULL CHECK (clave IN ('CASOS_ESPECIALES_LIMITE_MATERIAS')),
    valor             INTEGER       NOT NULL CHECK (valor > 0),
    vigente_desde     DATE          NOT NULL,
    motivo            VARCHAR(1000) NOT NULL,
    fuente            VARCHAR(500),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    -- Nulo solo en el valor inicial de esta migración (no lo registró una persona usuaria).
    registrado_por_id BIGINT REFERENCES usuarios (id)
);

CREATE INDEX idx_parametro_clave_vigencia ON parametro_historial (clave, vigente_desde DESC, id DESC);

ALTER TABLE solicitud
    ADD CONSTRAINT fk_solicitud_limite_materias
        FOREIGN KEY (limite_materias_id) REFERENCES parametro_historial (id);

-- Valor provisional inicial confirmado como criterio de trabajo (DEC-F-003): cinco materias, solo
-- para casos especiales académicos. Sin normativa identificada; Dirección puede cambiarlo con
-- historial.
INSERT INTO parametro_historial (clave, valor, vigente_desde, motivo, fuente, registrado_en)
VALUES ('CASOS_ESPECIALES_LIMITE_MATERIAS', 5, DATE '2026-12-08',
        'Valor provisional inicial; no hay normativa explícita identificada (DEC-F-003).',
        'Reunión con autoridades del 7-dic-2026 (DEC-F-003)', TIMESTAMPTZ '2026-12-08 00:00:00+00');

-- Cupos disponibles de referencia por periodo, materia y grupo (RF-16 parcial, CU-16). Fuente,
-- unidad y validador de cada valor siguen pendientes (DEC-F-004): se exige registrar el origen. El
-- valor vigente es el último registrado para la misma combinación.
CREATE TABLE cupo_referencia (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    periodo           VARCHAR(20)   NOT NULL,
    materia           VARCHAR(100)  NOT NULL,
    grupo             VARCHAR(20),
    cupos_disponibles INTEGER       NOT NULL CHECK (cupos_disponibles >= 0),
    origen            VARCHAR(500)  NOT NULL,
    observacion       VARCHAR(1000),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX idx_cupo_referencia_periodo ON cupo_referencia (periodo, upper(materia), id DESC);

-- Solo inserción en todas las tablas de este incremento (los tipos de trámite solo cambian por
-- migración y tampoco se borran).
CREATE FUNCTION rechazar_cambio_solicitudes() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'Los registros de solicitudes y casos especiales son de solo inserción (%): no se modifican ni se borran', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY['solicitud', 'solicitud_materia', 'solicitud_adjunto',
        'solicitud_actuacion', 'requisitos_version', 'requisito', 'parametro_historial',
        'cupo_referencia']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_solicitudes()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_solicitudes()', tabla);
    END LOOP;
END;
$$;

CREATE TRIGGER trg_tipo_tramite_sin_borrado BEFORE DELETE ON tipo_tramite
    FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_solicitudes();
CREATE TRIGGER trg_tipo_tramite_sin_truncate BEFORE TRUNCATE ON tipo_tramite
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_solicitudes();
