-- Incremento 2 (base provisional del 2026-12-08, DEC-F-015 y FEAT-CORR-001): corrección trazable,
-- anulación sin borrado y estructura para el responsable asignado.
--
-- Migración no destructiva: solo añade columnas que admiten nulos, una tabla de solo inserción y
-- reemplaza la función que protege la correspondencia. Los registros existentes no cambian y siguen
-- consultables aunque no tengan los campos mínimos provisionales (que se exigen en la API solo al
-- registrar).
--
-- * Los metadatos solo cambian mediante una corrección autorizada por la API, que guarda el valor
--   anterior, el nuevo, el motivo, el actor y la fecha en correspondencia_correccion.
-- * La anulación conserva el registro, su historial y sus adjuntos; no se revierte.
-- * responsable_id prepara la identificación del aviso para un responsable; la operación de
--   asignar está pendiente (quién asigna y cómo no está definido).

ALTER TABLE correspondencia
    ADD COLUMN responsable_id   BIGINT REFERENCES usuarios (id),
    ADD COLUMN anulada_en       TIMESTAMPTZ,
    ADD COLUMN anulada_por_id   BIGINT REFERENCES usuarios (id),
    ADD COLUMN motivo_anulacion VARCHAR(1000),
    ADD CONSTRAINT ck_correspondencia_anulacion_completa CHECK (
        (anulada_en IS NULL AND anulada_por_id IS NULL AND motivo_anulacion IS NULL)
        OR (anulada_en IS NOT NULL AND anulada_por_id IS NOT NULL AND motivo_anulacion IS NOT NULL));

CREATE INDEX idx_correspondencia_responsable ON correspondencia (responsable_id)
    WHERE responsable_id IS NOT NULL;

-- Detalle de cada corrección: un registro por campo cambiado, agrupado por la actuación CORRECCION.
CREATE TABLE correspondencia_correccion (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    correspondencia_id BIGINT        NOT NULL REFERENCES correspondencia (id),
    actuacion_id       BIGINT        NOT NULL REFERENCES correspondencia_actuacion (id),
    campo              VARCHAR(40)   NOT NULL,
    valor_anterior     VARCHAR(4000),
    valor_nuevo        VARCHAR(4000),
    motivo             VARCHAR(1000) NOT NULL,
    corregido_en       TIMESTAMPTZ   NOT NULL,
    corregido_por_id   BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX idx_correccion_correspondencia ON correspondencia_correccion (correspondencia_id, id);

CREATE TRIGGER trg_correccion_inmutable BEFORE UPDATE OR DELETE ON correspondencia_correccion
    FOR EACH ROW EXECUTE FUNCTION rechazar_modificacion_historial();
CREATE TRIGGER trg_correccion_sin_truncate BEFORE TRUNCATE ON correspondencia_correccion
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_modificacion_historial();

-- Protección de la correspondencia (reemplaza la de V2):
-- * nunca se elimina; id, tipo, fecha de registro y autor nunca cambian;
-- * metadatos, anulación y responsable solo cambian si la API autorizó el cambio de ese registro
--   en la transacción en curso (set_config('ficct.cambio_autorizado', id, true));
-- * una anulación no se revierte ni se modifica, y un registro anulado no admite más cambios de
--   metadatos ni de responsable.
-- La fecha de seguimiento y la marca de respuesta siguen cambiando como en V2 (con historial).
CREATE OR REPLACE FUNCTION correspondencia_proteger() RETURNS trigger
    LANGUAGE plpgsql AS
$$
DECLARE
    autorizado BOOLEAN;
BEGIN
    IF TG_OP = 'DELETE' OR TG_OP = 'TRUNCATE' THEN
        RAISE EXCEPTION 'La correspondencia no se elimina'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF (NEW.id, NEW.tipo, NEW.creado_en, NEW.creado_por_id)
       IS DISTINCT FROM (OLD.id, OLD.tipo, OLD.creado_en, OLD.creado_por_id) THEN
        RAISE EXCEPTION 'El tipo, la fecha de registro y el autor de la correspondencia no se modifican'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF OLD.anulada_en IS NOT NULL
       AND (NEW.anulada_en, NEW.anulada_por_id, NEW.motivo_anulacion)
           IS DISTINCT FROM (OLD.anulada_en, OLD.anulada_por_id, OLD.motivo_anulacion) THEN
        RAISE EXCEPTION 'La anulación de la correspondencia no se modifica ni se revierte'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF (NEW.referencia_externa, NEW.asunto, NEW.resumen, NEW.remitente, NEW.destinatario,
        NEW.unidad_relacionada, NEW.fecha_documento, NEW.fecha_recepcion, NEW.fecha_emision,
        NEW.responsable_id, NEW.anulada_en, NEW.anulada_por_id, NEW.motivo_anulacion)
       IS DISTINCT FROM
       (OLD.referencia_externa, OLD.asunto, OLD.resumen, OLD.remitente, OLD.destinatario,
        OLD.unidad_relacionada, OLD.fecha_documento, OLD.fecha_recepcion, OLD.fecha_emision,
        OLD.responsable_id, OLD.anulada_en, OLD.anulada_por_id, OLD.motivo_anulacion) THEN
        autorizado := coalesce(current_setting('ficct.cambio_autorizado', true), '') = OLD.id::text;
        IF NOT autorizado THEN
            RAISE EXCEPTION 'Los metadatos de la correspondencia solo cambian mediante una corrección o anulación registrada'
                USING ERRCODE = 'insufficient_privilege';
        END IF;
        IF OLD.anulada_en IS NOT NULL THEN
            RAISE EXCEPTION 'Una correspondencia anulada no se modifica'
                USING ERRCODE = 'insufficient_privilege';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;
