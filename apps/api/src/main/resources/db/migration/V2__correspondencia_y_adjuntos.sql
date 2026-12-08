-- Incremento 2: correspondencia (MOD-02) y adjuntos (MOD-03). FEAT-CORR-001, RF-05..RF-08, RF-24.
--
-- Criterios aplicados (no son reglas institucionales nuevas):
-- * Solo el tipo (recibida/emitida) es obligatorio: los campos obligatorios por tipo siguen
--   pendientes (FEAT-CORR-001). No hay correlativo oficial: la referencia externa se guarda tal cual.
-- * No hay vocabulario de estados aprobado (DEC-F-015, DEC-F-022): no se guarda un "estado".
-- * Las reglas de edición/anulación están pendientes: los metadatos no se modifican; solo cambian
--   la fecha de seguimiento y la marca de respuesta registrada (ambas con actuación en el historial).
-- * Historial, adjuntos y relaciones son de solo inserción. Nada se borra físicamente (DEC-T-002).

CREATE TABLE correspondencia (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo                    VARCHAR(10)   NOT NULL CHECK (tipo IN ('RECIBIDA', 'EMITIDA')),
    referencia_externa      VARCHAR(200),
    asunto                  VARCHAR(500),
    resumen                 VARCHAR(4000),
    remitente               VARCHAR(300),
    destinatario            VARCHAR(300),
    unidad_relacionada      VARCHAR(300),
    fecha_documento         DATE,
    fecha_recepcion         DATE,
    fecha_emision           DATE,
    fecha_seguimiento       DATE,
    respuesta_registrada_en TIMESTAMPTZ,
    creado_en               TIMESTAMPTZ   NOT NULL,
    creado_por_id           BIGINT        NOT NULL REFERENCES usuarios (id),
    version                 BIGINT        NOT NULL DEFAULT 0,
    -- La fecha de recepción solo tiene sentido en lo recibido y la de emisión en lo emitido.
    CONSTRAINT ck_correspondencia_fecha_recepcion CHECK (fecha_recepcion IS NULL OR tipo = 'RECIBIDA'),
    CONSTRAINT ck_correspondencia_fecha_emision CHECK (fecha_emision IS NULL OR tipo = 'EMITIDA')
);

CREATE INDEX idx_correspondencia_creado_en ON correspondencia (creado_en DESC);
CREATE INDEX idx_correspondencia_tipo ON correspondencia (tipo);
CREATE INDEX idx_correspondencia_seguimiento_pendiente
    ON correspondencia (fecha_seguimiento) WHERE respuesta_registrada_en IS NULL;

CREATE TABLE correspondencia_adjunto (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    correspondencia_id   BIGINT       NOT NULL REFERENCES correspondencia (id),
    nombre_original      VARCHAR(255) NOT NULL,
    formato              VARCHAR(10)  NOT NULL,
    tipo_contenido       VARCHAR(150) NOT NULL,
    tamano_bytes         BIGINT       NOT NULL CHECK (tamano_bytes > 0),
    sha256               CHAR(64)     NOT NULL,
    clave_almacenamiento VARCHAR(200) NOT NULL UNIQUE,
    cargado_en           TIMESTAMPTZ  NOT NULL,
    cargado_por_id       BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX idx_adjunto_correspondencia ON correspondencia_adjunto (correspondencia_id);

CREATE TABLE correspondencia_actuacion (
    id                              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    correspondencia_id              BIGINT       NOT NULL REFERENCES correspondencia (id),
    tipo                            VARCHAR(40)  NOT NULL,
    fecha_actuacion                 DATE,
    descripcion                     VARCHAR(4000),
    origen_externo                  VARCHAR(300),
    adjunto_id                      BIGINT REFERENCES correspondencia_adjunto (id),
    correspondencia_relacionada_id  BIGINT REFERENCES correspondencia (id),
    valor_anterior                  VARCHAR(40),
    valor_nuevo                     VARCHAR(40),
    registrado_en                   TIMESTAMPTZ  NOT NULL,
    registrado_por_id               BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX idx_actuacion_correspondencia ON correspondencia_actuacion (correspondencia_id, id);

CREATE TABLE correspondencia_relacion (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    origen_id      BIGINT      NOT NULL REFERENCES correspondencia (id),
    destino_id     BIGINT      NOT NULL REFERENCES correspondencia (id),
    tipo           VARCHAR(30) NOT NULL,
    registrado_en  TIMESTAMPTZ NOT NULL,
    registrado_por_id BIGINT   NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_relacion_distinta CHECK (origen_id <> destino_id),
    CONSTRAINT uq_relacion UNIQUE (origen_id, destino_id, tipo)
);

CREATE INDEX idx_relacion_destino ON correspondencia_relacion (destino_id);

-- Solo inserción para historial, adjuntos y relaciones.
CREATE FUNCTION rechazar_modificacion_historial() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'El historial de correspondencia es de solo inserción (%): no se modifica ni se borra', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

CREATE TRIGGER trg_actuacion_inmutable BEFORE UPDATE OR DELETE ON correspondencia_actuacion
    FOR EACH ROW EXECUTE FUNCTION rechazar_modificacion_historial();
CREATE TRIGGER trg_actuacion_sin_truncate BEFORE TRUNCATE ON correspondencia_actuacion
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_modificacion_historial();
CREATE TRIGGER trg_adjunto_inmutable BEFORE UPDATE OR DELETE ON correspondencia_adjunto
    FOR EACH ROW EXECUTE FUNCTION rechazar_modificacion_historial();
CREATE TRIGGER trg_adjunto_sin_truncate BEFORE TRUNCATE ON correspondencia_adjunto
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_modificacion_historial();
CREATE TRIGGER trg_relacion_inmutable BEFORE UPDATE OR DELETE ON correspondencia_relacion
    FOR EACH ROW EXECUTE FUNCTION rechazar_modificacion_historial();
CREATE TRIGGER trg_relacion_sin_truncate BEFORE TRUNCATE ON correspondencia_relacion
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_modificacion_historial();

-- Correspondencia: sin borrado y sin cambios de metadatos (reglas de edición pendientes).
CREATE FUNCTION correspondencia_proteger() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF TG_OP = 'DELETE' OR TG_OP = 'TRUNCATE' THEN
        RAISE EXCEPTION 'La correspondencia no se elimina'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF (NEW.id, NEW.tipo, NEW.referencia_externa, NEW.asunto, NEW.resumen, NEW.remitente,
        NEW.destinatario, NEW.unidad_relacionada, NEW.fecha_documento, NEW.fecha_recepcion,
        NEW.fecha_emision, NEW.creado_en, NEW.creado_por_id)
       IS DISTINCT FROM
       (OLD.id, OLD.tipo, OLD.referencia_externa, OLD.asunto, OLD.resumen, OLD.remitente,
        OLD.destinatario, OLD.unidad_relacionada, OLD.fecha_documento, OLD.fecha_recepcion,
        OLD.fecha_emision, OLD.creado_en, OLD.creado_por_id) THEN
        RAISE EXCEPTION 'Los metadatos de la correspondencia no se modifican (reglas de corrección pendientes)'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_correspondencia_proteger BEFORE UPDATE OR DELETE ON correspondencia
    FOR EACH ROW EXECUTE FUNCTION correspondencia_proteger();
CREATE TRIGGER trg_correspondencia_sin_truncate BEFORE TRUNCATE ON correspondencia
    FOR EACH STATEMENT EXECUTE FUNCTION correspondencia_proteger();
