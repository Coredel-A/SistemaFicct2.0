-- Incremento 5, primer recorrido de MOD-10: convocatorias (campañas) de postulantes docentes,
-- postulaciones recibidas y CV PDF asociados manualmente por Dirección. RF-21 y CU-21 (parciales).
--
-- Migración aditiva: solo crea tablas nuevas y una función propia. No toca tablas existentes ni
-- depende de las tablas de solicitudes (Incremento 3) ni del directorio de docentes (MOD-09,
-- Incremento 4).
--
-- Estructura técnica reversible (DEC-F-014, DEC-F-024), no reglas institucionales:
-- * convocatoria_docente: título, fechas de inicio y cierre indicadas por Dirección, el texto de los
--   criterios/requisitos tal como se publicaron para ESA convocatoria y la fuente de la publicación.
--   Los criterios no son reglas permanentes ni se evalúan automáticamente. Sin estados: los estados
--   iniciales sugeridos en la especificación (Preparación/Abierta/Cerrada) son una propuesta sin
--   validar y no se implementan todavía.
-- * postulacion_docente: nombre del postulante, fecha en que se recibió la postulación (por correo
--   oficial, que consulta el Director) y observación opcional. Datos mínimos: sin documento de
--   identidad, contacto ni méritos estructurados hasta validar qué datos se conservan. Sin estados
--   ni resultados: la evaluación y la selección son decisiones humanas fuera del sistema.
-- * postulacion_cv: CV en PDF cargado manualmente. El original se guarda fuera de la base de datos
--   (DEC-T-002, ADR-012) y solo Dirección lo consulta (DEC-F-014). Una carga nueva no reemplaza a
--   las anteriores: todas se conservan.
-- * SEPARACIÓN: ninguna tabla referencia a "docente". Un postulante no es un docente activo y no se
--   convierte en uno por registrarse aquí.
-- * Todas las tablas son de solo inserción; la retención de CV está pendiente (DEC-F-014), por lo
--   que no hay borrado.

CREATE TABLE convocatoria_docente (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titulo            VARCHAR(200)  NOT NULL,
    fecha_inicio      DATE          NOT NULL,
    fecha_cierre      DATE          NOT NULL,
    criterios         VARCHAR(10000) NOT NULL,
    fuente            VARCHAR(500)  NOT NULL,
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id),
    CONSTRAINT ck_convocatoria_docente_fechas CHECK (fecha_cierre >= fecha_inicio)
);

CREATE TABLE postulacion_docente (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    convocatoria_id   BIGINT        NOT NULL REFERENCES convocatoria_docente (id),
    nombre_postulante VARCHAR(200)  NOT NULL,
    fecha_recepcion   DATE          NOT NULL,
    observacion       VARCHAR(1000),
    registrado_en     TIMESTAMPTZ   NOT NULL,
    registrado_por_id BIGINT        NOT NULL REFERENCES usuarios (id)
);

CREATE TABLE postulacion_cv (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    postulacion_id       BIGINT       NOT NULL REFERENCES postulacion_docente (id),
    nombre_original      VARCHAR(255) NOT NULL,
    formato              VARCHAR(20)  NOT NULL CHECK (formato = 'PDF'),
    tipo_contenido       VARCHAR(100) NOT NULL,
    tamano_bytes         BIGINT       NOT NULL CHECK (tamano_bytes > 0),
    sha256               CHAR(64)     NOT NULL,
    clave_almacenamiento VARCHAR(500) NOT NULL UNIQUE,
    registrado_en        TIMESTAMPTZ  NOT NULL,
    registrado_por_id    BIGINT       NOT NULL REFERENCES usuarios (id)
);

CREATE INDEX ix_convocatoria_docente_fechas ON convocatoria_docente (fecha_inicio DESC, id DESC);
CREATE INDEX ix_postulacion_docente_convocatoria ON postulacion_docente (convocatoria_id, id);
CREATE INDEX ix_postulacion_cv_postulacion ON postulacion_cv (postulacion_id, id);

CREATE FUNCTION rechazar_cambio_postulantes() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'Los registros de % son de solo inserción', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

DO
$$
DECLARE
    tabla TEXT;
BEGIN
    FOREACH tabla IN ARRAY ARRAY ['convocatoria_docente', 'postulacion_docente', 'postulacion_cv']
    LOOP
        EXECUTE format('CREATE TRIGGER trg_%1$s_inmutable BEFORE UPDATE OR DELETE ON %1$I'
                       ' FOR EACH ROW EXECUTE FUNCTION rechazar_cambio_postulantes()', tabla);
        EXECUTE format('CREATE TRIGGER trg_%1$s_sin_truncate BEFORE TRUNCATE ON %1$I'
                       ' FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_postulantes()', tabla);
    END LOOP;
END;
$$;
