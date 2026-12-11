-- Incremento 5, MOD-12 (RF-23, CU-23): titulados, trabajos de grado e investigaciones, pasantías y
-- trabajo dirigido, eventos con asistentes y certificados (DECISION_REGISTER, §Validación del
-- Incremento 5 y ajustes al implementar).
--
-- No destructiva: tablas nuevas de solo inserción. Sin registro central de estudiantes (depende del
-- Incremento 3): el estudiante se guarda como nombre y registro, como en las cartas de mesa. Los PDF
-- se guardan en planificacion_documento. Modalidad de graduación y tipo de evento son texto: no hay
-- catálogo oficial.

CREATE TABLE titulado (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    estudiante_nombre   VARCHAR(200)  NOT NULL,
    estudiante_registro VARCHAR(20)   NOT NULL,
    modalidad           VARCHAR(100)  NOT NULL,
    fecha_defensa       DATE          NOT NULL,
    nota_final          NUMERIC(5, 2) NOT NULL CHECK (nota_final BETWEEN 0 AND 100),
    acta_documento_id   BIGINT        NOT NULL REFERENCES planificacion_documento (id),
    observacion         VARCHAR(1000),
    registrado_en       TIMESTAMPTZ   NOT NULL,
    registrado_por_id   BIGINT        NOT NULL REFERENCES usuarios (id)
);
CREATE UNIQUE INDEX uq_titulado_registro ON titulado (upper(estudiante_registro));

-- Número de título en provisión: se obtiene en el campus después del acta; se registra una vez.
CREATE TABLE titulado_titulo (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titulado_id       BIGINT      NOT NULL UNIQUE REFERENCES titulado (id),
    numero            VARCHAR(60) NOT NULL,
    registrado_en     TIMESTAMPTZ NOT NULL,
    registrado_por_id BIGINT      NOT NULL REFERENCES usuarios (id)
);

CREATE TABLE trabajo_grado (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titulo              VARCHAR(300) NOT NULL,
    tipo                VARCHAR(30)  NOT NULL
        CHECK (tipo IN ('TESIS', 'PROYECTO_GRADO', 'INVESTIGACION_DOCENTE')),
    estudiante_nombre   VARCHAR(200),
    estudiante_registro VARCHAR(20),
    docente_tutor_id    BIGINT       NOT NULL REFERENCES docente (id),
    linea_investigacion VARCHAR(200) NOT NULL,
    fecha_registro      DATE         NOT NULL,
    registrado_en       TIMESTAMPTZ  NOT NULL,
    registrado_por_id   BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_trabajo_grado_estudiante CHECK (
        tipo = 'INVESTIGACION_DOCENTE'
        OR (estudiante_nombre IS NOT NULL AND estudiante_registro IS NOT NULL))
);

CREATE TABLE trabajo_grado_estado (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trabajo_id        BIGINT        NOT NULL REFERENCES trabajo_grado (id),
    estado            VARCHAR(20)   NOT NULL CHECK (estado IN ('EN_CURSO', 'CONCLUIDO', 'CANCELADO')),
    observacion       VARCHAR(1000),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE TABLE pasantia (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo                VARCHAR(20)  NOT NULL CHECK (tipo IN ('PASANTIA', 'TRABAJO_DIRIGIDO')),
    estudiante_nombre   VARCHAR(200) NOT NULL,
    estudiante_registro VARCHAR(20)  NOT NULL,
    empresa_destino     VARCHAR(200) NOT NULL,
    fecha_solicitud     DATE         NOT NULL,
    carta_documento_id  BIGINT       NOT NULL REFERENCES planificacion_documento (id),
    registrado_en       TIMESTAMPTZ  NOT NULL,
    registrado_por_id   BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE TABLE pasantia_estado (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pasantia_id       BIGINT        NOT NULL REFERENCES pasantia (id),
    estado            VARCHAR(30)   NOT NULL
        CHECK (estado IN ('SOLICITADA', 'CARTA_ENVIADA', 'ACEPTADA_POR_EMPRESA',
                          'RECHAZADA_POR_EMPRESA', 'CON_VISTO_BUENO')),
    observacion       VARCHAR(1000),
    documento_id      BIGINT        REFERENCES planificacion_documento (id),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE TABLE evento (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre                  VARCHAR(200) NOT NULL,
    tipo                    VARCHAR(60)  NOT NULL,
    fecha_inicio            DATE         NOT NULL,
    fecha_fin               DATE         NOT NULL,
    lugar_o_enlace          VARCHAR(300) NOT NULL,
    expositor               VARCHAR(200) NOT NULL,
    participantes_estimados INTEGER      CHECK (participantes_estimados > 0),
    registrado_en           TIMESTAMPTZ  NOT NULL,
    registrado_por_id       BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_evento_fechas CHECK (fecha_fin >= fecha_inicio)
);

-- Asistentes con datos mínimos (minimización: el celular es opcional).
CREATE TABLE evento_participante (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    evento_id              BIGINT       NOT NULL REFERENCES evento (id),
    nombre_completo        VARCHAR(200) NOT NULL,
    registro_universitario VARCHAR(20),
    correo                 VARCHAR(200) NOT NULL,
    celular                VARCHAR(30),
    registrado_en          TIMESTAMPTZ  NOT NULL,
    registrado_por_id      BIGINT       NOT NULL REFERENCES usuarios (id)
);
CREATE UNIQUE INDEX uq_evento_participante_correo ON evento_participante (evento_id, lower(correo));

CREATE TABLE evento_documento (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    evento_id         BIGINT      NOT NULL REFERENCES evento (id),
    tipo              VARCHAR(20) NOT NULL CHECK (tipo IN ('LISTA_ASISTENCIA', 'CERTIFICADO')),
    participante_id   BIGINT      REFERENCES evento_participante (id),
    documento_id      BIGINT      NOT NULL REFERENCES planificacion_documento (id),
    registrado_en     TIMESTAMPTZ NOT NULL,
    registrado_por_id BIGINT      NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_titulado_defensa ON titulado (fecha_defensa DESC, id DESC);
CREATE INDEX ix_trabajo_grado_estado ON trabajo_grado_estado (trabajo_id, id);
CREATE INDEX ix_pasantia_estado ON pasantia_estado (pasantia_id, id);
CREATE INDEX ix_evento_fecha ON evento (fecha_inicio DESC, id DESC);
CREATE INDEX ix_evento_participante ON evento_participante (evento_id, id);
CREATE INDEX ix_evento_documento ON evento_documento (evento_id, id);

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['titulado', 'titulado_titulo', 'trabajo_grado',
                                  'trabajo_grado_estado', 'pasantia', 'pasantia_estado', 'evento',
                                  'evento_participante', 'evento_documento']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_institucional()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_institucional()', tabla);
    END LOOP;
END;
$$;
