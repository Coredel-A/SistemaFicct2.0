-- Incremento 4, etapa D (MOD-07): registro de mesa examinadora, mesa extraordinaria y curso de
-- verano como flujos distintos con el mismo formato de sesiones. FEAT-ACAD-001; RF-19 y CU-19
-- (parciales).
--
-- Migración aditiva: solo crea tablas nuevas y reutiliza la función de solo inserción de V7. No toca
-- tablas existentes ni depende de las tablas de solicitudes (Incremento 3).
--
-- Estructura técnica reversible (DEC-F-017 provisional; formato indicado por el usuario el
-- 2026-12-09), no reglas institucionales:
-- * mesa_curso: un registro por flujo (tipo), carrera, periodo indicado por la persona y versión de
--   malla de la que se toman las materias. Los tres tipos se consultan y registran por separado.
-- * mesa_curso_documento: documento que autoriza la mesa extraordinaria o el curso de verano. El
--   original se guarda fuera de la base de datos (DEC-T-002, ADR-012), igual que el de la malla.
-- * mesa_curso_version: cada versión de la lista. No hay estado "publicada" ni correlativo oficial.
--   Desde la versión 2 se exige el motivo del cambio. Una versión puede conservar el documento de
--   la anterior o referenciar uno nuevo del mismo registro.
-- * mesa_curso_sesion: materia de la malla, fecha, hora de inicio, hora de fin opcional, aula
--   opcional y a quién se dirige (todos o solo repitentes), tal como se indica. Ese dato se muestra;
--   el sistema no verifica quién puede inscribirse ni inscribe a nadie (la inscripción es en CPD).
--   El día de la semana no se guarda: se deriva de la fecha.
-- * mesa_curso_docente: docentes del directorio (MOD-09) elegidos explícitamente; no se copian de
--   la oferta (MOD-06).
-- * Todas las tablas son de solo inserción: un cambio se registra como versión nueva y las
--   anteriores se conservan.

CREATE TABLE mesa_curso (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo              VARCHAR(30)  NOT NULL
        CHECK (tipo IN ('MESA_EXAMINADORA', 'MESA_EXTRAORDINARIA', 'CURSO_VERANO')),
    carrera_codigo    VARCHAR(20)  NOT NULL,
    periodo           VARCHAR(20)  NOT NULL,
    malla_version_id  BIGINT       NOT NULL REFERENCES malla_version (id),
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT uq_mesa_curso_malla UNIQUE (id, malla_version_id)
);

CREATE TABLE mesa_curso_documento (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    mesa_curso_id        BIGINT       NOT NULL REFERENCES mesa_curso (id),
    nombre_original      VARCHAR(255) NOT NULL,
    formato              VARCHAR(20)  NOT NULL,
    tipo_contenido       VARCHAR(100) NOT NULL,
    tamano_bytes         BIGINT       NOT NULL CHECK (tamano_bytes > 0),
    sha256               CHAR(64)     NOT NULL,
    clave_almacenamiento VARCHAR(500) NOT NULL UNIQUE,
    registrado_en        TIMESTAMPTZ  NOT NULL,
    registrado_por_id    BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT uq_mesa_curso_documento UNIQUE (mesa_curso_id, id)
);

CREATE TABLE mesa_curso_version (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    mesa_curso_id     BIGINT       NOT NULL,
    malla_version_id  BIGINT       NOT NULL,
    numero            INTEGER      NOT NULL CHECK (numero > 0),
    documento_id      BIGINT,
    motivo_cambio     VARCHAR(500),
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT fk_mesa_curso_version_registro FOREIGN KEY (mesa_curso_id, malla_version_id)
        REFERENCES mesa_curso (id, malla_version_id),
    -- El documento debe pertenecer al mismo registro.
    CONSTRAINT fk_mesa_curso_version_documento FOREIGN KEY (mesa_curso_id, documento_id)
        REFERENCES mesa_curso_documento (mesa_curso_id, id),
    CONSTRAINT uq_mesa_curso_version_numero UNIQUE (mesa_curso_id, numero),
    CONSTRAINT uq_mesa_curso_version_malla UNIQUE (id, malla_version_id),
    CONSTRAINT ck_mesa_curso_version_motivo CHECK (numero = 1 OR motivo_cambio IS NOT NULL)
);

CREATE TABLE mesa_curso_sesion (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id       BIGINT       NOT NULL,
    malla_version_id BIGINT       NOT NULL,
    materia_id       BIGINT       NOT NULL,
    orden            INTEGER      NOT NULL CHECK (orden > 0),
    fecha            DATE         NOT NULL,
    hora_inicio      TIME         NOT NULL,
    hora_fin         TIME,
    aula             VARCHAR(100),
    aplica_a         VARCHAR(20)  NOT NULL CHECK (aplica_a IN ('TODOS', 'REPITENTES')),
    CONSTRAINT fk_mesa_curso_sesion_version FOREIGN KEY (version_id, malla_version_id)
        REFERENCES mesa_curso_version (id, malla_version_id),
    CONSTRAINT fk_mesa_curso_sesion_materia FOREIGN KEY (malla_version_id, materia_id)
        REFERENCES malla_materia (version_id, id),
    CONSTRAINT ck_mesa_curso_sesion_horas CHECK (hora_fin IS NULL OR hora_fin > hora_inicio),
    CONSTRAINT uq_mesa_curso_sesion_orden UNIQUE (version_id, orden),
    CONSTRAINT uq_mesa_curso_sesion_version_id UNIQUE (version_id, id)
);

CREATE TABLE mesa_curso_docente (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id BIGINT  NOT NULL,
    sesion_id  BIGINT  NOT NULL,
    orden      INTEGER NOT NULL CHECK (orden > 0),
    docente_id BIGINT  NOT NULL REFERENCES docente (id),
    CONSTRAINT fk_mesa_curso_docente_sesion FOREIGN KEY (version_id, sesion_id)
        REFERENCES mesa_curso_sesion (version_id, id),
    CONSTRAINT uq_mesa_curso_docente_orden UNIQUE (sesion_id, orden),
    CONSTRAINT uq_mesa_curso_docente_unico UNIQUE (sesion_id, docente_id)
);

CREATE INDEX ix_mesa_curso_periodo ON mesa_curso (tipo, carrera_codigo, periodo);
CREATE INDEX ix_mesa_curso_version_registro ON mesa_curso_version (mesa_curso_id, numero DESC);
CREATE INDEX ix_mesa_curso_sesion_version ON mesa_curso_sesion (version_id);
CREATE INDEX ix_mesa_curso_docente_version ON mesa_curso_docente (version_id);
CREATE INDEX ix_mesa_curso_docente_docente ON mesa_curso_docente (docente_id);

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['mesa_curso', 'mesa_curso_documento', 'mesa_curso_version',
                                  'mesa_curso_sesion', 'mesa_curso_docente']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_planificacion()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_planificacion()', tabla);
    END LOOP;
END;
$$;
