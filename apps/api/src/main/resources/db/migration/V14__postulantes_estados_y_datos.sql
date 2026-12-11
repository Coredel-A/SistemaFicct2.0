-- Incremento 5, MOD-10 (RF-21, CU-21): estados de convocatorias y postulaciones, datos mínimos del
-- postulante y reemplazo del CV (DECISION_REGISTER, §Validación del Incremento 5).
--
-- No destructiva: añade columnas opcionales y tablas nuevas de solo inserción. Las convocatorias y
-- postulaciones registradas antes no se modifican: sin estados registrados, la API trata a una
-- convocatoria como ABIERTA y a una postulación como RECIBIDA o FUERA_DE_PLAZO según sus fechas.

-- Datos mínimos (obligatorios para las postulaciones nuevas; la API los exige).
ALTER TABLE postulacion_docente
    ADD COLUMN ci              VARCHAR(20),
    ADD COLUMN correo          VARCHAR(200),
    ADD COLUMN telefono        VARCHAR(30),
    ADD COLUMN tiene_diplomado BOOLEAN,
    ADD COLUMN tiene_maestria  BOOLEAN,
    ADD COLUMN area_interes    VARCHAR(500);

CREATE TABLE convocatoria_estado (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    convocatoria_id   BIGINT      NOT NULL REFERENCES convocatoria_docente (id),
    estado            VARCHAR(20) NOT NULL
        CHECK (estado IN ('BORRADOR', 'ABIERTA', 'CERRADA', 'FINALIZADA')),
    registrado_en     TIMESTAMPTZ NOT NULL,
    registrado_por_id BIGINT      NOT NULL REFERENCES usuarios (id)
);

CREATE TABLE postulacion_estado (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    postulacion_id    BIGINT        NOT NULL REFERENCES postulacion_docente (id),
    estado            VARCHAR(20)   NOT NULL
        CHECK (estado IN ('RECIBIDA', 'FUERA_DE_PLAZO', 'EN_EVALUACION', 'SELECCIONADA',
                          'NO_SELECCIONADA')),
    -- Resultado comunicado u observación; obligatorio en SELECCIONADA y NO_SELECCIONADA (API).
    resultado         VARCHAR(1000),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_convocatoria_estado ON convocatoria_estado (convocatoria_id, id);
CREATE INDEX ix_postulacion_estado ON postulacion_estado (postulacion_id, id);

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['convocatoria_estado', 'postulacion_estado']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_postulantes()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_postulantes()', tabla);
    END LOOP;
END;
$$;
