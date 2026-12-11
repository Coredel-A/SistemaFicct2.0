-- Incremento 4 (MOD-06, MOD-07 y MOD-09): estados de los planes, documentos de la oferta, materias
-- compartidas, cartas de mesa extraordinaria y cobertura docente. FEAT-ACAD-001; RF-17 a RF-19 y
-- CU-17 a CU-19 (parciales). Base provisional indicada por el usuario el 2026-12-11.
--
-- Migración no destructiva: crea tablas de solo inserción y quita la obligación de fecha y hora en
-- las sesiones (el curso de verano se propone sin horario; la API lo sigue exigiendo en las mesas).
--
-- * planificacion_documento: PDF originales; el archivo se guarda fuera de la base de datos.
-- * planificacion_estado: historial de estados de una versión de mesa o curso, o de una oferta. Sin
--   eventos, el estado es BORRADOR. Un cambio es un evento nuevo; nada se sobrescribe.
-- * oferta_documento: cronograma y autorización de una oferta.
-- * oferta_grupo_compartido: grupo compartido con otra unidad y quién lo dicta.
-- * mesa_extraordinaria_carta: carta con que un estudiante pide la mesa; solo nombre y registro. No
--   es un registro central de estudiantes ni verifica si le corresponde la mesa.
-- * cobertura_docente y su historial: interinato, suplencia o año sabático sobre un grupo de una
--   oferta, que no se modifica. Sin eventos, el estado es POR_CUBRIR.

ALTER TABLE mesa_curso_sesion ALTER COLUMN fecha DROP NOT NULL;
ALTER TABLE mesa_curso_sesion ALTER COLUMN hora_inicio DROP NOT NULL;

CREATE TABLE planificacion_documento (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre_original      VARCHAR(255) NOT NULL,
    tamano_bytes         BIGINT       NOT NULL CHECK (tamano_bytes > 0),
    sha256               CHAR(64)     NOT NULL,
    clave_almacenamiento VARCHAR(500) NOT NULL UNIQUE,
    registrado_en        TIMESTAMPTZ  NOT NULL,
    registrado_por_id    BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE TABLE planificacion_estado (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    mesa_version_id   BIGINT       REFERENCES mesa_curso_version (id),
    oferta_id         BIGINT       REFERENCES oferta_version (id),
    secuencia         INTEGER      NOT NULL CHECK (secuencia > 0),
    estado            VARCHAR(20)  NOT NULL
        CHECK (estado IN ('EN_ESPERA', 'ACEPTADO', 'OBSERVADO', 'RECHAZADO')),
    observacion       VARCHAR(1000),
    documento_id      BIGINT       UNIQUE REFERENCES planificacion_documento (id),
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_planificacion_estado_sujeto CHECK (num_nonnulls(mesa_version_id, oferta_id) = 1),
    CONSTRAINT ck_planificacion_estado_aceptado
        CHECK (estado <> 'ACEPTADO' OR documento_id IS NOT NULL),
    CONSTRAINT uq_planificacion_estado_mesa UNIQUE (mesa_version_id, secuencia),
    CONSTRAINT uq_planificacion_estado_oferta UNIQUE (oferta_id, secuencia)
);

CREATE TABLE oferta_documento (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    oferta_id    BIGINT      NOT NULL REFERENCES oferta_version (id),
    tipo         VARCHAR(20) NOT NULL CHECK (tipo IN ('CRONOGRAMA', 'AUTORIZACION')),
    documento_id BIGINT      NOT NULL UNIQUE REFERENCES planificacion_documento (id)
);

CREATE INDEX ix_oferta_documento_oferta ON oferta_documento (oferta_id);

CREATE TABLE oferta_grupo_compartido (
    grupo_id BIGINT       PRIMARY KEY REFERENCES oferta_grupo (id),
    unidad   VARCHAR(200) NOT NULL,
    dicta    VARCHAR(20)  NOT NULL CHECK (dicta IN ('ESTA_CARRERA', 'OTRA_UNIDAD'))
);

CREATE TABLE mesa_extraordinaria_carta (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    estudiante_nombre   VARCHAR(200) NOT NULL,
    estudiante_registro VARCHAR(20)  NOT NULL,
    fecha               DATE         NOT NULL,
    documento_id        BIGINT       NOT NULL UNIQUE REFERENCES planificacion_documento (id),
    registrado_en       TIMESTAMPTZ  NOT NULL,
    registrado_por_id   BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_mesa_extraordinaria_carta_fecha ON mesa_extraordinaria_carta (fecha DESC, id DESC);

CREATE TABLE cobertura_docente (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo               VARCHAR(20)  NOT NULL
        CHECK (tipo IN ('INTERINATO', 'SUPLENCIA', 'ANIO_SABATICO')),
    grupo_id           BIGINT       NOT NULL REFERENCES oferta_grupo (id),
    docente_ausente_id BIGINT       REFERENCES docente (id),
    desde              DATE         NOT NULL,
    hasta              DATE,
    nota               VARCHAR(1000),
    registrado_en      TIMESTAMPTZ  NOT NULL,
    registrado_por_id  BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_cobertura_docente_fechas CHECK (hasta IS NULL OR hasta >= desde),
    CONSTRAINT ck_cobertura_docente_ausente
        CHECK (tipo = 'INTERINATO' OR docente_ausente_id IS NOT NULL)
);

CREATE TABLE cobertura_docente_estado (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cobertura_id      BIGINT       NOT NULL REFERENCES cobertura_docente (id),
    secuencia         INTEGER      NOT NULL CHECK (secuencia > 0),
    estado            VARCHAR(20)  NOT NULL
        CHECK (estado IN ('POR_CUBRIR', 'PROPUESTO', 'DESIGNADO', 'FINALIZADO')),
    reemplazo_id      BIGINT       REFERENCES docente (id),
    observacion       VARCHAR(1000),
    documento_id      BIGINT       UNIQUE REFERENCES planificacion_documento (id),
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_cobertura_estado_reemplazo
        CHECK (estado NOT IN ('PROPUESTO', 'DESIGNADO') OR reemplazo_id IS NOT NULL),
    CONSTRAINT ck_cobertura_estado_resolucion
        CHECK (estado <> 'DESIGNADO' OR documento_id IS NOT NULL),
    CONSTRAINT uq_cobertura_estado UNIQUE (cobertura_id, secuencia)
);

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['planificacion_documento', 'planificacion_estado',
                                  'oferta_documento', 'oferta_grupo_compartido',
                                  'mesa_extraordinaria_carta', 'cobertura_docente',
                                  'cobertura_docente_estado']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_planificacion()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_planificacion()', tabla);
    END LOOP;
END;
$$;
