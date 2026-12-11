-- Incremento 4 (MOD-08, MOD-09, MOD-07): versión vigente de cada plan, equivalencias entre planes,
-- datos mínimos de docentes y oficios remitidos al CPD. FEAT-ACAD-001; RF-17, RF-19 y RF-20
-- (parciales); CU-18 y CU-20 (parciales). Decisiones validadas el 2026-12-11 (DECISION_REGISTER,
-- §Validación del Incremento 4).
--
-- Migración aditiva: solo crea tablas nuevas. No modifica ni borra datos; los registros anteriores
-- quedan sin vigencia marcada, sin equivalencias, sin datos de docente ni oficios.
--
-- Criterios aplicados:
-- * Vigencia de la malla: solo el Director la marca (DEC-F-023). Es un historial por carrera y
--   plan; la última fila indica la versión vigente de ese plan, o ninguna (plan extinguido). Dos
--   planes de una carrera pueden estar vigentes a la vez durante la migración progresiva.
-- * Equivalencias: relación directa entre una materia de un plan y otra de otro plan de la misma
--   carrera, con la resolución que la respalda. Una equivalencia registrada por error se anula con
--   motivo; no se borra. El sistema no la aplica a estudiantes.
-- * Docentes: código de docente (columna identificador ya existente), correo institucional y
--   categoría (Titular, Interino, Invitado) como historial de datos; la última fila es la vigente.
-- * Oficio al CPD: código y fecha del oficio con que se remitió una versión aceptada de una mesa o
--   un curso de verano. Es un dato de la comunicación emitida; el sistema no genera correlativos.

CREATE TABLE malla_vigencia (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    carrera_codigo    VARCHAR(20)   NOT NULL,
    plan_codigo       VARCHAR(40)   NOT NULL,
    -- Nulo: el plan queda sin versión vigente.
    version_id        BIGINT        REFERENCES malla_version (id),
    motivo            VARCHAR(500)  NOT NULL,
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_malla_vigencia_plan ON malla_vigencia (carrera_codigo, plan_codigo, id DESC);

CREATE TABLE malla_equivalencia (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    materia_origen_id  BIGINT        NOT NULL REFERENCES malla_materia (id),
    materia_destino_id BIGINT        NOT NULL REFERENCES malla_materia (id),
    resolucion         VARCHAR(200)  NOT NULL,
    observacion        VARCHAR(500),
    registrado_en      TIMESTAMPTZ   NOT NULL,
    registrado_por_id  BIGINT        NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_malla_equivalencia_distintas CHECK (materia_origen_id <> materia_destino_id)
);

CREATE INDEX ix_malla_equivalencia_origen ON malla_equivalencia (materia_origen_id);
CREATE INDEX ix_malla_equivalencia_destino ON malla_equivalencia (materia_destino_id);

CREATE TABLE malla_equivalencia_anulacion (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    equivalencia_id   BIGINT        NOT NULL UNIQUE REFERENCES malla_equivalencia (id),
    motivo            VARCHAR(500)  NOT NULL,
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE TABLE docente_datos (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    docente_id           BIGINT        NOT NULL REFERENCES docente (id),
    correo_institucional VARCHAR(200)  NOT NULL,
    categoria            VARCHAR(10)   NOT NULL
        CHECK (categoria IN ('TITULAR', 'INTERINO', 'INVITADO')),
    fuente               VARCHAR(500)  NOT NULL,
    registrado_en        TIMESTAMPTZ   NOT NULL,
    registrado_por_id    BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_docente_datos_docente ON docente_datos (docente_id, id DESC);

CREATE TABLE mesa_curso_oficio (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id        BIGINT        NOT NULL REFERENCES mesa_curso_version (id),
    codigo            VARCHAR(60)   NOT NULL,
    fecha             DATE          NOT NULL,
    observacion       VARCHAR(500),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_mesa_curso_oficio_version ON mesa_curso_oficio (version_id, id);

-- Solo inserción en las tablas nuevas.
DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['malla_vigencia', 'malla_equivalencia',
                                  'malla_equivalencia_anulacion']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_malla()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_malla()', tabla);
    END LOOP;
END;
$$;

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['docente_datos', 'mesa_curso_oficio']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_planificacion()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_planificacion()', tabla);
    END LOOP;
END;
$$;
