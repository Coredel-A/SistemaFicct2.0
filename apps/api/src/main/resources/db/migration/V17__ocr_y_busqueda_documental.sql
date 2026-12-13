-- Incremento 6: OCR (MOD-13) y búsqueda documental (MOD-14). FEAT-DOC-001; RF-25, RF-26, RF-27;
-- CU-24, CU-25, CU-26; RNF-09.
--
-- No destructiva: solo crea tablas. El original (correspondencia_adjunto y su archivo) no se toca:
-- el texto extraído se guarda aparte, con vínculo al adjunto, versión y validación humana.
-- Los estados son técnicos del procesamiento, no estados administrativos (DEC-F-022).

-- Búsqueda sin distinguir tildes. unaccent es una extensión de confianza (trusted) desde
-- PostgreSQL 13: la puede crear el dueño de la base de datos.
CREATE EXTENSION IF NOT EXISTS unaccent;

CREATE TABLE ocr_procesamiento (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Única fuente implementada. Otras fuentes requieren decidir quién puede ver su texto.
    origen              VARCHAR(40)  NOT NULL CHECK (origen IN ('CORRESPONDENCIA_ADJUNTO')),
    correspondencia_id  BIGINT       NOT NULL REFERENCES correspondencia (id),
    adjunto_id          BIGINT       NOT NULL REFERENCES correspondencia_adjunto (id),
    -- SHA-256 del original registrado al cargarlo; la copia de trabajo debe coincidir.
    sha256_original     CHAR(64)     NOT NULL,
    estado              VARCHAR(20)  NOT NULL
        CHECK (estado IN ('PENDIENTE', 'EN_PROCESO', 'EXTRAIDO', 'VALIDADO', 'FALLIDO')),
    codigo_error        VARCHAR(60),
    mensaje_error       VARCHAR(500),
    motor               VARCHAR(120),
    paginas             INTEGER      CHECK (paginas IS NULL OR paginas > 0),
    solicitado_en       TIMESTAMPTZ  NOT NULL,
    solicitado_por_id   BIGINT       NOT NULL REFERENCES usuarios (id),
    iniciado_en         TIMESTAMPTZ,
    finalizado_en       TIMESTAMPTZ,
    validado_en         TIMESTAMPTZ,
    validado_por_id     BIGINT       REFERENCES usuarios (id),
    CONSTRAINT ck_ocr_error CHECK ((estado = 'FALLIDO') = (codigo_error IS NOT NULL)),
    CONSTRAINT ck_ocr_validacion CHECK (
        (estado = 'VALIDADO') = (validado_en IS NOT NULL AND validado_por_id IS NOT NULL))
);

CREATE INDEX idx_ocr_procesamiento_estado ON ocr_procesamiento (estado, solicitado_en DESC);
CREATE INDEX idx_ocr_procesamiento_adjunto ON ocr_procesamiento (adjunto_id);
-- Un solo procesamiento vigente por adjunto: solo uno fallido admite otro nuevo.
CREATE UNIQUE INDEX uq_ocr_procesamiento_vigente ON ocr_procesamiento (adjunto_id)
    WHERE estado <> 'FALLIDO';

-- Versiones del texto: la 1 la produce el motor; las siguientes son correcciones humanas.
CREATE TABLE ocr_texto (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    procesamiento_id   BIGINT      NOT NULL REFERENCES ocr_procesamiento (id),
    numero             INTEGER     NOT NULL CHECK (numero > 0),
    origen             VARCHAR(20) NOT NULL CHECK (origen IN ('MOTOR', 'CORRECCION')),
    texto              TEXT        NOT NULL,
    registrado_en      TIMESTAMPTZ NOT NULL,
    -- Nulo solo para el texto del motor (proceso automático).
    registrado_por_id  BIGINT      REFERENCES usuarios (id),
    CONSTRAINT uq_ocr_texto_version UNIQUE (procesamiento_id, numero),
    CONSTRAINT ck_ocr_texto_autor CHECK ((origen = 'MOTOR') = (registrado_por_id IS NULL))
);

-- Segmentos (líneas) con la confianza tal como la informa el motor; sin umbral.
CREATE TABLE ocr_segmento (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    procesamiento_id  BIGINT        NOT NULL REFERENCES ocr_procesamiento (id),
    pagina            INTEGER       NOT NULL CHECK (pagina > 0),
    orden             INTEGER       NOT NULL CHECK (orden > 0),
    texto             VARCHAR(2000) NOT NULL,
    confianza         NUMERIC(5, 2) CHECK (confianza IS NULL OR confianza BETWEEN 0 AND 100)
);

CREATE INDEX idx_ocr_segmento_procesamiento ON ocr_segmento (procesamiento_id, confianza);

-- Índice de búsqueda: SOLO texto validado por una persona (CA-03.2, CA-03.4). La búsqueda no
-- consulta ninguna otra tabla de texto.
CREATE TABLE texto_documental_validado (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    procesamiento_id    BIGINT      NOT NULL UNIQUE REFERENCES ocr_procesamiento (id),
    texto_id            BIGINT      NOT NULL UNIQUE REFERENCES ocr_texto (id),
    correspondencia_id  BIGINT      NOT NULL REFERENCES correspondencia (id),
    adjunto_id          BIGINT      NOT NULL REFERENCES correspondencia_adjunto (id),
    texto               TEXT        NOT NULL,
    documento           TSVECTOR    NOT NULL,
    validado_en         TIMESTAMPTZ NOT NULL,
    validado_por_id     BIGINT      NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX idx_texto_validado_documento ON texto_documental_validado USING GIN (documento);

-- Texto, segmentos e índice: solo inserción. El procesamiento no se borra.
CREATE FUNCTION ocr_rechazar_modificacion() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'El texto OCR es de solo inserción (%): no se modifica ni se borra', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

CREATE TRIGGER trg_ocr_texto_inmutable BEFORE UPDATE OR DELETE ON ocr_texto
    FOR EACH ROW EXECUTE FUNCTION ocr_rechazar_modificacion();
CREATE TRIGGER trg_ocr_texto_sin_truncate BEFORE TRUNCATE ON ocr_texto
    FOR EACH STATEMENT EXECUTE FUNCTION ocr_rechazar_modificacion();
CREATE TRIGGER trg_ocr_segmento_inmutable BEFORE UPDATE OR DELETE ON ocr_segmento
    FOR EACH ROW EXECUTE FUNCTION ocr_rechazar_modificacion();
CREATE TRIGGER trg_ocr_segmento_sin_truncate BEFORE TRUNCATE ON ocr_segmento
    FOR EACH STATEMENT EXECUTE FUNCTION ocr_rechazar_modificacion();
CREATE TRIGGER trg_texto_validado_inmutable BEFORE UPDATE OR DELETE ON texto_documental_validado
    FOR EACH ROW EXECUTE FUNCTION ocr_rechazar_modificacion();
CREATE TRIGGER trg_texto_validado_sin_truncate BEFORE TRUNCATE ON texto_documental_validado
    FOR EACH STATEMENT EXECUTE FUNCTION ocr_rechazar_modificacion();

-- Procesamiento: sin borrado; el origen y quién lo pidió no cambian; un texto validado no vuelve
-- atrás.
CREATE FUNCTION ocr_procesamiento_proteger() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF TG_OP = 'DELETE' OR TG_OP = 'TRUNCATE' THEN
        RAISE EXCEPTION 'Los procesamientos OCR no se eliminan'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF (NEW.id, NEW.origen, NEW.correspondencia_id, NEW.adjunto_id, NEW.sha256_original,
        NEW.solicitado_en, NEW.solicitado_por_id)
       IS DISTINCT FROM
       (OLD.id, OLD.origen, OLD.correspondencia_id, OLD.adjunto_id, OLD.sha256_original,
        OLD.solicitado_en, OLD.solicitado_por_id) THEN
        RAISE EXCEPTION 'El origen de un procesamiento OCR no se modifica'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF OLD.estado IN ('VALIDADO', 'FALLIDO') AND NEW IS DISTINCT FROM OLD THEN
        RAISE EXCEPTION 'Un procesamiento OCR % no se modifica', OLD.estado
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_ocr_procesamiento_proteger BEFORE UPDATE OR DELETE ON ocr_procesamiento
    FOR EACH ROW EXECUTE FUNCTION ocr_procesamiento_proteger();
CREATE TRIGGER trg_ocr_procesamiento_sin_truncate BEFORE TRUNCATE ON ocr_procesamiento
    FOR EACH STATEMENT EXECUTE FUNCTION ocr_procesamiento_proteger();
