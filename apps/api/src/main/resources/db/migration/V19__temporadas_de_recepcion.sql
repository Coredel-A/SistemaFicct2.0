-- Incremento 3 (tercer recorrido, FEAT-SOL-001 v0.3): temporadas para recibir trámites.
-- RF-09 a RF-12; CU-09, CU-11, CU-13; DEC-F-020, DEC-F-022.
--
-- Conserva todos los registros: crea una tabla y amplía la lista de entradas del historial.
--
-- Criterios (provisionales hasta que los confirme la Dirección):
-- * Una temporada es un trámite en un periodo. Sus fechas siguen en ventana_recepcion: vale la
--   última registrada y las anteriores se conservan.
-- * Las solicitudes se relacionan por trámite y periodo, así que las registradas antes de existir la
--   temporada aparecen en ella.
-- * Los cupos los ve la Dirección por su cuenta: cupo_tramite y cupo_referencia, y la columna
--   tipo_tramite.compara_ppa, ya no se usan y solo conservan lo registrado.

CREATE TABLE temporada_tramite (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo_tramite  VARCHAR(40) NOT NULL REFERENCES tipo_tramite (codigo),
    periodo       VARCHAR(20) NOT NULL,
    creado_en     TIMESTAMPTZ NOT NULL,
    creado_por_id BIGINT      NOT NULL REFERENCES usuarios (id),
    CONSTRAINT uq_temporada_tramite UNIQUE (tipo_tramite, periodo)
);

-- Las fechas que ya eran de un trámite concreto pasan a ser su temporada.
INSERT INTO temporada_tramite (tipo_tramite, periodo, creado_en, creado_por_id)
SELECT DISTINCT ON (tipo_tramite, periodo) tipo_tramite, periodo, registrado_en, registrado_por_id
FROM ventana_recepcion
WHERE tipo_tramite IS NOT NULL
ORDER BY tipo_tramite, periodo, id;

CREATE TRIGGER trg_temporada_tramite_inmutable BEFORE UPDATE OR DELETE ON temporada_tramite
    FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_solicitudes();
CREATE TRIGGER trg_temporada_tramite_sin_truncate BEFORE TRUNCATE ON temporada_tramite
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_solicitudes();

ALTER TABLE solicitud_actuacion DROP CONSTRAINT solicitud_actuacion_tipo_check;
ALTER TABLE solicitud_actuacion ADD CONSTRAINT solicitud_actuacion_tipo_check CHECK (tipo IN (
    'REGISTRO', 'OBSERVACION', 'ACTUACION', 'DOCUMENTO_AGREGADO', 'DERIVACION_EXTERNA',
    'RESPUESTA_EXTERNA', 'REQUISITOS_REVISADOS', 'EN_REVISION', 'DETERMINACION', 'FINALIZACION',
    'CORRECCION', 'ANULACION'));
