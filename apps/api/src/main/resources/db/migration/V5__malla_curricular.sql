-- Incremento 4, etapa A (MOD-08): malla curricular versionada. FEAT-ACAD-001; RF-20 (parcial);
-- CU-18 (parcial: malla) y CU-20 (parcial: consulta de versiones).
--
-- Migración aditiva: solo crea tablas y funciones nuevas; no toca tablas existentes ni depende de
-- las tablas de solicitudes (Incremento 3).
--
-- Criterios aplicados (no son reglas institucionales):
-- * No se carga ninguna malla: la fuente oficial, su vigencia y las carreras incluidas están
--   pendientes (DEC-F-023). Toda versión la registra una persona e indica su fuente.
-- * Una versión es inmutable: se registra completa (materias y relaciones) en una sola operación;
--   un cambio o una corrección se registra como versión nueva, que puede tomar otra como base.
--   Así, la versión aplicada a periodos anteriores no cambia retroactivamente.
-- * La carrera es texto (código y nombre) porque el catálogo oficial de carreras no está definido.
-- * La versión no se marca como "vigente" ni "publicada": las reglas de publicación están
--   pendientes. Solo se guarda la vigencia declarada por la fuente, si se conoce.
-- * Electivas: se marcan como electivas y opcionalmente con una etiqueta de agrupación tal como la
--   presenta la fuente. No se registran cuántas deben elegirse, créditos ni equivalencias.
-- * Relaciones: se guardan las relaciones de prerrequisito representadas en la fuente (de la
--   materia requerida a la materia que la requiere). Su semántica exacta (simultaneidad,
--   alternativas, correquisitos, excepciones) está pendiente; el sistema no las aplica ni valida
--   inscripciones con ellas.

CREATE TABLE malla_version (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    carrera_codigo    VARCHAR(20)   NOT NULL,
    carrera_nombre    VARCHAR(200)  NOT NULL,
    plan_codigo       VARCHAR(40),
    numero            INTEGER       NOT NULL CHECK (numero > 0),
    fuente            VARCHAR(500)  NOT NULL,
    vigente_desde     DATE,
    observacion       VARCHAR(1000),
    basada_en_id      BIGINT        REFERENCES malla_version (id),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id),
    CONSTRAINT uq_malla_version UNIQUE (carrera_codigo, numero)
);

CREATE TABLE malla_materia (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id     BIGINT        NOT NULL REFERENCES malla_version (id),
    orden          INTEGER       NOT NULL CHECK (orden > 0),
    sigla          VARCHAR(20)   NOT NULL,
    nombre         VARCHAR(200)  NOT NULL,
    -- Semestre de ubicación en el plan (no es el periodo en que se abre la materia). Puede faltar
    -- solo en electivas que la fuente no ubica en un semestre.
    semestre       SMALLINT      CHECK (semestre IS NULL OR semestre > 0),
    electiva       BOOLEAN       NOT NULL DEFAULT FALSE,
    grupo_electivo VARCHAR(100),
    CONSTRAINT ck_malla_materia_semestre CHECK (semestre IS NOT NULL OR electiva),
    CONSTRAINT ck_malla_materia_grupo_electivo CHECK (grupo_electivo IS NULL OR electiva),
    CONSTRAINT uq_malla_materia_sigla UNIQUE (version_id, sigla),
    CONSTRAINT uq_malla_materia_orden UNIQUE (version_id, orden),
    -- Permite que las relaciones exijan que ambas materias pertenezcan a la misma versión.
    CONSTRAINT uq_malla_materia_version_id UNIQUE (version_id, id)
);

CREATE TABLE malla_relacion (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id         BIGINT        NOT NULL REFERENCES malla_version (id),
    tipo               VARCHAR(20)   NOT NULL CHECK (tipo IN ('PRERREQUISITO')),
    -- Materia requerida (origen de la flecha) y materia que la requiere (destino).
    materia_origen_id  BIGINT        NOT NULL,
    materia_destino_id BIGINT        NOT NULL,
    nota               VARCHAR(500),
    CONSTRAINT fk_malla_relacion_origen FOREIGN KEY (version_id, materia_origen_id)
        REFERENCES malla_materia (version_id, id),
    CONSTRAINT fk_malla_relacion_destino FOREIGN KEY (version_id, materia_destino_id)
        REFERENCES malla_materia (version_id, id),
    CONSTRAINT ck_malla_relacion_distintas CHECK (materia_origen_id <> materia_destino_id),
    CONSTRAINT uq_malla_relacion UNIQUE (version_id, tipo, materia_origen_id, materia_destino_id)
);

CREATE INDEX ix_malla_version_carrera ON malla_version (carrera_codigo, numero DESC);
CREATE INDEX ix_malla_materia_version ON malla_materia (version_id);
CREATE INDEX ix_malla_relacion_version ON malla_relacion (version_id);

-- Solo inserción: la base de datos rechaza UPDATE, DELETE y TRUNCATE en las tres tablas.
CREATE FUNCTION rechazar_cambio_malla() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'La malla curricular es de solo inserción (%): registre una versión nueva', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['malla_version', 'malla_materia', 'malla_relacion']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_malla()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_malla()', tabla);
    END LOOP;
END;
$$;
