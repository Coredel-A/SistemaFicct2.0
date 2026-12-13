-- Incremento 3 (segundo recorrido, FEAT-SOL-001 v0.2): lo que las entrevistas permitieron resolver.
-- RF-10 a RF-16; CU-10, CU-11, CU-13, CU-15, CU-16.
--
-- Conserva todos los registros: añade columnas con valor por defecto o nulas, tablas de solo
-- inserción y datos de catálogo, y reemplaza la protección de solicitud y solicitud_materia.
--
-- Criterios (provisionales hasta que los confirme la Dirección; no son reglas institucionales):
-- * El PPA y los cupos del trámite corresponden a los trámites de ingreso a la carrera. Los casos
--   especiales se revisan por normas. Los que ya tenían PPA lo conservan.
-- * La determinación es un hecho humano: se registra quién participó, cuándo y por qué. Ninguna
--   columna la calcula a partir del PPA, los cupos o los requisitos.
-- * Los datos de una solicitud solo cambian mediante una corrección o anulación registrada.

-- ---------- tipos de trámite ----------

ALTER TABLE tipo_tramite
    -- Se compara por PPA frente a los cupos del trámite.
    ADD COLUMN compara_ppa      BOOLEAN NOT NULL DEFAULT FALSE,
    -- Se registra el lugar de procedencia (estadística de cambios de residencia).
    ADD COLUMN pide_procedencia BOOLEAN NOT NULL DEFAULT FALSE,
    -- Unidad a la que suele derivarse; solo sugerencia.
    ADD COLUMN unidad_sugerida  VARCHAR(300);

UPDATE tipo_tramite
SET compara_ppa = TRUE, unidad_sugerida = 'Registro y Trámites (campus)', nota = NULL
WHERE codigo IN ('CARRERA_PARALELA', 'CAMBIO_RESIDENCIA', 'TRASPASO');

UPDATE tipo_tramite
SET compara_ppa = TRUE, unidad_sugerida = 'Registro y Trámites (campus)',
    nota = 'Desde otra facultad. Si la carrera de origen es de la FICCT, use «Cambio de carrera dentro de la facultad».'
WHERE codigo = 'CAMBIO_CARRERA';

UPDATE tipo_tramite SET pide_procedencia = TRUE WHERE codigo = 'CAMBIO_RESIDENCIA';

UPDATE tipo_tramite
SET unidad_sugerida = 'CPD', nota = 'Inscripción de materias que no se puede hacer por la vía normal.'
WHERE codigo = 'CASO_ESPECIAL_ACADEMICO';

UPDATE tipo_tramite
SET habilitado = TRUE, unidad_sugerida = 'Registro y Trámites (campus)',
    nota = 'Para profesionales titulados en la UAGRM.'
WHERE codigo = 'EXENCION_CUP_PSA';

INSERT INTO tipo_tramite (codigo, nombre, caso_especial, habilitado, nota, compara_ppa,
    unidad_sugerida)
VALUES ('CAMBIO_CARRERA_INTERNO', 'Cambio de carrera dentro de la facultad', FALSE, TRUE,
        'La carrera de origen es de la FICCT.', TRUE, 'Registro y Trámites (campus)');

-- ---------- solicitud: procedencia, versión y anulación ----------

ALTER TABLE solicitud
    ADD COLUMN procedencia      VARCHAR(200),
    ADD COLUMN version          INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN anulada_en       TIMESTAMPTZ,
    ADD COLUMN anulada_por_id   BIGINT REFERENCES usuarios (id),
    ADD COLUMN motivo_anulacion VARCHAR(1000),
    ADD CONSTRAINT ck_solicitud_anulacion_completa CHECK (
        (anulada_en IS NULL AND anulada_por_id IS NULL AND motivo_anulacion IS NULL)
        OR (anulada_en IS NOT NULL AND anulada_por_id IS NOT NULL AND motivo_anulacion IS NOT NULL));

ALTER TABLE solicitud_actuacion DROP CONSTRAINT solicitud_actuacion_tipo_check;
ALTER TABLE solicitud_actuacion ADD CONSTRAINT solicitud_actuacion_tipo_check CHECK (tipo IN (
    'REGISTRO', 'OBSERVACION', 'ACTUACION', 'DOCUMENTO_AGREGADO', 'DERIVACION_EXTERNA',
    'RESPUESTA_EXTERNA', 'REQUISITOS_REVISADOS', 'DETERMINACION', 'CORRECCION', 'ANULACION'));

-- Un registro por campo corregido, agrupado por la actuación CORRECCION.
CREATE TABLE solicitud_correccion (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    solicitud_id     BIGINT      NOT NULL REFERENCES solicitud (id),
    actuacion_id     BIGINT      NOT NULL REFERENCES solicitud_actuacion (id),
    campo            VARCHAR(40) NOT NULL,
    valor_anterior   VARCHAR(5000),
    valor_nuevo      VARCHAR(5000)
);

CREATE INDEX idx_solicitud_correccion ON solicitud_correccion (solicitud_id, id);

-- ---------- determinación de las autoridades (RF-13, CU-11) ----------

-- Vale la última registrada; las anteriores se conservan. La evidencia va en la actuación.
CREATE TABLE solicitud_determinacion (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    solicitud_id  BIGINT      NOT NULL REFERENCES solicitud (id),
    actuacion_id  BIGINT      NOT NULL UNIQUE REFERENCES solicitud_actuacion (id),
    resultado     VARCHAR(20) NOT NULL CHECK (resultado IN ('APROBADA', 'RECHAZADA', 'OBSERVADA')),
    fecha         DATE        NOT NULL,
    director      BOOLEAN     NOT NULL,
    decano        BOOLEAN     NOT NULL,
    vicedecano    BOOLEAN     NOT NULL,
    motivo        VARCHAR(4000),
    CONSTRAINT ck_determinacion_autoridad CHECK (director OR decano OR vicedecano),
    CONSTRAINT ck_determinacion_motivo CHECK (resultado = 'APROBADA' OR motivo IS NOT NULL)
);

CREATE INDEX idx_solicitud_determinacion ON solicitud_determinacion (solicitud_id, id DESC);

-- ---------- requisitos verificados por solicitud (RF-11, CU-10) ----------

-- Vale la última situación de cada requisito; las anteriores se conservan.
CREATE TABLE solicitud_requisito (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    solicitud_id BIGINT      NOT NULL REFERENCES solicitud (id),
    requisito_id BIGINT      NOT NULL REFERENCES requisito (id),
    actuacion_id BIGINT      NOT NULL REFERENCES solicitud_actuacion (id),
    situacion    VARCHAR(10) NOT NULL CHECK (situacion IN ('CUMPLE', 'FALTA', 'NO_APLICA'))
);

CREATE INDEX idx_solicitud_requisito ON solicitud_requisito (solicitud_id, requisito_id, id DESC);

-- ---------- fechas de recepción y ampliaciones (DEC-F-020, CU-13) ----------

-- Vale la última registrada por periodo y trámite; tipo_tramite nulo = todos los trámites.
CREATE TABLE ventana_recepcion (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    periodo           VARCHAR(20)  NOT NULL,
    tipo_tramite      VARCHAR(40) REFERENCES tipo_tramite (codigo),
    clase             VARCHAR(12)  NOT NULL CHECK (clase IN ('APERTURA', 'AMPLIACION', 'CORRECCION')),
    desde             DATE         NOT NULL,
    hasta             DATE         NOT NULL,
    documento         VARCHAR(500) NOT NULL,
    autoridad         VARCHAR(300) NOT NULL,
    observacion       VARCHAR(1000),
    correspondencia_id BIGINT REFERENCES correspondencia (id),
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_ventana_fechas CHECK (hasta >= desde)
);

CREATE INDEX idx_ventana_recepcion ON ventana_recepcion (periodo, tipo_tramite, id DESC);

-- ---------- cupos del trámite (RF-16, CU-16) ----------

CREATE TABLE cupo_tramite (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    periodo           VARCHAR(20)  NOT NULL,
    tipo_tramite      VARCHAR(40)  NOT NULL REFERENCES tipo_tramite (codigo),
    cupos             INTEGER      NOT NULL CHECK (cupos >= 0),
    origen            VARCHAR(500) NOT NULL,
    observacion       VARCHAR(1000),
    registrado_en     TIMESTAMPTZ  NOT NULL,
    registrado_por_id BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX idx_cupo_tramite ON cupo_tramite (tipo_tramite, periodo, id DESC);

-- ---------- protección ----------

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY['solicitud_correccion', 'solicitud_determinacion',
        'solicitud_requisito', 'ventana_recepcion', 'cupo_tramite']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_solicitudes()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_solicitudes()', tabla);
    END LOOP;
END;
$$;

-- La API autoriza el cambio de una solicitud concreta dentro de su transacción con
-- set_config('ficct.solicitud_autorizada', id, true), después de registrar la corrección.
CREATE FUNCTION proteger_solicitud() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'Las solicitudes no se eliminan'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF (NEW.id, NEW.tipo_tramite, NEW.requisitos_version_id, NEW.limite_materias_id, NEW.creado_en,
        NEW.creado_por_id)
       IS DISTINCT FROM
       (OLD.id, OLD.tipo_tramite, OLD.requisitos_version_id, OLD.limite_materias_id, OLD.creado_en,
        OLD.creado_por_id) THEN
        RAISE EXCEPTION 'El trámite, los requisitos aplicados, el límite aplicado y el registro de una solicitud no se modifican'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF OLD.anulada_en IS NOT NULL THEN
        RAISE EXCEPTION 'Una solicitud anulada no se modifica'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF coalesce(current_setting('ficct.solicitud_autorizada', true), '') <> OLD.id::text THEN
        RAISE EXCEPTION 'Una solicitud solo cambia mediante una corrección o anulación registrada'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER trg_solicitud_inmutable ON solicitud;
CREATE TRIGGER trg_solicitud_protegida BEFORE UPDATE OR DELETE ON solicitud
    FOR EACH ROW EXECUTE FUNCTION proteger_solicitud();

-- Las materias se reemplazan completas al corregirlas; la lista anterior queda en la corrección.
CREATE FUNCTION proteger_solicitud_materia() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF TG_OP = 'DELETE'
       AND coalesce(current_setting('ficct.solicitud_autorizada', true), '')
           = OLD.solicitud_id::text THEN
        RETURN OLD;
    END IF;
    RAISE EXCEPTION 'Las materias de una solicitud solo cambian mediante una corrección registrada'
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

DROP TRIGGER trg_solicitud_materia_inmutable ON solicitud_materia;
CREATE TRIGGER trg_solicitud_materia_protegida BEFORE UPDATE OR DELETE ON solicitud_materia
    FOR EACH ROW EXECUTE FUNCTION proteger_solicitud_materia();

-- ---------- listas iniciales de requisitos ----------

-- Nulo solo en las listas iniciales de esta migración (no las registró una persona usuaria).
ALTER TABLE requisitos_version ALTER COLUMN registrado_por_id DROP NOT NULL;

-- LOCAL = lo que pide siempre la Dirección de Sistemas (carta al Director e histórico); BASE = lo
-- demás. No se incluyen los pagos posteriores a la aprobación. Solo se carga en los trámites que
-- todavía no tienen una lista.
DO
$$
DECLARE
    listas CONSTANT JSONB := '{
      "CAMBIO_CARRERA": [
        ["BASE", "Haber vencido un semestre en la carrera de origen"],
        ["BASE", "Certificado de No Deudor"],
        ["BASE", "Test vocacional (Orientación)"],
        ["BASE", "Formulario de cambio de carrera emitido por Registro y Admisiones"],
        ["LOCAL", "Carta de solicitud dirigida al Director de Carrera (dos copias)"],
        ["BASE", "Fotocopia del carnet de identidad"],
        ["LOCAL", "Histórico académico"]
      ],
      "CAMBIO_CARRERA_INTERNO": [
        ["BASE", "Haber vencido todas las materias hasta el segundo semestre de la carrera de origen"],
        ["BASE", "Formulario de cambio de carrera emitido por el CPD facultativo"],
        ["LOCAL", "Carta de solicitud dirigida al Director de Carrera (dos copias)"],
        ["BASE", "Fotocopia del carnet de identidad"],
        ["LOCAL", "Histórico académico"]
      ],
      "CARRERA_PARALELA": [
        ["BASE", "Haber vencido cuatro semestres de la carrera de origen"],
        ["BASE", "Haber aprobado el 70 % de las materias del último periodo cursado"],
        ["BASE", "No tener otra carrera paralela"],
        ["BASE", "Formulario de carrera paralela emitido por el CPD facultativo"],
        ["LOCAL", "Carta dirigida al Director de Carrera con el motivo, que señale el 70 % aprobado y que no tiene otra carrera paralela"],
        ["BASE", "Fotocopia del carnet de identidad"],
        ["LOCAL", "Histórico académico simple"]
      ],
      "CAMBIO_RESIDENCIA": [
        ["BASE", "Antigüedad según el ingreso: directo, seis semestres vencidos; CUP/PSA o bachiller destacado, un semestre vencido"],
        ["BASE", "Solicitud dirigida al Departamento de Registro y Trámites"],
        ["BASE", "Formulario de cambio de residencia (tres copias)"],
        ["BASE", "Certificado de No Deudor para cambio de residencia"],
        ["LOCAL", "Carta de solicitud dirigida al Director de Carrera (dos copias)"],
        ["BASE", "Fotocopia del carnet de identidad"],
        ["LOCAL", "Histórico académico simple"]
      ],
      "TRASPASO": [
        ["BASE", "Tener al menos cinco materias aprobadas o un semestre en la carrera de origen"],
        ["BASE", "Carta de solicitud de plaza de la universidad de origen"],
        ["BASE", "Formulario de traspaso emitido por Registro y Admisiones"],
        ["LOCAL", "Carta con los motivos del traspaso dirigida al Director de Carrera (dos copias)"],
        ["BASE", "Fotocopia del carnet de identidad"],
        ["LOCAL", "Histórico académico"]
      ],
      "EXENCION_CUP_PSA": [
        ["LOCAL", "Carta con el motivo dirigida al Director de Carrera (dos copias)"],
        ["BASE", "Carta de solicitud a Registro y Admisiones"],
        ["BASE", "Formulario de Registro y Admisiones (tres copias)"],
        ["BASE", "Fotocopia legalizada del título profesional emitido por la UAGRM"],
        ["BASE", "Fotocopia del carnet de identidad"],
        ["LOCAL", "Histórico académico simple"]
      ],
      "CASO_ESPECIAL_ACADEMICO": [
        ["LOCAL", "Las materias no dejan huecos en la malla"],
        ["LOCAL", "La inscripción no se puede hacer por la vía normal"],
        ["LOCAL", "No es un doble levantamiento"],
        ["LOCAL", "Carta de solicitud con las materias pedidas"],
        ["LOCAL", "Histórico académico"],
        ["BASE", "Fotocopia del carnet de identidad"],
        ["BASE", "Boleta de inscripción"]
      ]
    }';
    tramite TEXT;
    version BIGINT;
BEGIN
    FOR tramite IN SELECT jsonb_object_keys(listas) LOOP
        CONTINUE WHEN EXISTS (SELECT 1 FROM requisitos_version WHERE tipo_tramite = tramite);
        INSERT INTO requisitos_version (tipo_tramite, numero, fuente, vigente_desde, observacion,
            registrado_en)
        VALUES (tramite, 1, 'Entrevistas con autoridades y Secretaría de Ingeniería en Sistemas',
                DATE '2026-12-07', 'Lista inicial, por confirmar con la Dirección de Carrera.',
                TIMESTAMPTZ '2026-12-12 00:00:00+00')
        RETURNING id INTO version;
        INSERT INTO requisito (version_id, orden, descripcion, origen)
        SELECT version, r.orden, r.valor ->> 1, r.valor ->> 0
        FROM jsonb_array_elements(listas -> tramite) WITH ORDINALITY AS r (valor, orden);
    END LOOP;
END;
$$;
