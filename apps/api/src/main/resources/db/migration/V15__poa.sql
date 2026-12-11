-- Incremento 5, MOD-11 (RF-22, CU-22): POA por gestión, actividades y avance
-- (DECISION_REGISTER, §Validación del Incremento 5). La contadora de la JAF elabora el POA; la
-- Dirección lo revisa, lo firma y lo carga aquí con su PDF de respaldo. El sistema no calcula ni
-- reemplaza la contabilidad. Montos y PDF solo para el Director (lo aplica la API).
--
-- No destructiva: tablas nuevas de solo inserción. Los PDF se guardan en planificacion_documento
-- (mismo almacenamiento y límites, DEC-T-002).

CREATE FUNCTION rechazar_cambio_institucional() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'Los registros de % son de solo inserción', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

CREATE TABLE poa_gestion (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    anio              INTEGER        NOT NULL UNIQUE CHECK (anio BETWEEN 2000 AND 2100),
    presupuesto_total NUMERIC(14, 2) NOT NULL CHECK (presupuesto_total >= 0),
    documento_id      BIGINT         NOT NULL REFERENCES planificacion_documento (id),
    observacion       VARCHAR(1000),
    registrado_en     TIMESTAMPTZ    NOT NULL,
    registrado_por_id BIGINT         NOT NULL REFERENCES usuarios (id)
);

CREATE TABLE poa_actividad (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    gestion_id           BIGINT         NOT NULL REFERENCES poa_gestion (id),
    orden                INTEGER        NOT NULL CHECK (orden > 0),
    descripcion          VARCHAR(500)   NOT NULL,
    meta                 VARCHAR(500)   NOT NULL,
    presupuesto_asignado NUMERIC(14, 2) NOT NULL CHECK (presupuesto_asignado >= 0),
    CONSTRAINT uq_poa_actividad_orden UNIQUE (gestion_id, orden)
);

CREATE TABLE poa_avance (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actividad_id      BIGINT         NOT NULL REFERENCES poa_actividad (id),
    fecha_corte       DATE           NOT NULL,
    porcentaje_avance NUMERIC(5, 2)  NOT NULL CHECK (porcentaje_avance BETWEEN 0 AND 100),
    -- Monto ejecutado acumulado a la fecha de corte.
    monto_ejecutado   NUMERIC(14, 2) NOT NULL CHECK (monto_ejecutado >= 0),
    estado            VARCHAR(20)    NOT NULL
        CHECK (estado IN ('PENDIENTE', 'EN_CURSO', 'CUMPLIDA')),
    observacion       VARCHAR(1000),
    documento_id      BIGINT         REFERENCES planificacion_documento (id),
    registrado_en     TIMESTAMPTZ    NOT NULL,
    registrado_por_id BIGINT         NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_poa_actividad_gestion ON poa_actividad (gestion_id, orden);
CREATE INDEX ix_poa_avance_actividad ON poa_avance (actividad_id, id);

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['poa_gestion', 'poa_actividad', 'poa_avance']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_institucional()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_institucional()', tabla);
    END LOOP;
END;
$$;
