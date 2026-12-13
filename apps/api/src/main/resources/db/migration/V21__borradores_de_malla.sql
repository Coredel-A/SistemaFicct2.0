-- Incremento 4 (MOD-08, FEAT-ACAD-001): borradores de la malla curricular, área y mención.
-- RF-20, CU-18; DEC-F-023. Aprobado por el usuario el 2026-12-12.
--
-- No destructiva: crea una tabla y añade dos columnas opcionales.
--
-- * El borrador es lo único editable de la malla. Su contenido se guarda completo en JSON porque
--   puede estar incompleto (materias sin sigla o sin semestre). Al registrarlo se valida y pasa a
--   malla_version y sus tablas, que siguen siendo de solo inserción.
-- * Un borrador registrado o descartado ya no cambia. Ninguno se borra.
-- * Área y mención se guardan como las nombra la fuente; el sistema no las interpreta.

ALTER TABLE malla_materia
    ADD COLUMN area    VARCHAR(100),
    ADD COLUMN mencion VARCHAR(100);

CREATE TABLE malla_borrador (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    contenido          JSONB       NOT NULL,
    version            INTEGER     NOT NULL DEFAULT 1,
    basada_en_id       BIGINT REFERENCES malla_version (id),
    creado_en          TIMESTAMPTZ NOT NULL,
    creado_por_id      BIGINT      NOT NULL REFERENCES usuarios (id),
    actualizado_en     TIMESTAMPTZ NOT NULL,
    actualizado_por_id BIGINT      NOT NULL REFERENCES usuarios (id),
    registrada_como_id BIGINT UNIQUE REFERENCES malla_version (id),
    descartado_en      TIMESTAMPTZ,
    CONSTRAINT ck_malla_borrador_cierre CHECK (registrada_como_id IS NULL OR descartado_en IS NULL)
);

CREATE INDEX idx_malla_borrador_abierto ON malla_borrador (actualizado_en DESC)
    WHERE registrada_como_id IS NULL AND descartado_en IS NULL;

CREATE FUNCTION proteger_malla_borrador() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF TG_OP <> 'UPDATE' THEN
        RAISE EXCEPTION 'Los borradores de malla no se borran: se descartan'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF OLD.registrada_como_id IS NOT NULL OR OLD.descartado_en IS NOT NULL THEN
        RAISE EXCEPTION 'Un borrador de malla registrado o descartado no cambia'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_malla_borrador_protegido BEFORE UPDATE OR DELETE ON malla_borrador
    FOR EACH ROW EXECUTE FUNCTION proteger_malla_borrador();
CREATE TRIGGER trg_malla_borrador_sin_truncate BEFORE TRUNCATE ON malla_borrador
    FOR EACH STATEMENT EXECUTE FUNCTION proteger_malla_borrador();
