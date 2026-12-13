-- Incremento 5, MOD-11 (RF-22, CU-22): lectura y análisis del POA (DECISION_REGISTER, §Análisis del
-- POA). Otra unidad elabora el POA; la Dirección lo recibe, lo firma y lo guarda aquí.
--
-- * poa_documento: el POA firmado y escaneado, el PDF digital, o ambos. Agregar otro del mismo tipo
--   no reemplaza al anterior: el vigente es el último. Los documentos ya guardados pasan como
--   FIRMADO, que es como se pedían; poa_gestion.documento_id queda sin uso.
-- * poa_partida: presupuesto por partida de gasto, si el POA lo trae. Sin catálogo oficial: se
--   guarda el código y el texto del documento.
-- * poa_actividad: código, indicador y responsable opcionales; la meta pasa a ser opcional porque un
--   POA puede no indicarla.
--
-- No destructiva. Tablas nuevas de solo inserción.

ALTER TABLE poa_gestion ALTER COLUMN documento_id DROP NOT NULL;

ALTER TABLE poa_actividad ALTER COLUMN meta DROP NOT NULL;
ALTER TABLE poa_actividad ADD COLUMN codigo VARCHAR(30);
ALTER TABLE poa_actividad ADD COLUMN indicador VARCHAR(500);
ALTER TABLE poa_actividad ADD COLUMN responsable VARCHAR(200);

CREATE TABLE poa_documento (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    gestion_id        BIGINT      NOT NULL REFERENCES poa_gestion (id),
    tipo              VARCHAR(10) NOT NULL CHECK (tipo IN ('FIRMADO', 'DIGITAL')),
    documento_id      BIGINT      NOT NULL UNIQUE REFERENCES planificacion_documento (id),
    registrado_en     TIMESTAMPTZ NOT NULL,
    registrado_por_id BIGINT      NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_poa_documento_gestion ON poa_documento (gestion_id, id);

INSERT INTO poa_documento (gestion_id, tipo, documento_id, registrado_en, registrado_por_id)
SELECT id, 'FIRMADO', documento_id, registrado_en, registrado_por_id
FROM poa_gestion
WHERE documento_id IS NOT NULL
ORDER BY id;

CREATE TABLE poa_partida (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    gestion_id  BIGINT         NOT NULL REFERENCES poa_gestion (id),
    orden       INTEGER        NOT NULL CHECK (orden > 0),
    codigo      VARCHAR(30),
    descripcion VARCHAR(300)   NOT NULL,
    monto       NUMERIC(14, 2) NOT NULL CHECK (monto >= 0),
    CONSTRAINT uq_poa_partida_orden UNIQUE (gestion_id, orden)
);

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['poa_documento', 'poa_partida']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_institucional()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_institucional()', tabla);
    END LOOP;
END;
$$;
