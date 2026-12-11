-- Incremento 4, etapa A (MOD-08): duración declarada y documento fuente de cada versión de malla.
-- FEAT-ACAD-001; RF-20 (parcial); CU-18 (parcial). Pedido del usuario del 2026-12-09.
--
-- Migración aditiva: agrega columnas opcionales a malla_version y crea malla_documento. No modifica
-- ni borra datos; las versiones ya registradas conservan su fuente de texto y quedan sin duración
-- ni documento.
--
-- Criterios aplicados (no son reglas institucionales):
-- * Duración en años y cantidad de semestres son datos declarados al registrar la versión, tal
--   como los presenta la fuente. El sistema no deriva uno del otro ni los aplica a estudiantes.
--   Los límites (15 años, 20 semestres) son técnicos de captura.
-- * El documento fuente se guarda fuera de la base de datos con el mismo almacenamiento, formatos
--   y límites provisionales de DEC-T-002; aquí solo hay metadatos y SHA-256. Un documento por
--   versión. La carga sigue sujeta a ficct.adjuntos.carga-habilitada (deshabilitada por defecto).

ALTER TABLE malla_version
    ADD COLUMN duracion_anios     SMALLINT CHECK (duracion_anios IS NULL OR duracion_anios BETWEEN 1 AND 15),
    ADD COLUMN cantidad_semestres SMALLINT CHECK (cantidad_semestres IS NULL OR cantidad_semestres BETWEEN 1 AND 20);

CREATE TABLE malla_documento (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id            BIGINT        NOT NULL UNIQUE REFERENCES malla_version (id),
    nombre_original       VARCHAR(255)  NOT NULL,
    formato               VARCHAR(10)   NOT NULL,
    tipo_contenido        VARCHAR(120)  NOT NULL,
    tamano_bytes          BIGINT        NOT NULL CHECK (tamano_bytes > 0),
    sha256                CHAR(64)      NOT NULL,
    clave_almacenamiento  VARCHAR(200)  NOT NULL UNIQUE,
    registrado_en         TIMESTAMPTZ   NOT NULL,
    registrado_por_id     BIGINT        NOT NULL REFERENCES usuarios (id)
);

-- Solo inserción, como el resto de la malla.
CREATE TRIGGER trg_malla_documento_inmutable BEFORE UPDATE OR DELETE ON malla_documento
    FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_malla();
CREATE TRIGGER trg_malla_documento_sin_truncate BEFORE TRUNCATE ON malla_documento
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_malla();
