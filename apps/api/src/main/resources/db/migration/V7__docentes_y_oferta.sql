-- Incremento 4, etapas B (MOD-09) y C (MOD-06): directorio mínimo de docentes activos y oferta
-- académica por periodo. FEAT-ACAD-001; RF-17 y RF-18 (parciales); CU-17 y CU-18 (parciales).
--
-- Migración aditiva: solo crea tablas, una función y datos de catálogo nuevos. No toca tablas
-- existentes ni depende de las tablas de solicitudes (Incremento 3).
--
-- Estructura técnica reversible (DEC-F-023, DEC-F-024), no reglas institucionales:
-- * Docentes: solo el nombre y un identificador institucional opcional (texto según la fuente).
--   Los atributos mínimos, la fuente institucional y los permisos están pendientes; no se guardan
--   datos de contacto, CV ni condición laboral. El estado (activo/inactivo) es un historial de
--   vigencias con su fuente; nunca se deduce de una oferta ni de una postulación.
-- * Oferta: versión por carrera y periodo, construida sobre una versión de malla. El periodo es el
--   identificador que indica la persona (p. ej. 1-2026); no se deriva de la fecha. No hay estado
--   "publicada" ni "oficial": esas reglas están pendientes.
-- * Grupo: código tal como lo asigna la fuente (no se genera), modalidad de un catálogo extensible,
--   capacidad opcional siempre con su origen (DEC-F-004: sin tope universal) y docente opcional.
-- * Sesiones: día de la semana (1 = lunes … 7 = domingo, ISO 8601), hora de inicio y de fin.
-- * Los choques de horario no se impiden en la base de datos: se informan como advertencias.
-- * Todas las tablas son de solo inserción. Un cambio de oferta se registra como versión nueva;
--   un cambio de vigencia docente, como un evento nuevo del historial.

CREATE TABLE docente (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre_completo   VARCHAR(200) NOT NULL,
    identificador     VARCHAR(40),
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE UNIQUE INDEX uq_docente_identificador ON docente (upper(identificador))
    WHERE identificador IS NOT NULL;

CREATE TABLE docente_vigencia (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    docente_id        BIGINT       NOT NULL REFERENCES docente (id),
    estado            VARCHAR(10)  NOT NULL CHECK (estado IN ('ACTIVO', 'INACTIVO')),
    desde             DATE         NOT NULL,
    fuente            VARCHAR(500) NOT NULL,
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_docente_vigencia_docente ON docente_vigencia (docente_id, id DESC);

-- Catálogo extensible de modalidades. La virtual existe pero no está habilitada: la oferta virtual
-- de Sistemas queda bloqueada hasta resolver DEC-F-010.
CREATE TABLE modalidad (
    codigo     VARCHAR(20)  PRIMARY KEY,
    nombre     VARCHAR(100) NOT NULL,
    habilitada BOOLEAN      NOT NULL
);

INSERT INTO modalidad (codigo, nombre, habilitada)
VALUES ('PRESENCIAL', 'Presencial', TRUE),
       ('VIRTUAL', 'Virtual', FALSE);

CREATE TABLE oferta_version (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    carrera_codigo    VARCHAR(20)  NOT NULL,
    periodo           VARCHAR(20)  NOT NULL,
    numero            INTEGER      NOT NULL CHECK (numero > 0),
    malla_version_id  BIGINT       NOT NULL REFERENCES malla_version (id),
    basada_en_id      BIGINT       REFERENCES oferta_version (id),
    fuente            VARCHAR(500) NOT NULL,
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT uq_oferta_version UNIQUE (carrera_codigo, periodo, numero),
    -- Permite que los grupos exijan materias de la misma versión de malla que la oferta.
    CONSTRAINT uq_oferta_version_malla UNIQUE (id, malla_version_id)
);

CREATE TABLE oferta_grupo (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    oferta_id         BIGINT       NOT NULL,
    malla_version_id  BIGINT       NOT NULL,
    materia_id        BIGINT       NOT NULL,
    orden             INTEGER      NOT NULL CHECK (orden > 0),
    codigo            VARCHAR(20)  NOT NULL,
    modalidad         VARCHAR(20)  NOT NULL REFERENCES modalidad (codigo),
    capacidad         INTEGER      CHECK (capacidad IS NULL OR capacidad > 0),
    capacidad_origen  VARCHAR(200),
    docente_id        BIGINT       REFERENCES docente (id),
    CONSTRAINT fk_oferta_grupo_oferta FOREIGN KEY (oferta_id, malla_version_id)
        REFERENCES oferta_version (id, malla_version_id),
    CONSTRAINT fk_oferta_grupo_materia FOREIGN KEY (malla_version_id, materia_id)
        REFERENCES malla_materia (version_id, id),
    CONSTRAINT ck_oferta_grupo_capacidad_origen
        CHECK (capacidad IS NULL OR capacidad_origen IS NOT NULL),
    CONSTRAINT uq_oferta_grupo_orden UNIQUE (oferta_id, orden),
    CONSTRAINT uq_oferta_grupo_oferta_id UNIQUE (oferta_id, id)
);

CREATE UNIQUE INDEX uq_oferta_grupo_codigo ON oferta_grupo (oferta_id, materia_id, upper(codigo));

CREATE TABLE oferta_sesion (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    oferta_id   BIGINT   NOT NULL,
    grupo_id    BIGINT   NOT NULL,
    dia         SMALLINT NOT NULL CHECK (dia BETWEEN 1 AND 7),
    hora_inicio TIME     NOT NULL,
    hora_fin    TIME     NOT NULL,
    CONSTRAINT fk_oferta_sesion_grupo FOREIGN KEY (oferta_id, grupo_id)
        REFERENCES oferta_grupo (oferta_id, id),
    CONSTRAINT ck_oferta_sesion_horas CHECK (hora_fin > hora_inicio)
);

CREATE INDEX ix_oferta_version_periodo ON oferta_version (carrera_codigo, periodo, numero DESC);
CREATE INDEX ix_oferta_grupo_oferta ON oferta_grupo (oferta_id);
CREATE INDEX ix_oferta_grupo_docente ON oferta_grupo (docente_id);
CREATE INDEX ix_oferta_sesion_oferta ON oferta_sesion (oferta_id);

-- Solo inserción: la base de datos rechaza UPDATE, DELETE y TRUNCATE. El catálogo de modalidades
-- queda fuera: habilitar una modalidad (p. ej. al resolver DEC-F-010) se hará con una migración.
CREATE FUNCTION rechazar_cambio_planificacion() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'El registro es de solo inserción (%): registre una versión o un evento nuevo', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['docente', 'docente_vigencia', 'oferta_version', 'oferta_grupo',
                                  'oferta_sesion']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_planificacion()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_planificacion()', tabla);
    END LOOP;
END;
$$;
