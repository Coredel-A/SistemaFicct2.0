-- Incremento 7 (MOD-15, FEAT-ANA-001): atención humana de las alertas. RF-29, CU-28.
--
-- No destructiva: solo crea una tabla.
--
-- * Las alertas no se guardan: se calculan al consultarlas. Aquí queda lo que anotó una persona.
-- * entidad_id y condicion identifican la alerta: el registro de origen y el hecho concreto (la
--   fecha de seguimiento, la fecha de cierre o la versión). Si el hecho cambia, es otra alerta.
-- * motivo es el texto que el sistema mostraba al atenderla; no lleva nombres de personas.
-- * Vale la última anotación. Ninguna se modifica ni se borra, y el registro de origen no cambia.

CREATE TABLE alerta_atencion (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    regla             VARCHAR(40)   NOT NULL,
    entidad_id        BIGINT        NOT NULL,
    condicion         VARCHAR(40)   NOT NULL,
    estado            VARCHAR(20)   NOT NULL CHECK (estado IN ('ATENDIDA', 'PENDIENTE')),
    motivo            VARCHAR(1000) NOT NULL,
    nota              VARCHAR(1000) NOT NULL CHECK (btrim(nota) <> ''),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_alerta_atencion ON alerta_atencion (regla, entidad_id, condicion, id);

CREATE TRIGGER trg_alerta_atencion_inmutable BEFORE UPDATE OR DELETE ON alerta_atencion
    FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_institucional();
CREATE TRIGGER trg_alerta_atencion_sin_truncate BEFORE TRUNCATE ON alerta_atencion
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_institucional();
