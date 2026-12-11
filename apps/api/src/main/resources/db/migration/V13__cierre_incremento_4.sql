-- Incremento 4, cierre (MOD-06, MOD-09): ciclo de la oferta, corrección de una oferta en curso,
-- aprobación del Vicedecano para capacidades mayores al freno y postulación de origen de un docente.
-- Definiciones delegadas por el usuario el 2026-12-11 (DECISION_REGISTER).
--
-- Migración aditiva: amplía dos restricciones CHECK (admiten más valores; ningún dato existente
-- queda inválido), agrega una columna opcional y crea una tabla nueva de solo inserción. No borra ni
-- modifica datos.

-- Estados En curso y Cerrado (solo los usa la oferta; lo controla la API).
DO
$$
DECLARE
    nombre TEXT;
BEGIN
    SELECT conname INTO nombre FROM pg_constraint
    WHERE conrelid = 'planificacion_estado'::regclass AND contype = 'c'
      AND pg_get_constraintdef(oid) LIKE '%EN_ESPERA%';
    EXECUTE format('ALTER TABLE planificacion_estado DROP CONSTRAINT %I', nombre);

    SELECT conname INTO nombre FROM pg_constraint
    WHERE conrelid = 'oferta_documento'::regclass AND contype = 'c'
      AND pg_get_constraintdef(oid) LIKE '%CRONOGRAMA%';
    EXECUTE format('ALTER TABLE oferta_documento DROP CONSTRAINT %I', nombre);
END;
$$;

ALTER TABLE planificacion_estado
    ADD CONSTRAINT ck_planificacion_estado_valor
        CHECK (estado IN ('EN_ESPERA', 'ACEPTADO', 'OBSERVADO', 'RECHAZADO', 'EN_CURSO', 'CERRADO'));

-- APROBACION_VICEDECANO (21) no cabe en VARCHAR(20): se amplía sin perder datos.
ALTER TABLE oferta_documento ALTER COLUMN tipo TYPE VARCHAR(40);

ALTER TABLE oferta_documento
    ADD CONSTRAINT ck_oferta_documento_tipo
        CHECK (tipo IN ('CRONOGRAMA', 'AUTORIZACION', 'APROBACION_VICEDECANO'));

-- Código del oficio al CPD con que se autorizó corregir una oferta en curso. Nulo en las demás.
ALTER TABLE oferta_version ADD COLUMN oficio_correccion VARCHAR(60);

-- Postulación de la que proviene un docente, indicada por el Director. Sin copia del CV.
CREATE TABLE docente_origen_postulacion (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    docente_id        BIGINT       NOT NULL UNIQUE REFERENCES docente (id),
    postulacion_id    BIGINT       NOT NULL REFERENCES postulacion_docente (id),
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE TRIGGER trg_docente_origen_postulacion_inmutable
    BEFORE UPDATE OR DELETE ON docente_origen_postulacion
    FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_planificacion();
CREATE TRIGGER trg_docente_origen_postulacion_sin_truncate
    BEFORE TRUNCATE ON docente_origen_postulacion
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_planificacion();
