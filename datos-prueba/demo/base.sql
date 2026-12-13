--
-- PostgreSQL database dump
--

\restrict byclfrB7NdjaEVhPIgdHyuIPQAoYQjgqofxjhCcTaafXberIUDpAKGEXJnRWo1d

-- Dumped from database version 17.12 (Debian 17.12-1.pgdg13+1)
-- Dumped by pg_dump version 17.12 (Debian 17.12-1.pgdg13+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: unaccent; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS unaccent WITH SCHEMA public;


--
-- Name: EXTENSION unaccent; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION unaccent IS 'text search dictionary that removes accents';


--
-- Name: bitacora_auditoria_inmutable(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.bitacora_auditoria_inmutable() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'La bitácora de auditoría es de solo inserción: % no está permitido', TG_OP
        USING ERRCODE = 'insufficient_privilege';
END;
$$;


--
-- Name: correspondencia_proteger(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.correspondencia_proteger() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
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


--
-- Name: ocr_procesamiento_proteger(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.ocr_procesamiento_proteger() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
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


--
-- Name: ocr_rechazar_modificacion(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.ocr_rechazar_modificacion() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'El texto OCR es de solo inserción (%): no se modifica ni se borra', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;


--
-- Name: proteger_malla_borrador(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.proteger_malla_borrador() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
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


--
-- Name: proteger_solicitud(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.proteger_solicitud() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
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


--
-- Name: proteger_solicitud_materia(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.proteger_solicitud_materia() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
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


--
-- Name: rechazar_cambio_institucional(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.rechazar_cambio_institucional() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'Los registros de % son de solo inserción', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;


--
-- Name: rechazar_cambio_malla(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.rechazar_cambio_malla() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'La malla curricular es de solo inserción (%): registre una versión nueva', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;


--
-- Name: rechazar_cambio_planificacion(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.rechazar_cambio_planificacion() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'El registro es de solo inserción (%): registre una versión o un evento nuevo', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;


--
-- Name: rechazar_cambio_postulantes(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.rechazar_cambio_postulantes() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'Los registros de % son de solo inserción', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;


--
-- Name: rechazar_cambio_solicitudes(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.rechazar_cambio_solicitudes() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'Los registros de solicitudes y casos especiales son de solo inserción (%): no se modifican ni se borran', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;


--
-- Name: rechazar_modificacion_historial(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.rechazar_modificacion_historial() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'El historial de correspondencia es de solo inserción (%): no se modifica ni se borra', TG_TABLE_NAME
        USING ERRCODE = 'insufficient_privilege';
END;
$$;


--
-- Name: usuarios_sin_borrado(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.usuarios_sin_borrado() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'Las cuentas no se eliminan; se desactivan (DEC-T-004)'
        USING ERRCODE = 'insufficient_privilege';
END;
$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: alerta_atencion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.alerta_atencion (
    id bigint NOT NULL,
    regla character varying(40) NOT NULL,
    entidad_id bigint NOT NULL,
    condicion character varying(40) NOT NULL,
    estado character varying(20) NOT NULL,
    motivo character varying(1000) NOT NULL,
    nota character varying(1000) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT alerta_atencion_estado_check CHECK (((estado)::text = ANY ((ARRAY['ATENDIDA'::character varying, 'PENDIENTE'::character varying])::text[]))),
    CONSTRAINT alerta_atencion_nota_check CHECK ((btrim((nota)::text) <> ''::text))
);


--
-- Name: alerta_atencion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.alerta_atencion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.alerta_atencion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: bitacora_auditoria; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.bitacora_auditoria (
    id bigint NOT NULL,
    fecha_hora timestamp with time zone NOT NULL,
    actor_id bigint,
    actor_nombre_usuario character varying(64),
    accion character varying(60) NOT NULL,
    resultado character varying(20) NOT NULL,
    entidad character varying(60),
    entidad_id character varying(64),
    direccion_ip character varying(45),
    detalle jsonb,
    CONSTRAINT ck_bitacora_resultado CHECK (((resultado)::text = ANY ((ARRAY['EXITO'::character varying, 'FALLO'::character varying, 'DENEGADO'::character varying])::text[])))
);


--
-- Name: TABLE bitacora_auditoria; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.bitacora_auditoria IS 'Bitácora de solo inserción (RNF-06). UPDATE, DELETE y TRUNCATE se rechazan por trigger.';


--
-- Name: bitacora_auditoria_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.bitacora_auditoria ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.bitacora_auditoria_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: cobertura_docente; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cobertura_docente (
    id bigint NOT NULL,
    tipo character varying(20) NOT NULL,
    grupo_id bigint NOT NULL,
    docente_ausente_id bigint,
    desde date NOT NULL,
    hasta date,
    nota character varying(1000),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_cobertura_docente_ausente CHECK ((((tipo)::text = 'INTERINATO'::text) OR (docente_ausente_id IS NOT NULL))),
    CONSTRAINT ck_cobertura_docente_fechas CHECK (((hasta IS NULL) OR (hasta >= desde))),
    CONSTRAINT cobertura_docente_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['INTERINATO'::character varying, 'SUPLENCIA'::character varying, 'ANIO_SABATICO'::character varying])::text[])))
);


--
-- Name: cobertura_docente_estado; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cobertura_docente_estado (
    id bigint NOT NULL,
    cobertura_id bigint NOT NULL,
    secuencia integer NOT NULL,
    estado character varying(20) NOT NULL,
    reemplazo_id bigint,
    observacion character varying(1000),
    documento_id bigint,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_cobertura_estado_reemplazo CHECK ((((estado)::text <> ALL ((ARRAY['PROPUESTO'::character varying, 'DESIGNADO'::character varying])::text[])) OR (reemplazo_id IS NOT NULL))),
    CONSTRAINT ck_cobertura_estado_resolucion CHECK ((((estado)::text <> 'DESIGNADO'::text) OR (documento_id IS NOT NULL))),
    CONSTRAINT cobertura_docente_estado_estado_check CHECK (((estado)::text = ANY ((ARRAY['POR_CUBRIR'::character varying, 'PROPUESTO'::character varying, 'DESIGNADO'::character varying, 'FINALIZADO'::character varying])::text[]))),
    CONSTRAINT cobertura_docente_estado_secuencia_check CHECK ((secuencia > 0))
);


--
-- Name: cobertura_docente_estado_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.cobertura_docente_estado ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.cobertura_docente_estado_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: cobertura_docente_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.cobertura_docente ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.cobertura_docente_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: convocatoria_docente; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.convocatoria_docente (
    id bigint NOT NULL,
    titulo character varying(200) NOT NULL,
    fecha_inicio date NOT NULL,
    fecha_cierre date NOT NULL,
    criterios character varying(10000) NOT NULL,
    fuente character varying(500),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_convocatoria_docente_fechas CHECK ((fecha_cierre >= fecha_inicio))
);


--
-- Name: convocatoria_docente_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.convocatoria_docente ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.convocatoria_docente_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: convocatoria_estado; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.convocatoria_estado (
    id bigint NOT NULL,
    convocatoria_id bigint NOT NULL,
    estado character varying(20) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT convocatoria_estado_estado_check CHECK (((estado)::text = ANY ((ARRAY['BORRADOR'::character varying, 'ABIERTA'::character varying, 'CERRADA'::character varying, 'FINALIZADA'::character varying])::text[])))
);


--
-- Name: convocatoria_estado_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.convocatoria_estado ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.convocatoria_estado_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: correspondencia; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.correspondencia (
    id bigint NOT NULL,
    tipo character varying(10) NOT NULL,
    referencia_externa character varying(200),
    asunto character varying(500),
    resumen character varying(4000),
    remitente character varying(300),
    destinatario character varying(300),
    unidad_relacionada character varying(300),
    fecha_documento date,
    fecha_recepcion date,
    fecha_emision date,
    fecha_seguimiento date,
    respuesta_registrada_en timestamp with time zone,
    creado_en timestamp with time zone NOT NULL,
    creado_por_id bigint NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    responsable_id bigint,
    anulada_en timestamp with time zone,
    anulada_por_id bigint,
    motivo_anulacion character varying(1000),
    CONSTRAINT ck_correspondencia_anulacion_completa CHECK ((((anulada_en IS NULL) AND (anulada_por_id IS NULL) AND (motivo_anulacion IS NULL)) OR ((anulada_en IS NOT NULL) AND (anulada_por_id IS NOT NULL) AND (motivo_anulacion IS NOT NULL)))),
    CONSTRAINT ck_correspondencia_fecha_emision CHECK (((fecha_emision IS NULL) OR ((tipo)::text = 'EMITIDA'::text))),
    CONSTRAINT ck_correspondencia_fecha_recepcion CHECK (((fecha_recepcion IS NULL) OR ((tipo)::text = 'RECIBIDA'::text))),
    CONSTRAINT correspondencia_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['RECIBIDA'::character varying, 'EMITIDA'::character varying])::text[])))
);


--
-- Name: correspondencia_actuacion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.correspondencia_actuacion (
    id bigint NOT NULL,
    correspondencia_id bigint NOT NULL,
    tipo character varying(40) NOT NULL,
    fecha_actuacion date,
    descripcion character varying(4000),
    origen_externo character varying(300),
    adjunto_id bigint,
    correspondencia_relacionada_id bigint,
    valor_anterior character varying(40),
    valor_nuevo character varying(40),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL
);


--
-- Name: correspondencia_actuacion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.correspondencia_actuacion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.correspondencia_actuacion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: correspondencia_adjunto; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.correspondencia_adjunto (
    id bigint NOT NULL,
    correspondencia_id bigint NOT NULL,
    nombre_original character varying(255) NOT NULL,
    formato character varying(10) NOT NULL,
    tipo_contenido character varying(150) NOT NULL,
    tamano_bytes bigint NOT NULL,
    sha256 character(64) NOT NULL,
    clave_almacenamiento character varying(200) NOT NULL,
    cargado_en timestamp with time zone NOT NULL,
    cargado_por_id bigint NOT NULL,
    CONSTRAINT correspondencia_adjunto_tamano_bytes_check CHECK ((tamano_bytes > 0))
);


--
-- Name: correspondencia_adjunto_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.correspondencia_adjunto ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.correspondencia_adjunto_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: correspondencia_correccion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.correspondencia_correccion (
    id bigint NOT NULL,
    correspondencia_id bigint NOT NULL,
    actuacion_id bigint NOT NULL,
    campo character varying(40) NOT NULL,
    valor_anterior character varying(4000),
    valor_nuevo character varying(4000),
    motivo character varying(1000) NOT NULL,
    corregido_en timestamp with time zone NOT NULL,
    corregido_por_id bigint NOT NULL
);


--
-- Name: correspondencia_correccion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.correspondencia_correccion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.correspondencia_correccion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: correspondencia_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.correspondencia ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.correspondencia_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: correspondencia_relacion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.correspondencia_relacion (
    id bigint NOT NULL,
    origen_id bigint NOT NULL,
    destino_id bigint NOT NULL,
    tipo character varying(30) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_relacion_distinta CHECK ((origen_id <> destino_id))
);


--
-- Name: correspondencia_relacion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.correspondencia_relacion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.correspondencia_relacion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: cupo_referencia; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cupo_referencia (
    id bigint NOT NULL,
    periodo character varying(20) NOT NULL,
    materia character varying(100) NOT NULL,
    grupo character varying(20),
    cupos_disponibles integer NOT NULL,
    origen character varying(500) NOT NULL,
    observacion character varying(1000),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT cupo_referencia_cupos_disponibles_check CHECK ((cupos_disponibles >= 0))
);


--
-- Name: cupo_referencia_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.cupo_referencia ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.cupo_referencia_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: cupo_tramite; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cupo_tramite (
    id bigint NOT NULL,
    periodo character varying(20) NOT NULL,
    tipo_tramite character varying(40) NOT NULL,
    cupos integer NOT NULL,
    origen character varying(500) NOT NULL,
    observacion character varying(1000),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT cupo_tramite_cupos_check CHECK ((cupos >= 0))
);


--
-- Name: cupo_tramite_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.cupo_tramite ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.cupo_tramite_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: docente; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.docente (
    id bigint NOT NULL,
    nombre_completo character varying(200) NOT NULL,
    identificador character varying(40),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL
);


--
-- Name: docente_datos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.docente_datos (
    id bigint NOT NULL,
    docente_id bigint NOT NULL,
    correo_institucional character varying(200) NOT NULL,
    categoria character varying(10) NOT NULL,
    fuente character varying(500) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT docente_datos_categoria_check CHECK (((categoria)::text = ANY ((ARRAY['TITULAR'::character varying, 'INTERINO'::character varying, 'INVITADO'::character varying])::text[])))
);


--
-- Name: docente_datos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.docente_datos ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.docente_datos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: docente_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.docente ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.docente_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: docente_origen_postulacion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.docente_origen_postulacion (
    id bigint NOT NULL,
    docente_id bigint NOT NULL,
    postulacion_id bigint NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL
);


--
-- Name: docente_origen_postulacion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.docente_origen_postulacion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.docente_origen_postulacion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: docente_vigencia; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.docente_vigencia (
    id bigint NOT NULL,
    docente_id bigint NOT NULL,
    estado character varying(10) NOT NULL,
    desde date NOT NULL,
    fuente character varying(500) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT docente_vigencia_estado_check CHECK (((estado)::text = ANY ((ARRAY['ACTIVO'::character varying, 'INACTIVO'::character varying])::text[])))
);


--
-- Name: docente_vigencia_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.docente_vigencia ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.docente_vigencia_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: evento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evento (
    id bigint NOT NULL,
    nombre character varying(200) NOT NULL,
    tipo character varying(60) NOT NULL,
    fecha_inicio date NOT NULL,
    fecha_fin date NOT NULL,
    lugar_o_enlace character varying(300) NOT NULL,
    expositor character varying(200) NOT NULL,
    participantes_estimados integer,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_evento_fechas CHECK ((fecha_fin >= fecha_inicio)),
    CONSTRAINT evento_participantes_estimados_check CHECK ((participantes_estimados > 0))
);


--
-- Name: evento_documento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evento_documento (
    id bigint NOT NULL,
    evento_id bigint NOT NULL,
    tipo character varying(20) NOT NULL,
    participante_id bigint,
    documento_id bigint NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT evento_documento_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['LISTA_ASISTENCIA'::character varying, 'CERTIFICADO'::character varying])::text[])))
);


--
-- Name: evento_documento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.evento_documento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.evento_documento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: evento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.evento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.evento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: evento_participante; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evento_participante (
    id bigint NOT NULL,
    evento_id bigint NOT NULL,
    nombre_completo character varying(200) NOT NULL,
    registro_universitario character varying(20),
    correo character varying(200) NOT NULL,
    celular character varying(30),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL
);


--
-- Name: evento_participante_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.evento_participante ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.evento_participante_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: flyway_schema_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.flyway_schema_history (
    installed_rank integer NOT NULL,
    version character varying(50),
    description character varying(200) NOT NULL,
    type character varying(20) NOT NULL,
    script character varying(1000) NOT NULL,
    checksum integer,
    installed_by character varying(100) NOT NULL,
    installed_on timestamp without time zone DEFAULT now() NOT NULL,
    execution_time integer NOT NULL,
    success boolean NOT NULL
);


--
-- Name: malla_borrador; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.malla_borrador (
    id bigint NOT NULL,
    contenido jsonb NOT NULL,
    version integer DEFAULT 1 NOT NULL,
    basada_en_id bigint,
    creado_en timestamp with time zone NOT NULL,
    creado_por_id bigint NOT NULL,
    actualizado_en timestamp with time zone NOT NULL,
    actualizado_por_id bigint NOT NULL,
    registrada_como_id bigint,
    descartado_en timestamp with time zone,
    CONSTRAINT ck_malla_borrador_cierre CHECK (((registrada_como_id IS NULL) OR (descartado_en IS NULL)))
);


--
-- Name: malla_borrador_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.malla_borrador ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.malla_borrador_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: malla_documento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.malla_documento (
    id bigint NOT NULL,
    version_id bigint NOT NULL,
    nombre_original character varying(255) NOT NULL,
    formato character varying(10) NOT NULL,
    tipo_contenido character varying(120) NOT NULL,
    tamano_bytes bigint NOT NULL,
    sha256 character(64) NOT NULL,
    clave_almacenamiento character varying(200) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT malla_documento_tamano_bytes_check CHECK ((tamano_bytes > 0))
);


--
-- Name: malla_documento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.malla_documento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.malla_documento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: malla_equivalencia; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.malla_equivalencia (
    id bigint NOT NULL,
    materia_origen_id bigint NOT NULL,
    materia_destino_id bigint NOT NULL,
    resolucion character varying(200) NOT NULL,
    observacion character varying(500),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_malla_equivalencia_distintas CHECK ((materia_origen_id <> materia_destino_id))
);


--
-- Name: malla_equivalencia_anulacion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.malla_equivalencia_anulacion (
    id bigint NOT NULL,
    equivalencia_id bigint NOT NULL,
    motivo character varying(500) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL
);


--
-- Name: malla_equivalencia_anulacion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.malla_equivalencia_anulacion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.malla_equivalencia_anulacion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: malla_equivalencia_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.malla_equivalencia ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.malla_equivalencia_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: malla_materia; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.malla_materia (
    id bigint NOT NULL,
    version_id bigint NOT NULL,
    orden integer NOT NULL,
    sigla character varying(20) NOT NULL,
    nombre character varying(200) NOT NULL,
    semestre smallint,
    electiva boolean DEFAULT false NOT NULL,
    grupo_electivo character varying(100),
    area character varying(100),
    mencion character varying(100),
    CONSTRAINT ck_malla_materia_grupo_electivo CHECK (((grupo_electivo IS NULL) OR electiva)),
    CONSTRAINT ck_malla_materia_semestre CHECK (((semestre IS NOT NULL) OR electiva)),
    CONSTRAINT malla_materia_orden_check CHECK ((orden > 0)),
    CONSTRAINT malla_materia_semestre_check CHECK (((semestre IS NULL) OR (semestre > 0)))
);


--
-- Name: malla_materia_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.malla_materia ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.malla_materia_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: malla_relacion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.malla_relacion (
    id bigint NOT NULL,
    version_id bigint NOT NULL,
    tipo character varying(20) NOT NULL,
    materia_origen_id bigint NOT NULL,
    materia_destino_id bigint NOT NULL,
    nota character varying(500),
    CONSTRAINT ck_malla_relacion_distintas CHECK ((materia_origen_id <> materia_destino_id)),
    CONSTRAINT malla_relacion_tipo_check CHECK (((tipo)::text = 'PRERREQUISITO'::text))
);


--
-- Name: malla_relacion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.malla_relacion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.malla_relacion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: malla_version; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.malla_version (
    id bigint NOT NULL,
    carrera_codigo character varying(20) NOT NULL,
    carrera_nombre character varying(200) NOT NULL,
    plan_codigo character varying(40),
    numero integer NOT NULL,
    fuente character varying(500) NOT NULL,
    vigente_desde date,
    observacion character varying(1000),
    basada_en_id bigint,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    duracion_anios smallint,
    cantidad_semestres smallint,
    CONSTRAINT malla_version_cantidad_semestres_check CHECK (((cantidad_semestres IS NULL) OR ((cantidad_semestres >= 1) AND (cantidad_semestres <= 20)))),
    CONSTRAINT malla_version_duracion_anios_check CHECK (((duracion_anios IS NULL) OR ((duracion_anios >= 1) AND (duracion_anios <= 15)))),
    CONSTRAINT malla_version_numero_check CHECK ((numero > 0))
);


--
-- Name: malla_version_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.malla_version ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.malla_version_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: malla_vigencia; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.malla_vigencia (
    id bigint NOT NULL,
    carrera_codigo character varying(20) NOT NULL,
    plan_codigo character varying(40) NOT NULL,
    version_id bigint,
    motivo character varying(500) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL
);


--
-- Name: malla_vigencia_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.malla_vigencia ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.malla_vigencia_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: mesa_curso; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mesa_curso (
    id bigint NOT NULL,
    tipo character varying(30) NOT NULL,
    carrera_codigo character varying(20) NOT NULL,
    periodo character varying(20) NOT NULL,
    malla_version_id bigint NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT mesa_curso_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['MESA_EXAMINADORA'::character varying, 'MESA_EXTRAORDINARIA'::character varying, 'CURSO_VERANO'::character varying])::text[])))
);


--
-- Name: mesa_curso_docente; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mesa_curso_docente (
    id bigint NOT NULL,
    version_id bigint NOT NULL,
    sesion_id bigint NOT NULL,
    orden integer NOT NULL,
    docente_id bigint NOT NULL,
    CONSTRAINT mesa_curso_docente_orden_check CHECK ((orden > 0))
);


--
-- Name: mesa_curso_docente_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.mesa_curso_docente ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.mesa_curso_docente_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: mesa_curso_documento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mesa_curso_documento (
    id bigint NOT NULL,
    mesa_curso_id bigint NOT NULL,
    nombre_original character varying(255) NOT NULL,
    formato character varying(20) NOT NULL,
    tipo_contenido character varying(100) NOT NULL,
    tamano_bytes bigint NOT NULL,
    sha256 character(64) NOT NULL,
    clave_almacenamiento character varying(500) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT mesa_curso_documento_tamano_bytes_check CHECK ((tamano_bytes > 0))
);


--
-- Name: mesa_curso_documento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.mesa_curso_documento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.mesa_curso_documento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: mesa_curso_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.mesa_curso ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.mesa_curso_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: mesa_curso_oficio; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mesa_curso_oficio (
    id bigint NOT NULL,
    version_id bigint NOT NULL,
    codigo character varying(60) NOT NULL,
    fecha date NOT NULL,
    observacion character varying(500),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL
);


--
-- Name: mesa_curso_oficio_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.mesa_curso_oficio ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.mesa_curso_oficio_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: mesa_curso_sesion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mesa_curso_sesion (
    id bigint NOT NULL,
    version_id bigint NOT NULL,
    malla_version_id bigint NOT NULL,
    materia_id bigint NOT NULL,
    orden integer NOT NULL,
    fecha date,
    hora_inicio time without time zone,
    hora_fin time without time zone,
    aula character varying(100),
    aplica_a character varying(20) NOT NULL,
    CONSTRAINT ck_mesa_curso_sesion_horas CHECK (((hora_fin IS NULL) OR (hora_fin > hora_inicio))),
    CONSTRAINT mesa_curso_sesion_aplica_a_check CHECK (((aplica_a)::text = ANY ((ARRAY['TODOS'::character varying, 'REPITENTES'::character varying])::text[]))),
    CONSTRAINT mesa_curso_sesion_orden_check CHECK ((orden > 0))
);


--
-- Name: mesa_curso_sesion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.mesa_curso_sesion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.mesa_curso_sesion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: mesa_curso_version; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mesa_curso_version (
    id bigint NOT NULL,
    mesa_curso_id bigint NOT NULL,
    malla_version_id bigint NOT NULL,
    numero integer NOT NULL,
    documento_id bigint,
    motivo_cambio character varying(500),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_mesa_curso_version_motivo CHECK (((numero = 1) OR (motivo_cambio IS NOT NULL))),
    CONSTRAINT mesa_curso_version_numero_check CHECK ((numero > 0))
);


--
-- Name: mesa_curso_version_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.mesa_curso_version ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.mesa_curso_version_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: mesa_extraordinaria_carta; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mesa_extraordinaria_carta (
    id bigint NOT NULL,
    estudiante_nombre character varying(200) NOT NULL,
    estudiante_registro character varying(20) NOT NULL,
    fecha date NOT NULL,
    documento_id bigint NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL
);


--
-- Name: mesa_extraordinaria_carta_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.mesa_extraordinaria_carta ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.mesa_extraordinaria_carta_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: modalidad; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.modalidad (
    codigo character varying(20) NOT NULL,
    nombre character varying(100) NOT NULL,
    habilitada boolean NOT NULL
);


--
-- Name: ocr_procesamiento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ocr_procesamiento (
    id bigint NOT NULL,
    origen character varying(40) NOT NULL,
    correspondencia_id bigint NOT NULL,
    adjunto_id bigint NOT NULL,
    sha256_original character(64) NOT NULL,
    estado character varying(20) NOT NULL,
    codigo_error character varying(60),
    mensaje_error character varying(500),
    motor character varying(120),
    paginas integer,
    solicitado_en timestamp with time zone NOT NULL,
    solicitado_por_id bigint NOT NULL,
    iniciado_en timestamp with time zone,
    finalizado_en timestamp with time zone,
    validado_en timestamp with time zone,
    validado_por_id bigint,
    CONSTRAINT ck_ocr_error CHECK ((((estado)::text = 'FALLIDO'::text) = (codigo_error IS NOT NULL))),
    CONSTRAINT ck_ocr_validacion CHECK ((((estado)::text = 'VALIDADO'::text) = ((validado_en IS NOT NULL) AND (validado_por_id IS NOT NULL)))),
    CONSTRAINT ocr_procesamiento_estado_check CHECK (((estado)::text = ANY ((ARRAY['PENDIENTE'::character varying, 'EN_PROCESO'::character varying, 'EXTRAIDO'::character varying, 'VALIDADO'::character varying, 'FALLIDO'::character varying])::text[]))),
    CONSTRAINT ocr_procesamiento_origen_check CHECK (((origen)::text = 'CORRESPONDENCIA_ADJUNTO'::text)),
    CONSTRAINT ocr_procesamiento_paginas_check CHECK (((paginas IS NULL) OR (paginas > 0)))
);


--
-- Name: ocr_procesamiento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.ocr_procesamiento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.ocr_procesamiento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: ocr_segmento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ocr_segmento (
    id bigint NOT NULL,
    procesamiento_id bigint NOT NULL,
    pagina integer NOT NULL,
    orden integer NOT NULL,
    texto character varying(2000) NOT NULL,
    confianza numeric(5,2),
    CONSTRAINT ocr_segmento_confianza_check CHECK (((confianza IS NULL) OR ((confianza >= (0)::numeric) AND (confianza <= (100)::numeric)))),
    CONSTRAINT ocr_segmento_orden_check CHECK ((orden > 0)),
    CONSTRAINT ocr_segmento_pagina_check CHECK ((pagina > 0))
);


--
-- Name: ocr_segmento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.ocr_segmento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.ocr_segmento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: ocr_texto; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ocr_texto (
    id bigint NOT NULL,
    procesamiento_id bigint NOT NULL,
    numero integer NOT NULL,
    origen character varying(20) NOT NULL,
    texto text NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint,
    CONSTRAINT ck_ocr_texto_autor CHECK ((((origen)::text = 'MOTOR'::text) = (registrado_por_id IS NULL))),
    CONSTRAINT ocr_texto_numero_check CHECK ((numero > 0)),
    CONSTRAINT ocr_texto_origen_check CHECK (((origen)::text = ANY ((ARRAY['MOTOR'::character varying, 'CORRECCION'::character varying])::text[])))
);


--
-- Name: ocr_texto_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.ocr_texto ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.ocr_texto_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: oferta_documento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.oferta_documento (
    id bigint NOT NULL,
    oferta_id bigint NOT NULL,
    tipo character varying(40) NOT NULL,
    documento_id bigint NOT NULL,
    CONSTRAINT ck_oferta_documento_tipo CHECK (((tipo)::text = ANY ((ARRAY['CRONOGRAMA'::character varying, 'AUTORIZACION'::character varying, 'APROBACION_VICEDECANO'::character varying])::text[])))
);


--
-- Name: oferta_documento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.oferta_documento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.oferta_documento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: oferta_grupo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.oferta_grupo (
    id bigint NOT NULL,
    oferta_id bigint NOT NULL,
    malla_version_id bigint NOT NULL,
    materia_id bigint NOT NULL,
    orden integer NOT NULL,
    codigo character varying(20) NOT NULL,
    modalidad character varying(20) NOT NULL,
    capacidad integer,
    capacidad_origen character varying(200),
    docente_id bigint,
    CONSTRAINT ck_oferta_grupo_capacidad_origen CHECK (((capacidad IS NULL) OR (capacidad_origen IS NOT NULL))),
    CONSTRAINT oferta_grupo_capacidad_check CHECK (((capacidad IS NULL) OR (capacidad > 0))),
    CONSTRAINT oferta_grupo_orden_check CHECK ((orden > 0))
);


--
-- Name: oferta_grupo_compartido; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.oferta_grupo_compartido (
    grupo_id bigint NOT NULL,
    unidad character varying(200) NOT NULL,
    dicta character varying(20) NOT NULL,
    CONSTRAINT oferta_grupo_compartido_dicta_check CHECK (((dicta)::text = ANY ((ARRAY['ESTA_CARRERA'::character varying, 'OTRA_UNIDAD'::character varying])::text[])))
);


--
-- Name: oferta_grupo_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.oferta_grupo ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.oferta_grupo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: oferta_sesion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.oferta_sesion (
    id bigint NOT NULL,
    oferta_id bigint NOT NULL,
    grupo_id bigint NOT NULL,
    dia smallint NOT NULL,
    hora_inicio time without time zone NOT NULL,
    hora_fin time without time zone NOT NULL,
    CONSTRAINT ck_oferta_sesion_horas CHECK ((hora_fin > hora_inicio)),
    CONSTRAINT oferta_sesion_dia_check CHECK (((dia >= 1) AND (dia <= 7)))
);


--
-- Name: oferta_sesion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.oferta_sesion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.oferta_sesion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: oferta_version; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.oferta_version (
    id bigint NOT NULL,
    carrera_codigo character varying(20) NOT NULL,
    periodo character varying(20) NOT NULL,
    numero integer NOT NULL,
    malla_version_id bigint NOT NULL,
    basada_en_id bigint,
    fuente character varying(500) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    oficio_correccion character varying(60),
    CONSTRAINT oferta_version_numero_check CHECK ((numero > 0))
);


--
-- Name: oferta_version_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.oferta_version ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.oferta_version_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: parametro_historial; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.parametro_historial (
    id bigint NOT NULL,
    clave character varying(60) NOT NULL,
    valor integer NOT NULL,
    vigente_desde date NOT NULL,
    motivo character varying(1000) NOT NULL,
    fuente character varying(500),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint,
    CONSTRAINT parametro_historial_clave_check CHECK (((clave)::text = 'CASOS_ESPECIALES_LIMITE_MATERIAS'::text)),
    CONSTRAINT parametro_historial_valor_check CHECK ((valor > 0))
);


--
-- Name: parametro_historial_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.parametro_historial ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.parametro_historial_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: pasantia; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pasantia (
    id bigint NOT NULL,
    tipo character varying(20) NOT NULL,
    estudiante_nombre character varying(200) NOT NULL,
    estudiante_registro character varying(20) NOT NULL,
    empresa_destino character varying(200) NOT NULL,
    fecha_solicitud date NOT NULL,
    carta_documento_id bigint NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT pasantia_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['PASANTIA'::character varying, 'TRABAJO_DIRIGIDO'::character varying])::text[])))
);


--
-- Name: pasantia_estado; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pasantia_estado (
    id bigint NOT NULL,
    pasantia_id bigint NOT NULL,
    estado character varying(30) NOT NULL,
    observacion character varying(1000),
    documento_id bigint,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT pasantia_estado_estado_check CHECK (((estado)::text = ANY ((ARRAY['SOLICITADA'::character varying, 'CARTA_ENVIADA'::character varying, 'ACEPTADA_POR_EMPRESA'::character varying, 'RECHAZADA_POR_EMPRESA'::character varying, 'CON_VISTO_BUENO'::character varying])::text[])))
);


--
-- Name: pasantia_estado_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.pasantia_estado ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.pasantia_estado_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: pasantia_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.pasantia ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.pasantia_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: planificacion_documento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.planificacion_documento (
    id bigint NOT NULL,
    nombre_original character varying(255) NOT NULL,
    tamano_bytes bigint NOT NULL,
    sha256 character(64) NOT NULL,
    clave_almacenamiento character varying(500) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT planificacion_documento_tamano_bytes_check CHECK ((tamano_bytes > 0))
);


--
-- Name: planificacion_documento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.planificacion_documento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.planificacion_documento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: planificacion_estado; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.planificacion_estado (
    id bigint NOT NULL,
    mesa_version_id bigint,
    oferta_id bigint,
    secuencia integer NOT NULL,
    estado character varying(20) NOT NULL,
    observacion character varying(1000),
    documento_id bigint,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_planificacion_estado_aceptado CHECK ((((estado)::text <> 'ACEPTADO'::text) OR (documento_id IS NOT NULL))),
    CONSTRAINT ck_planificacion_estado_sujeto CHECK ((num_nonnulls(mesa_version_id, oferta_id) = 1)),
    CONSTRAINT ck_planificacion_estado_valor CHECK (((estado)::text = ANY ((ARRAY['EN_ESPERA'::character varying, 'ACEPTADO'::character varying, 'OBSERVADO'::character varying, 'RECHAZADO'::character varying, 'EN_CURSO'::character varying, 'CERRADO'::character varying])::text[]))),
    CONSTRAINT planificacion_estado_secuencia_check CHECK ((secuencia > 0))
);


--
-- Name: planificacion_estado_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.planificacion_estado ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.planificacion_estado_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: poa_actividad; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.poa_actividad (
    id bigint NOT NULL,
    gestion_id bigint NOT NULL,
    orden integer NOT NULL,
    descripcion character varying(500) NOT NULL,
    meta character varying(500),
    presupuesto_asignado numeric(14,2) NOT NULL,
    codigo character varying(30),
    indicador character varying(500),
    responsable character varying(200),
    CONSTRAINT poa_actividad_orden_check CHECK ((orden > 0)),
    CONSTRAINT poa_actividad_presupuesto_asignado_check CHECK ((presupuesto_asignado >= (0)::numeric))
);


--
-- Name: poa_actividad_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.poa_actividad ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.poa_actividad_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: poa_avance; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.poa_avance (
    id bigint NOT NULL,
    actividad_id bigint NOT NULL,
    fecha_corte date NOT NULL,
    porcentaje_avance numeric(5,2) NOT NULL,
    monto_ejecutado numeric(14,2) NOT NULL,
    estado character varying(20) NOT NULL,
    observacion character varying(1000),
    documento_id bigint,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT poa_avance_estado_check CHECK (((estado)::text = ANY ((ARRAY['PENDIENTE'::character varying, 'EN_CURSO'::character varying, 'CUMPLIDA'::character varying])::text[]))),
    CONSTRAINT poa_avance_monto_ejecutado_check CHECK ((monto_ejecutado >= (0)::numeric)),
    CONSTRAINT poa_avance_porcentaje_avance_check CHECK (((porcentaje_avance >= (0)::numeric) AND (porcentaje_avance <= (100)::numeric)))
);


--
-- Name: poa_avance_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.poa_avance ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.poa_avance_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: poa_documento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.poa_documento (
    id bigint NOT NULL,
    gestion_id bigint NOT NULL,
    tipo character varying(10) NOT NULL,
    documento_id bigint NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT poa_documento_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['FIRMADO'::character varying, 'DIGITAL'::character varying])::text[])))
);


--
-- Name: poa_documento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.poa_documento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.poa_documento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: poa_gestion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.poa_gestion (
    id bigint NOT NULL,
    anio integer NOT NULL,
    presupuesto_total numeric(14,2) NOT NULL,
    documento_id bigint,
    observacion character varying(1000),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT poa_gestion_anio_check CHECK (((anio >= 2000) AND (anio <= 2100))),
    CONSTRAINT poa_gestion_presupuesto_total_check CHECK ((presupuesto_total >= (0)::numeric))
);


--
-- Name: poa_gestion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.poa_gestion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.poa_gestion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: poa_partida; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.poa_partida (
    id bigint NOT NULL,
    gestion_id bigint NOT NULL,
    orden integer NOT NULL,
    codigo character varying(30),
    descripcion character varying(300) NOT NULL,
    monto numeric(14,2) NOT NULL,
    CONSTRAINT poa_partida_monto_check CHECK ((monto >= (0)::numeric)),
    CONSTRAINT poa_partida_orden_check CHECK ((orden > 0))
);


--
-- Name: poa_partida_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.poa_partida ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.poa_partida_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: postulacion_cv; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.postulacion_cv (
    id bigint NOT NULL,
    postulacion_id bigint NOT NULL,
    nombre_original character varying(255) NOT NULL,
    formato character varying(20) NOT NULL,
    tipo_contenido character varying(100) NOT NULL,
    tamano_bytes bigint NOT NULL,
    sha256 character(64) NOT NULL,
    clave_almacenamiento character varying(500) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT postulacion_cv_formato_check CHECK (((formato)::text = 'PDF'::text)),
    CONSTRAINT postulacion_cv_tamano_bytes_check CHECK ((tamano_bytes > 0))
);


--
-- Name: postulacion_cv_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.postulacion_cv ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.postulacion_cv_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: postulacion_docente; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.postulacion_docente (
    id bigint NOT NULL,
    convocatoria_id bigint NOT NULL,
    nombre_postulante character varying(200) NOT NULL,
    fecha_recepcion date NOT NULL,
    observacion character varying(1000),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    ci character varying(20),
    correo character varying(200),
    telefono character varying(30),
    tiene_diplomado boolean,
    tiene_maestria boolean,
    area_interes character varying(500)
);


--
-- Name: postulacion_docente_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.postulacion_docente ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.postulacion_docente_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: postulacion_estado; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.postulacion_estado (
    id bigint NOT NULL,
    postulacion_id bigint NOT NULL,
    estado character varying(20) NOT NULL,
    resultado character varying(1000),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT postulacion_estado_estado_check CHECK (((estado)::text = ANY ((ARRAY['RECIBIDA'::character varying, 'FUERA_DE_PLAZO'::character varying, 'EN_EVALUACION'::character varying, 'SELECCIONADA'::character varying, 'NO_SELECCIONADA'::character varying])::text[])))
);


--
-- Name: postulacion_estado_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.postulacion_estado ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.postulacion_estado_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: requisito; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.requisito (
    id bigint NOT NULL,
    version_id bigint NOT NULL,
    orden integer NOT NULL,
    descripcion character varying(1000) NOT NULL,
    origen character varying(10) NOT NULL,
    CONSTRAINT requisito_orden_check CHECK ((orden > 0)),
    CONSTRAINT requisito_origen_check CHECK (((origen)::text = ANY ((ARRAY['BASE'::character varying, 'LOCAL'::character varying])::text[])))
);


--
-- Name: requisito_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.requisito ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.requisito_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: requisitos_version; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.requisitos_version (
    id bigint NOT NULL,
    tipo_tramite character varying(40) NOT NULL,
    numero integer NOT NULL,
    fuente character varying(500) NOT NULL,
    vigente_desde date NOT NULL,
    observacion character varying(1000),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint,
    CONSTRAINT requisitos_version_numero_check CHECK ((numero > 0))
);


--
-- Name: requisitos_version_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.requisitos_version ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.requisitos_version_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: solicitud; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.solicitud (
    id bigint NOT NULL,
    tipo_tramite character varying(40) NOT NULL,
    estudiante_nombre character varying(300) NOT NULL,
    estudiante_registro character varying(30),
    periodo character varying(20) NOT NULL,
    fecha_recepcion date NOT NULL,
    descripcion character varying(4000),
    requisitos_version_id bigint,
    ppa numeric(5,2),
    limite_materias_id bigint,
    creado_en timestamp with time zone NOT NULL,
    creado_por_id bigint NOT NULL,
    procedencia character varying(200),
    version integer DEFAULT 1 NOT NULL,
    anulada_en timestamp with time zone,
    anulada_por_id bigint,
    motivo_anulacion character varying(1000),
    CONSTRAINT ck_solicitud_anulacion_completa CHECK ((((anulada_en IS NULL) AND (anulada_por_id IS NULL) AND (motivo_anulacion IS NULL)) OR ((anulada_en IS NOT NULL) AND (anulada_por_id IS NOT NULL) AND (motivo_anulacion IS NOT NULL)))),
    CONSTRAINT solicitud_ppa_check CHECK (((ppa IS NULL) OR ((ppa >= (0)::numeric) AND (ppa <= (100)::numeric))))
);


--
-- Name: solicitud_actuacion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.solicitud_actuacion (
    id bigint NOT NULL,
    solicitud_id bigint NOT NULL,
    tipo character varying(40) NOT NULL,
    fecha_evento date,
    descripcion character varying(4000),
    unidad_externa character varying(300),
    resultado_comunicado character varying(1000),
    derivacion_id bigint,
    adjunto_id bigint,
    correspondencia_id bigint,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_solicitud_evento_externo CHECK ((((tipo)::text <> ALL ((ARRAY['DERIVACION_EXTERNA'::character varying, 'RESPUESTA_EXTERNA'::character varying])::text[])) OR ((unidad_externa IS NOT NULL) AND (fecha_evento IS NOT NULL)))),
    CONSTRAINT ck_solicitud_resultado_solo_respuesta CHECK ((((resultado_comunicado IS NULL) AND (derivacion_id IS NULL)) OR ((tipo)::text = 'RESPUESTA_EXTERNA'::text))),
    CONSTRAINT solicitud_actuacion_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['REGISTRO'::character varying, 'OBSERVACION'::character varying, 'ACTUACION'::character varying, 'DOCUMENTO_AGREGADO'::character varying, 'DERIVACION_EXTERNA'::character varying, 'RESPUESTA_EXTERNA'::character varying, 'REQUISITOS_REVISADOS'::character varying, 'EN_REVISION'::character varying, 'DETERMINACION'::character varying, 'FINALIZACION'::character varying, 'CORRECCION'::character varying, 'ANULACION'::character varying])::text[])))
);


--
-- Name: solicitud_actuacion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.solicitud_actuacion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.solicitud_actuacion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: solicitud_adjunto; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.solicitud_adjunto (
    id bigint NOT NULL,
    solicitud_id bigint NOT NULL,
    nombre_original character varying(255) NOT NULL,
    formato character varying(10) NOT NULL,
    tipo_contenido character varying(150) NOT NULL,
    tamano_bytes bigint NOT NULL,
    sha256 character(64) NOT NULL,
    clave_almacenamiento character varying(200) NOT NULL,
    cargado_en timestamp with time zone NOT NULL,
    cargado_por_id bigint NOT NULL,
    CONSTRAINT solicitud_adjunto_tamano_bytes_check CHECK ((tamano_bytes > 0))
);


--
-- Name: solicitud_adjunto_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.solicitud_adjunto ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.solicitud_adjunto_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: solicitud_correccion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.solicitud_correccion (
    id bigint NOT NULL,
    solicitud_id bigint NOT NULL,
    actuacion_id bigint NOT NULL,
    campo character varying(40) NOT NULL,
    valor_anterior character varying(5000),
    valor_nuevo character varying(5000)
);


--
-- Name: solicitud_correccion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.solicitud_correccion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.solicitud_correccion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: solicitud_determinacion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.solicitud_determinacion (
    id bigint NOT NULL,
    solicitud_id bigint NOT NULL,
    actuacion_id bigint NOT NULL,
    resultado character varying(20) NOT NULL,
    fecha date NOT NULL,
    director boolean NOT NULL,
    decano boolean NOT NULL,
    vicedecano boolean NOT NULL,
    motivo character varying(4000),
    CONSTRAINT ck_determinacion_autoridad CHECK ((director OR decano OR vicedecano)),
    CONSTRAINT ck_determinacion_motivo CHECK ((((resultado)::text = 'APROBADA'::text) OR (motivo IS NOT NULL))),
    CONSTRAINT solicitud_determinacion_resultado_check CHECK (((resultado)::text = ANY ((ARRAY['APROBADA'::character varying, 'RECHAZADA'::character varying, 'OBSERVADA'::character varying])::text[])))
);


--
-- Name: solicitud_determinacion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.solicitud_determinacion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.solicitud_determinacion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: solicitud_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.solicitud ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.solicitud_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: solicitud_materia; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.solicitud_materia (
    id bigint NOT NULL,
    solicitud_id bigint NOT NULL,
    orden integer NOT NULL,
    materia character varying(100) NOT NULL,
    grupo character varying(20),
    CONSTRAINT solicitud_materia_orden_check CHECK ((orden > 0))
);


--
-- Name: solicitud_materia_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.solicitud_materia ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.solicitud_materia_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: solicitud_requisito; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.solicitud_requisito (
    id bigint NOT NULL,
    solicitud_id bigint NOT NULL,
    requisito_id bigint NOT NULL,
    actuacion_id bigint NOT NULL,
    situacion character varying(10) NOT NULL,
    CONSTRAINT solicitud_requisito_situacion_check CHECK (((situacion)::text = ANY ((ARRAY['CUMPLE'::character varying, 'FALTA'::character varying, 'NO_APLICA'::character varying])::text[])))
);


--
-- Name: solicitud_requisito_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.solicitud_requisito ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.solicitud_requisito_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: temporada_tramite; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.temporada_tramite (
    id bigint NOT NULL,
    tipo_tramite character varying(40) NOT NULL,
    periodo character varying(20) NOT NULL,
    creado_en timestamp with time zone NOT NULL,
    creado_por_id bigint NOT NULL
);


--
-- Name: temporada_tramite_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.temporada_tramite ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.temporada_tramite_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: texto_documental_validado; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.texto_documental_validado (
    id bigint NOT NULL,
    procesamiento_id bigint NOT NULL,
    texto_id bigint NOT NULL,
    correspondencia_id bigint NOT NULL,
    adjunto_id bigint NOT NULL,
    texto text NOT NULL,
    documento tsvector NOT NULL,
    validado_en timestamp with time zone NOT NULL,
    validado_por_id bigint NOT NULL
);


--
-- Name: texto_documental_validado_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.texto_documental_validado ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.texto_documental_validado_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: tipo_tramite; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tipo_tramite (
    codigo character varying(40) NOT NULL,
    nombre character varying(200) NOT NULL,
    caso_especial boolean DEFAULT false NOT NULL,
    habilitado boolean NOT NULL,
    nota character varying(1000),
    compara_ppa boolean DEFAULT false NOT NULL,
    pide_procedencia boolean DEFAULT false NOT NULL,
    unidad_sugerida character varying(300)
);


--
-- Name: titulado; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.titulado (
    id bigint NOT NULL,
    estudiante_nombre character varying(200) NOT NULL,
    estudiante_registro character varying(20) NOT NULL,
    modalidad character varying(100) NOT NULL,
    fecha_defensa date NOT NULL,
    nota_final numeric(5,2) NOT NULL,
    acta_documento_id bigint NOT NULL,
    observacion character varying(1000),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT titulado_nota_final_check CHECK (((nota_final >= (0)::numeric) AND (nota_final <= (100)::numeric)))
);


--
-- Name: titulado_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.titulado ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.titulado_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: titulado_titulo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.titulado_titulo (
    id bigint NOT NULL,
    titulado_id bigint NOT NULL,
    numero character varying(60) NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL
);


--
-- Name: titulado_titulo_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.titulado_titulo ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.titulado_titulo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: trabajo_grado; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.trabajo_grado (
    id bigint NOT NULL,
    titulo character varying(300) NOT NULL,
    tipo character varying(30) NOT NULL,
    estudiante_nombre character varying(200),
    estudiante_registro character varying(20),
    docente_tutor_id bigint NOT NULL,
    linea_investigacion character varying(200) NOT NULL,
    fecha_registro date NOT NULL,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT ck_trabajo_grado_estudiante CHECK ((((tipo)::text = 'INVESTIGACION_DOCENTE'::text) OR ((estudiante_nombre IS NOT NULL) AND (estudiante_registro IS NOT NULL)))),
    CONSTRAINT trabajo_grado_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['TESIS'::character varying, 'PROYECTO_GRADO'::character varying, 'INVESTIGACION_DOCENTE'::character varying])::text[])))
);


--
-- Name: trabajo_grado_estado; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.trabajo_grado_estado (
    id bigint NOT NULL,
    trabajo_id bigint NOT NULL,
    estado character varying(20) NOT NULL,
    observacion character varying(1000),
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    CONSTRAINT trabajo_grado_estado_estado_check CHECK (((estado)::text = ANY ((ARRAY['EN_CURSO'::character varying, 'CONCLUIDO'::character varying, 'CANCELADO'::character varying])::text[])))
);


--
-- Name: trabajo_grado_estado_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.trabajo_grado_estado ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.trabajo_grado_estado_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: trabajo_grado_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.trabajo_grado ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.trabajo_grado_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: usuarios; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.usuarios (
    id bigint NOT NULL,
    nombre_usuario character varying(64) NOT NULL,
    nombre_completo character varying(150) NOT NULL,
    perfil character varying(30) NOT NULL,
    hash_contrasena character varying(255) NOT NULL,
    activo boolean DEFAULT true NOT NULL,
    creado_en timestamp with time zone NOT NULL,
    creado_por_id bigint,
    desactivado_en timestamp with time zone,
    desactivado_por_id bigint,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT ck_usuarios_desactivacion CHECK (((activo AND (desactivado_en IS NULL) AND (desactivado_por_id IS NULL)) OR ((NOT activo) AND (desactivado_en IS NOT NULL)))),
    CONSTRAINT ck_usuarios_nombre_usuario CHECK (((nombre_usuario)::text ~ '^[a-z0-9._-]{3,64}$'::text)),
    CONSTRAINT ck_usuarios_perfil CHECK (((perfil)::text = ANY ((ARRAY['DIRECTOR'::character varying, 'COORDINACION'::character varying, 'SECRETARIA'::character varying])::text[])))
);


--
-- Name: TABLE usuarios; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.usuarios IS 'Cuentas internas (Director, Coordinación, Secretaría). Sin borrado: se desactivan y conservan historial.';


--
-- Name: usuarios_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.usuarios ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.usuarios_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: ventana_recepcion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ventana_recepcion (
    id bigint NOT NULL,
    periodo character varying(20) NOT NULL,
    tipo_tramite character varying(40),
    clase character varying(12) NOT NULL,
    desde date NOT NULL,
    hasta date NOT NULL,
    documento character varying(500),
    autoridad character varying(300),
    observacion character varying(1000),
    correspondencia_id bigint,
    registrado_en timestamp with time zone NOT NULL,
    registrado_por_id bigint NOT NULL,
    documento_id bigint,
    CONSTRAINT ck_ventana_fechas CHECK ((hasta >= desde)),
    CONSTRAINT ventana_recepcion_clase_check CHECK (((clase)::text = ANY ((ARRAY['APERTURA'::character varying, 'AMPLIACION'::character varying, 'CORRECCION'::character varying])::text[])))
);


--
-- Name: ventana_recepcion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.ventana_recepcion ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.ventana_recepcion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Data for Name: alerta_atencion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.alerta_atencion (id, regla, entidad_id, condicion, estado, motivo, nota, registrado_en, registrado_por_id) FROM stdin;
1	SEGUIMIENTO_VENCIDO	62	2026-10-09	ATENDIDA	La fecha de seguimiento del oficio era el 09/10/2026 y no hay una respuesta registrada.	Se llamó a la unidad. Enviarán la respuesta esta semana.	2026-12-11 20:00:00+00	2
2	SEGUIMIENTO_VENCIDO	68	2026-10-30	ATENDIDA	La fecha de seguimiento del oficio era el 30/10/2026 y no hay una respuesta registrada.	Se envió una reiteración y se espera la respuesta.	2026-12-11 20:01:00+00	3
\.


--
-- Data for Name: bitacora_auditoria; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.bitacora_auditoria (id, fecha_hora, actor_id, actor_nombre_usuario, accion, resultado, entidad, entidad_id, direccion_ip, detalle) FROM stdin;
1	2026-02-02 12:00:00+00	\N	\N	ARRANQUE_DIRECTOR	EXITO	usuario	1	\N	{"nombreUsuario": "director", "procedimiento": "arranque-director"}
2	2026-02-02 12:00:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
3	2026-02-02 12:00:00+00	1	director	CUENTA_CREADA	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION", "nombreUsuario": "coordinacion"}
4	2026-02-02 12:01:00+00	1	director	CUENTA_CREADA	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA", "nombreUsuario": "secretaria"}
5	2026-02-02 12:02:00+00	1	director	CUENTA_CREADA	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA", "nombreUsuario": "auxiliar"}
6	2026-02-02 12:03:00+00	1	director	CUENTA_CREADA	EXITO	usuario	5	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA", "nombreUsuario": "pasante.2026"}
7	2026-02-02 12:06:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
8	2026-02-02 12:06:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	1	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
9	2026-02-02 13:00:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
10	2026-02-02 13:00:00+00	1	director	MALLA_VERSION_REGISTRADA	EXITO	malla_version	1	0:0:0:0:0:0:0:1	{"numero": "1", "carrera": "SIS", "materias": "53", "relaciones": "63", "documentoFormato": "PDF", "documentoTamanoBytes": "75037"}
11	2026-02-02 13:04:00+00	1	director	MALLA_VIGENCIA_REGISTRADA	EXITO	malla_version	1	0:0:0:0:0:0:0:1	{"plan": "187-3", "vigente": "true"}
12	2026-02-03 12:14:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
13	2026-02-03 12:14:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	1	0:0:0:0:0:0:0:1	{"activoDesde": "2018-02-01", "conPostulacionOrigen": "false"}
14	2026-02-03 12:18:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	2	0:0:0:0:0:0:0:1	{"activoDesde": "2018-04-01", "conPostulacionOrigen": "false"}
15	2026-02-03 12:20:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	3	0:0:0:0:0:0:0:1	{"activoDesde": "2012-02-01", "conPostulacionOrigen": "false"}
16	2026-02-03 12:21:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	4	0:0:0:0:0:0:0:1	{"activoDesde": "2019-06-01", "conPostulacionOrigen": "false"}
17	2026-02-03 12:25:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	5	0:0:0:0:0:0:0:1	{"activoDesde": "2010-05-01", "conPostulacionOrigen": "false"}
18	2026-02-03 12:29:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	6	0:0:0:0:0:0:0:1	{"activoDesde": "2013-08-01", "conPostulacionOrigen": "false"}
19	2026-02-03 12:31:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	7	0:0:0:0:0:0:0:1	{"activoDesde": "2020-05-01", "conPostulacionOrigen": "false"}
20	2026-02-03 12:32:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	8	0:0:0:0:0:0:0:1	{"activoDesde": "2024-03-01", "conPostulacionOrigen": "false"}
21	2026-02-03 12:36:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	9	0:0:0:0:0:0:0:1	{"activoDesde": "2012-02-01", "conPostulacionOrigen": "false"}
22	2026-02-03 12:40:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	10	0:0:0:0:0:0:0:1	{"activoDesde": "2021-08-01", "conPostulacionOrigen": "false"}
23	2026-02-03 12:43:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	11	0:0:0:0:0:0:0:1	{"activoDesde": "2008-07-01", "conPostulacionOrigen": "false"}
24	2026-02-03 12:47:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	12	0:0:0:0:0:0:0:1	{"activoDesde": "2009-08-01", "conPostulacionOrigen": "false"}
25	2026-02-03 12:48:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	13	0:0:0:0:0:0:0:1	{"activoDesde": "2011-06-01", "conPostulacionOrigen": "false"}
26	2026-02-03 12:52:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	14	0:0:0:0:0:0:0:1	{"activoDesde": "2021-08-01", "conPostulacionOrigen": "false"}
27	2026-02-03 12:55:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	15	0:0:0:0:0:0:0:1	{"activoDesde": "2010-02-01", "conPostulacionOrigen": "false"}
28	2026-02-03 12:56:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	16	0:0:0:0:0:0:0:1	{"activoDesde": "2009-02-01", "conPostulacionOrigen": "false"}
29	2026-02-03 12:57:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	17	0:0:0:0:0:0:0:1	{"activoDesde": "2010-03-01", "conPostulacionOrigen": "false"}
30	2026-02-03 13:01:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	18	0:0:0:0:0:0:0:1	{"activoDesde": "2020-02-01", "conPostulacionOrigen": "false"}
31	2026-02-03 13:05:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	19	0:0:0:0:0:0:0:1	{"activoDesde": "2024-03-01", "conPostulacionOrigen": "false"}
32	2026-02-03 13:06:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	20	0:0:0:0:0:0:0:1	{"activoDesde": "2009-03-01", "conPostulacionOrigen": "false"}
33	2026-02-03 13:09:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	21	0:0:0:0:0:0:0:1	{"activoDesde": "2025-02-01", "conPostulacionOrigen": "false"}
34	2026-02-03 13:12:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	22	0:0:0:0:0:0:0:1	{"activoDesde": "2023-03-01", "conPostulacionOrigen": "false"}
35	2026-02-03 13:13:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	23	0:0:0:0:0:0:0:1	{"activoDesde": "2013-03-01", "conPostulacionOrigen": "false"}
36	2026-02-03 13:15:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	24	0:0:0:0:0:0:0:1	{"activoDesde": "2020-04-01", "conPostulacionOrigen": "false"}
37	2026-02-03 13:16:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	25	0:0:0:0:0:0:0:1	{"activoDesde": "2022-08-01", "conPostulacionOrigen": "false"}
38	2026-02-03 13:17:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	26	0:0:0:0:0:0:0:1	{"activoDesde": "2023-05-01", "conPostulacionOrigen": "false"}
39	2026-02-03 13:18:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	27	0:0:0:0:0:0:0:1	{"activoDesde": "2011-03-01", "conPostulacionOrigen": "false"}
40	2026-02-03 13:22:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	28	0:0:0:0:0:0:0:1	{"activoDesde": "2019-03-01", "conPostulacionOrigen": "false"}
41	2026-02-03 13:23:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	29	0:0:0:0:0:0:0:1	{"activoDesde": "2014-02-01", "conPostulacionOrigen": "false"}
42	2026-02-03 13:27:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	30	0:0:0:0:0:0:0:1	{"activoDesde": "2011-07-01", "conPostulacionOrigen": "false"}
43	2026-02-03 13:28:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	31	0:0:0:0:0:0:0:1	{"activoDesde": "2025-06-01", "conPostulacionOrigen": "false"}
44	2026-02-03 13:29:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	32	0:0:0:0:0:0:0:1	{"activoDesde": "2021-08-01", "conPostulacionOrigen": "false"}
45	2026-02-03 13:33:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	33	0:0:0:0:0:0:0:1	{"activoDesde": "2022-08-01", "conPostulacionOrigen": "false"}
46	2026-02-03 13:34:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	34	0:0:0:0:0:0:0:1	{"activoDesde": "2025-02-01", "conPostulacionOrigen": "false"}
47	2026-02-03 13:38:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	35	0:0:0:0:0:0:0:1	{"activoDesde": "2017-08-01", "conPostulacionOrigen": "false"}
48	2026-02-03 13:39:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	36	0:0:0:0:0:0:0:1	{"activoDesde": "2014-04-01", "conPostulacionOrigen": "false"}
49	2026-02-03 13:41:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	37	0:0:0:0:0:0:0:1	{"activoDesde": "2012-07-01", "conPostulacionOrigen": "false"}
50	2026-02-03 13:42:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	38	0:0:0:0:0:0:0:1	{"activoDesde": "2019-03-01", "conPostulacionOrigen": "false"}
51	2026-02-03 13:44:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	39	0:0:0:0:0:0:0:1	{"activoDesde": "2014-03-01", "conPostulacionOrigen": "false"}
52	2026-02-03 13:46:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	40	0:0:0:0:0:0:0:1	{"activoDesde": "2023-08-01", "conPostulacionOrigen": "false"}
53	2026-02-03 13:48:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	41	0:0:0:0:0:0:0:1	{"activoDesde": "2015-03-01", "conPostulacionOrigen": "false"}
54	2026-02-03 13:52:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	42	0:0:0:0:0:0:0:1	{"activoDesde": "2020-05-01", "conPostulacionOrigen": "false"}
55	2026-02-03 13:53:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	43	0:0:0:0:0:0:0:1	{"activoDesde": "2022-04-01", "conPostulacionOrigen": "false"}
56	2026-02-03 13:54:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	44	0:0:0:0:0:0:0:1	{"activoDesde": "2017-04-01", "conPostulacionOrigen": "false"}
57	2026-02-03 13:57:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	45	0:0:0:0:0:0:0:1	{"activoDesde": "2021-07-01", "conPostulacionOrigen": "false"}
58	2026-02-03 13:58:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	46	0:0:0:0:0:0:0:1	{"activoDesde": "2011-03-01", "conPostulacionOrigen": "false"}
59	2026-02-03 14:01:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	47	0:0:0:0:0:0:0:1	{"activoDesde": "2008-08-01", "conPostulacionOrigen": "false"}
60	2026-02-03 14:04:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	48	0:0:0:0:0:0:0:1	{"activoDesde": "2018-08-01", "conPostulacionOrigen": "false"}
61	2026-02-03 14:05:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	49	0:0:0:0:0:0:0:1	{"activoDesde": "2008-07-01", "conPostulacionOrigen": "false"}
62	2026-02-03 14:08:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	50	0:0:0:0:0:0:0:1	{"activoDesde": "2010-03-01", "conPostulacionOrigen": "false"}
63	2026-02-03 14:11:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	51	0:0:0:0:0:0:0:1	{"activoDesde": "2021-06-01", "conPostulacionOrigen": "false"}
64	2026-02-03 14:13:00+00	2	coordinacion	DOCENTE_REGISTRADO	EXITO	docente	52	0:0:0:0:0:0:0:1	{"activoDesde": "2008-08-01", "conPostulacionOrigen": "false"}
65	2026-02-03 16:04:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
66	2026-02-03 16:04:00+00	1	director	CONVOCATORIA_DOCENTE_REGISTRADA	EXITO	convocatoria_docente	1	0:0:0:0:0:0:0:1	{"fechaCierre": "2026-02-20", "fechaInicio": "2026-02-06"}
67	2026-02-04 13:33:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
68	2026-02-04 13:33:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	1	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
69	2026-02-04 13:36:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	1	0:0:0:0:0:0:0:1	{"adjunto": "1", "formato": "PDF", "tamanoBytes": "68346"}
70	2026-02-04 13:38:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	1	0:0:0:0:0:0:0:1	{"adjunto": "1", "correspondencia": "1"}
71	2026-02-04 13:41:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	1	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "1", "paginas": "1", "segmentos": "16", "correspondencia": "1"}
72	2026-02-04 13:41:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	1	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "1"}
73	2026-02-05 14:20:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
74	2026-02-05 14:20:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	2	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
75	2026-02-05 16:13:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
76	2026-02-05 16:13:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	1	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
77	2026-02-05 16:14:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	1	0:0:0:0:0:0:0:1	{"requisitos": "7"}
78	2026-02-06 12:00:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
79	2026-02-06 12:00:00+00	1	director	CONVOCATORIA_ESTADO_CAMBIADO	EXITO	convocatoria_docente	1	0:0:0:0:0:0:0:1	{"estado": "ABIERTA", "anterior": "BORRADOR"}
80	2026-02-06 12:36:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
81	2026-02-06 12:36:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	\N
82	2026-02-06 12:38:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
83	2026-02-06 12:38:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	1	0:0:0:0:0:0:0:1	\N
84	2026-02-06 13:07:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
85	2026-02-06 13:07:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	\N
86	2026-02-06 14:35:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
87	2026-02-06 14:35:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	3	0:0:0:0:0:0:0:1	\N
88	2026-02-06 14:39:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	\N
89	2026-02-06 15:09:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
90	2026-02-06 15:09:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	\N
91	2026-02-06 18:33:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
92	2026-02-06 18:33:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	\N
93	2026-02-06 19:45:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
94	2026-02-06 19:45:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	\N
95	2026-02-09 12:39:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
96	2026-02-09 12:39:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	2	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
97	2026-02-09 12:41:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	2	0:0:0:0:0:0:0:1	{"adjunto": "1", "formato": "PDF", "tamanoBytes": "66621"}
98	2026-02-09 12:44:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	2	0:0:0:0:0:0:0:1	{"requisitos": "7"}
99	2026-02-09 13:17:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
100	2026-02-09 13:17:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "1"}
101	2026-02-09 13:18:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
102	2026-02-09 13:18:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "2"}
103	2026-02-09 13:22:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "3"}
104	2026-02-09 13:26:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "4"}
105	2026-02-09 13:29:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "5"}
106	2026-02-09 13:30:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "6"}
107	2026-02-09 13:32:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "7"}
108	2026-02-09 13:35:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "8"}
109	2026-02-09 13:37:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "9"}
110	2026-02-09 13:40:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "10"}
111	2026-02-09 13:41:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "11"}
112	2026-02-09 13:45:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "12"}
113	2026-02-09 13:49:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "13"}
114	2026-02-09 13:53:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "14"}
115	2026-02-09 13:54:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "15"}
116	2026-02-09 13:55:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "16"}
117	2026-02-09 13:58:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "17"}
118	2026-02-09 14:01:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "18"}
119	2026-02-09 14:02:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "19"}
120	2026-02-09 14:03:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "20"}
121	2026-02-09 14:07:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "21"}
122	2026-02-09 14:09:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "22"}
123	2026-02-09 14:12:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	4	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
124	2026-02-09 14:16:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	3	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
125	2026-02-09 14:19:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	3	0:0:0:0:0:0:0:1	{"adjunto": "2", "formato": "PDF", "tamanoBytes": "66030"}
126	2026-02-09 14:22:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	3	0:0:0:0:0:0:0:1	{"requisitos": "7"}
127	2026-02-09 14:25:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "23"}
128	2026-02-09 14:27:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "24"}
129	2026-02-09 14:31:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "25"}
130	2026-02-09 14:32:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "26"}
131	2026-02-09 14:34:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "27"}
132	2026-02-09 14:37:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "28"}
133	2026-02-09 14:38:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "29"}
134	2026-02-09 14:42:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "30"}
135	2026-02-09 14:45:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "31"}
136	2026-02-09 14:48:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "32"}
137	2026-02-09 14:50:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "33"}
138	2026-02-09 14:53:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "34"}
139	2026-02-09 14:55:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "35"}
140	2026-02-09 14:56:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "36"}
141	2026-02-09 14:57:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "37"}
142	2026-02-09 14:58:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "38"}
143	2026-02-09 15:02:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	5	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
144	2026-02-09 15:03:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "39"}
145	2026-02-09 15:07:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "40"}
146	2026-02-09 15:10:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "41"}
147	2026-02-09 15:14:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "42"}
148	2026-02-09 15:17:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "43"}
149	2026-02-09 15:19:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "44"}
150	2026-02-09 15:20:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "45"}
151	2026-02-09 15:23:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "46"}
152	2026-02-09 15:26:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
153	2026-02-09 15:28:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
154	2026-02-09 15:29:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	3	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
155	2026-02-09 15:30:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	3	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
156	2026-02-09 15:34:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	3	0:0:0:0:0:0:0:1	{"adjunto": "2", "formato": "PDF", "tamanoBytes": "70842"}
157	2026-02-09 15:38:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	2	0:0:0:0:0:0:0:1	{"adjunto": "2", "correspondencia": "3"}
159	2026-02-09 15:39:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	2	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "3"}
160	2026-02-09 16:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
161	2026-02-09 16:23:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	1	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "1"}
162	2026-02-09 16:23:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	1	0:0:0:0:0:0:0:1	{"sha256": "7060c9f2554632359160b50a0929b5fa0d319fa7276ee4cf3d2a8f3c72e6491e", "tamanoBytes": "57668", "curriculumId": "1"}
163	2026-02-09 18:35:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
164	2026-02-09 18:35:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "47"}
165	2026-02-09 18:38:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "48"}
166	2026-02-09 18:41:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "49"}
167	2026-02-09 18:43:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "50"}
168	2026-02-09 18:46:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "51"}
169	2026-02-09 18:50:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
170	2026-02-09 18:50:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "52"}
171	2026-02-09 18:53:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "53"}
172	2026-02-09 18:55:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "54"}
173	2026-02-09 18:58:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "55"}
174	2026-02-09 18:59:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "56"}
175	2026-02-09 19:01:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "57"}
176	2026-02-09 19:05:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "58"}
177	2026-02-09 19:08:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "59"}
178	2026-02-09 19:11:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "60"}
179	2026-02-09 19:12:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "61"}
180	2026-02-09 19:14:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "62"}
181	2026-02-09 19:17:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "63"}
182	2026-02-09 19:20:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "64"}
183	2026-02-09 19:22:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "65"}
184	2026-02-09 19:23:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "66"}
185	2026-02-09 19:24:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "67"}
186	2026-02-09 19:25:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "68"}
187	2026-02-09 19:26:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	6	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
188	2026-02-09 19:27:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	2	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "1"}
189	2026-02-09 19:27:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	2	0:0:0:0:0:0:0:1	{"sha256": "e468509fb34c7557044198faf531ebf7ae80278e348094593244a72c858c67b6", "tamanoBytes": "59100", "curriculumId": "2"}
190	2026-02-09 19:43:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	4	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
191	2026-02-09 19:46:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	4	0:0:0:0:0:0:0:1	{"adjunto": "3", "formato": "PDF", "tamanoBytes": "66426"}
192	2026-02-09 19:48:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	4	0:0:0:0:0:0:0:1	{"requisitos": "7"}
193	2026-02-09 19:58:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
194	2026-02-09 19:58:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "69"}
195	2026-02-09 20:01:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "70"}
196	2026-02-09 20:05:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "71"}
197	2026-02-09 20:06:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "72"}
198	2026-02-09 20:08:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "73"}
199	2026-02-09 20:10:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "74"}
158	2026-02-09 15:39:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	2	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "2", "paginas": "1", "segmentos": "15", "correspondencia": "3"}
292	2026-02-11 19:44:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	3	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "3", "paginas": "1", "segmentos": "16", "correspondencia": "4"}
636	2026-03-03 16:48:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	4	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "4", "paginas": "1", "segmentos": "15", "correspondencia": "12"}
736	2026-03-17 12:55:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	5	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "5", "paginas": "1", "segmentos": "16", "correspondencia": "16"}
1328	2026-07-20 17:40:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1329	2026-07-20 17:40:00+00	2	coordinacion	DOCENTE_VIGENCIA_REGISTRADA	EXITO	docente	51	0:0:0:0:0:0:0:1	{"desde": "2026-07-20", "estado": "INACTIVO"}
1330	2026-07-20 17:42:00+00	2	coordinacion	DOCENTE_VIGENCIA_REGISTRADA	EXITO	docente	52	0:0:0:0:0:0:0:1	{"desde": "2026-07-20", "estado": "INACTIVO"}
1331	2026-07-20 17:44:00+00	2	coordinacion	DOCENTE_DATOS_REGISTRADOS	EXITO	docente	4	0:0:0:0:0:0:0:1	{"categoria": "TITULAR"}
1332	2026-07-20 17:45:00+00	2	coordinacion	DOCENTE_DATOS_REGISTRADOS	EXITO	docente	14	0:0:0:0:0:0:0:1	{"categoria": "TITULAR"}
1333	2026-07-20 21:30:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1334	2026-07-20 21:30:00+00	1	director	CONVOCATORIA_ESTADO_CAMBIADO	EXITO	convocatoria_docente	2	0:0:0:0:0:0:0:1	{"estado": "CERRADA", "anterior": "ABIERTA"}
1335	2026-07-21 12:49:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1336	2026-07-21 12:49:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	9	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
1337	2026-07-21 12:51:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	10	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
1338	2026-07-21 12:55:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	11	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
1339	2026-07-21 12:56:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	12	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
1340	2026-07-21 13:00:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	13	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
1341	2026-07-21 13:01:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	14	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
1342	2026-07-21 13:04:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	15	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
1343	2026-07-21 13:05:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	16	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
1344	2026-07-21 13:08:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	17	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
1345	2026-07-21 13:12:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1346	2026-07-21 13:12:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	27	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1347	2026-07-21 13:21:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1348	2026-07-21 13:21:00+00	2	coordinacion	OFERTA_REGISTRADA	EXITO	oferta_version	3	0:0:0:0:0:0:0:1	{"grupos": "123", "numero": "1", "carrera": "SIS", "periodo": "2-2026", "sesiones": "330"}
1349	2026-07-21 13:24:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	3	0:0:0:0:0:0:0:1	{"estado": "EN_ESPERA", "anterior": "BORRADOR"}
1350	2026-07-21 15:43:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1351	2026-07-21 15:43:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	22	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1352	2026-07-21 17:41:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1353	2026-07-21 17:41:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	45	0:0:0:0:0:0:0:1	{"tipoTramite": "TRASPASO"}
1354	2026-07-21 17:44:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	45	0:0:0:0:0:0:0:1	{"adjunto": "29", "formato": "PDF", "tamanoBytes": "67324"}
1355	2026-07-21 17:48:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	45	0:0:0:0:0:0:0:1	{"requisitos": "6"}
1356	2026-07-22 12:56:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1357	2026-07-22 12:56:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	21	0:0:0:0:0:0:0:1	{"actuacion": "214"}
1358	2026-07-22 13:26:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1359	2026-07-22 13:26:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	23	0:0:0:0:0:0:0:1	{"actuacion": "215"}
1360	2026-07-22 16:46:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1361	2026-07-22 16:46:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	24	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1362	2026-07-22 18:26:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1363	2026-07-22 18:26:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	28	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1364	2026-07-22 18:54:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1365	2026-07-22 18:54:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	27	0:0:0:0:0:0:0:1	{"actuacion": "218"}
1366	2026-07-22 18:58:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1367	2026-07-22 18:58:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	46	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1368	2026-07-22 19:02:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	40	0:0:0:0:0:0:0:1	{"actuacion": "219"}
1369	2026-07-22 19:40:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1370	2026-07-22 19:40:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	29	0:0:0:0:0:0:0:1	{"actuacion": "220"}
1938	2026-10-14 20:10:00+00	4	auxiliar	ACTUACION_REGISTRADA	EXITO	correspondencia	64	0:0:0:0:0:0:0:1	\N
200	2026-02-09 20:14:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "75"}
201	2026-02-09 20:15:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "76"}
202	2026-02-09 20:16:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "77"}
203	2026-02-09 20:19:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "78"}
204	2026-02-09 20:21:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "79"}
205	2026-02-09 20:22:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "80"}
206	2026-02-09 20:26:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "81"}
207	2026-02-09 20:27:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "82"}
208	2026-02-09 20:29:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "83"}
209	2026-02-09 20:31:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "84"}
210	2026-02-09 20:32:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "85"}
211	2026-02-09 20:34:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "86"}
212	2026-02-09 20:35:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "87"}
213	2026-02-09 20:39:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "88"}
214	2026-02-09 20:41:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "89"}
215	2026-02-09 20:43:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "90"}
216	2026-02-09 20:47:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
217	2026-02-09 20:48:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
218	2026-02-09 20:52:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	2	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
219	2026-02-09 20:54:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "91"}
220	2026-02-09 20:57:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "92"}
221	2026-02-09 20:59:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "93"}
222	2026-02-09 21:01:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "94"}
223	2026-02-09 21:03:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "95"}
224	2026-02-09 21:06:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "96"}
225	2026-02-09 21:09:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "97"}
226	2026-02-09 21:12:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "98"}
227	2026-02-09 21:14:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "99"}
228	2026-02-09 21:17:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	7	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
229	2026-02-09 21:20:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	5	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
230	2026-02-09 21:23:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	5	0:0:0:0:0:0:0:1	{"adjunto": "4", "formato": "PDF", "tamanoBytes": "66257"}
231	2026-02-09 21:24:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	5	0:0:0:0:0:0:0:1	{"requisitos": "7"}
232	2026-02-09 21:25:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "100"}
233	2026-02-09 21:28:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "101"}
234	2026-02-09 21:29:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "102"}
235	2026-02-09 21:32:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "103"}
236	2026-02-09 21:35:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "104"}
237	2026-02-09 21:39:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "105"}
238	2026-02-09 21:41:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "106"}
239	2026-02-09 21:42:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "107"}
240	2026-02-09 21:46:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
241	2026-02-09 21:46:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "108"}
242	2026-02-09 21:50:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "109"}
243	2026-02-09 21:54:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "110"}
244	2026-02-09 21:56:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "111"}
245	2026-02-09 21:58:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "112"}
246	2026-02-09 22:00:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
247	2026-02-09 22:02:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
248	2026-02-09 22:03:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	1	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
249	2026-02-10 17:40:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
250	2026-02-10 17:40:00+00	2	coordinacion	OFERTA_REGISTRADA	EXITO	oferta_version	1	0:0:0:0:0:0:0:1	{"grupos": "123", "numero": "1", "carrera": "SIS", "periodo": "1-2026", "sesiones": "322"}
251	2026-02-10 17:42:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	1	0:0:0:0:0:0:0:1	{"estado": "EN_ESPERA", "anterior": "BORRADOR"}
252	2026-02-10 18:19:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
253	2026-02-10 18:19:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	1	0:0:0:0:0:0:0:1	\N
254	2026-02-10 18:42:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
255	2026-02-10 18:42:00+00	1	director	POA_GESTION_REGISTRADA	EXITO	poa_gestion	1	0:0:0:0:0:0:0:1	{"anio": "2022", "actividades": "6"}
256	2026-02-10 18:44:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	1	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
257	2026-02-10 18:48:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	2	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
258	2026-02-10 18:50:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	3	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "40"}
259	2026-02-10 18:52:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	4	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "25"}
260	2026-02-10 18:56:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	5	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
261	2026-02-10 18:59:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	6	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
262	2026-02-10 19:03:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	1	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
263	2026-02-10 19:07:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	2	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
264	2026-02-10 19:10:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	3	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "80"}
265	2026-02-10 19:11:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	4	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
266	2026-02-10 19:15:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	5	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
267	2026-02-10 19:18:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	6	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
268	2026-02-11 15:47:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
269	2026-02-11 15:47:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	3	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "1"}
270	2026-02-11 15:47:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	3	0:0:0:0:0:0:0:1	{"sha256": "d27e8454a7514a374963251b0f801b85a6fd2dc912da4a4c57ed8c5efcf7e068", "tamanoBytes": "57747", "curriculumId": "3"}
271	2026-02-11 18:57:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
272	2026-02-11 18:57:00+00	1	director	POA_GESTION_REGISTRADA	EXITO	poa_gestion	2	0:0:0:0:0:0:0:1	{"anio": "2023", "actividades": "7"}
273	2026-02-11 18:59:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	7	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
274	2026-02-11 19:03:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	8	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
275	2026-02-11 19:07:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	9	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
276	2026-02-11 19:08:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	10	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "30"}
277	2026-02-11 19:12:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	11	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
278	2026-02-11 19:15:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	12	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "25"}
279	2026-02-11 19:19:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	13	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
280	2026-02-11 19:20:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	7	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
281	2026-02-11 19:23:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	8	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
282	2026-02-11 19:26:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	9	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
283	2026-02-11 19:27:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	10	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "60"}
284	2026-02-11 19:31:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	11	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
285	2026-02-11 19:34:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	12	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
286	2026-02-11 19:36:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	13	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
287	2026-02-11 19:39:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
288	2026-02-11 19:39:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	4	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
289	2026-02-11 19:41:00+00	4	auxiliar	ADJUNTO_AGREGADO	EXITO	correspondencia	4	0:0:0:0:0:0:0:1	{"adjunto": "3", "formato": "PDF", "tamanoBytes": "72468"}
290	2026-02-11 19:43:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
291	2026-02-11 19:43:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	3	0:0:0:0:0:0:0:1	{"adjunto": "3", "correspondencia": "4"}
293	2026-02-11 19:44:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	3	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "4"}
294	2026-02-12 13:48:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
295	2026-02-12 13:48:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	1	0:0:0:0:0:0:0:1	{"estado": "OBSERVADO", "anterior": "EN_ESPERA"}
296	2026-02-12 17:24:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
297	2026-02-12 17:24:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	3	0:0:0:0:0:0:0:1	\N
298	2026-02-12 18:17:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
299	2026-02-12 18:17:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	4	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "1"}
300	2026-02-12 18:17:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	4	0:0:0:0:0:0:0:1	{"sha256": "98b8ad7bd347c2ee81d62b90f11b4d93c6a5263e98f33ea921861c3e55fd9c04", "tamanoBytes": "58644", "curriculumId": "4"}
351	2026-02-16 12:46:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	2	0:0:0:0:0:0:0:1	\N
301	2026-02-12 18:49:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
302	2026-02-12 18:49:00+00	1	director	POA_GESTION_REGISTRADA	EXITO	poa_gestion	3	0:0:0:0:0:0:0:1	{"anio": "2024", "actividades": "7"}
303	2026-02-12 18:53:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	14	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "35"}
304	2026-02-12 18:55:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	15	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
305	2026-02-12 18:57:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	16	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "45"}
306	2026-02-12 19:01:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	17	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
307	2026-02-12 19:03:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	18	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
308	2026-02-12 19:04:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	19	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
309	2026-02-12 19:06:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	20	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
310	2026-02-12 19:08:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	14	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "70"}
311	2026-02-12 19:12:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	15	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
312	2026-02-12 19:13:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	16	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "90"}
313	2026-02-12 19:16:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	17	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
314	2026-02-12 19:20:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	18	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
315	2026-02-12 19:23:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	19	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
316	2026-02-12 19:26:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	20	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
317	2026-02-13 13:49:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
318	2026-02-13 13:49:00+00	1	director	POA_GESTION_REGISTRADA	EXITO	poa_gestion	4	0:0:0:0:0:0:0:1	{"anio": "2025", "actividades": "7"}
319	2026-02-13 13:52:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	21	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
320	2026-02-13 13:53:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	22	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
321	2026-02-13 13:55:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	23	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
322	2026-02-13 13:59:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	24	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
323	2026-02-13 14:03:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	25	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "20"}
324	2026-02-13 14:05:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	26	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
325	2026-02-13 14:08:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	27	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
326	2026-02-13 14:10:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	21	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
327	2026-02-13 14:13:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	22	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
328	2026-02-13 14:17:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	23	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
329	2026-02-13 14:20:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	24	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
330	2026-02-13 14:24:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	25	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "40"}
331	2026-02-13 14:26:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	26	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
332	2026-02-13 14:29:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	27	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
333	2026-02-13 14:32:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
334	2026-02-13 14:32:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	5	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
335	2026-02-13 14:34:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	2	0:0:0:0:0:0:0:1	\N
336	2026-02-13 14:57:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
337	2026-02-13 14:57:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	6	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
338	2026-02-13 15:01:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	6	0:0:0:0:0:0:0:1	{"requisitos": "7"}
339	2026-02-13 16:54:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
340	2026-02-13 16:54:00+00	2	coordinacion	OFERTA_REGISTRADA	EXITO	oferta_version	2	0:0:0:0:0:0:0:1	{"grupos": "123", "numero": "2", "carrera": "SIS", "periodo": "1-2026", "sesiones": "322"}
341	2026-02-13 16:56:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	2	0:0:0:0:0:0:0:1	{"estado": "EN_ESPERA", "anterior": "BORRADOR"}
342	2026-02-13 18:13:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
343	2026-02-13 18:13:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	\N
344	2026-02-13 19:05:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
345	2026-02-13 19:05:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	6	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
346	2026-02-14 14:19:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
347	2026-02-14 14:19:00+00	1	director	POA_GESTION_REGISTRADA	EXITO	poa_gestion	5	0:0:0:0:0:0:0:1	{"anio": "2026", "actividades": "8"}
348	2026-02-16 12:26:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
349	2026-02-16 12:26:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	1	0:0:0:0:0:0:0:1	\N
350	2026-02-16 12:46:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
352	2026-02-16 12:55:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	3	0:0:0:0:0:0:0:1	\N
353	2026-02-16 13:36:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
354	2026-02-16 13:36:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	5	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "1"}
355	2026-02-16 13:36:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	5	0:0:0:0:0:0:0:1	{"sha256": "3978d05a31ed1ca8ba820a9ce07fd292772128d9a81b6e9c331ff09587fcfc4e", "tamanoBytes": "59951", "curriculumId": "5"}
356	2026-02-16 13:40:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
357	2026-02-16 13:40:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	4	0:0:0:0:0:0:0:1	\N
358	2026-02-16 14:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
359	2026-02-16 14:23:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	5	0:0:0:0:0:0:0:1	\N
360	2026-02-16 14:27:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	6	0:0:0:0:0:0:0:1	\N
361	2026-02-16 14:31:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	7	0:0:0:0:0:0:0:1	\N
362	2026-02-16 15:04:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
363	2026-02-16 15:04:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	8	0:0:0:0:0:0:0:1	\N
364	2026-02-16 15:11:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	9	0:0:0:0:0:0:0:1	\N
365	2026-02-16 15:33:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
366	2026-02-16 15:33:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	10	0:0:0:0:0:0:0:1	\N
367	2026-02-16 15:57:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
368	2026-02-16 15:57:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	11	0:0:0:0:0:0:0:1	\N
369	2026-02-16 16:03:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
370	2026-02-16 16:03:00+00	4	auxiliar	RESPUESTA_REGISTRADA	EXITO	correspondencia	4	0:0:0:0:0:0:0:1	\N
371	2026-02-16 16:05:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	12	0:0:0:0:0:0:0:1	\N
372	2026-02-16 17:39:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
373	2026-02-16 17:39:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	13	0:0:0:0:0:0:0:1	\N
374	2026-02-16 17:58:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
375	2026-02-16 17:58:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	6	0:0:0:0:0:0:0:1	\N
376	2026-02-16 18:59:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
377	2026-02-16 18:59:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	14	0:0:0:0:0:0:0:1	\N
378	2026-02-16 19:50:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
379	2026-02-16 19:50:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	15	0:0:0:0:0:0:0:1	\N
380	2026-02-16 20:33:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
381	2026-02-16 20:33:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	7	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
382	2026-02-16 20:34:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	7	0:0:0:0:0:0:0:1	{"requisitos": "7"}
383	2026-02-17 12:56:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
384	2026-02-17 12:56:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	16	0:0:0:0:0:0:0:1	\N
385	2026-02-17 12:58:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	16	0:0:0:0:0:0:0:1	\N
386	2026-02-17 13:01:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	17	0:0:0:0:0:0:0:1	\N
387	2026-02-17 13:02:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	17	0:0:0:0:0:0:0:1	\N
388	2026-02-17 13:16:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	18	0:0:0:0:0:0:0:1	\N
389	2026-02-17 13:20:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	18	0:0:0:0:0:0:0:1	\N
390	2026-02-17 15:14:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
391	2026-02-17 15:14:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	2	0:0:0:0:0:0:0:1	\N
392	2026-02-17 15:35:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
393	2026-02-17 15:35:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	19	0:0:0:0:0:0:0:1	\N
394	2026-02-17 15:39:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	19	0:0:0:0:0:0:0:1	\N
395	2026-02-17 15:55:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	20	0:0:0:0:0:0:0:1	\N
396	2026-02-17 15:57:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	20	0:0:0:0:0:0:0:1	\N
397	2026-02-17 17:17:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
398	2026-02-17 17:17:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	21	0:0:0:0:0:0:0:1	\N
399	2026-02-17 17:20:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	21	0:0:0:0:0:0:0:1	\N
400	2026-02-17 19:18:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
401	2026-02-17 19:18:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	7	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
402	2026-02-17 19:19:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	6	0:0:0:0:0:0:0:1	{"relacionadoCon": "7"}
403	2026-02-17 19:20:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	6	0:0:0:0:0:0:0:1	\N
404	2026-02-17 19:22:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	6	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-02-20"}
405	2026-02-17 19:48:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
406	2026-02-17 19:48:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	8	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
407	2026-02-17 19:52:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	8	0:0:0:0:0:0:0:1	{"requisitos": "7"}
408	2026-02-17 19:57:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
409	2026-02-17 19:57:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	22	0:0:0:0:0:0:0:1	\N
410	2026-02-17 19:59:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	22	0:0:0:0:0:0:0:1	\N
411	2026-02-18 12:49:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
412	2026-02-18 12:49:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	2	0:0:0:0:0:0:0:1	{"estado": "ACEPTADO", "anterior": "EN_ESPERA"}
413	2026-02-18 12:51:00+00	2	coordinacion	OFERTA_DOCUMENTO_AGREGADO	EXITO	oferta_version	2	0:0:0:0:0:0:0:1	{"tipo": "CRONOGRAMA", "documentoId": "46"}
414	2026-02-18 14:43:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
415	2026-02-18 14:43:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	6	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "1"}
416	2026-02-18 14:43:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	6	0:0:0:0:0:0:0:1	{"sha256": "fe5f22094f6afca0b7a43491af23b23c0092511d4af99120ceb55b588c3c1eac", "tamanoBytes": "59469", "curriculumId": "6"}
417	2026-02-18 15:04:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
418	2026-02-18 15:04:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	23	0:0:0:0:0:0:0:1	\N
419	2026-02-18 15:07:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	23	0:0:0:0:0:0:0:1	\N
420	2026-02-18 16:37:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
421	2026-02-18 16:37:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	24	0:0:0:0:0:0:0:1	\N
422	2026-02-18 16:38:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	24	0:0:0:0:0:0:0:1	\N
423	2026-02-18 16:48:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	25	0:0:0:0:0:0:0:1	\N
424	2026-02-18 16:49:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	25	0:0:0:0:0:0:0:1	\N
425	2026-02-18 17:03:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
426	2026-02-18 17:03:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	7	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "1"}
427	2026-02-18 17:03:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	7	0:0:0:0:0:0:0:1	{"sha256": "4cd30c0bcc0b89f974fe7febb8d9c6591dc0c4517041ad208b5148d3bf9d82c4", "tamanoBytes": "56511", "curriculumId": "7"}
428	2026-02-18 18:24:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
429	2026-02-18 18:24:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	8	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
430	2026-02-18 18:33:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	26	0:0:0:0:0:0:0:1	\N
431	2026-02-18 18:35:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	26	0:0:0:0:0:0:0:1	\N
432	2026-02-18 18:37:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	27	0:0:0:0:0:0:0:1	\N
433	2026-02-18 18:38:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	27	0:0:0:0:0:0:0:1	\N
434	2026-02-18 19:32:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
435	2026-02-18 19:32:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	28	0:0:0:0:0:0:0:1	\N
436	2026-02-18 19:35:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	28	0:0:0:0:0:0:0:1	\N
437	2026-02-18 19:45:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	29	0:0:0:0:0:0:0:1	\N
438	2026-02-18 19:48:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	29	0:0:0:0:0:0:0:1	\N
439	2026-02-18 19:56:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	9	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
440	2026-02-18 19:58:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	3	0:0:0:0:0:0:0:1	{"relacionadoCon": "9"}
441	2026-02-18 20:00:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	3	0:0:0:0:0:0:0:1	\N
442	2026-02-18 20:03:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	3	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-02-20"}
443	2026-02-18 20:41:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
444	2026-02-18 20:41:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	30	0:0:0:0:0:0:0:1	\N
445	2026-02-18 20:43:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	30	0:0:0:0:0:0:0:1	\N
446	2026-02-18 21:00:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	31	0:0:0:0:0:0:0:1	\N
447	2026-02-18 21:01:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	31	0:0:0:0:0:0:0:1	\N
448	2026-02-19 12:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
449	2026-02-19 12:05:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	2	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
450	2026-02-19 12:09:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
451	2026-02-19 12:09:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	32	0:0:0:0:0:0:0:1	\N
452	2026-02-19 12:11:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	32	0:0:0:0:0:0:0:1	\N
453	2026-02-19 12:29:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	33	0:0:0:0:0:0:0:1	\N
454	2026-02-19 12:32:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	33	0:0:0:0:0:0:0:1	\N
455	2026-02-19 13:21:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
456	2026-02-19 13:21:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	34	0:0:0:0:0:0:0:1	\N
457	2026-02-19 13:24:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	34	0:0:0:0:0:0:0:1	\N
458	2026-02-19 14:18:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
459	2026-02-19 14:18:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	35	0:0:0:0:0:0:0:1	\N
460	2026-02-19 14:22:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	35	0:0:0:0:0:0:0:1	\N
461	2026-02-19 14:23:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	36	0:0:0:0:0:0:0:1	\N
462	2026-02-19 14:27:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	36	0:0:0:0:0:0:0:1	\N
463	2026-02-19 14:41:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	37	0:0:0:0:0:0:0:1	\N
464	2026-02-19 14:43:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	37	0:0:0:0:0:0:0:1	\N
465	2026-02-19 15:10:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
466	2026-02-19 15:10:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	38	0:0:0:0:0:0:0:1	\N
467	2026-02-19 15:13:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	38	0:0:0:0:0:0:0:1	\N
468	2026-02-19 16:38:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
469	2026-02-19 16:38:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	39	0:0:0:0:0:0:0:1	\N
470	2026-02-19 16:40:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	39	0:0:0:0:0:0:0:1	\N
471	2026-02-19 16:44:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	40	0:0:0:0:0:0:0:1	\N
472	2026-02-19 16:48:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	40	0:0:0:0:0:0:0:1	\N
473	2026-02-19 17:08:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
474	2026-02-19 17:08:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	9	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
475	2026-02-19 17:10:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	9	0:0:0:0:0:0:0:1	{"adjunto": "5", "formato": "PDF", "tamanoBytes": "67208"}
476	2026-02-19 17:11:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	9	0:0:0:0:0:0:0:1	{"requisitos": "7"}
477	2026-02-19 18:18:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
478	2026-02-19 18:18:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	41	0:0:0:0:0:0:0:1	\N
479	2026-02-19 18:21:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	41	0:0:0:0:0:0:0:1	\N
480	2026-02-19 18:28:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	42	0:0:0:0:0:0:0:1	\N
481	2026-02-19 18:31:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	42	0:0:0:0:0:0:0:1	\N
482	2026-02-19 18:57:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
483	2026-02-19 18:57:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	43	0:0:0:0:0:0:0:1	\N
484	2026-02-19 19:01:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	43	0:0:0:0:0:0:0:1	\N
485	2026-02-20 12:14:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
486	2026-02-20 12:14:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	44	0:0:0:0:0:0:0:1	\N
487	2026-02-20 12:17:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	44	0:0:0:0:0:0:0:1	\N
488	2026-02-20 13:39:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
489	2026-02-20 13:39:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	45	0:0:0:0:0:0:0:1	\N
490	2026-02-20 13:41:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	45	0:0:0:0:0:0:0:1	\N
491	2026-02-20 14:54:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
492	2026-02-20 14:54:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	46	0:0:0:0:0:0:0:1	\N
493	2026-02-20 14:58:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	46	0:0:0:0:0:0:0:1	\N
494	2026-02-20 15:02:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	47	0:0:0:0:0:0:0:1	\N
495	2026-02-20 15:06:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	47	0:0:0:0:0:0:0:1	\N
496	2026-02-20 16:31:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
497	2026-02-20 16:31:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	48	0:0:0:0:0:0:0:1	\N
498	2026-02-20 16:34:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	48	0:0:0:0:0:0:0:1	\N
499	2026-02-20 16:46:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	49	0:0:0:0:0:0:0:1	\N
500	2026-02-20 16:49:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	49	0:0:0:0:0:0:0:1	\N
501	2026-02-20 17:29:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
502	2026-02-20 17:29:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	50	0:0:0:0:0:0:0:1	\N
503	2026-02-20 17:30:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	50	0:0:0:0:0:0:0:1	\N
504	2026-02-20 17:33:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	51	0:0:0:0:0:0:0:1	\N
505	2026-02-20 17:37:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	51	0:0:0:0:0:0:0:1	\N
506	2026-02-20 19:32:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
507	2026-02-20 19:32:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	52	0:0:0:0:0:0:0:1	\N
508	2026-02-20 19:36:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	52	0:0:0:0:0:0:0:1	\N
509	2026-02-20 20:03:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
510	2026-02-20 20:03:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	53	0:0:0:0:0:0:0:1	\N
511	2026-02-20 20:05:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	53	0:0:0:0:0:0:0:1	\N
512	2026-02-20 20:09:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	54	0:0:0:0:0:0:0:1	\N
513	2026-02-20 20:12:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	54	0:0:0:0:0:0:0:1	\N
514	2026-02-23 12:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
515	2026-02-23 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	1	0:0:0:0:0:0:0:1	\N
516	2026-02-23 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	2	0:0:0:0:0:0:0:1	\N
517	2026-02-23 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	3	0:0:0:0:0:0:0:1	\N
518	2026-02-23 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	4	0:0:0:0:0:0:0:1	\N
519	2026-02-23 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	5	0:0:0:0:0:0:0:1	\N
520	2026-02-23 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	6	0:0:0:0:0:0:0:1	\N
521	2026-02-23 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	7	0:0:0:0:0:0:0:1	\N
522	2026-02-23 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	8	0:0:0:0:0:0:0:1	\N
523	2026-02-23 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	9	0:0:0:0:0:0:0:1	\N
524	2026-02-23 13:32:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
525	2026-02-23 13:32:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	10	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
526	2026-02-23 13:36:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	10	0:0:0:0:0:0:0:1	{"adjunto": "6", "formato": "PDF", "tamanoBytes": "68647"}
527	2026-02-23 13:38:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	10	0:0:0:0:0:0:0:1	{"requisitos": "7"}
528	2026-02-23 16:59:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
529	2026-02-23 16:59:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	8	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "FUERA_DE_PLAZO", "convocatoriaId": "1"}
530	2026-02-23 16:59:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	8	0:0:0:0:0:0:0:1	{"sha256": "27aa2913f9a31b00dda46883d779e8beb8801d51c4ff27188f9f2ba1493e97a1", "tamanoBytes": "57666", "curriculumId": "8"}
531	2026-02-23 21:30:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
532	2026-02-23 21:30:00+00	1	director	CONVOCATORIA_ESTADO_CAMBIADO	EXITO	convocatoria_docente	1	0:0:0:0:0:0:0:1	{"estado": "CERRADA", "anterior": "ABIERTA"}
533	2026-02-24 12:41:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
534	2026-02-24 12:41:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	1	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
535	2026-02-24 12:42:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	2	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
536	2026-02-24 12:43:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	3	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
537	2026-02-24 12:45:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	4	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
538	2026-02-24 12:46:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	5	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
539	2026-02-24 12:48:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	6	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
540	2026-02-24 12:52:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	7	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
541	2026-02-24 12:55:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
542	2026-02-24 12:55:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	10	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
543	2026-02-24 13:22:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
544	2026-02-24 13:22:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	3	0:0:0:0:0:0:0:1	\N
545	2026-02-24 14:50:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
546	2026-02-24 14:50:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	11	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
547	2026-02-24 14:54:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	8	0:0:0:0:0:0:0:1	\N
548	2026-02-24 15:02:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
549	2026-02-24 15:02:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	11	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
550	2026-02-24 15:06:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	11	0:0:0:0:0:0:0:1	{"adjunto": "7", "formato": "PDF", "tamanoBytes": "68975"}
551	2026-02-24 15:10:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	11	0:0:0:0:0:0:0:1	{"requisitos": "7"}
552	2026-02-24 15:31:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
553	2026-02-24 15:31:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	5	0:0:0:0:0:0:0:1	{"requisitos": "1"}
554	2026-02-24 19:57:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
555	2026-02-24 19:57:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	12	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
556	2026-02-24 20:00:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	12	0:0:0:0:0:0:0:1	{"adjunto": "8", "formato": "PDF", "tamanoBytes": "68709"}
557	2026-02-24 20:01:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	12	0:0:0:0:0:0:0:1	{"requisitos": "7"}
558	2026-02-24 20:10:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	3	0:0:0:0:0:0:0:1	{"requisitos": "1"}
559	2026-02-25 16:01:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
560	2026-02-25 16:01:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	9	0:0:0:0:0:0:0:1	{"actuacion": "44"}
561	2026-02-25 17:06:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
562	2026-02-25 17:06:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	2	0:0:0:0:0:0:0:1	{"actuacion": "45"}
563	2026-02-25 17:41:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
564	2026-02-25 17:41:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	4	0:0:0:0:0:0:0:1	{"actuacion": "46"}
565	2026-02-25 17:45:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	7	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
566	2026-02-25 18:12:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
567	2026-02-25 18:12:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	13	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
568	2026-02-25 18:13:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	13	0:0:0:0:0:0:0:1	{"adjunto": "9", "formato": "PDF", "tamanoBytes": "70727"}
569	2026-02-25 18:16:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	13	0:0:0:0:0:0:0:1	{"requisitos": "7"}
570	2026-02-25 20:17:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
571	2026-02-25 20:17:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	5	0:0:0:0:0:0:0:1	{"actuacion": "51"}
572	2026-02-25 20:36:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	3	0:0:0:0:0:0:0:1	{"actuacion": "52"}
573	2026-02-26 16:04:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
574	2026-02-26 16:04:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	14	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
575	2026-02-26 16:08:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	14	0:0:0:0:0:0:0:1	{"adjunto": "10", "formato": "PDF", "tamanoBytes": "68897"}
576	2026-02-26 16:10:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	14	0:0:0:0:0:0:0:1	{"requisitos": "7"}
577	2026-02-26 19:31:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
578	2026-02-26 19:31:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	15	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
579	2026-02-26 19:33:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	15	0:0:0:0:0:0:0:1	{"adjunto": "11", "formato": "PDF", "tamanoBytes": "70185"}
580	2026-02-26 19:35:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	15	0:0:0:0:0:0:0:1	{"requisitos": "7"}
581	2026-02-27 18:00:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
582	2026-02-27 18:00:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	16	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
583	2026-02-27 18:01:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	16	0:0:0:0:0:0:0:1	{"adjunto": "12", "formato": "PDF", "tamanoBytes": "69319"}
584	2026-02-27 18:04:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	16	0:0:0:0:0:0:0:1	{"requisitos": "7"}
585	2026-03-02 12:04:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
586	2026-03-02 12:04:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	2	0:0:0:0:0:0:0:1	{"actuacion": "62"}
587	2026-03-02 12:33:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
588	2026-03-02 12:33:00+00	1	director	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	2	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "anterior": "ACEPTADO"}
589	2026-03-02 13:46:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
590	2026-03-02 13:46:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	17	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
591	2026-03-02 13:48:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	17	0:0:0:0:0:0:0:1	{"adjunto": "13", "formato": "PDF", "tamanoBytes": "69433"}
592	2026-03-02 13:50:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	17	0:0:0:0:0:0:0:1	{"requisitos": "7"}
593	2026-03-02 14:04:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	3	0:0:0:0:0:0:0:1	{"actuacion": "66"}
594	2026-03-02 14:16:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	5	0:0:0:0:0:0:0:1	{"actuacion": "67"}
595	2026-03-02 18:04:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
596	2026-03-02 18:04:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	4	0:0:0:0:0:0:0:1	{"actuacion": "68"}
597	2026-03-02 18:46:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
598	2026-03-02 18:46:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	18	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
599	2026-03-02 18:49:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	18	0:0:0:0:0:0:0:1	{"adjunto": "14", "formato": "PDF", "tamanoBytes": "69093"}
600	2026-03-02 18:53:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	18	0:0:0:0:0:0:0:1	{"requisitos": "7"}
601	2026-03-02 19:36:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
602	2026-03-02 19:36:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	9	0:0:0:0:0:0:0:1	{"actuacion": "72"}
603	2026-03-02 20:11:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
604	2026-03-02 20:11:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	19	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
605	2026-03-02 20:13:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	19	0:0:0:0:0:0:0:1	{"adjunto": "15", "formato": "PDF", "tamanoBytes": "69135"}
606	2026-03-02 20:17:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	19	0:0:0:0:0:0:0:1	{"requisitos": "7"}
607	2026-03-02 20:41:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
608	2026-03-02 20:41:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "113"}
609	2026-03-02 20:44:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
610	2026-03-02 20:44:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "114"}
611	2026-03-02 20:48:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "115"}
612	2026-03-02 20:52:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "116"}
613	2026-03-02 20:56:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "117"}
614	2026-03-02 20:59:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "118"}
615	2026-03-02 21:03:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "119"}
616	2026-03-02 21:06:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "120"}
617	2026-03-02 21:10:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "121"}
618	2026-03-02 21:12:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "122"}
619	2026-03-02 21:13:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "123"}
620	2026-03-02 21:16:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "124"}
621	2026-03-02 21:19:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "125"}
622	2026-03-02 21:20:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "126"}
623	2026-03-02 21:23:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "127"}
624	2026-03-02 21:25:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "128"}
625	2026-03-02 21:28:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "129"}
626	2026-03-02 21:30:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "130"}
627	2026-03-02 21:34:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "131"}
628	2026-03-02 21:38:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "132"}
629	2026-03-02 21:39:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "133"}
630	2026-03-02 21:43:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	8	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
631	2026-03-03 16:42:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
632	2026-03-03 16:42:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	12	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
633	2026-03-03 16:44:00+00	4	auxiliar	ADJUNTO_AGREGADO	EXITO	correspondencia	12	0:0:0:0:0:0:0:1	{"adjunto": "4", "formato": "JPEG", "tamanoBytes": "63986"}
634	2026-03-03 16:45:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
635	2026-03-03 16:45:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	4	0:0:0:0:0:0:0:1	{"adjunto": "4", "correspondencia": "12"}
637	2026-03-03 16:48:00+00	3	secretaria	OCR_TEXTO_CORREGIDO	EXITO	ocr_procesamiento	4	0:0:0:0:0:0:0:1	{"version": "2"}
638	2026-03-03 16:52:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	4	0:0:0:0:0:0:0:1	{"version": "2", "correspondencia": "12"}
639	2026-03-04 14:06:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
640	2026-03-04 14:06:00+00	2	coordinacion	COBERTURA_DOCENTE_REGISTRADA	EXITO	cobertura_docente	1	0:0:0:0:0:0:0:1	{"tipo": "SUPLENCIA", "grupoId": "134"}
641	2026-03-04 17:20:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
642	2026-03-04 17:20:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	20	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
643	2026-03-04 17:21:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	20	0:0:0:0:0:0:0:1	{"adjunto": "16", "formato": "PDF", "tamanoBytes": "68927"}
644	2026-03-04 17:22:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	20	0:0:0:0:0:0:0:1	{"requisitos": "7"}
645	2026-03-05 13:39:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
646	2026-03-05 13:39:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	5	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
647	2026-03-05 14:15:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
648	2026-03-05 14:15:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	12	0:0:0:0:0:0:0:1	\N
649	2026-03-05 15:08:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
650	2026-03-05 15:08:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	1	0:0:0:0:0:0:0:1	{"estado": "PROPUESTO", "anterior": "POR_CUBRIR"}
651	2026-03-05 17:23:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
652	2026-03-05 17:23:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	7	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
653	2026-03-05 18:24:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
654	2026-03-05 18:24:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	3	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
655	2026-03-06 12:49:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
656	2026-03-06 12:49:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	1	0:0:0:0:0:0:0:1	{"estado": "SELECCIONADA", "anterior": "EN_EVALUACION"}
657	2026-03-06 12:51:00+00	1	director	DOCENTE_REGISTRADO	EXITO	docente	53	0:0:0:0:0:0:0:1	{"activoDesde": "2026-03-06", "conPostulacionOrigen": "true"}
658	2026-03-06 12:52:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	2	0:0:0:0:0:0:0:1	{"estado": "SELECCIONADA", "anterior": "EN_EVALUACION"}
659	2026-03-06 12:54:00+00	1	director	DOCENTE_REGISTRADO	EXITO	docente	54	0:0:0:0:0:0:0:1	{"activoDesde": "2026-03-06", "conPostulacionOrigen": "true"}
660	2026-03-06 12:58:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	3	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
661	2026-03-06 13:01:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	4	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
662	2026-03-06 13:04:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	5	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
663	2026-03-06 13:06:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	6	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
664	2026-03-06 13:09:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	7	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
665	2026-03-06 13:12:00+00	1	director	CONVOCATORIA_ESTADO_CAMBIADO	EXITO	convocatoria_docente	1	0:0:0:0:0:0:0:1	{"estado": "FINALIZADA", "anterior": "CERRADA"}
666	2026-03-06 13:13:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	2	0:0:0:0:0:0:0:1	{"resultado": "RECHAZADA"}
667	2026-03-06 17:03:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
668	2026-03-06 17:03:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	1	0:0:0:0:0:0:0:1	{"resultado": "OBSERVADA"}
669	2026-03-06 17:29:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
670	2026-03-06 17:29:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	9	0:0:0:0:0:0:0:1	\N
671	2026-03-06 18:33:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
672	2026-03-06 18:33:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	13	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
673	2026-03-06 20:55:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
674	2026-03-06 20:55:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	8	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
675	2026-03-09 12:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
676	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	10	0:0:0:0:0:0:0:1	\N
677	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	11	0:0:0:0:0:0:0:1	\N
678	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	12	0:0:0:0:0:0:0:1	\N
679	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	13	0:0:0:0:0:0:0:1	\N
680	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	14	0:0:0:0:0:0:0:1	\N
681	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	15	0:0:0:0:0:0:0:1	\N
682	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	16	0:0:0:0:0:0:0:1	\N
683	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	17	0:0:0:0:0:0:0:1	\N
684	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	18	0:0:0:0:0:0:0:1	\N
685	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	19	0:0:0:0:0:0:0:1	\N
686	2026-03-09 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	20	0:0:0:0:0:0:0:1	\N
687	2026-03-09 13:25:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
688	2026-03-09 13:25:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	9	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
689	2026-03-09 18:40:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
690	2026-03-09 18:40:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	6	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
691	2026-03-09 20:11:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
692	2026-03-09 20:11:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	4	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
693	2026-03-09 20:47:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
694	2026-03-09 20:47:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	1	0:0:0:0:0:0:0:1	{"estado": "DESIGNADO", "anterior": "PROPUESTO"}
695	2026-03-10 14:20:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
696	2026-03-10 14:20:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	17	0:0:0:0:0:0:0:1	{"requisitos": "1"}
697	2026-03-10 14:31:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	1	0:0:0:0:0:0:0:1	\N
698	2026-03-10 14:53:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
699	2026-03-10 14:53:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	16	0:0:0:0:0:0:0:1	{"requisitos": "1"}
700	2026-03-10 16:34:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
701	2026-03-10 16:34:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	15	0:0:0:0:0:0:0:1	{"requisitos": "1"}
702	2026-03-10 17:19:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
703	2026-03-10 17:19:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	14	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
704	2026-03-10 17:22:00+00	4	auxiliar	RELACION_REGISTRADA	EXITO	correspondencia	12	0:0:0:0:0:0:0:1	{"relacionadoCon": "14"}
705	2026-03-10 17:24:00+00	4	auxiliar	ACTUACION_REGISTRADA	EXITO	correspondencia	12	0:0:0:0:0:0:0:1	\N
706	2026-03-10 17:25:00+00	4	auxiliar	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	12	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-03-12"}
707	2026-03-10 19:15:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
708	2026-03-10 19:15:00+00	2	coordinacion	COBERTURA_DOCENTE_REGISTRADA	EXITO	cobertura_docente	2	0:0:0:0:0:0:0:1	{"tipo": "INTERINATO", "grupoId": "201"}
709	2026-03-11 12:53:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
710	2026-03-11 12:53:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	10	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
711	2026-03-11 15:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
712	2026-03-11 15:23:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	15	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
713	2026-03-11 16:39:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
714	2026-03-11 16:39:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	19	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
715	2026-03-11 18:29:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
716	2026-03-11 18:29:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	20	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
717	2026-03-11 18:41:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	14	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
718	2026-03-11 20:35:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
719	2026-03-11 20:35:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	1	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
720	2026-03-11 20:57:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
721	2026-03-11 20:57:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	4	0:0:0:0:0:0:0:1	\N
722	2026-03-12 13:42:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
723	2026-03-12 13:42:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	2	0:0:0:0:0:0:0:1	{"estado": "PROPUESTO", "anterior": "POR_CUBRIR"}
724	2026-03-13 15:08:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
725	2026-03-13 15:08:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	1	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
726	2026-03-13 17:50:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
727	2026-03-13 17:50:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	\N
728	2026-03-16 13:26:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
729	2026-03-16 13:26:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	15	0:0:0:0:0:0:0:1	\N
730	2026-03-16 20:18:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
731	2026-03-16 20:18:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	13	0:0:0:0:0:0:0:1	\N
732	2026-03-17 12:48:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
733	2026-03-17 12:48:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	16	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
734	2026-03-17 12:49:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	16	0:0:0:0:0:0:0:1	{"adjunto": "5", "formato": "PDF", "tamanoBytes": "71818"}
735	2026-03-17 12:52:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	5	0:0:0:0:0:0:0:1	{"adjunto": "5", "correspondencia": "16"}
737	2026-03-17 12:55:00+00	3	secretaria	OCR_TEXTO_CORREGIDO	EXITO	ocr_procesamiento	5	0:0:0:0:0:0:0:1	{"version": "2"}
738	2026-03-17 12:59:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	5	0:0:0:0:0:0:0:1	{"version": "2", "correspondencia": "16"}
739	2026-03-17 14:45:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
740	2026-03-17 14:45:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	4	0:0:0:0:0:0:0:1	\N
741	2026-03-17 18:30:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
742	2026-03-17 18:30:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	2	0:0:0:0:0:0:0:1	\N
743	2026-03-17 20:24:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
744	2026-03-17 20:24:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	5	0:0:0:0:0:0:0:1	\N
745	2026-03-18 15:54:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
746	2026-03-18 15:54:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	5	0:0:0:0:0:0:0:1	\N
747	2026-03-18 17:22:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
748	2026-03-18 17:22:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	55	0:0:0:0:0:0:0:1	\N
749	2026-03-18 17:32:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
750	2026-03-18 17:32:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	2	0:0:0:0:0:0:0:1	{"estado": "DESIGNADO", "anterior": "PROPUESTO"}
751	2026-03-18 18:27:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
752	2026-03-18 18:27:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	6	0:0:0:0:0:0:0:1	\N
753	2026-03-19 12:43:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
754	2026-03-19 12:43:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	14	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
755	2026-03-19 12:45:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	10	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
756	2026-03-19 12:57:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
757	2026-03-19 12:57:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	56	0:0:0:0:0:0:0:1	\N
758	2026-03-19 14:31:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
759	2026-03-19 14:31:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	19	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
760	2026-03-19 16:09:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
761	2026-03-19 16:09:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	2	0:0:0:0:0:0:0:1	\N
762	2026-03-19 17:40:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
763	2026-03-19 17:40:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	9	0:0:0:0:0:0:0:1	\N
764	2026-03-19 19:12:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
765	2026-03-19 19:12:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	20	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
766	2026-03-20 12:01:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
767	2026-03-20 12:01:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	1	0:0:0:0:0:0:0:1	\N
768	2026-03-20 12:16:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
769	2026-03-20 12:16:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	17	0:0:0:0:0:0:0:1	{"resultado": "RECHAZADA"}
770	2026-03-20 13:14:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
771	2026-03-20 13:14:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	11	0:0:0:0:0:0:0:1	{"resultado": "RECHAZADA"}
772	2026-03-20 13:56:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
773	2026-03-20 13:56:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	13	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
774	2026-03-20 16:45:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
775	2026-03-20 16:45:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	7	0:0:0:0:0:0:0:1	\N
776	2026-03-20 17:13:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
777	2026-03-20 17:13:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	16	0:0:0:0:0:0:0:1	{"resultado": "OBSERVADA"}
778	2026-03-23 12:19:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
779	2026-03-23 12:19:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	9	0:0:0:0:0:0:0:1	{"detalle": "134"}
780	2026-03-23 12:20:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	9	0:0:0:0:0:0:0:1	{"detalle": "135"}
781	2026-03-23 12:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
782	2026-03-23 12:23:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	9	0:0:0:0:0:0:0:1	{"detalle": "136"}
783	2026-03-23 12:24:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	9	0:0:0:0:0:0:0:1	{"detalle": "137"}
784	2026-03-23 12:27:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	9	0:0:0:0:0:0:0:1	{"detalle": "138"}
785	2026-03-23 12:29:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	9	0:0:0:0:0:0:0:1	{"detalle": "139"}
786	2026-03-23 12:32:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	9	0:0:0:0:0:0:0:1	{"detalle": "140"}
787	2026-03-23 12:33:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	9	0:0:0:0:0:0:0:1	{"detalle": "141"}
788	2026-03-23 12:36:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	9	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
789	2026-03-23 14:35:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
790	2026-03-23 14:35:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	12	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
791	2026-03-23 15:24:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
792	2026-03-23 15:24:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	17	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
793	2026-03-23 17:07:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
794	2026-03-23 17:07:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	2	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
795	2026-03-23 20:14:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
796	2026-03-23 20:14:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	15	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
797	2026-03-23 20:19:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	18	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
798	2026-03-23 20:36:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
799	2026-03-23 20:36:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	1	0:0:0:0:0:0:0:1	{"estado": "ACEPTADA_POR_EMPRESA"}
800	2026-03-25 12:05:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
801	2026-03-25 12:05:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	18	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
802	2026-03-25 12:06:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	15	0:0:0:0:0:0:0:1	{"relacionadoCon": "18"}
803	2026-03-25 12:08:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	15	0:0:0:0:0:0:0:1	\N
804	2026-03-25 12:09:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	15	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-03-27"}
805	2026-03-25 19:25:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
806	2026-03-25 19:25:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	16	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
807	2026-03-26 12:00:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
808	2026-03-26 12:00:00+00	3	secretaria	REITERATIVA_REGISTRADA	EXITO	correspondencia	19	0:0:0:0:0:0:0:1	{"oficioOriginal": "16"}
809	2026-03-26 13:47:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
810	2026-03-26 13:47:00+00	1	director	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	1	0:0:0:0:0:0:0:1	{"estado": "CON_VISTO_BUENO"}
811	2026-03-30 13:58:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
812	2026-03-30 13:58:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	17	0:0:0:0:0:0:0:1	\N
813	2026-03-30 18:38:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
814	2026-03-30 18:38:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	11	0:0:0:0:0:0:0:1	\N
815	2026-03-30 20:03:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
816	2026-03-30 20:03:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "142"}
817	2026-03-30 20:07:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "143"}
818	2026-03-30 20:08:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
819	2026-03-30 20:08:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "144"}
820	2026-03-30 20:12:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "145"}
821	2026-03-30 20:13:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "146"}
822	2026-03-30 20:14:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "147"}
823	2026-03-30 20:17:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "148"}
824	2026-03-30 20:18:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "149"}
825	2026-03-30 20:19:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "150"}
826	2026-03-30 20:22:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "151"}
827	2026-03-30 20:25:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "152"}
828	2026-03-30 20:26:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "153"}
829	2026-03-30 20:28:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "154"}
830	2026-03-30 20:32:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "155"}
831	2026-03-30 20:34:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "156"}
832	2026-03-30 20:35:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "157"}
833	2026-03-30 20:36:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "158"}
834	2026-03-30 20:39:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	10	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
835	2026-03-31 12:25:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
836	2026-03-31 12:25:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	10	0:0:0:0:0:0:0:1	\N
837	2026-03-31 14:35:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
838	2026-03-31 14:35:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	2	0:0:0:0:0:0:0:1	{"estado": "ACEPTADA_POR_EMPRESA"}
839	2026-03-31 15:08:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
840	2026-03-31 15:08:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	11	0:0:0:0:0:0:0:1	\N
841	2026-03-31 15:49:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
842	2026-03-31 15:49:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	12	0:0:0:0:0:0:0:1	\N
843	2026-04-01 13:22:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
844	2026-04-01 13:22:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	18	0:0:0:0:0:0:0:1	\N
845	2026-04-01 13:40:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	19	0:0:0:0:0:0:0:1	\N
846	2026-04-01 14:21:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
847	2026-04-01 14:21:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	16	0:0:0:0:0:0:0:1	\N
848	2026-04-01 19:48:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
849	2026-04-01 19:48:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	20	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
850	2026-04-02 12:50:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
851	2026-04-02 12:50:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	17	0:0:0:0:0:0:0:1	\N
852	2026-04-02 15:29:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
853	2026-04-02 15:29:00+00	3	secretaria	CORRESPONDENCIA_CORREGIDA	EXITO	correspondencia	20	0:0:0:0:0:0:0:1	{"campos": "unidadRelacionada"}
854	2026-04-02 20:00:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
855	2026-04-02 20:00:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	28	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "15"}
856	2026-04-02 20:02:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	29	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "20"}
857	2026-04-02 20:03:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	30	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "20"}
858	2026-04-02 20:07:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	31	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "12"}
859	2026-04-02 20:11:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	33	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "20"}
860	2026-04-02 20:14:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	34	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "10"}
861	2026-04-02 20:16:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	35	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "20"}
862	2026-04-02 20:22:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
863	2026-04-02 20:22:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	15	0:0:0:0:0:0:0:1	\N
864	2026-04-03 15:20:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
865	2026-04-03 15:20:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	16	0:0:0:0:0:0:0:1	\N
866	2026-04-03 16:10:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
867	2026-04-03 16:10:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	20	0:0:0:0:0:0:0:1	\N
868	2026-04-06 12:21:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
869	2026-04-06 12:21:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	57	0:0:0:0:0:0:0:1	\N
870	2026-04-06 20:47:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
871	2026-04-06 20:47:00+00	1	director	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	2	0:0:0:0:0:0:0:1	{"estado": "CON_VISTO_BUENO"}
872	2026-04-08 12:18:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
873	2026-04-08 12:18:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	21	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
874	2026-04-13 13:13:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
875	2026-04-13 13:13:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	22	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
876	2026-04-13 13:14:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	20	0:0:0:0:0:0:0:1	{"relacionadoCon": "22"}
877	2026-04-13 13:16:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	20	0:0:0:0:0:0:0:1	\N
878	2026-04-13 13:17:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	20	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-04-15"}
879	2026-04-13 14:43:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
880	2026-04-13 14:43:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	6	0:0:0:0:0:0:0:1	\N
881	2026-04-13 17:49:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
882	2026-04-13 17:49:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	21	0:0:0:0:0:0:0:1	\N
883	2026-04-13 19:58:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
884	2026-04-13 19:58:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	3	0:0:0:0:0:0:0:1	\N
885	2026-04-14 14:50:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
886	2026-04-14 14:50:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	23	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
887	2026-04-16 13:58:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
888	2026-04-16 13:58:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	23	0:0:0:0:0:0:0:1	\N
889	2026-04-16 19:13:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
890	2026-04-16 19:13:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	3	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
891	2026-04-20 12:04:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
892	2026-04-20 12:04:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	1	0:0:0:0:0:0:0:1	{"estado": "FINALIZADO", "anterior": "DESIGNADO"}
893	2026-04-20 18:10:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
894	2026-04-20 18:10:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "159"}
1314	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	23	0:0:0:0:0:0:0:1	\N
895	2026-04-20 18:14:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "160"}
896	2026-04-20 18:16:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
897	2026-04-20 18:16:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "161"}
898	2026-04-20 18:17:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "162"}
899	2026-04-20 18:18:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "163"}
900	2026-04-20 18:22:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "164"}
901	2026-04-20 18:23:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "165"}
902	2026-04-20 18:26:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "166"}
903	2026-04-20 18:28:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
904	2026-04-20 18:32:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
905	2026-04-20 18:35:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	11	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
906	2026-04-20 19:28:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
907	2026-04-20 19:28:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	7	0:0:0:0:0:0:0:1	\N
908	2026-04-20 19:48:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
909	2026-04-20 19:48:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	4	0:0:0:0:0:0:0:1	\N
910	2026-04-21 12:58:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
911	2026-04-21 12:58:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	24	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
912	2026-04-22 20:22:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
913	2026-04-22 20:22:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	58	0:0:0:0:0:0:0:1	\N
914	2026-04-23 15:20:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
915	2026-04-23 15:20:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	4	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
916	2026-04-24 19:06:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
917	2026-04-24 19:06:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	\N
918	2026-04-24 19:40:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
919	2026-04-24 19:40:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	25	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
920	2026-04-24 19:42:00+00	4	auxiliar	RELACION_REGISTRADA	EXITO	correspondencia	24	0:0:0:0:0:0:0:1	{"relacionadoCon": "25"}
921	2026-04-24 19:45:00+00	4	auxiliar	ACTUACION_REGISTRADA	EXITO	correspondencia	24	0:0:0:0:0:0:0:1	\N
922	2026-04-24 19:46:00+00	4	auxiliar	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	24	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-04-28"}
923	2026-04-27 15:30:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
924	2026-04-27 15:30:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	3	0:0:0:0:0:0:0:1	{"estado": "ACEPTADA_POR_EMPRESA"}
925	2026-04-28 12:38:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
926	2026-04-28 12:38:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	26	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
927	2026-04-29 20:24:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
928	2026-04-29 20:24:00+00	1	director	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	3	0:0:0:0:0:0:0:1	{"estado": "CON_VISTO_BUENO"}
929	2026-05-04 13:52:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
930	2026-05-04 13:52:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	4	0:0:0:0:0:0:0:1	{"estado": "ACEPTADA_POR_EMPRESA"}
931	2026-05-05 12:28:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
932	2026-05-05 12:28:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	27	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
933	2026-05-05 12:32:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	27	0:0:0:0:0:0:0:1	{"adjunto": "6", "formato": "PDF", "tamanoBytes": "69721"}
934	2026-05-05 12:33:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	6	0:0:0:0:0:0:0:1	{"adjunto": "6", "correspondencia": "27"}
935	2026-05-05 12:35:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	6	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "6", "paginas": "1", "segmentos": "15", "correspondencia": "27"}
936	2026-05-05 12:35:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	6	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "27"}
937	2026-05-06 15:12:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
938	2026-05-06 15:12:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	59	0:0:0:0:0:0:0:1	\N
939	2026-05-08 12:28:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
940	2026-05-08 12:28:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	\N
941	2026-05-08 15:41:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
942	2026-05-08 15:41:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	27	0:0:0:0:0:0:0:1	\N
943	2026-05-11 12:52:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
944	2026-05-11 12:52:00+00	2	coordinacion	MESA_CURSO_REGISTRADO	EXITO	mesa_curso	1	0:0:0:0:0:0:0:1	{"tipo": "MESA_EXAMINADORA", "carrera": "SIS", "periodo": "1-2026", "version": "1", "sesiones": "15", "documento": "no", "versionId": "1"}
945	2026-05-11 20:55:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
946	2026-05-11 20:55:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "167"}
947	2026-05-11 20:57:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
948	2026-05-11 20:57:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "168"}
949	2026-05-11 21:01:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "169"}
950	2026-05-11 21:02:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "170"}
951	2026-05-11 21:03:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "171"}
952	2026-05-11 21:06:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "172"}
953	2026-05-11 21:10:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "173"}
954	2026-05-11 21:11:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "174"}
955	2026-05-11 21:15:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "175"}
956	2026-05-11 21:18:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "176"}
957	2026-05-11 21:19:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "177"}
958	2026-05-11 21:23:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	12	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
959	2026-05-12 14:04:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
960	2026-05-12 14:04:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	mesa_curso_version	1	0:0:0:0:0:0:0:1	{"estado": "EN_ESPERA", "anterior": "BORRADOR"}
961	2026-05-12 18:14:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
962	2026-05-12 18:14:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	28	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
963	2026-05-12 18:15:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	28	0:0:0:0:0:0:0:1	{"adjunto": "7", "formato": "PDF", "tamanoBytes": "73248"}
964	2026-05-12 18:17:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	7	0:0:0:0:0:0:0:1	{"adjunto": "7", "correspondencia": "28"}
966	2026-05-12 18:18:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	7	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "28"}
967	2026-05-12 20:20:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
968	2026-05-12 20:20:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	5	0:0:0:0:0:0:0:1	\N
969	2026-05-13 17:00:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
970	2026-05-13 17:00:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	8	0:0:0:0:0:0:0:1	\N
971	2026-05-14 20:25:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
972	2026-05-14 20:25:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	29	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
973	2026-05-14 20:27:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	27	0:0:0:0:0:0:0:1	{"relacionadoCon": "29"}
974	2026-05-14 20:31:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	27	0:0:0:0:0:0:0:1	\N
975	2026-05-14 20:34:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	27	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-05-15"}
976	2026-05-14 20:36:00+00	3	secretaria	REITERATIVA_REGISTRADA	EXITO	correspondencia	30	0:0:0:0:0:0:0:1	{"oficioOriginal": "26"}
977	2026-05-15 13:28:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
978	2026-05-15 13:28:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	5	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
979	2026-05-19 13:56:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
980	2026-05-19 13:56:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	31	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
981	2026-05-20 12:46:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
982	2026-05-20 12:46:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	mesa_curso_version	1	0:0:0:0:0:0:0:1	{"estado": "ACEPTADO", "anterior": "EN_ESPERA"}
983	2026-05-20 13:59:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
984	2026-05-20 13:59:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	28	0:0:0:0:0:0:0:1	\N
985	2026-05-20 14:47:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
986	2026-05-20 14:47:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	9	0:0:0:0:0:0:0:1	\N
987	2026-05-21 15:15:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
988	2026-05-21 15:15:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	6	0:0:0:0:0:0:0:1	\N
989	2026-05-22 13:50:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
990	2026-05-22 13:50:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	26	0:0:0:0:0:0:0:1	\N
991	2026-05-25 12:36:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
992	2026-05-25 12:36:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "178"}
993	2026-05-25 12:38:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "179"}
994	2026-05-25 12:39:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "180"}
995	2026-05-25 12:40:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "181"}
996	2026-05-25 12:42:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
997	2026-05-25 12:42:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "182"}
998	2026-05-25 12:46:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "183"}
999	2026-05-25 12:47:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "184"}
1000	2026-05-25 12:48:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "185"}
1001	2026-05-25 12:51:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "186"}
1002	2026-05-25 12:53:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "187"}
965	2026-05-12 18:18:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	7	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "7", "paginas": "1", "segmentos": "16", "correspondencia": "28"}
1081	2026-06-17 16:31:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	8	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "8", "paginas": "1", "segmentos": "15", "correspondencia": "38"}
1279	2026-07-15 18:20:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	9	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "9", "paginas": "1", "segmentos": "16", "correspondencia": "45"}
1371	2026-07-22 19:54:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	26	0:0:0:0:0:0:0:1	{"actuacion": "221"}
1372	2026-07-22 19:59:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	13	0:0:0:0:0:0:0:1	\N
1373	2026-07-22 20:52:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1374	2026-07-22 20:52:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	22	0:0:0:0:0:0:0:1	{"actuacion": "222"}
1375	2026-07-23 15:22:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1376	2026-07-23 15:22:00+00	3	secretaria	CORRESPONDENCIA_CORREGIDA	EXITO	correspondencia	46	0:0:0:0:0:0:0:1	{"campos": "unidadRelacionada"}
1377	2026-07-23 15:55:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1378	2026-07-23 15:55:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	46	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_RESIDENCIA"}
1379	2026-07-23 15:59:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	46	0:0:0:0:0:0:0:1	{"adjunto": "30", "formato": "PDF", "tamanoBytes": "66227"}
1380	2026-07-23 16:00:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	46	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1381	2026-07-23 19:03:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1382	2026-07-23 19:03:00+00	2	coordinacion	OFERTA_DOCUMENTO_AGREGADO	EXITO	oferta_version	3	0:0:0:0:0:0:0:1	{"tipo": "APROBACION_VICEDECANO", "documentoId": "130"}
1383	2026-07-23 19:05:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	3	0:0:0:0:0:0:0:1	{"estado": "ACEPTADO", "anterior": "EN_ESPERA"}
1384	2026-07-23 20:00:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1385	2026-07-23 20:00:00+00	4	auxiliar	RESPUESTA_REGISTRADA	EXITO	correspondencia	45	0:0:0:0:0:0:0:1	\N
1386	2026-07-24 17:52:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1387	2026-07-24 17:52:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	47	0:0:0:0:0:0:0:1	{"tipoTramite": "TRASPASO"}
1388	2026-07-24 17:53:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	47	0:0:0:0:0:0:0:1	{"adjunto": "31", "formato": "PDF", "tamanoBytes": "66343"}
1389	2026-07-24 17:56:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	47	0:0:0:0:0:0:0:1	{"requisitos": "6"}
1390	2026-07-27 12:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1391	2026-07-27 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	30	0:0:0:0:0:0:0:1	\N
1392	2026-07-27 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	31	0:0:0:0:0:0:0:1	\N
1393	2026-07-27 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	32	0:0:0:0:0:0:0:1	\N
1394	2026-07-27 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	36	0:0:0:0:0:0:0:1	\N
1395	2026-07-27 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	38	0:0:0:0:0:0:0:1	\N
1396	2026-07-27 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	41	0:0:0:0:0:0:0:1	\N
1397	2026-07-27 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	44	0:0:0:0:0:0:0:1	\N
1398	2026-07-27 12:39:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1399	2026-07-27 12:39:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	26	0:0:0:0:0:0:0:1	{"actuacion": "236"}
1400	2026-07-27 12:55:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	23	0:0:0:0:0:0:0:1	{"actuacion": "237"}
1401	2026-07-27 13:57:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1402	2026-07-27 13:57:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	8	0:0:0:0:0:0:0:1	{"estado": "RECHAZADA_POR_EMPRESA"}
1403	2026-07-27 14:41:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1404	2026-07-27 14:41:00+00	2	coordinacion	COBERTURA_DOCENTE_REGISTRADA	EXITO	cobertura_docente	3	0:0:0:0:0:0:0:1	{"tipo": "ANIO_SABATICO", "grupoId": "297"}
1405	2026-07-27 14:53:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1406	2026-07-27 14:53:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	40	0:0:0:0:0:0:0:1	{"actuacion": "238"}
1407	2026-07-27 15:50:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1408	2026-07-27 15:50:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	21	0:0:0:0:0:0:0:1	{"actuacion": "239"}
1409	2026-07-27 16:06:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	27	0:0:0:0:0:0:0:1	{"actuacion": "240"}
1410	2026-07-27 16:29:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1411	2026-07-27 16:29:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	29	0:0:0:0:0:0:0:1	{"actuacion": "241"}
1412	2026-07-27 18:29:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1413	2026-07-27 18:29:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	22	0:0:0:0:0:0:0:1	{"actuacion": "242"}
1414	2026-07-27 19:37:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1415	2026-07-27 19:37:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	46	0:0:0:0:0:0:0:1	\N
1416	2026-07-28 14:43:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1417	2026-07-28 14:43:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	48	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_RESIDENCIA"}
1418	2026-07-28 14:44:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	48	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1419	2026-07-28 17:34:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1003	2026-05-25 12:55:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "188"}
1004	2026-05-25 12:57:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "189"}
1005	2026-05-25 13:00:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "190"}
1006	2026-05-25 13:01:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "191"}
1007	2026-05-25 13:02:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
1008	2026-05-25 13:03:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
1009	2026-05-25 13:05:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	13	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
1010	2026-05-25 16:55:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1011	2026-05-25 16:55:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	5	0:0:0:0:0:0:0:1	{"estado": "ACEPTADA_POR_EMPRESA"}
1012	2026-05-25 17:37:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1013	2026-05-25 17:37:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	31	0:0:0:0:0:0:0:1	\N
1014	2026-05-25 18:56:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1015	2026-05-25 18:56:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	6	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
1016	2026-05-26 17:39:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1017	2026-05-26 17:39:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	32	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1018	2026-05-28 20:19:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1019	2026-05-28 20:19:00+00	1	director	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	5	0:0:0:0:0:0:0:1	{"estado": "CON_VISTO_BUENO"}
1020	2026-05-29 16:43:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1021	2026-05-29 16:43:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	33	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1022	2026-05-29 16:45:00+00	4	auxiliar	RELACION_REGISTRADA	EXITO	correspondencia	31	0:0:0:0:0:0:0:1	{"relacionadoCon": "33"}
1023	2026-05-29 16:46:00+00	4	auxiliar	ACTUACION_REGISTRADA	EXITO	correspondencia	31	0:0:0:0:0:0:0:1	\N
1024	2026-05-29 16:47:00+00	4	auxiliar	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	31	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-05-29"}
1025	2026-06-01 12:03:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1026	2026-06-01 12:03:00+00	2	coordinacion	TRABAJO_GRADO_ESTADO_CAMBIADO	EXITO	trabajo_grado	1	0:0:0:0:0:0:0:1	{"estado": "CONCLUIDO"}
1027	2026-06-02 13:10:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1028	2026-06-02 13:10:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	34	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1029	2026-06-02 13:13:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	32	0:0:0:0:0:0:0:1	\N
1030	2026-06-03 12:22:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1031	2026-06-03 12:22:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	35	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1032	2026-06-05 16:35:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1033	2026-06-05 16:35:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	\N
1034	2026-06-08 14:40:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1035	2026-06-08 14:40:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	1	0:0:0:0:0:0:0:1	\N
1036	2026-06-09 17:26:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1037	2026-06-09 17:26:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	2	0:0:0:0:0:0:0:1	\N
1038	2026-06-10 15:58:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1039	2026-06-10 15:58:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	3	0:0:0:0:0:0:0:1	\N
1040	2026-06-10 16:01:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	36	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1041	2026-06-10 19:26:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1042	2026-06-10 19:26:00+00	2	coordinacion	MESA_CURSO_OFICIO_REGISTRADO	EXITO	mesa_curso_version	1	0:0:0:0:0:0:0:1	{"fecha": "2026-06-10"}
1043	2026-06-11 14:32:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1044	2026-06-11 14:32:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	37	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1045	2026-06-11 14:35:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	35	0:0:0:0:0:0:0:1	{"relacionadoCon": "37"}
1046	2026-06-11 14:37:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	35	0:0:0:0:0:0:0:1	\N
1047	2026-06-11 14:39:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	35	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-06-12"}
1048	2026-06-11 16:44:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1049	2026-06-11 16:44:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	4	0:0:0:0:0:0:0:1	\N
1050	2026-06-12 15:18:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1051	2026-06-12 15:18:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	5	0:0:0:0:0:0:0:1	\N
1052	2026-06-12 17:26:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1053	2026-06-12 17:26:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	36	0:0:0:0:0:0:0:1	\N
1054	2026-06-15 14:26:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1055	2026-06-15 14:26:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	1	0:0:0:0:0:0:0:1	\N
1056	2026-06-15 15:12:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1057	2026-06-15 15:12:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	3	0:0:0:0:0:0:0:1	\N
1058	2026-06-15 15:59:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1059	2026-06-15 15:59:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	15	0:0:0:0:0:0:0:1	\N
1060	2026-06-15 17:22:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1061	2026-06-15 17:22:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	6	0:0:0:0:0:0:0:1	\N
1062	2026-06-15 18:15:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1063	2026-06-15 18:15:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	7	0:0:0:0:0:0:0:1	\N
1064	2026-06-15 18:26:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1065	2026-06-15 18:26:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	10	0:0:0:0:0:0:0:1	\N
1066	2026-06-15 19:34:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1067	2026-06-15 19:34:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	5	0:0:0:0:0:0:0:1	\N
1068	2026-06-15 19:39:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	7	0:0:0:0:0:0:0:1	\N
1069	2026-06-15 20:00:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1070	2026-06-15 20:00:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	13	0:0:0:0:0:0:0:1	\N
1071	2026-06-15 20:15:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	4	0:0:0:0:0:0:0:1	\N
1072	2026-06-15 20:27:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	11	0:0:0:0:0:0:0:1	\N
1073	2026-06-15 20:29:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	2	0:0:0:0:0:0:0:1	\N
1074	2026-06-15 20:50:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1075	2026-06-15 20:50:00+00	3	secretaria	TITULADO_TITULO_REGISTRADO	EXITO	titulado	9	0:0:0:0:0:0:0:1	\N
1076	2026-06-17 16:24:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1077	2026-06-17 16:24:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	38	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1078	2026-06-17 16:25:00+00	4	auxiliar	ADJUNTO_AGREGADO	EXITO	correspondencia	38	0:0:0:0:0:0:0:1	{"adjunto": "8", "formato": "PDF", "tamanoBytes": "69085"}
1079	2026-06-17 16:27:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1080	2026-06-17 16:27:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	8	0:0:0:0:0:0:0:1	{"adjunto": "8", "correspondencia": "38"}
1082	2026-06-17 16:31:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	8	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "38"}
1083	2026-06-18 12:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1084	2026-06-18 12:05:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	3	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1085	2026-06-18 13:30:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1086	2026-06-18 13:30:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	38	0:0:0:0:0:0:0:1	\N
1087	2026-06-18 17:39:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1088	2026-06-18 17:39:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	7	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
1089	2026-06-19 13:26:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1090	2026-06-19 13:26:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	\N
1091	2026-06-22 13:17:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1092	2026-06-22 13:17:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	11	0:0:0:0:0:0:0:1	\N
1093	2026-06-22 17:34:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1094	2026-06-22 17:34:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	21	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1095	2026-06-22 17:38:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	21	0:0:0:0:0:0:0:1	{"adjunto": "17", "formato": "PDF", "tamanoBytes": "66973"}
1096	2026-06-22 17:39:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	21	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1097	2026-06-22 18:56:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1098	2026-06-22 18:56:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "192"}
1099	2026-06-22 18:58:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "193"}
1100	2026-06-22 19:01:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "194"}
1101	2026-06-22 19:02:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "195"}
1102	2026-06-22 19:03:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1103	2026-06-22 19:03:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "196"}
1104	2026-06-22 19:04:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "197"}
1105	2026-06-22 19:06:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "198"}
1106	2026-06-22 19:09:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "199"}
1107	2026-06-22 19:12:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "200"}
1108	2026-06-22 19:15:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "201"}
1109	2026-06-22 19:18:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "202"}
1110	2026-06-22 19:20:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "203"}
1111	2026-06-22 19:24:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "204"}
1112	2026-06-22 19:27:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "205"}
1113	2026-06-22 19:29:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "206"}
1114	2026-06-22 19:30:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "207"}
1115	2026-06-22 19:31:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "208"}
1116	2026-06-22 19:32:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "209"}
1117	2026-06-22 19:36:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "210"}
1118	2026-06-22 19:40:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "211"}
1119	2026-06-22 19:44:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "212"}
1120	2026-06-22 19:45:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "213"}
1121	2026-06-22 19:47:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	14	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
1122	2026-06-22 19:48:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	22	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1123	2026-06-22 19:50:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	22	0:0:0:0:0:0:0:1	{"adjunto": "18", "formato": "PDF", "tamanoBytes": "67135"}
1124	2026-06-22 19:54:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	22	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1125	2026-06-24 18:38:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1126	2026-06-24 18:38:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	39	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1127	2026-06-29 16:21:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1128	2026-06-29 16:21:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	23	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1129	2026-06-29 16:23:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	23	0:0:0:0:0:0:0:1	{"adjunto": "19", "formato": "PDF", "tamanoBytes": "67696"}
1130	2026-06-29 16:25:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	23	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1131	2026-06-29 16:44:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1132	2026-06-29 16:44:00+00	1	director	CONVOCATORIA_DOCENTE_REGISTRADA	EXITO	convocatoria_docente	2	0:0:0:0:0:0:0:1	{"fechaCierre": "2026-07-17", "fechaInicio": "2026-07-01"}
1133	2026-06-29 17:07:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1134	2026-06-29 17:07:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	24	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1135	2026-06-29 17:11:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	24	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1136	2026-06-29 20:01:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1137	2026-06-29 20:01:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	7	0:0:0:0:0:0:0:1	{"estado": "ACEPTADA_POR_EMPRESA"}
1138	2026-06-30 17:26:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1139	2026-06-30 17:26:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	39	0:0:0:0:0:0:0:1	\N
1140	2026-07-01 12:00:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1141	2026-07-01 12:00:00+00	1	director	CONVOCATORIA_ESTADO_CAMBIADO	EXITO	convocatoria_docente	2	0:0:0:0:0:0:0:1	{"estado": "ABIERTA", "anterior": "BORRADOR"}
1142	2026-07-01 16:35:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1143	2026-07-01 16:35:00+00	1	director	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	7	0:0:0:0:0:0:0:1	{"estado": "CON_VISTO_BUENO"}
1144	2026-07-01 17:26:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1145	2026-07-01 17:26:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	40	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1146	2026-07-02 12:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1147	2026-07-02 12:05:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	4	0:0:0:0:0:0:0:1	{"tipoTramite": "CARRERA_PARALELA"}
1148	2026-07-02 13:41:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1149	2026-07-02 13:41:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	28	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "38"}
1150	2026-07-02 13:42:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	29	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
1151	2026-07-02 13:46:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	30	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
1152	2026-07-02 13:47:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	31	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "30"}
1153	2026-07-02 13:48:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	33	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
1154	2026-07-02 13:51:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	34	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "25"}
1155	2026-07-02 13:53:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	35	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
1156	2026-07-02 13:56:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1157	2026-07-02 13:56:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	25	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1158	2026-07-02 13:58:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	25	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1159	2026-07-03 15:46:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1160	2026-07-03 15:46:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	26	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1161	2026-07-03 15:50:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	26	0:0:0:0:0:0:0:1	{"adjunto": "20", "formato": "PDF", "tamanoBytes": "67585"}
1162	2026-07-03 15:52:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	26	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1163	2026-07-03 15:58:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1164	2026-07-03 15:58:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	27	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1165	2026-07-03 16:00:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	27	0:0:0:0:0:0:0:1	{"adjunto": "21", "formato": "PDF", "tamanoBytes": "67947"}
1166	2026-07-03 16:03:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	27	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1167	2026-07-06 13:28:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1168	2026-07-06 13:28:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	2	0:0:0:0:0:0:0:1	{"estado": "FINALIZADO", "anterior": "DESIGNADO"}
1169	2026-07-06 15:01:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1170	2026-07-06 15:01:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	60	0:0:0:0:0:0:0:1	\N
1171	2026-07-06 16:30:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1172	2026-07-06 16:30:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	28	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1173	2026-07-06 16:33:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	28	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1174	2026-07-06 16:48:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	9	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "2"}
1175	2026-07-06 16:48:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	9	0:0:0:0:0:0:0:1	{"sha256": "881801488e5385d59023111d079a4ceb4c651a8ca14b6adc13abab627eb0c0ca", "tamanoBytes": "58822", "curriculumId": "9"}
1176	2026-07-06 18:38:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1177	2026-07-06 18:38:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	29	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1178	2026-07-06 18:41:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	29	0:0:0:0:0:0:0:1	{"adjunto": "22", "formato": "PDF", "tamanoBytes": "67687"}
1179	2026-07-06 18:43:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	29	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1180	2026-07-06 20:38:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1181	2026-07-06 20:38:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	10	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "2"}
1182	2026-07-06 20:38:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	10	0:0:0:0:0:0:0:1	{"sha256": "02d799b2e7cecb5d23505ff6751afe4486e3beda35a25968451c90ac315540a2", "tamanoBytes": "59173", "curriculumId": "10"}
1183	2026-07-06 20:40:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1184	2026-07-06 20:40:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "214"}
1185	2026-07-06 20:42:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1186	2026-07-06 20:42:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "215"}
1187	2026-07-06 20:45:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "216"}
1188	2026-07-06 20:46:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "217"}
1189	2026-07-06 20:49:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "218"}
1190	2026-07-06 20:53:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "219"}
1191	2026-07-06 20:56:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "220"}
1192	2026-07-06 20:57:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "221"}
1193	2026-07-06 20:59:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "222"}
1194	2026-07-06 21:00:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "223"}
1195	2026-07-06 21:03:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "224"}
1196	2026-07-06 21:04:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "225"}
1197	2026-07-06 21:07:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "226"}
1198	2026-07-06 21:11:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "227"}
1199	2026-07-06 21:13:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "228"}
1200	2026-07-06 21:15:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	15	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
1201	2026-07-07 15:14:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1202	2026-07-07 15:14:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	30	0:0:0:0:0:0:0:1	{"tipoTramite": "CARRERA_PARALELA"}
1203	2026-07-07 15:18:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	30	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1204	2026-07-07 15:56:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1205	2026-07-07 15:56:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	11	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "2"}
1206	2026-07-07 15:56:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	11	0:0:0:0:0:0:0:1	{"sha256": "bfa366dfc7f828ad8dbeba23f35dfb2b134752265fc897220c674b091d7dadb3", "tamanoBytes": "58934", "curriculumId": "11"}
1207	2026-07-07 19:40:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1208	2026-07-07 19:40:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	12	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "2"}
1209	2026-07-07 19:40:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	12	0:0:0:0:0:0:0:1	{"sha256": "d023e6fc8cc4bf81ca4967adcaf5efded04bae4ede9bb65262fec627aa29799e", "tamanoBytes": "58975", "curriculumId": "12"}
1210	2026-07-08 12:58:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1211	2026-07-08 12:58:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	41	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1212	2026-07-08 13:53:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1315	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	24	0:0:0:0:0:0:0:1	\N
1213	2026-07-08 13:53:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	31	0:0:0:0:0:0:0:1	{"tipoTramite": "CARRERA_PARALELA"}
1214	2026-07-08 13:56:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	31	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1215	2026-07-08 20:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1216	2026-07-08 20:23:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	61	0:0:0:0:0:0:0:1	\N
1217	2026-07-09 12:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1218	2026-07-09 12:05:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	5	0:0:0:0:0:0:0:1	{"tipoTramite": "TRASPASO"}
1219	2026-07-09 12:09:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	6	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_RESIDENCIA"}
1220	2026-07-09 12:44:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1221	2026-07-09 12:44:00+00	2	coordinacion	VENTANA_RECEPCION_REGISTRADA	EXITO	temporada_tramite	3	0:0:0:0:0:0:0:1	{"clase": "AMPLIACION"}
1222	2026-07-09 16:55:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1223	2026-07-09 16:55:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	42	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1224	2026-07-09 16:59:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	40	0:0:0:0:0:0:0:1	{"relacionadoCon": "42"}
1225	2026-07-09 17:01:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	40	0:0:0:0:0:0:0:1	\N
1226	2026-07-09 17:03:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	40	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-07-10"}
1227	2026-07-10 12:05:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1228	2026-07-10 12:05:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	13	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "2"}
1229	2026-07-10 12:05:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	13	0:0:0:0:0:0:0:1	{"sha256": "4234b41cf1342ad0040e567dbd906b605f3b7388eb22956cc8851e573549a3d2", "tamanoBytes": "57516", "curriculumId": "13"}
1230	2026-07-10 12:59:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1231	2026-07-10 12:59:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	14	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "2"}
1232	2026-07-10 12:59:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	14	0:0:0:0:0:0:0:1	{"sha256": "8f8406059d693e1be342c106cd6e9d104ef8be28c2ec0e9eaf2f2b7303dc0dcf", "tamanoBytes": "58163", "curriculumId": "14"}
1233	2026-07-10 18:55:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1234	2026-07-10 18:55:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	15	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "2"}
1235	2026-07-10 18:55:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	15	0:0:0:0:0:0:0:1	{"sha256": "6a360c5d690dbb46bd6ba7a69e3526639a7521166c28758f5a31c4d234fb9189", "tamanoBytes": "58307", "curriculumId": "15"}
1236	2026-07-10 20:53:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1237	2026-07-10 20:53:00+00	1	director	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	2	0:0:0:0:0:0:0:1	{"estado": "CERRADO", "anterior": "EN_CURSO"}
1238	2026-07-13 13:28:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1239	2026-07-13 13:28:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	32	0:0:0:0:0:0:0:1	{"tipoTramite": "CARRERA_PARALELA"}
1240	2026-07-13 13:30:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	32	0:0:0:0:0:0:0:1	{"adjunto": "23", "formato": "PDF", "tamanoBytes": "64927"}
1241	2026-07-13 13:33:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	32	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1242	2026-07-13 16:30:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1243	2026-07-13 16:30:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	33	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1244	2026-07-13 16:31:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	33	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1245	2026-07-14 15:38:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1246	2026-07-14 15:38:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	8	0:0:0:0:0:0:0:1	\N
1247	2026-07-14 17:42:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1248	2026-07-14 17:42:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	34	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_RESIDENCIA"}
1249	2026-07-14 17:46:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	34	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1250	2026-07-14 19:16:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1251	2026-07-14 19:16:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	43	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1252	2026-07-14 19:20:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	41	0:0:0:0:0:0:0:1	{"relacionadoCon": "43"}
1253	2026-07-14 19:21:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	41	0:0:0:0:0:0:0:1	\N
1254	2026-07-14 19:25:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	41	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-07-15"}
1255	2026-07-14 19:29:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	44	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1256	2026-07-14 19:30:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	39	0:0:0:0:0:0:0:1	\N
1257	2026-07-15 12:02:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1258	2026-07-15 12:02:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	16	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "2"}
1259	2026-07-15 12:02:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	16	0:0:0:0:0:0:0:1	{"sha256": "84b94cb3280d17e91a1be59426bd7458d1693f3769994a18fb996056e98ac3f7", "tamanoBytes": "57151", "curriculumId": "16"}
1260	2026-07-15 13:00:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1261	2026-07-15 13:00:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	35	0:0:0:0:0:0:0:1	{"tipoTramite": "TRASPASO"}
1262	2026-07-15 13:03:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	35	0:0:0:0:0:0:0:1	{"adjunto": "24", "formato": "PDF", "tamanoBytes": "67632"}
1263	2026-07-15 13:04:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	35	0:0:0:0:0:0:0:1	{"requisitos": "6"}
1264	2026-07-15 13:44:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1265	2026-07-15 13:44:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	12	0:0:0:0:0:0:0:1	\N
1266	2026-07-15 14:13:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1267	2026-07-15 14:13:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	36	0:0:0:0:0:0:0:1	{"tipoTramite": "CARRERA_PARALELA"}
1268	2026-07-15 14:17:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	36	0:0:0:0:0:0:0:1	{"adjunto": "25", "formato": "PDF", "tamanoBytes": "65343"}
1269	2026-07-15 14:18:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	36	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1270	2026-07-15 15:12:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1271	2026-07-15 15:12:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	62	0:0:0:0:0:0:0:1	\N
1272	2026-07-15 15:22:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	17	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "2"}
1273	2026-07-15 15:22:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	17	0:0:0:0:0:0:0:1	{"sha256": "8de04ad2615d458ae3a53149b03a78e0721806bc596a43a38b4b56f8b3992b22", "tamanoBytes": "57942", "curriculumId": "17"}
1274	2026-07-15 18:16:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1275	2026-07-15 18:16:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	45	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1276	2026-07-15 18:17:00+00	4	auxiliar	ADJUNTO_AGREGADO	EXITO	correspondencia	45	0:0:0:0:0:0:0:1	{"adjunto": "9", "formato": "PDF", "tamanoBytes": "72731"}
1277	2026-07-15 18:18:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1278	2026-07-15 18:18:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	9	0:0:0:0:0:0:0:1	{"adjunto": "9", "correspondencia": "45"}
1280	2026-07-15 18:20:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	9	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "45"}
1281	2026-07-15 20:16:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1282	2026-07-15 20:16:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	37	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1283	2026-07-15 20:20:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	37	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1284	2026-07-15 20:38:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1285	2026-07-15 20:38:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	38	0:0:0:0:0:0:0:1	{"tipoTramite": "CARRERA_PARALELA"}
1286	2026-07-15 20:40:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	38	0:0:0:0:0:0:0:1	{"adjunto": "26", "formato": "PDF", "tamanoBytes": "65935"}
1287	2026-07-15 20:42:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	38	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1288	2026-07-16 12:37:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1289	2026-07-16 12:37:00+00	3	secretaria	SOLICITUD_CORREGIDA	EXITO	solicitud	22	0:0:0:0:0:0:0:1	{"campos": "PPA"}
1290	2026-07-16 16:14:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1291	2026-07-16 16:14:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	39	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1292	2026-07-16 16:17:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	39	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1293	2026-07-16 18:54:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1294	2026-07-16 18:54:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	40	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
1295	2026-07-16 18:58:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	40	0:0:0:0:0:0:0:1	{"adjunto": "27", "formato": "PDF", "tamanoBytes": "66748"}
1296	2026-07-16 19:02:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	40	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1297	2026-07-16 19:04:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	41	0:0:0:0:0:0:0:1	{"tipoTramite": "CARRERA_PARALELA"}
1298	2026-07-16 19:05:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	41	0:0:0:0:0:0:0:1	{"adjunto": "28", "formato": "PDF", "tamanoBytes": "65604"}
1299	2026-07-16 19:06:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	41	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1300	2026-07-17 15:59:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1301	2026-07-17 15:59:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	42	0:0:0:0:0:0:0:1	{"tipoTramite": "TRASPASO"}
1302	2026-07-17 16:02:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	42	0:0:0:0:0:0:0:1	{"requisitos": "6"}
1303	2026-07-17 16:06:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1304	2026-07-17 16:06:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	43	0:0:0:0:0:0:0:1	{"tipoTramite": "TRASPASO"}
1305	2026-07-17 16:08:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	43	0:0:0:0:0:0:0:1	{"requisitos": "6"}
1306	2026-07-17 16:24:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1307	2026-07-17 16:24:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	44	0:0:0:0:0:0:0:1	{"tipoTramite": "CARRERA_PARALELA"}
1308	2026-07-17 16:25:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	44	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1309	2026-07-17 17:50:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1310	2026-07-17 17:50:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	8	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
1311	2026-07-20 12:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1312	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	21	0:0:0:0:0:0:0:1	\N
1313	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	22	0:0:0:0:0:0:0:1	\N
1316	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	25	0:0:0:0:0:0:0:1	\N
1317	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	26	0:0:0:0:0:0:0:1	\N
1318	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	27	0:0:0:0:0:0:0:1	\N
1319	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	28	0:0:0:0:0:0:0:1	\N
1320	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	29	0:0:0:0:0:0:0:1	\N
1321	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	33	0:0:0:0:0:0:0:1	\N
1322	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	37	0:0:0:0:0:0:0:1	\N
1323	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	39	0:0:0:0:0:0:0:1	\N
1324	2026-07-20 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	40	0:0:0:0:0:0:0:1	\N
1325	2026-07-20 17:14:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1326	2026-07-20 17:14:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	18	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "FUERA_DE_PLAZO", "convocatoriaId": "2"}
1327	2026-07-20 17:14:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	18	0:0:0:0:0:0:0:1	{"sha256": "2741a701a162aa99f9a852d05fab763851355be130b4af5ac1997e6544eaf380", "tamanoBytes": "57735", "curriculumId": "18"}
1420	2026-07-28 17:34:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	30	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1421	2026-07-29 12:20:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1422	2026-07-29 12:20:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	32	0:0:0:0:0:0:0:1	{"actuacion": "246"}
1423	2026-07-29 17:00:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1424	2026-07-29 17:00:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	41	0:0:0:0:0:0:0:1	{"actuacion": "247"}
1425	2026-07-29 17:45:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1426	2026-07-29 17:45:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	47	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1427	2026-07-29 19:07:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1428	2026-07-29 19:07:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	3	0:0:0:0:0:0:0:1	{"estado": "PROPUESTO", "anterior": "POR_CUBRIR"}
1429	2026-07-29 19:27:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1430	2026-07-29 19:27:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	36	0:0:0:0:0:0:0:1	{"actuacion": "248"}
1431	2026-07-29 20:28:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1432	2026-07-29 20:28:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	30	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1433	2026-07-29 20:33:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	38	0:0:0:0:0:0:0:1	{"actuacion": "250"}
1434	2026-07-30 12:05:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1435	2026-07-30 12:05:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	28	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1436	2026-07-30 12:07:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1437	2026-07-30 12:07:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	7	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1438	2026-07-30 12:28:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1439	2026-07-30 12:28:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	47	0:0:0:0:0:0:0:1	\N
1440	2026-07-30 14:18:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1441	2026-07-30 14:18:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	21	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1442	2026-07-30 14:33:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1443	2026-07-30 14:33:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	49	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_RESIDENCIA"}
1444	2026-07-30 14:35:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	49	0:0:0:0:0:0:0:1	{"adjunto": "32", "formato": "PDF", "tamanoBytes": "66709"}
1445	2026-07-30 14:36:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	49	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1446	2026-07-30 15:25:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1447	2026-07-30 15:25:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	27	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1448	2026-07-30 18:08:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1449	2026-07-30 18:08:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	29	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1450	2026-07-30 19:54:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1451	2026-07-30 19:54:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	24	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1452	2026-07-31 12:48:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1453	2026-07-31 12:48:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	16	0:0:0:0:0:0:0:1	\N
1454	2026-07-31 13:26:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1455	2026-07-31 13:26:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	37	0:0:0:0:0:0:0:1	{"resultado": "OBSERVADA"}
1456	2026-07-31 15:05:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1457	2026-07-31 15:05:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	40	0:0:0:0:0:0:0:1	{"resultado": "RECHAZADA"}
1458	2026-07-31 15:47:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1459	2026-07-31 15:47:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	39	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1460	2026-07-31 16:42:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1461	2026-07-31 16:42:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	9	0:0:0:0:0:0:0:1	{"estado": "SELECCIONADA", "anterior": "EN_EVALUACION"}
1462	2026-07-31 16:46:00+00	1	director	DOCENTE_REGISTRADO	EXITO	docente	55	0:0:0:0:0:0:0:1	{"activoDesde": "2026-07-31", "conPostulacionOrigen": "true"}
1463	2026-07-31 16:48:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	10	0:0:0:0:0:0:0:1	{"estado": "SELECCIONADA", "anterior": "EN_EVALUACION"}
1464	2026-07-31 16:52:00+00	1	director	DOCENTE_REGISTRADO	EXITO	docente	56	0:0:0:0:0:0:0:1	{"activoDesde": "2026-07-31", "conPostulacionOrigen": "true"}
1465	2026-07-31 16:54:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	11	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
1466	2026-07-31 16:57:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	12	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
1467	2026-07-31 16:58:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	13	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
1468	2026-07-31 17:00:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	14	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
1469	2026-07-31 17:03:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	15	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
1470	2026-07-31 17:06:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	16	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
1471	2026-07-31 17:10:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	17	0:0:0:0:0:0:0:1	{"estado": "NO_SELECCIONADA", "anterior": "EN_EVALUACION"}
1472	2026-07-31 17:12:00+00	1	director	CONVOCATORIA_ESTADO_CAMBIADO	EXITO	convocatoria_docente	2	0:0:0:0:0:0:0:1	{"estado": "FINALIZADA", "anterior": "CERRADA"}
1473	2026-07-31 17:16:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	22	0:0:0:0:0:0:0:1	{"resultado": "RECHAZADA"}
1474	2026-07-31 17:25:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1475	2026-07-31 17:25:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	48	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1476	2026-07-31 17:28:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	46	0:0:0:0:0:0:0:1	{"relacionadoCon": "48"}
1477	2026-07-31 17:30:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	46	0:0:0:0:0:0:0:1	\N
1478	2026-07-31 17:31:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	46	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-07-31"}
1479	2026-07-31 17:43:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1480	2026-07-31 17:43:00+00	1	director	CUENTA_DESACTIVADA	EXITO	usuario	5	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA", "nombreUsuario": "pasante.2026"}
1481	2026-08-03 12:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1482	2026-08-03 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	35	0:0:0:0:0:0:0:1	\N
1483	2026-08-03 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	42	0:0:0:0:0:0:0:1	\N
1484	2026-08-03 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	43	0:0:0:0:0:0:0:1	\N
1485	2026-08-03 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	45	0:0:0:0:0:0:0:1	\N
1486	2026-08-03 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	47	0:0:0:0:0:0:0:1	\N
1487	2026-08-03 12:04:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	34	0:0:0:0:0:0:0:1	\N
1488	2026-08-03 12:04:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	46	0:0:0:0:0:0:0:1	\N
1489	2026-08-03 12:04:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	48	0:0:0:0:0:0:0:1	\N
1490	2026-08-03 12:04:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	49	0:0:0:0:0:0:0:1	\N
1491	2026-08-03 12:24:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1492	2026-08-03 12:24:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	25	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1493	2026-08-03 14:19:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1494	2026-08-03 14:19:00+00	1	director	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	3	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "anterior": "ACEPTADO"}
1495	2026-08-03 14:41:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1496	2026-08-03 14:41:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	36	0:0:0:0:0:0:0:1	{"actuacion": "273"}
1497	2026-08-03 16:54:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1498	2026-08-03 16:54:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	3	0:0:0:0:0:0:0:1	{"estado": "DESIGNADO", "anterior": "PROPUESTO"}
1499	2026-08-03 17:07:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1500	2026-08-03 17:07:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	41	0:0:0:0:0:0:0:1	{"actuacion": "274"}
1501	2026-08-03 18:09:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1502	2026-08-03 18:09:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	33	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1503	2026-08-03 18:43:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1504	2026-08-03 18:43:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	38	0:0:0:0:0:0:0:1	{"actuacion": "276"}
1505	2026-08-03 19:00:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	32	0:0:0:0:0:0:0:1	{"actuacion": "277"}
1506	2026-08-03 19:01:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1507	2026-08-03 19:01:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	26	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1508	2026-08-03 19:54:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1509	2026-08-03 19:54:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	50	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1510	2026-08-03 19:56:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	50	0:0:0:0:0:0:0:1	{"adjunto": "33", "formato": "PDF", "tamanoBytes": "68709"}
1511	2026-08-03 19:58:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	50	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1512	2026-08-03 20:23:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1513	2026-08-03 20:23:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	23	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1514	2026-08-04 12:24:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1515	2026-08-04 12:24:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	47	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1516	2026-08-04 14:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1517	2026-08-04 14:23:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	42	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1518	2026-08-04 15:30:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1519	2026-08-04 15:30:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	45	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1520	2026-08-04 17:02:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1521	2026-08-04 17:02:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	49	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1522	2026-08-04 17:31:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1523	2026-08-04 17:31:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	35	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1524	2026-08-04 19:51:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1525	2026-08-04 19:51:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	43	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1526	2026-08-04 20:11:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1527	2026-08-04 20:11:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	34	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1528	2026-08-05 12:55:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1529	2026-08-05 12:55:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	46	0:0:0:0:0:0:0:1	{"actuacion": "289"}
1530	2026-08-05 14:19:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1531	2026-08-05 14:19:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	45	0:0:0:0:0:0:0:1	{"actuacion": "290"}
1532	2026-08-05 15:53:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1533	2026-08-05 15:53:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	37	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1534	2026-08-05 17:38:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1535	2026-08-05 17:38:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	34	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1536	2026-08-05 18:15:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1537	2026-08-05 18:15:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	35	0:0:0:0:0:0:0:1	{"actuacion": "293"}
1538	2026-08-05 19:47:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1539	2026-08-05 19:47:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	47	0:0:0:0:0:0:0:1	{"actuacion": "294"}
1540	2026-08-05 20:30:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1541	2026-08-05 20:30:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	43	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1542	2026-08-05 20:33:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	49	0:0:0:0:0:0:0:1	{"actuacion": "296"}
1543	2026-08-06 13:07:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1544	2026-08-06 13:07:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	32	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1545	2026-08-06 14:35:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1546	2026-08-06 14:35:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	30	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1547	2026-08-06 19:00:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1548	2026-08-06 19:00:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	36	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1549	2026-08-07 16:52:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1550	2026-08-07 16:52:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	38	0:0:0:0:0:0:0:1	{"resultado": "RECHAZADA"}
1551	2026-08-07 20:43:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1552	2026-08-07 20:43:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	31	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1553	2026-08-10 12:33:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1554	2026-08-10 12:33:00+00	2	coordinacion	TRABAJO_GRADO_ESTADO_CAMBIADO	EXITO	trabajo_grado	7	0:0:0:0:0:0:0:1	{"estado": "CONCLUIDO"}
1555	2026-08-10 13:56:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1556	2026-08-10 13:56:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	44	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1557	2026-08-10 14:01:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1558	2026-08-10 14:01:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	45	0:0:0:0:0:0:0:1	{"actuacion": "303"}
1559	2026-08-10 14:31:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1560	2026-08-10 14:31:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	46	0:0:0:0:0:0:0:1	{"actuacion": "304"}
1561	2026-08-10 14:57:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1562	2026-08-10 14:57:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	41	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1563	2026-08-10 15:08:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1564	2026-08-10 15:08:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	49	0:0:0:0:0:0:0:1	{"actuacion": "306"}
1565	2026-08-10 15:15:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	47	0:0:0:0:0:0:0:1	{"actuacion": "307"}
1566	2026-08-10 15:23:00+00	3	secretaria	SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA	EXITO	solicitud	35	0:0:0:0:0:0:0:1	{"actuacion": "308"}
1567	2026-08-10 16:33:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1568	2026-08-10 16:33:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	50	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1569	2026-08-10 16:34:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	49	0:0:0:0:0:0:0:1	{"relacionadoCon": "50"}
1570	2026-08-10 16:37:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	49	0:0:0:0:0:0:0:1	\N
1571	2026-08-10 16:40:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	49	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-08-12"}
1572	2026-08-10 19:02:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1573	2026-08-10 19:02:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	51	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1574	2026-08-10 19:03:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	51	0:0:0:0:0:0:0:1	{"adjunto": "34", "formato": "PDF", "tamanoBytes": "69090"}
1575	2026-08-10 19:07:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	51	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1576	2026-08-10 20:20:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1577	2026-08-10 20:20:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	52	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1578	2026-08-10 20:21:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	52	0:0:0:0:0:0:0:1	{"adjunto": "35", "formato": "PDF", "tamanoBytes": "69572"}
1579	2026-08-10 20:25:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	52	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1580	2026-08-11 12:00:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1581	2026-08-11 12:00:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	21	0:0:0:0:0:0:0:1	\N
1582	2026-08-11 14:14:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1583	2026-08-11 14:14:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	29	0:0:0:0:0:0:0:1	\N
1584	2026-08-11 16:01:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1585	2026-08-11 16:01:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	26	0:0:0:0:0:0:0:1	\N
1586	2026-08-11 16:14:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	22	0:0:0:0:0:0:0:1	\N
1587	2026-08-11 18:10:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1588	2026-08-11 18:10:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	51	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1589	2026-08-12 12:19:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1590	2026-08-12 12:19:00+00	2	coordinacion	COBERTURA_DOCENTE_REGISTRADA	EXITO	cobertura_docente	4	0:0:0:0:0:0:0:1	{"tipo": "SUPLENCIA", "grupoId": "313"}
1591	2026-08-12 14:46:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1592	2026-08-12 14:46:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	28	0:0:0:0:0:0:0:1	\N
1593	2026-08-12 15:24:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1594	2026-08-12 15:24:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	53	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1595	2026-08-12 15:25:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	53	0:0:0:0:0:0:0:1	{"adjunto": "36", "formato": "PDF", "tamanoBytes": "68598"}
1596	2026-08-12 15:29:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	53	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1597	2026-08-12 20:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1598	2026-08-12 20:02:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	25	0:0:0:0:0:0:0:1	\N
1599	2026-08-13 12:18:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1600	2026-08-13 12:18:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	49	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1601	2026-08-13 12:22:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	34	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1602	2026-08-13 12:36:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1603	2026-08-13 12:36:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	54	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1604	2026-08-13 12:40:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	54	0:0:0:0:0:0:0:1	{"adjunto": "37", "formato": "PDF", "tamanoBytes": "70425"}
1605	2026-08-13 12:42:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	54	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1606	2026-08-13 12:46:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1607	2026-08-13 12:46:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	43	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1608	2026-08-13 13:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1609	2026-08-13 13:02:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	4	0:0:0:0:0:0:0:1	{"estado": "PROPUESTO", "anterior": "POR_CUBRIR"}
1610	2026-08-13 15:29:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1611	2026-08-13 15:29:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	40	0:0:0:0:0:0:0:1	\N
1612	2026-08-13 15:53:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1613	2026-08-13 15:53:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	35	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1614	2026-08-13 19:08:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1615	2026-08-13 19:08:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	55	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1616	2026-08-13 19:11:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	55	0:0:0:0:0:0:0:1	{"adjunto": "38", "formato": "PDF", "tamanoBytes": "69352"}
1617	2026-08-13 19:13:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	55	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1618	2026-08-13 20:06:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1619	2026-08-13 20:06:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	23	0:0:0:0:0:0:0:1	\N
1620	2026-08-14 13:45:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1621	2026-08-14 13:45:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	24	0:0:0:0:0:0:0:1	\N
1622	2026-08-14 14:18:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1623	2026-08-14 14:18:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	42	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1624	2026-08-14 15:59:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1625	2026-08-14 15:59:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	47	0:0:0:0:0:0:0:1	{"resultado": "RECHAZADA"}
1626	2026-08-14 17:16:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1627	2026-08-14 17:16:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	\N
1628	2026-08-14 18:10:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1629	2026-08-14 18:10:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	37	0:0:0:0:0:0:0:1	\N
1630	2026-08-14 18:58:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1631	2026-08-14 18:58:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	48	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1632	2026-08-17 12:58:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1633	2026-08-17 12:58:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	9	0:0:0:0:0:0:0:1	\N
1634	2026-08-17 13:00:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1635	2026-08-17 13:00:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	4	0:0:0:0:0:0:0:1	{"estado": "DESIGNADO", "anterior": "PROPUESTO"}
1636	2026-08-17 13:33:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1637	2026-08-17 13:33:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	45	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1638	2026-08-17 14:58:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1639	2026-08-17 14:58:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	52	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1640	2026-08-17 15:01:00+00	4	auxiliar	RESPUESTA_REGISTRADA	EXITO	correspondencia	51	0:0:0:0:0:0:0:1	\N
1641	2026-08-17 15:37:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1642	2026-08-17 15:37:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	56	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1643	2026-08-17 15:41:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	56	0:0:0:0:0:0:0:1	{"adjunto": "39", "formato": "PDF", "tamanoBytes": "67959"}
1644	2026-08-17 15:43:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	56	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1645	2026-08-17 15:47:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1646	2026-08-17 15:47:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	46	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1647	2026-08-17 15:50:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1648	2026-08-17 15:50:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	57	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1649	2026-08-17 15:54:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	57	0:0:0:0:0:0:0:1	{"adjunto": "40", "formato": "PDF", "tamanoBytes": "68410"}
1650	2026-08-17 15:55:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	57	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1651	2026-08-17 15:56:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1652	2026-08-17 15:56:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	14	0:0:0:0:0:0:0:1	\N
1653	2026-08-17 16:28:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1654	2026-08-17 16:28:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	16	0:0:0:0:0:0:0:1	{"detalle": "229"}
1655	2026-08-17 16:31:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	16	0:0:0:0:0:0:0:1	{"detalle": "230"}
1656	2026-08-17 16:35:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	16	0:0:0:0:0:0:0:1	{"detalle": "231"}
1657	2026-08-17 16:37:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	16	0:0:0:0:0:0:0:1	{"detalle": "232"}
1658	2026-08-17 16:38:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1659	2026-08-17 16:38:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	16	0:0:0:0:0:0:0:1	{"detalle": "233"}
1660	2026-08-17 16:42:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	16	0:0:0:0:0:0:0:1	{"detalle": "234"}
1661	2026-08-17 16:43:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	16	0:0:0:0:0:0:0:1	{"detalle": "235"}
1662	2026-08-17 16:46:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	16	0:0:0:0:0:0:0:1	{"detalle": "236"}
1663	2026-08-17 16:50:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	16	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
1664	2026-08-17 16:53:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	58	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1665	2026-08-17 16:57:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	58	0:0:0:0:0:0:0:1	{"adjunto": "41", "formato": "PDF", "tamanoBytes": "68516"}
1666	2026-08-17 17:00:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	58	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1667	2026-08-18 12:47:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1668	2026-08-18 12:47:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	38	0:0:0:0:0:0:0:1	\N
1669	2026-08-18 13:11:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1670	2026-08-18 13:11:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	53	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1671	2026-08-18 13:15:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	53	0:0:0:0:0:0:0:1	{"adjunto": "10", "formato": "PDF", "tamanoBytes": "69054"}
1672	2026-08-18 13:18:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	10	0:0:0:0:0:0:0:1	{"adjunto": "10", "correspondencia": "53"}
1673	2026-08-18 13:20:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	10	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "10", "paginas": "1", "segmentos": "15", "correspondencia": "53"}
1674	2026-08-18 13:20:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	10	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "53"}
1675	2026-08-18 16:54:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1676	2026-08-18 16:54:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	59	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1677	2026-08-18 16:56:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	59	0:0:0:0:0:0:0:1	{"adjunto": "42", "formato": "PDF", "tamanoBytes": "70810"}
1678	2026-08-18 17:00:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	59	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1679	2026-08-18 18:12:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1680	2026-08-18 18:12:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	60	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1681	2026-08-18 18:16:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	60	0:0:0:0:0:0:0:1	{"adjunto": "43", "formato": "PDF", "tamanoBytes": "68754"}
1682	2026-08-18 18:17:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	60	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1683	2026-08-18 18:50:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1684	2026-08-18 18:50:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	32	0:0:0:0:0:0:0:1	\N
1685	2026-08-19 14:27:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1686	2026-08-19 14:27:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	61	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1687	2026-08-19 14:30:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	61	0:0:0:0:0:0:0:1	{"adjunto": "44", "formato": "PDF", "tamanoBytes": "68145"}
1688	2026-08-19 14:31:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	61	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1689	2026-08-19 16:07:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1690	2026-08-19 16:07:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	44	0:0:0:0:0:0:0:1	\N
1691	2026-08-19 18:07:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1692	2026-08-19 18:07:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	62	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1693	2026-08-19 18:10:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	62	0:0:0:0:0:0:0:1	{"adjunto": "45", "formato": "PDF", "tamanoBytes": "70404"}
1694	2026-08-19 18:11:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	62	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1695	2026-08-20 12:02:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1696	2026-08-20 12:02:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	9	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
1697	2026-08-20 14:21:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1698	2026-08-20 14:21:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	63	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
1699	2026-08-20 14:22:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	63	0:0:0:0:0:0:0:1	{"adjunto": "46", "formato": "PDF", "tamanoBytes": "68079"}
1700	2026-08-20 14:25:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	63	0:0:0:0:0:0:0:1	{"requisitos": "7"}
1701	2026-08-20 16:40:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1702	2026-08-20 16:40:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	41	0:0:0:0:0:0:0:1	\N
1703	2026-08-20 20:03:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1704	2026-08-20 20:03:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	53	0:0:0:0:0:0:0:1	\N
1705	2026-08-21 20:44:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1706	2026-08-21 20:44:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	30	0:0:0:0:0:0:0:1	\N
1707	2026-08-24 12:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1708	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	50	0:0:0:0:0:0:0:1	\N
1709	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	51	0:0:0:0:0:0:0:1	\N
1710	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	52	0:0:0:0:0:0:0:1	\N
1711	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	53	0:0:0:0:0:0:0:1	\N
1712	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	54	0:0:0:0:0:0:0:1	\N
1713	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	55	0:0:0:0:0:0:0:1	\N
1714	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	56	0:0:0:0:0:0:0:1	\N
1715	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	57	0:0:0:0:0:0:0:1	\N
1716	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	58	0:0:0:0:0:0:0:1	\N
1717	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	59	0:0:0:0:0:0:0:1	\N
1718	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	60	0:0:0:0:0:0:0:1	\N
1719	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	61	0:0:0:0:0:0:0:1	\N
1720	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	62	0:0:0:0:0:0:0:1	\N
1721	2026-08-24 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	63	0:0:0:0:0:0:0:1	\N
1722	2026-08-24 15:34:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1723	2026-08-24 15:34:00+00	2	coordinacion	TRABAJO_GRADO_REGISTRADO	EXITO	trabajo_grado	15	0:0:0:0:0:0:0:1	\N
1724	2026-08-25 13:37:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1725	2026-08-25 13:37:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	59	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1726	2026-08-25 13:41:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	58	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1727	2026-08-25 13:44:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1728	2026-08-25 13:44:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	35	0:0:0:0:0:0:0:1	\N
1729	2026-08-25 17:48:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1730	2026-08-25 17:48:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	52	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1731	2026-08-25 18:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1732	2026-08-25 18:05:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	49	0:0:0:0:0:0:0:1	\N
1733	2026-08-25 18:11:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1734	2026-08-25 18:11:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	60	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1735	2026-08-25 18:49:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1736	2026-08-25 18:49:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	53	0:0:0:0:0:0:0:1	{"requisitos": "1"}
1737	2026-08-25 20:01:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1738	2026-08-25 20:01:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	54	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1739	2026-08-25 20:41:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1740	2026-08-25 20:41:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	47	0:0:0:0:0:0:0:1	\N
1741	2026-08-26 14:49:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1742	2026-08-26 14:49:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	51	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1743	2026-08-26 16:44:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1744	2026-08-26 16:44:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	59	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1745	2026-08-26 17:19:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1746	2026-08-26 17:19:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	56	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1747	2026-08-26 17:49:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1748	2026-08-26 17:49:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	50	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1749	2026-08-26 20:24:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1750	2026-08-26 20:24:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	58	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
1751	2026-08-27 18:52:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1752	2026-08-27 18:52:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	45	0:0:0:0:0:0:0:1	\N
1753	2026-08-27 20:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1754	2026-08-27 20:02:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	46	0:0:0:0:0:0:0:1	\N
1755	2026-08-28 13:33:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1756	2026-08-28 13:33:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	43	0:0:0:0:0:0:0:1	\N
1757	2026-08-28 13:39:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	34	0:0:0:0:0:0:0:1	\N
1758	2026-08-31 14:17:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1759	2026-08-31 14:17:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	9	0:0:0:0:0:0:0:1	{"estado": "ACEPTADA_POR_EMPRESA"}
1760	2026-08-31 18:41:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1761	2026-08-31 18:41:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "237"}
1762	2026-08-31 18:42:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "238"}
1763	2026-08-31 18:46:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "239"}
1764	2026-08-31 18:47:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "240"}
1765	2026-08-31 18:48:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1766	2026-08-31 18:48:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "241"}
1767	2026-08-31 18:50:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "242"}
1768	2026-08-31 18:52:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "243"}
1769	2026-08-31 18:56:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "244"}
1770	2026-08-31 18:58:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "245"}
1771	2026-08-31 18:59:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "246"}
1772	2026-08-31 19:02:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "247"}
1773	2026-08-31 19:06:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "248"}
1774	2026-08-31 19:08:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "249"}
1775	2026-08-31 19:10:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	17	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
1831	2026-09-16 15:07:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	55	0:0:0:0:0:0:0:1	\N
1776	2026-08-31 19:49:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1777	2026-08-31 19:49:00+00	2	coordinacion	TRABAJO_GRADO_ESTADO_CAMBIADO	EXITO	trabajo_grado	8	0:0:0:0:0:0:0:1	{"estado": "CONCLUIDO"}
1778	2026-09-02 15:39:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1779	2026-09-02 15:39:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	55	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1780	2026-09-02 15:43:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	54	0:0:0:0:0:0:0:1	{"relacionadoCon": "55"}
1781	2026-09-02 15:47:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	54	0:0:0:0:0:0:0:1	\N
1782	2026-09-02 15:51:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	54	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-09-04"}
1783	2026-09-02 17:19:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1784	2026-09-02 17:19:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	56	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1785	2026-09-02 19:55:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1786	2026-09-02 19:55:00+00	1	director	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	9	0:0:0:0:0:0:0:1	{"estado": "CON_VISTO_BUENO"}
1787	2026-09-03 13:30:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1788	2026-09-03 13:30:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	56	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1789	2026-09-03 14:02:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1790	2026-09-03 14:02:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	59	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1791	2026-09-03 16:31:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1792	2026-09-03 16:31:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	51	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1793	2026-09-03 16:41:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1794	2026-09-03 16:41:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	63	0:0:0:0:0:0:0:1	\N
1795	2026-09-03 16:51:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1796	2026-09-03 16:51:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	58	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1797	2026-09-04 12:16:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1798	2026-09-04 12:16:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	52	0:0:0:0:0:0:0:1	{"resultado": "OBSERVADA"}
1799	2026-09-04 12:28:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	53	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1800	2026-09-04 17:28:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1801	2026-09-04 17:28:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	62	0:0:0:0:0:0:0:1	{"resultado": "RECHAZADA"}
1802	2026-09-07 14:31:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1803	2026-09-07 14:31:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	56	0:0:0:0:0:0:0:1	\N
1804	2026-09-07 15:17:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1805	2026-09-07 15:17:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	60	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1806	2026-09-07 16:49:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1807	2026-09-07 16:49:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	\N
1808	2026-09-07 18:46:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1809	2026-09-07 18:46:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	55	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1810	2026-09-07 20:39:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1811	2026-09-07 20:39:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	54	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1812	2026-09-09 14:56:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1813	2026-09-09 14:56:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	57	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1814	2026-09-09 14:59:00+00	4	auxiliar	ADJUNTO_AGREGADO	EXITO	correspondencia	57	0:0:0:0:0:0:0:1	{"adjunto": "11", "formato": "PDF", "tamanoBytes": "68608"}
1815	2026-09-09 15:01:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1816	2026-09-09 15:01:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	11	0:0:0:0:0:0:0:1	{"adjunto": "11", "correspondencia": "57"}
1818	2026-09-09 15:03:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	11	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "57"}
1819	2026-09-09 19:18:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1820	2026-09-09 19:18:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	52	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
1821	2026-09-14 12:06:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1822	2026-09-14 12:06:00+00	2	coordinacion	TRABAJO_GRADO_ESTADO_CAMBIADO	EXITO	trabajo_grado	12	0:0:0:0:0:0:0:1	{"estado": "CANCELADO"}
1823	2026-09-15 14:22:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1824	2026-09-15 14:22:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	59	0:0:0:0:0:0:0:1	\N
1825	2026-09-15 14:24:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	60	0:0:0:0:0:0:0:1	\N
1826	2026-09-15 20:35:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1827	2026-09-15 20:35:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	62	0:0:0:0:0:0:0:1	\N
1828	2026-09-16 14:03:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1829	2026-09-16 14:03:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	10	0:0:0:0:0:0:0:1	\N
1830	2026-09-16 15:07:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1817	2026-09-09 15:03:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	11	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "11", "paginas": "1", "segmentos": "15", "correspondencia": "57"}
1832	2026-09-16 16:15:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1833	2026-09-16 16:15:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	57	0:0:0:0:0:0:0:1	\N
1834	2026-09-16 18:51:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1835	2026-09-16 18:51:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	58	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1836	2026-09-16 18:54:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1837	2026-09-16 18:54:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	56	0:0:0:0:0:0:0:1	\N
1838	2026-09-17 19:46:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1839	2026-09-17 19:46:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	54	0:0:0:0:0:0:0:1	\N
1840	2026-09-18 13:09:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1841	2026-09-18 13:09:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	58	0:0:0:0:0:0:0:1	\N
1842	2026-09-18 15:57:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1843	2026-09-18 15:57:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	58	0:0:0:0:0:0:0:1	\N
1844	2026-09-18 16:22:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1845	2026-09-18 16:22:00+00	2	coordinacion	SOLICITUD_FINALIZADA	EXITO	solicitud	52	0:0:0:0:0:0:0:1	\N
1846	2026-09-21 13:00:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1847	2026-09-21 13:00:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	59	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1848	2026-09-21 13:02:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	58	0:0:0:0:0:0:0:1	{"relacionadoCon": "59"}
1849	2026-09-21 13:04:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	58	0:0:0:0:0:0:0:1	\N
1850	2026-09-21 13:06:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	58	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-09-22"}
1851	2026-09-21 14:55:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1852	2026-09-21 14:55:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	64	0:0:0:0:0:0:0:1	\N
1853	2026-09-21 19:08:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1854	2026-09-21 19:08:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	10	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
1855	2026-09-21 20:07:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1856	2026-09-21 20:07:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	19	0:0:0:0:0:0:0:1	\N
1857	2026-09-23 19:21:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1858	2026-09-23 19:21:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	60	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1859	2026-09-28 12:15:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1860	2026-09-28 12:15:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "250"}
1861	2026-09-28 12:16:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "251"}
1862	2026-09-28 12:19:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "252"}
1863	2026-09-28 12:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1864	2026-09-28 12:23:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "253"}
1865	2026-09-28 12:26:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "254"}
1866	2026-09-28 12:27:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "255"}
1867	2026-09-28 12:29:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "256"}
1868	2026-09-28 12:32:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "257"}
1869	2026-09-28 12:35:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "258"}
1870	2026-09-28 12:39:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "259"}
1871	2026-09-28 12:42:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "260"}
1872	2026-09-28 12:44:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "261"}
1873	2026-09-28 12:48:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "262"}
1874	2026-09-28 12:51:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "263"}
1875	2026-09-28 12:55:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "264"}
1876	2026-09-28 12:56:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "265"}
1877	2026-09-28 12:59:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "266"}
1878	2026-09-28 13:00:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "267"}
1879	2026-09-28 13:04:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "268"}
1880	2026-09-28 13:06:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "269"}
1881	2026-09-28 13:09:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "270"}
1882	2026-09-28 13:13:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "271"}
1883	2026-09-28 13:17:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
1884	2026-09-28 13:18:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
1885	2026-09-28 13:19:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	18	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
1886	2026-09-28 16:52:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1887	2026-09-28 16:52:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	10	0:0:0:0:0:0:0:1	{"estado": "ACEPTADA_POR_EMPRESA"}
1888	2026-09-29 20:04:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1889	2026-09-29 20:04:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	61	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1890	2026-09-29 20:08:00+00	4	auxiliar	RELACION_REGISTRADA	EXITO	correspondencia	57	0:0:0:0:0:0:0:1	{"relacionadoCon": "61"}
1891	2026-09-29 20:09:00+00	4	auxiliar	ACTUACION_REGISTRADA	EXITO	correspondencia	57	0:0:0:0:0:0:0:1	\N
1892	2026-09-29 20:13:00+00	4	auxiliar	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	57	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-09-30"}
1893	2026-09-30 16:51:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1894	2026-09-30 16:51:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	62	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1895	2026-10-02 16:43:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1896	2026-10-02 16:43:00+00	1	director	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	10	0:0:0:0:0:0:0:1	{"estado": "CON_VISTO_BUENO"}
1897	2026-10-02 19:50:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1898	2026-10-02 19:50:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	28	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "56"}
1899	2026-10-02 19:54:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	29	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "75"}
1900	2026-10-02 19:56:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	30	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "75"}
1901	2026-10-02 19:58:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	31	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "45"}
1902	2026-10-02 20:00:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	33	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "75"}
1903	2026-10-02 20:03:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	34	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "38"}
1904	2026-10-02 20:05:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	35	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "75"}
1905	2026-10-05 12:04:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1906	2026-10-05 12:04:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	63	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1907	2026-10-05 12:05:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	60	0:0:0:0:0:0:0:1	\N
1908	2026-10-07 18:01:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1909	2026-10-07 18:01:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	64	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1910	2026-10-12 17:04:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1911	2026-10-12 17:04:00+00	3	secretaria	REITERATIVA_REGISTRADA	EXITO	correspondencia	65	0:0:0:0:0:0:0:1	{"oficioOriginal": "62"}
1912	2026-10-12 19:26:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1913	2026-10-12 19:26:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "272"}
1914	2026-10-12 19:28:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "273"}
1915	2026-10-12 19:32:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1916	2026-10-12 19:32:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "274"}
1917	2026-10-12 19:36:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "275"}
1918	2026-10-12 19:37:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "276"}
1919	2026-10-12 19:38:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "277"}
1920	2026-10-12 19:39:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "278"}
1921	2026-10-12 19:40:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "279"}
1922	2026-10-12 19:42:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
1923	2026-10-12 19:46:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
1924	2026-10-12 19:50:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	19	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
1925	2026-10-13 13:38:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1926	2026-10-13 13:38:00+00	2	coordinacion	MESA_CURSO_REGISTRADO	EXITO	mesa_curso	2	0:0:0:0:0:0:0:1	{"tipo": "MESA_EXAMINADORA", "carrera": "SIS", "periodo": "2-2026", "version": "1", "sesiones": "15", "documento": "no", "versionId": "2"}
1927	2026-10-14 18:18:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1928	2026-10-14 18:18:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	mesa_curso_version	2	0:0:0:0:0:0:0:1	{"estado": "EN_ESPERA", "anterior": "BORRADOR"}
1929	2026-10-14 19:52:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1930	2026-10-14 19:52:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	66	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1931	2026-10-14 19:54:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	66	0:0:0:0:0:0:0:1	{"adjunto": "12", "formato": "PDF", "tamanoBytes": "72744"}
1932	2026-10-14 19:58:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	12	0:0:0:0:0:0:0:1	{"adjunto": "12", "correspondencia": "66"}
1933	2026-10-14 20:01:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	12	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "12", "paginas": "1", "segmentos": "16", "correspondencia": "66"}
1934	2026-10-14 20:01:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	12	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "66"}
1935	2026-10-14 20:05:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1936	2026-10-14 20:05:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	67	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1937	2026-10-14 20:08:00+00	4	auxiliar	RELACION_REGISTRADA	EXITO	correspondencia	64	0:0:0:0:0:0:0:1	{"relacionadoCon": "67"}
1939	2026-10-14 20:11:00+00	4	auxiliar	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	64	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-10-16"}
1940	2026-10-16 16:03:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1941	2026-10-16 16:03:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	\N
1942	2026-10-19 18:02:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1943	2026-10-19 18:02:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	11	0:0:0:0:0:0:0:1	\N
1944	2026-10-21 13:25:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1945	2026-10-21 13:25:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	68	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1946	2026-10-22 19:38:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1947	2026-10-22 19:38:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	66	0:0:0:0:0:0:0:1	\N
1948	2026-10-22 20:20:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1949	2026-10-22 20:20:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	11	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
1950	2026-10-22 20:24:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1951	2026-10-22 20:24:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	mesa_curso_version	2	0:0:0:0:0:0:0:1	{"estado": "OBSERVADO", "anterior": "EN_ESPERA"}
1952	2026-10-26 15:40:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1953	2026-10-26 15:40:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	68	0:0:0:0:0:0:0:1	\N
1954	2026-10-27 20:58:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1955	2026-10-27 20:58:00+00	2	coordinacion	MESA_CURSO_VERSION_REGISTRADA	EXITO	mesa_curso	2	0:0:0:0:0:0:0:1	{"tipo": "MESA_EXAMINADORA", "version": "2", "sesiones": "15", "versionId": "3", "documentoNuevo": "no"}
1956	2026-10-28 15:39:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1957	2026-10-28 15:39:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	69	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
1958	2026-10-28 18:19:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1959	2026-10-28 18:19:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	65	0:0:0:0:0:0:0:1	\N
1960	2026-10-28 18:29:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1961	2026-10-28 18:29:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	mesa_curso_version	3	0:0:0:0:0:0:0:1	{"estado": "EN_ESPERA", "anterior": "BORRADOR"}
1962	2026-10-30 16:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1963	2026-10-30 16:05:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	\N
1964	2026-11-02 15:35:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1965	2026-11-02 15:35:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	11	0:0:0:0:0:0:0:1	{"estado": "ACEPTADA_POR_EMPRESA"}
1966	2026-11-02 20:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1967	2026-11-02 20:23:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "280"}
1968	2026-11-02 20:26:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "281"}
1969	2026-11-02 20:28:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1970	2026-11-02 20:28:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "282"}
1971	2026-11-02 20:30:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "283"}
1972	2026-11-02 20:32:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "284"}
1973	2026-11-02 20:33:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "285"}
1974	2026-11-02 20:35:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "286"}
1975	2026-11-02 20:38:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "287"}
1976	2026-11-02 20:39:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "288"}
1977	2026-11-02 20:41:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "289"}
1978	2026-11-02 20:44:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "290"}
1979	2026-11-02 20:48:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "291"}
1980	2026-11-02 20:49:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "292"}
1981	2026-11-02 20:51:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "293"}
1982	2026-11-02 20:55:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "294"}
1983	2026-11-02 20:59:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
1984	2026-11-02 21:02:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
1985	2026-11-02 21:06:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	20	0:0:0:0:0:0:0:1	{"detalle": "CERTIFICADO"}
1986	2026-11-03 13:27:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1987	2026-11-03 13:27:00+00	3	secretaria	RESPUESTA_REGISTRADA	EXITO	correspondencia	66	0:0:0:0:0:0:0:1	\N
1988	2026-11-03 13:45:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
1989	2026-11-03 13:45:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	mesa_curso_version	3	0:0:0:0:0:0:0:1	{"estado": "ACEPTADO", "anterior": "EN_ESPERA"}
1990	2026-11-04 17:30:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
1991	2026-11-04 17:30:00+00	1	director	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	11	0:0:0:0:0:0:0:1	{"estado": "CON_VISTO_BUENO"}
1992	2026-11-04 19:18:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1993	2026-11-04 19:18:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	70	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
1994	2026-11-04 19:21:00+00	4	auxiliar	ADJUNTO_AGREGADO	EXITO	correspondencia	70	0:0:0:0:0:0:0:1	{"adjunto": "13", "formato": "PDF", "tamanoBytes": "72377"}
1995	2026-11-04 19:24:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
1996	2026-11-04 19:24:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	13	0:0:0:0:0:0:0:1	{"adjunto": "13", "correspondencia": "70"}
1998	2026-11-04 19:26:00+00	3	secretaria	OCR_TEXTO_VALIDADO	EXITO	ocr_procesamiento	13	0:0:0:0:0:0:0:1	{"version": "1", "correspondencia": "70"}
1999	2026-11-04 19:44:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	66	0:0:0:0:0:0:0:1	\N
2000	2026-11-05 12:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2001	2026-11-05 12:05:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	8	0:0:0:0:0:0:0:1	{"tipoTramite": "EXENCION_CUP_PSA"}
2002	2026-11-05 17:10:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2003	2026-11-05 17:10:00+00	2	coordinacion	MESA_CURSO_OFICIO_REGISTRADO	EXITO	mesa_curso_version	3	0:0:0:0:0:0:0:1	{"fecha": "2026-11-05"}
2004	2026-11-06 16:31:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2005	2026-11-06 16:31:00+00	1	director	CONVOCATORIA_DOCENTE_REGISTRADA	EXITO	convocatoria_docente	3	0:0:0:0:0:0:0:1	{"fechaCierre": "2026-11-27", "fechaInicio": "2026-11-09"}
2006	2026-11-09 12:00:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2007	2026-11-09 12:00:00+00	1	director	CONVOCATORIA_ESTADO_CAMBIADO	EXITO	convocatoria_docente	3	0:0:0:0:0:0:0:1	{"estado": "ABIERTA", "anterior": "BORRADOR"}
2008	2026-11-09 15:49:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2009	2026-11-09 15:49:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	70	0:0:0:0:0:0:0:1	\N
2010	2026-11-09 16:48:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2011	2026-11-09 16:48:00+00	2	coordinacion	TRABAJO_GRADO_ESTADO_CAMBIADO	EXITO	trabajo_grado	13	0:0:0:0:0:0:0:1	{"estado": "CONCLUIDO"}
2012	2026-11-09 20:34:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2013	2026-11-09 20:34:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	64	0:0:0:0:0:0:0:1	{"tipoTramite": "EXENCION_CUP_PSA"}
2014	2026-11-09 20:38:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	64	0:0:0:0:0:0:0:1	{"requisitos": "6"}
2015	2026-11-10 12:28:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2016	2026-11-10 12:28:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	65	0:0:0:0:0:0:0:1	{"tipoTramite": "EXENCION_CUP_PSA"}
2017	2026-11-10 12:30:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	65	0:0:0:0:0:0:0:1	{"adjunto": "47", "formato": "PDF", "tamanoBytes": "67105"}
2018	2026-11-10 12:32:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	65	0:0:0:0:0:0:0:1	{"requisitos": "6"}
2019	2026-11-10 14:36:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2020	2026-11-10 14:36:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	19	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "3"}
2021	2026-11-10 14:36:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	19	0:0:0:0:0:0:0:1	{"sha256": "6bcd454ef58f174a2a17e06ce7abb9f091b10b866d7607a24179482448a0ace6", "tamanoBytes": "57786", "curriculumId": "19"}
2022	2026-11-10 20:29:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2023	2026-11-10 20:29:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	71	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
2024	2026-11-12 13:58:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2025	2026-11-12 13:58:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	67	0:0:0:0:0:0:0:1	\N
2026	2026-11-12 15:16:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2027	2026-11-12 15:16:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	66	0:0:0:0:0:0:0:1	{"tipoTramite": "EXENCION_CUP_PSA"}
2028	2026-11-12 15:18:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	66	0:0:0:0:0:0:0:1	{"requisitos": "6"}
2029	2026-11-13 13:00:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2030	2026-11-13 13:00:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	72	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
2031	2026-11-13 14:46:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2032	2026-11-13 14:46:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	\N
2033	2026-11-16 12:11:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2034	2026-11-16 12:11:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "295"}
2035	2026-11-16 12:15:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "296"}
2036	2026-11-16 12:19:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "297"}
2037	2026-11-16 12:20:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2038	2026-11-16 12:20:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "298"}
2039	2026-11-16 12:22:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "299"}
2040	2026-11-16 12:25:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "300"}
2041	2026-11-16 12:27:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "301"}
2042	2026-11-16 12:28:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "302"}
2043	2026-11-16 12:32:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "303"}
2044	2026-11-16 12:35:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "304"}
1997	2026-11-04 19:26:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	13	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "13", "paginas": "1", "segmentos": "16", "correspondencia": "70"}
2076	2026-11-17 18:27:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	14	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "14", "paginas": "1", "segmentos": "15", "correspondencia": "73"}
2135	2026-11-27 16:40:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	15	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "15", "paginas": "1", "segmentos": "16", "correspondencia": "78"}
2193	2026-12-01 15:30:00+00	\N	\N	OCR_COMPLETADO	EXITO	ocr_procesamiento	16	\N	{"origen": "PROCESO_AUTOMATICO_OCR", "adjunto": "16", "paginas": "1", "segmentos": "15", "correspondencia": "79"}
2045	2026-11-16 12:39:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "305"}
2046	2026-11-16 12:42:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "306"}
2047	2026-11-16 12:43:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "307"}
2048	2026-11-16 12:46:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "308"}
2049	2026-11-16 12:48:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	21	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
2050	2026-11-16 13:16:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2051	2026-11-16 13:16:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	20	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "3"}
2052	2026-11-16 13:16:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	20	0:0:0:0:0:0:0:1	{"sha256": "b06537a2c9ded686da687a1f37e81283fcc7fb0a5ffbc5f933d8b981ab6c7b6c", "tamanoBytes": "56872", "curriculumId": "20"}
2053	2026-11-16 14:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2054	2026-11-16 14:23:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	21	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "3"}
2055	2026-11-16 14:23:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	21	0:0:0:0:0:0:0:1	{"sha256": "5a480844958f6e48077546587cff7388c69b89be55c3eb251b89e696a44e492d", "tamanoBytes": "58437", "curriculumId": "21"}
2056	2026-11-16 15:39:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2057	2026-11-16 15:39:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	22	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "3"}
2058	2026-11-16 15:39:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	22	0:0:0:0:0:0:0:1	{"sha256": "f4cc2a57fa40020adc71cb548d13ae90d34eead3a02d8a9390deeb1adcd8a2c0", "tamanoBytes": "57895", "curriculumId": "22"}
2059	2026-11-16 18:49:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2060	2026-11-16 18:49:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	67	0:0:0:0:0:0:0:1	{"tipoTramite": "EXENCION_CUP_PSA"}
2061	2026-11-16 18:52:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	67	0:0:0:0:0:0:0:1	{"adjunto": "48", "formato": "PDF", "tamanoBytes": "67205"}
2062	2026-11-16 18:53:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	67	0:0:0:0:0:0:0:1	{"requisitos": "6"}
2063	2026-11-16 19:56:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2064	2026-11-16 19:56:00+00	1	director	MALLA_VERSION_REGISTRADA	EXITO	malla_version	2	0:0:0:0:0:0:0:1	{"numero": "2", "carrera": "SIS", "materias": "56", "relaciones": "65", "documentoFormato": "PDF", "documentoTamanoBytes": "75230"}
2065	2026-11-16 19:59:00+00	1	director	MALLA_VIGENCIA_REGISTRADA	EXITO	malla_version	2	0:0:0:0:0:0:0:1	{"plan": "187-4", "vigente": "true"}
2066	2026-11-16 20:02:00+00	1	director	MALLA_EQUIVALENCIA_REGISTRADA	EXITO	malla_equivalencia	1	0:0:0:0:0:0:0:1	{"planOrigen": "187-3", "planDestino": "187-4"}
2067	2026-11-16 20:03:00+00	1	director	MALLA_EQUIVALENCIA_REGISTRADA	EXITO	malla_equivalencia	2	0:0:0:0:0:0:0:1	{"planOrigen": "187-3", "planDestino": "187-4"}
2068	2026-11-16 20:04:00+00	1	director	MALLA_EQUIVALENCIA_REGISTRADA	EXITO	malla_equivalencia	3	0:0:0:0:0:0:0:1	{"planOrigen": "187-3", "planDestino": "187-4"}
2069	2026-11-16 20:08:00+00	1	director	MALLA_EQUIVALENCIA_REGISTRADA	EXITO	malla_equivalencia	4	0:0:0:0:0:0:0:1	{"planOrigen": "187-3", "planDestino": "187-4"}
2070	2026-11-16 20:11:00+00	1	director	MALLA_EQUIVALENCIA_REGISTRADA	EXITO	malla_equivalencia	5	0:0:0:0:0:0:0:1	{"planOrigen": "187-3", "planDestino": "187-4"}
2071	2026-11-16 20:14:00+00	1	director	MALLA_EQUIVALENCIA_REGISTRADA	EXITO	malla_equivalencia	6	0:0:0:0:0:0:0:1	{"planOrigen": "187-3", "planDestino": "187-4"}
2072	2026-11-17 18:18:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2073	2026-11-17 18:18:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	73	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
2074	2026-11-17 18:22:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	73	0:0:0:0:0:0:0:1	{"adjunto": "14", "formato": "PDF", "tamanoBytes": "67969"}
2075	2026-11-17 18:25:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	14	0:0:0:0:0:0:0:1	{"adjunto": "14", "correspondencia": "73"}
2077	2026-11-18 12:01:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2078	2026-11-18 12:01:00+00	2	coordinacion	MESA_CURSO_REGISTRADO	EXITO	mesa_curso	3	0:0:0:0:0:0:0:1	{"tipo": "CURSO_VERANO", "carrera": "SIS", "periodo": "VERANO 2027", "version": "1", "sesiones": "5", "documento": "no", "versionId": "4"}
2079	2026-11-18 15:15:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2080	2026-11-18 15:15:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	12	0:0:0:0:0:0:0:1	\N
2081	2026-11-18 19:43:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2082	2026-11-18 19:43:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	73	0:0:0:0:0:0:0:1	\N
2083	2026-11-19 14:53:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2084	2026-11-19 14:53:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	74	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
2085	2026-11-19 14:55:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	71	0:0:0:0:0:0:0:1	{"relacionadoCon": "74"}
2086	2026-11-19 14:56:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	71	0:0:0:0:0:0:0:1	\N
2087	2026-11-19 15:00:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	71	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-11-20"}
2088	2026-11-19 18:47:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2089	2026-11-19 18:47:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	mesa_curso_version	4	0:0:0:0:0:0:0:1	{"estado": "EN_ESPERA", "anterior": "BORRADOR"}
2090	2026-11-20 15:59:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2091	2026-11-20 15:59:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	\N
2092	2026-11-20 20:23:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2093	2026-11-20 20:23:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	75	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
2094	2026-11-23 13:27:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2095	2026-11-23 13:27:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	23	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "3"}
2096	2026-11-23 13:27:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	23	0:0:0:0:0:0:0:1	{"sha256": "b896de201331854348b03dc8b056f261d459ff868844339ef7b65e7a8c6d94b3", "tamanoBytes": "59704", "curriculumId": "23"}
2097	2026-11-23 14:12:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2098	2026-11-23 14:12:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	7	0:0:0:0:0:0:0:1	\N
2099	2026-11-23 14:46:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2100	2026-11-23 14:46:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	8	0:0:0:0:0:0:0:1	\N
2101	2026-11-23 15:14:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2102	2026-11-23 15:14:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	24	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "3"}
2103	2026-11-23 15:14:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	24	0:0:0:0:0:0:0:1	{"sha256": "c8e9f08079f28381b4fe4768d827650695aacfe00429664d1eeb3c726c62136c", "tamanoBytes": "57948", "curriculumId": "24"}
2104	2026-11-23 15:18:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	68	0:0:0:0:0:0:0:1	{"tipoTramite": "EXENCION_CUP_PSA"}
2105	2026-11-23 15:22:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	68	0:0:0:0:0:0:0:1	{"adjunto": "49", "formato": "PDF", "tamanoBytes": "67578"}
2106	2026-11-23 15:24:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	68	0:0:0:0:0:0:0:1	{"requisitos": "6"}
2107	2026-11-23 16:43:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2108	2026-11-23 16:43:00+00	3	secretaria	TITULADO_REGISTRADO	EXITO	titulado	68	0:0:0:0:0:0:0:1	\N
2109	2026-11-23 17:48:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2110	2026-11-23 17:48:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	12	0:0:0:0:0:0:0:1	{"estado": "CARTA_ENVIADA"}
2111	2026-11-23 19:28:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2112	2026-11-23 19:28:00+00	4	auxiliar	REITERATIVA_REGISTRADA	EXITO	correspondencia	76	0:0:0:0:0:0:0:1	{"oficioOriginal": "70"}
2113	2026-11-24 12:46:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2114	2026-11-24 12:46:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	75	0:0:0:0:0:0:0:1	\N
2115	2026-11-24 13:12:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2116	2026-11-24 13:12:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	9	0:0:0:0:0:0:0:1	\N
2117	2026-11-24 14:09:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2118	2026-11-24 14:09:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	77	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
2119	2026-11-24 15:17:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2120	2026-11-24 15:17:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	10	0:0:0:0:0:0:0:1	\N
2121	2026-11-25 17:41:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2122	2026-11-25 17:41:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	11	0:0:0:0:0:0:0:1	\N
2123	2026-11-26 13:06:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2124	2026-11-26 13:06:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	12	0:0:0:0:0:0:0:1	\N
2125	2026-11-26 14:25:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2126	2026-11-26 14:25:00+00	2	coordinacion	OFERTA_REGISTRADA	EXITO	oferta_version	4	0:0:0:0:0:0:0:1	{"grupos": "123", "numero": "1", "carrera": "SIS", "periodo": "1-2027", "sesiones": "328"}
2127	2026-11-26 14:29:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	oferta_version	4	0:0:0:0:0:0:0:1	{"estado": "EN_ESPERA", "anterior": "BORRADOR"}
2128	2026-11-27 12:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2129	2026-11-27 12:05:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	9	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2130	2026-11-27 12:09:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	10	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA_INTERNO"}
2131	2026-11-27 16:33:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2132	2026-11-27 16:33:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	78	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
2133	2026-11-27 16:35:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	78	0:0:0:0:0:0:0:1	{"adjunto": "15", "formato": "PDF", "tamanoBytes": "72743"}
2134	2026-11-27 16:39:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	15	0:0:0:0:0:0:0:1	{"adjunto": "15", "correspondencia": "78"}
2136	2026-11-27 19:02:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2137	2026-11-27 19:02:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	13	0:0:0:0:0:0:0:1	\N
2138	2026-11-27 19:06:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	77	0:0:0:0:0:0:0:1	\N
2139	2026-11-30 12:02:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2140	2026-11-30 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	64	0:0:0:0:0:0:0:1	\N
2141	2026-11-30 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	65	0:0:0:0:0:0:0:1	\N
2142	2026-11-30 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	66	0:0:0:0:0:0:0:1	\N
2143	2026-11-30 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	67	0:0:0:0:0:0:0:1	\N
2144	2026-11-30 12:02:00+00	2	coordinacion	SOLICITUD_EN_REVISION	EXITO	solicitud	68	0:0:0:0:0:0:0:1	\N
2145	2026-11-30 12:13:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2146	2026-11-30 12:13:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "309"}
2147	2026-11-30 12:17:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "310"}
2148	2026-11-30 12:21:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "311"}
2149	2026-11-30 12:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2150	2026-11-30 12:23:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "312"}
2151	2026-11-30 12:25:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "313"}
2152	2026-11-30 12:29:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "314"}
2153	2026-11-30 12:33:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "315"}
2154	2026-11-30 12:35:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "316"}
2155	2026-11-30 12:38:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "317"}
2156	2026-11-30 12:39:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "318"}
2157	2026-11-30 12:40:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "319"}
2158	2026-11-30 12:42:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "320"}
2159	2026-11-30 12:45:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "321"}
2160	2026-11-30 12:49:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "322"}
2161	2026-11-30 12:51:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "323"}
2162	2026-11-30 12:55:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "324"}
2163	2026-11-30 12:59:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "325"}
2164	2026-11-30 13:00:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "326"}
2165	2026-11-30 13:03:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "327"}
2166	2026-11-30 13:04:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "328"}
2167	2026-11-30 13:07:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "329"}
2168	2026-11-30 13:08:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "330"}
2169	2026-11-30 13:09:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	22	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
2170	2026-11-30 14:32:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2171	2026-11-30 14:32:00+00	3	secretaria	CARTA_MESA_REGISTRADA	EXITO	mesa_extraordinaria_carta	14	0:0:0:0:0:0:0:1	\N
2172	2026-11-30 15:44:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2173	2026-11-30 15:44:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	25	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "FUERA_DE_PLAZO", "convocatoriaId": "3"}
2174	2026-11-30 15:44:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	25	0:0:0:0:0:0:0:1	{"sha256": "eac35aeb81d243c33c12379a8984d766dd3441458c0d4281832c466258ce43ab", "tamanoBytes": "58781", "curriculumId": "25"}
2175	2026-11-30 16:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2176	2026-11-30 16:05:00+00	2	coordinacion	EVENTO_REGISTRADO	EXITO	evento	24	0:0:0:0:0:0:0:1	\N
2177	2026-11-30 19:07:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2178	2026-11-30 19:07:00+00	2	coordinacion	COBERTURA_DOCENTE_REGISTRADA	EXITO	cobertura_docente	5	0:0:0:0:0:0:0:1	{"tipo": "SUPLENCIA", "grupoId": "332"}
2179	2026-11-30 20:07:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2180	2026-11-30 20:07:00+00	1	director	CONVOCATORIA_DOCENTE_REGISTRADA	EXITO	convocatoria_docente	4	0:0:0:0:0:0:0:1	{"fechaCierre": "2026-12-18", "fechaInicio": "2026-12-01"}
2181	2026-11-30 20:31:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2182	2026-11-30 20:31:00+00	3	secretaria	PASANTIA_ESTADO_CAMBIADO	EXITO	pasantia	12	0:0:0:0:0:0:0:1	{"estado": "RECHAZADA_POR_EMPRESA"}
2183	2026-11-30 21:30:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2184	2026-11-30 21:30:00+00	1	director	CONVOCATORIA_ESTADO_CAMBIADO	EXITO	convocatoria_docente	3	0:0:0:0:0:0:0:1	{"estado": "CERRADA", "anterior": "ABIERTA"}
2185	2026-12-01 12:00:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2186	2026-12-01 12:00:00+00	1	director	CONVOCATORIA_ESTADO_CAMBIADO	EXITO	convocatoria_docente	4	0:0:0:0:0:0:0:1	{"estado": "ABIERTA", "anterior": "BORRADOR"}
2187	2026-12-01 14:53:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2188	2026-12-01 14:53:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	69	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2189	2026-12-01 15:23:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2190	2026-12-01 15:23:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	79	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
2191	2026-12-01 15:24:00+00	3	secretaria	ADJUNTO_AGREGADO	EXITO	correspondencia	79	0:0:0:0:0:0:0:1	{"adjunto": "16", "formato": "PDF", "tamanoBytes": "69122"}
2192	2026-12-01 15:27:00+00	3	secretaria	OCR_SOLICITADO	EXITO	ocr_procesamiento	16	0:0:0:0:0:0:0:1	{"adjunto": "16", "correspondencia": "79"}
2194	2026-12-01 17:38:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2195	2026-12-01 17:38:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	70	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2196	2026-12-01 17:41:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	70	0:0:0:0:0:0:0:1	{"adjunto": "50", "formato": "PDF", "tamanoBytes": "67069"}
2197	2026-12-01 17:42:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	70	0:0:0:0:0:0:0:1	{"requisitos": "7"}
2198	2026-12-01 19:06:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2199	2026-12-01 19:06:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	64	0:0:0:0:0:0:0:1	{"requisitos": "1"}
2200	2026-12-01 20:41:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2201	2026-12-01 20:41:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	19	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
2202	2026-12-01 20:44:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	20	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
2203	2026-12-01 20:46:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	21	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
2204	2026-12-01 20:49:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	22	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
2205	2026-12-01 20:50:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	23	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
2206	2026-12-01 20:53:00+00	1	director	POSTULACION_ESTADO_CAMBIADO	EXITO	postulacion_docente	24	0:0:0:0:0:0:0:1	{"estado": "EN_EVALUACION", "anterior": "RECIBIDA"}
2207	2026-12-02 12:19:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2208	2026-12-02 12:19:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	71	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA_INTERNO"}
2209	2026-12-02 12:22:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	71	0:0:0:0:0:0:0:1	{"adjunto": "51", "formato": "PDF", "tamanoBytes": "66829"}
2210	2026-12-02 12:23:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	71	0:0:0:0:0:0:0:1	{"requisitos": "5"}
2211	2026-12-02 13:38:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2212	2026-12-02 13:38:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	28	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "75"}
2213	2026-12-02 13:39:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	29	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
2214	2026-12-02 13:40:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	30	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
2215	2026-12-02 13:43:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	31	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "60"}
2216	2026-12-02 13:45:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	33	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
2217	2026-12-02 13:49:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	34	0:0:0:0:0:0:0:1	{"estado": "EN_CURSO", "porcentaje": "50"}
2218	2026-12-02 13:53:00+00	1	director	POA_AVANCE_REGISTRADO	EXITO	poa_actividad	35	0:0:0:0:0:0:0:1	{"estado": "CUMPLIDA", "porcentaje": "100"}
2219	2026-12-02 14:48:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2220	2026-12-02 14:48:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	72	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2221	2026-12-02 14:49:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	72	0:0:0:0:0:0:0:1	{"adjunto": "52", "formato": "PDF", "tamanoBytes": "67330"}
2222	2026-12-02 14:51:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	72	0:0:0:0:0:0:0:1	{"requisitos": "7"}
2223	2026-12-02 14:59:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2224	2026-12-02 14:59:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	65	0:0:0:0:0:0:0:1	{"actuacion": "451"}
2225	2026-12-02 16:58:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2226	2026-12-02 16:58:00+00	2	coordinacion	COBERTURA_DOCENTE_ESTADO_CAMBIADO	EXITO	cobertura_docente	5	0:0:0:0:0:0:0:1	{"estado": "PROPUESTO", "anterior": "POR_CUBRIR"}
2227	2026-12-02 17:02:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	68	0:0:0:0:0:0:0:1	{"actuacion": "452"}
2228	2026-12-02 17:08:00+00	2	coordinacion	SOLICITUD_ACTUACION_REGISTRADA	EXITO	solicitud	66	0:0:0:0:0:0:0:1	{"tipo": "OBSERVACION"}
2229	2026-12-02 17:35:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2230	2026-12-02 17:35:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	80	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
2231	2026-12-02 17:36:00+00	3	secretaria	RELACION_REGISTRADA	EXITO	correspondencia	77	0:0:0:0:0:0:0:1	{"relacionadoCon": "80"}
2232	2026-12-02 17:38:00+00	3	secretaria	ACTUACION_REGISTRADA	EXITO	correspondencia	77	0:0:0:0:0:0:0:1	\N
2233	2026-12-02 17:41:00+00	3	secretaria	SEGUIMIENTO_ACTUALIZADO	EXITO	correspondencia	77	0:0:0:0:0:0:0:1	{"nueva": "null", "anterior": "2026-12-02"}
2234	2026-12-02 18:08:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2235	2026-12-02 18:08:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	78	0:0:0:0:0:0:0:1	\N
2236	2026-12-02 18:23:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2237	2026-12-02 18:23:00+00	1	director	MALLA_BORRADOR_CREADO	EXITO	malla_borrador	1	0:0:0:0:0:0:0:1	\N
2238	2026-12-02 20:19:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2239	2026-12-02 20:19:00+00	2	coordinacion	SOLICITUD_DERIVACION_REGISTRADA	EXITO	solicitud	67	0:0:0:0:0:0:0:1	{"actuacion": "454"}
2240	2026-12-03 13:10:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2241	2026-12-03 13:10:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	73	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2242	2026-12-03 13:11:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	73	0:0:0:0:0:0:0:1	{"adjunto": "53", "formato": "PDF", "tamanoBytes": "66553"}
2243	2026-12-03 14:08:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2244	2026-12-03 14:08:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	81	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
2245	2026-12-03 20:22:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2246	2026-12-03 20:22:00+00	2	coordinacion	MESA_CURSO_REGISTRADO	EXITO	mesa_curso	4	0:0:0:0:0:0:0:1	{"tipo": "MESA_EXTRAORDINARIA", "carrera": "SIS", "periodo": "2-2026", "version": "1", "sesiones": "4", "documento": "sí", "versionId": "5"}
2247	2026-12-03 20:24:00+00	2	coordinacion	PLAN_ESTADO_CAMBIADO	EXITO	mesa_curso_version	5	0:0:0:0:0:0:0:1	{"estado": "EN_ESPERA", "anterior": "BORRADOR"}
2248	2026-12-04 13:56:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2249	2026-12-04 13:56:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	13	0:0:0:0:0:0:0:1	\N
2250	2026-12-04 14:11:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	26	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "4"}
2251	2026-12-04 14:11:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	26	0:0:0:0:0:0:0:1	{"sha256": "f2b36c0cb503044331c589d3d857139c5517ffcbdad0f688a35e0018f5e55b54", "tamanoBytes": "57371", "curriculumId": "26"}
2252	2026-12-04 14:17:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2253	2026-12-04 14:17:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	81	0:0:0:0:0:0:0:1	\N
2254	2026-12-04 17:36:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2255	2026-12-04 17:36:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	74	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2256	2026-12-07 12:24:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2257	2026-12-07 12:24:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	75	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA_INTERNO"}
2258	2026-12-07 12:27:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	75	0:0:0:0:0:0:0:1	{"adjunto": "54", "formato": "PDF", "tamanoBytes": "65986"}
2259	2026-12-07 12:28:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	75	0:0:0:0:0:0:0:1	{"requisitos": "5"}
2260	2026-12-07 12:34:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2261	2026-12-07 12:34:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	76	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2262	2026-12-07 12:35:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	76	0:0:0:0:0:0:0:1	{"requisitos": "7"}
2263	2026-12-07 13:14:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2264	2026-12-07 13:14:00+00	3	secretaria	PASANTIA_REGISTRADA	EXITO	pasantia	14	0:0:0:0:0:0:0:1	\N
2265	2026-12-07 13:38:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2266	2026-12-07 13:38:00+00	2	coordinacion	TRABAJO_GRADO_ESTADO_CAMBIADO	EXITO	trabajo_grado	14	0:0:0:0:0:0:0:1	{"estado": "CONCLUIDO"}
2267	2026-12-07 14:01:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2268	2026-12-07 14:01:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	77	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2269	2026-12-07 14:03:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	77	0:0:0:0:0:0:0:1	{"adjunto": "55", "formato": "PDF", "tamanoBytes": "67488"}
2270	2026-12-07 14:04:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	77	0:0:0:0:0:0:0:1	{"requisitos": "7"}
2271	2026-12-07 14:31:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2272	2026-12-07 14:31:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "331"}
2273	2026-12-07 14:33:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "332"}
2274	2026-12-07 14:36:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2275	2026-12-07 14:36:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "333"}
2276	2026-12-07 14:38:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "334"}
2277	2026-12-07 14:41:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "335"}
2278	2026-12-07 14:42:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "336"}
2279	2026-12-07 14:43:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "337"}
2280	2026-12-07 14:44:00+00	3	secretaria	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "338"}
2281	2026-12-07 14:47:00+00	4	auxiliar	EVENTO_PARTICIPANTE_REGISTRADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "339"}
2282	2026-12-07 14:51:00+00	3	secretaria	EVENTO_DOCUMENTO_AGREGADO	EXITO	evento	23	0:0:0:0:0:0:0:1	{"detalle": "LISTA_ASISTENCIA"}
2283	2026-12-07 14:55:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2284	2026-12-07 14:55:00+00	2	coordinacion	ACTUACION_REGISTRADA	EXITO	correspondencia	79	0:0:0:0:0:0:0:1	\N
2285	2026-12-07 15:47:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2286	2026-12-07 15:47:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	78	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2287	2026-12-07 15:48:00+00	3	secretaria	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	78	0:0:0:0:0:0:0:1	{"requisitos": "7"}
2288	2026-12-07 15:56:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	82	0:0:0:0:0:0:0:1	{"tipo": "EMITIDA"}
2289	2026-12-07 16:14:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2290	2026-12-07 16:14:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	27	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "4"}
2291	2026-12-07 16:14:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	27	0:0:0:0:0:0:0:1	{"sha256": "63be1645f4fdbe173222d194fedc00160de7df90eb0a59dff3c5e2d66302b88a", "tamanoBytes": "57712", "curriculumId": "27"}
2292	2026-12-07 17:57:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2293	2026-12-07 17:57:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	28	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "4"}
2294	2026-12-07 17:57:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	28	0:0:0:0:0:0:0:1	{"sha256": "79ebd6e841b41daa8f9dc2bf4e3ec0f3aa17adcff74c264015d5a70111d32922", "tamanoBytes": "55892", "curriculumId": "28"}
2295	2026-12-07 18:22:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2296	2026-12-07 18:22:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	29	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "4"}
2297	2026-12-07 18:22:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	29	0:0:0:0:0:0:0:1	{"sha256": "a77755f56cd08613b1802c697f577ebfb6742c1843d57d392e0e4e6836428044", "tamanoBytes": "58655", "curriculumId": "29"}
2298	2026-12-07 18:26:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2299	2026-12-07 18:26:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	79	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2300	2026-12-07 18:27:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	79	0:0:0:0:0:0:0:1	{"adjunto": "56", "formato": "PDF", "tamanoBytes": "66719"}
2301	2026-12-07 18:31:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	79	0:0:0:0:0:0:0:1	{"requisitos": "7"}
2302	2026-12-07 18:41:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	80	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA_INTERNO"}
2303	2026-12-07 18:44:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	80	0:0:0:0:0:0:0:1	{"requisitos": "5"}
2304	2026-12-08 13:04:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2305	2026-12-08 13:04:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	81	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA_INTERNO"}
2306	2026-12-08 14:42:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2307	2026-12-08 14:42:00+00	1	director	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	30	0:0:0:0:0:0:0:1	{"canal": "DIRECCION", "estado": "RECIBIDA", "convocatoriaId": "4"}
2308	2026-12-08 14:42:00+00	1	director	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	30	0:0:0:0:0:0:0:1	{"sha256": "a35b496dab5fb36fa7187195af3db5fe25497901d8b9ad830153bc624e272f05", "tamanoBytes": "56765", "curriculumId": "30"}
2309	2026-12-08 20:25:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2310	2026-12-08 20:25:00+00	2	coordinacion	COBERTURA_DOCENTE_REGISTRADA	EXITO	cobertura_docente	6	0:0:0:0:0:0:0:1	{"tipo": "SUPLENCIA", "grupoId": "343"}
2311	2026-12-09 13:14:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2312	2026-12-09 13:14:00+00	3	secretaria	POSTULACION_DOCENTE_REGISTRADA	EXITO	postulacion_docente	31	0:0:0:0:0:0:0:1	{"canal": "RECEPCION_FISICA", "estado": "RECIBIDA", "convocatoriaId": "4"}
2313	2026-12-09 13:14:00+00	3	secretaria	POSTULACION_CV_AGREGADO	EXITO	postulacion_docente	31	0:0:0:0:0:0:0:1	{"sha256": "564076c8882b63e9240307366c05feee76bb648dd31f8b72e9b425ac7fb87ca5", "tamanoBytes": "59262", "curriculumId": "31"}
2314	2026-12-09 15:45:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2315	2026-12-09 15:45:00+00	3	secretaria	SOLICITUD_REGISTRADA	EXITO	solicitud	82	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA_INTERNO"}
2316	2026-12-09 15:47:00+00	3	secretaria	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	82	0:0:0:0:0:0:0:1	{"adjunto": "57", "formato": "PDF", "tamanoBytes": "65714"}
2317	2026-12-09 16:52:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2318	2026-12-09 16:52:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	83	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
2319	2026-12-10 12:05:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2320	2026-12-10 12:05:00+00	2	coordinacion	TEMPORADA_CREADA	EXITO	temporada_tramite	11	0:0:0:0:0:0:0:1	{"tipoTramite": "CASO_ESPECIAL_ACADEMICO"}
2321	2026-12-10 12:19:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2322	2026-12-10 12:19:00+00	3	secretaria	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	84	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
2323	2026-12-10 13:59:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2324	2026-12-10 13:59:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	67	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
2325	2026-12-10 16:01:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2326	2026-12-10 16:01:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	83	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2327	2026-12-10 16:02:00+00	4	auxiliar	SOLICITUD_REQUISITOS_VERIFICADOS	EXITO	solicitud	83	0:0:0:0:0:0:0:1	{"requisitos": "7"}
2328	2026-12-10 19:38:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2329	2026-12-10 19:38:00+00	4	auxiliar	SOLICITUD_REGISTRADA	EXITO	solicitud	84	0:0:0:0:0:0:0:1	{"tipoTramite": "CAMBIO_CARRERA"}
2330	2026-12-10 19:39:00+00	4	auxiliar	SOLICITUD_ADJUNTO_AGREGADO	EXITO	solicitud	84	0:0:0:0:0:0:0:1	{"adjunto": "58", "formato": "PDF", "tamanoBytes": "67412"}
2331	2026-12-11 16:35:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2332	2026-12-11 16:35:00+00	1	director	SOLICITUD_DETERMINACION_REGISTRADA	EXITO	solicitud	64	0:0:0:0:0:0:0:1	{"resultado": "APROBADA"}
2333	2026-12-11 20:00:00+00	2	coordinacion	INICIO_SESION	EXITO	usuario	2	0:0:0:0:0:0:0:1	{"perfil": "COORDINACION"}
2334	2026-12-11 20:00:00+00	2	coordinacion	ALERTA_ATENCION_REGISTRADA	EXITO	alerta_atencion	1	0:0:0:0:0:0:0:1	{"regla": "SEGUIMIENTO_VENCIDO", "estado": "ATENDIDA", "registro": "62"}
2335	2026-12-11 20:01:00+00	3	secretaria	INICIO_SESION	EXITO	usuario	3	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2336	2026-12-11 20:01:00+00	3	secretaria	ALERTA_ATENCION_REGISTRADA	EXITO	alerta_atencion	2	0:0:0:0:0:0:0:1	{"regla": "SEGUIMIENTO_VENCIDO", "estado": "ATENDIDA", "registro": "68"}
2337	2026-12-11 20:11:00+00	4	auxiliar	INICIO_SESION	EXITO	usuario	4	0:0:0:0:0:0:0:1	{"perfil": "SECRETARIA"}
2338	2026-12-11 20:11:00+00	4	auxiliar	CORRESPONDENCIA_REGISTRADA	EXITO	correspondencia	85	0:0:0:0:0:0:0:1	{"tipo": "RECIBIDA"}
2339	2026-12-11 20:59:00+00	1	director	INICIO_SESION	EXITO	usuario	1	0:0:0:0:0:0:0:1	{"perfil": "DIRECTOR"}
2340	2026-12-11 20:59:00+00	1	director	CONVOCATORIA_DOCENTE_REGISTRADA	EXITO	convocatoria_docente	5	0:0:0:0:0:0:0:1	{"fechaCierre": "2026-12-22", "fechaInicio": "2026-12-14"}
2341	2026-12-11 21:00:00+00	1	director	SOLICITUD_ANULADA	EXITO	solicitud	69	0:0:0:0:0:0:0:1	\N
\.


--
-- Data for Name: cobertura_docente; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.cobertura_docente (id, tipo, grupo_id, docente_ausente_id, desde, hasta, nota, registrado_en, registrado_por_id) FROM stdin;
1	SUPLENCIA	134	31	2026-03-09	2026-04-17	Licencia médica por intervención quirúrgica.	2026-03-04 14:06:00+00	2
2	INTERINATO	201	\N	2026-03-16	2026-07-03	Grupo sin docente desde el inicio del semestre.	2026-03-10 19:15:00+00	2
3	ANIO_SABATICO	297	33	2026-08-03	2027-07-30	Año sabático para estudios de doctorado.	2026-07-27 14:41:00+00	2
4	SUPLENCIA	313	3	2026-08-17	2026-12-18	Licencia médica hasta fin de semestre.	2026-08-12 12:19:00+00	2
5	SUPLENCIA	332	12	2026-12-07	2026-12-18	Viaje por congreso académico.	2026-11-30 19:07:00+00	2
6	SUPLENCIA	343	32	2026-12-10	2026-12-22	Licencia por maternidad. Falta cubrir las evaluaciones finales.	2026-12-08 20:25:00+00	2
\.


--
-- Data for Name: cobertura_docente_estado; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.cobertura_docente_estado (id, cobertura_id, secuencia, estado, reemplazo_id, observacion, documento_id, registrado_en, registrado_por_id) FROM stdin;
1	1	1	PROPUESTO	11	Dictó la materia en 2025.	\N	2026-03-05 15:08:00+00	2
2	1	2	DESIGNADO	11	\N	81	2026-03-09 20:47:00+00	2
3	2	1	PROPUESTO	12	\N	\N	2026-03-12 13:42:00+00	2
4	2	2	DESIGNADO	12	\N	85	2026-03-18 17:32:00+00	2
5	1	3	FINALIZADO	11	El titular retomó el grupo.	\N	2026-04-20 12:04:00+00	2
6	2	3	FINALIZADO	12	Concluyó el semestre.	\N	2026-07-06 13:28:00+00	2
7	3	1	PROPUESTO	13	\N	\N	2026-07-29 19:07:00+00	2
8	3	2	DESIGNADO	13	\N	133	2026-08-03 16:54:00+00	2
9	4	1	PROPUESTO	21	\N	\N	2026-08-13 13:02:00+00	2
10	4	2	DESIGNADO	21	\N	135	2026-08-17 13:00:00+00	2
11	5	1	PROPUESTO	22	A la espera de la resolución de designación.	\N	2026-12-02 16:58:00+00	2
\.


--
-- Data for Name: convocatoria_docente; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.convocatoria_docente (id, titulo, fecha_inicio, fecha_cierre, criterios, fuente, registrado_en, registrado_por_id) FROM stdin;
1	Convocatoria docente 1-2026	2026-02-06	2026-02-20	Se valorará la formación de posgrado en educación superior, la experiencia profesional en el área y la disponibilidad de horario.\n\nDocumentos: carta de postulación, currículum documentado y fotocopia del carnet de identidad.	\N	2026-02-03 16:04:00+00	1
2	Convocatoria docente 2-2026	2026-07-01	2026-07-17	Se valorará la formación de posgrado en educación superior, la experiencia profesional en el área y la disponibilidad de horario.\n\nDocumentos: carta de postulación, currículum documentado y fotocopia del carnet de identidad.	\N	2026-06-29 16:44:00+00	1
3	Convocatoria para tutores de Taller de Grado	2026-11-09	2026-11-27	Se valorará la formación de posgrado en educación superior, la experiencia profesional en el área y la disponibilidad de horario.\n\nDocumentos: carta de postulación, currículum documentado y fotocopia del carnet de identidad.	\N	2026-11-06 16:31:00+00	1
4	Convocatoria docente 1-2027	2026-12-01	2026-12-18	Se valorará la formación de posgrado en educación superior, la experiencia profesional en el área y la disponibilidad de horario.\n\nDocumentos: carta de postulación, currículum documentado y fotocopia del carnet de identidad.	\N	2026-11-30 20:07:00+00	1
5	Convocatoria para cursos de verano 2027	2026-12-14	2026-12-22	Se valorará la formación de posgrado en educación superior, la experiencia profesional en el área y la disponibilidad de horario.\n\nDocumentos: carta de postulación, currículum documentado y fotocopia del carnet de identidad.	\N	2026-12-11 20:59:00+00	1
\.


--
-- Data for Name: convocatoria_estado; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.convocatoria_estado (id, convocatoria_id, estado, registrado_en, registrado_por_id) FROM stdin;
1	1	BORRADOR	2026-02-03 16:04:00+00	1
2	1	ABIERTA	2026-02-06 12:00:00+00	1
3	1	CERRADA	2026-02-23 21:30:00+00	1
4	1	FINALIZADA	2026-03-06 13:12:00+00	1
5	2	BORRADOR	2026-06-29 16:44:00+00	1
6	2	ABIERTA	2026-07-01 12:00:00+00	1
7	2	CERRADA	2026-07-20 21:30:00+00	1
8	2	FINALIZADA	2026-07-31 17:12:00+00	1
9	3	BORRADOR	2026-11-06 16:31:00+00	1
10	3	ABIERTA	2026-11-09 12:00:00+00	1
11	4	BORRADOR	2026-11-30 20:07:00+00	1
12	3	CERRADA	2026-11-30 21:30:00+00	1
13	4	ABIERTA	2026-12-01 12:00:00+00	1
14	5	BORRADOR	2026-12-11 20:59:00+00	1
\.


--
-- Data for Name: correspondencia; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.correspondencia (id, tipo, referencia_externa, asunto, resumen, remitente, destinatario, unidad_relacionada, fecha_documento, fecha_recepcion, fecha_emision, fecha_seguimiento, respuesta_registrada_en, creado_en, creado_por_id, version, responsable_id, anulada_en, anulada_por_id, motivo_anulacion) FROM stdin;
1	RECIBIDA	VD 121/2026	Calendario académico de la gestión 2026	Remite el calendario académico aprobado y solicita difundirlo entre docentes y estudiantes de la carrera.	MSc. Elvira Cronenbold Salas	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Vicedecanato FICCT	2026-02-03	2026-02-04	\N	\N	\N	2026-02-04 13:33:00+00	3	0	\N	\N	\N	\N
5	RECIBIDA	RYA 136/2026	Respuesta a DIR-SIS 024/2026	Remiten el listado en formato digital.	Lic. Noemí Barrientos Áñez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Registro y Admisiones	2026-02-13	2026-02-13	\N	\N	\N	2026-02-13 14:32:00+00	3	0	\N	\N	\N	\N
2	EMITIDA	DIR-SIS 024/2026	Solicitud del listado de estudiantes habilitados para 1-2026	Solicita el listado de estudiantes habilitados para la inscripción del primer semestre.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Noemí Barrientos Áñez	Registro y Admisiones	2026-02-05	\N	2026-02-05	2026-02-16	2026-02-13 14:34:00+00	2026-02-05 14:20:00+00	3	1	\N	\N	\N	\N
4	EMITIDA	DIR-SIS 027/2026	Remisión de la oferta académica 1-2026 para aprobación	Remite la oferta de grupos, horarios y docentes del primer semestre para su aprobación.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-02-11	\N	2026-02-11	2026-02-18	2026-02-16 16:03:00+00	2026-02-11 19:39:00+00	4	1	\N	\N	\N	\N
7	EMITIDA	DIR-SIS 030/2026	Respuesta a CES 184/2026	Se comunica la apertura del grupo SF de Programación I.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Univ. Franz Altamirano Coca	Centro de Estudiantes de Sistemas	2026-02-17	\N	2026-02-17	\N	\N	2026-02-17 19:18:00+00	3	0	\N	\N	\N	\N
6	RECIBIDA	CES 184/2026	Solicitud de apertura de un grupo adicional de Programación I	El centro de estudiantes solicita un grupo adicional en turno noche por la cantidad de repitentes.	Univ. Franz Altamirano Coca	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Centro de Estudiantes de Sistemas	2026-02-11	2026-02-13	\N	\N	\N	2026-02-13 19:05:00+00	3	1	\N	\N	\N	\N
9	EMITIDA	DIR-SIS 035/2026	Respuesta a ADM 446/2026	Reciben el POA reformulado en plazo.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-02-18	\N	2026-02-18	\N	\N	2026-02-18 19:56:00+00	3	0	\N	\N	\N	\N
3	RECIBIDA	ADM 446/2026	Cronograma para la elaboración del POA reformulado 2026	Fija las fechas de entrega del POA reformulado y los formatos que debe usar cada unidad.	Lic. Óscar Tarradelles Peña	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección Administrativa y Financiera	2026-02-07	2026-02-09	\N	\N	\N	2026-02-09 15:30:00+00	3	1	\N	\N	\N	\N
10	RECIBIDA	CPD 136/2026	Habilitación del sistema de inscripción web	Informa las fechas en que estará habilitada la inscripción web y los horarios de soporte.	Ing. Saúl Mendieta Cortez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Centro de Procesamiento de Datos	2026-02-24	2026-02-24	\N	\N	\N	2026-02-24 12:55:00+00	3	0	\N	\N	\N	\N
11	RECIBIDA	LAB 316/2026	Respuesta a DIR-SIS 033/2026	Confirman la reserva de los laboratorios 1, 2 y 4.	Ing. Fausto Camargo Leigue	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Jefatura de Laboratorios	2026-02-24	2026-02-24	\N	\N	\N	2026-02-24 14:50:00+00	3	0	\N	\N	\N	\N
8	EMITIDA	DIR-SIS 033/2026	Asignación de laboratorios para materias de programación	Solicita reservar los laboratorios 1, 2 y 4 para las prácticas de programación.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Ing. Fausto Camargo Leigue	Jefatura de Laboratorios	2026-02-18	\N	2026-02-18	2026-02-25	2026-02-24 14:54:00+00	2026-02-18 18:24:00+00	3	1	\N	\N	\N	\N
14	EMITIDA	DIR-SIS 043/2026	Respuesta a RYA 168/2026	Se remiten los expedientes corregidos.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Noemí Barrientos Áñez	Registro y Admisiones	2026-03-10	\N	2026-03-10	\N	\N	2026-03-10 17:19:00+00	4	0	\N	\N	\N	\N
12	RECIBIDA	RYA 168/2026	Observaciones a expedientes de cambio de carrera	Devuelve cuatro expedientes con observaciones en el certificado de no deudor.	Lic. Noemí Barrientos Áñez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Registro y Admisiones	2026-03-02	2026-03-03	\N	\N	\N	2026-03-03 16:42:00+00	4	1	\N	\N	\N	\N
13	EMITIDA	DIR-SIS 039/2026	Aval para la feria de proyectos estudiantiles	Solicita el aval institucional y la difusión de la feria de proyectos del primer semestre.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Teresa Montaño Gil	Extensión Universitaria	2026-03-06	\N	2026-03-06	2026-03-16	2026-03-16 20:18:00+00	2026-03-06 18:33:00+00	3	1	\N	\N	\N	\N
17	RECIBIDA	DICYT 103/2026	Convocatoria a proyectos de investigación 2026	Invita a presentar perfiles de investigación con participación de estudiantes.	Dra. Amparo Villagómez Ruiz	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección de Investigación	2026-03-21	2026-03-23	\N	\N	\N	2026-03-23 15:24:00+00	4	0	\N	\N	\N	\N
18	EMITIDA	DIR-SIS 049/2026	Respuesta a BIB 236/2026	Se envía la bibliografía de 24 materias.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Dora Escóbar Rau	Biblioteca Facultativa	2026-03-25	\N	2026-03-25	\N	\N	2026-03-25 12:05:00+00	3	0	\N	\N	\N	\N
15	RECIBIDA	BIB 236/2026	Solicitud de bibliografía básica por materia	Solicita la bibliografía básica actualizada de las materias de quinto a noveno semestre.	Lic. Dora Escóbar Rau	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Biblioteca Facultativa	2026-03-10	2026-03-11	\N	\N	\N	2026-03-11 15:23:00+00	3	1	\N	\N	\N	\N
19	EMITIDA	DIR-SIS 053/2026	Reiteración: designación de docentes interinos	Se reitera lo solicitado en DIR-SIS 046/2026, que sigue sin respuesta.	\N	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-03-26	\N	2026-03-26	\N	\N	2026-03-26 12:00:00+00	3	0	\N	\N	\N	\N
16	EMITIDA	DIR-SIS 046/2026	Solicitud de designación de docentes interinos	Solicita la designación de dos docentes interinos para cubrir grupos sin docente.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-03-17	\N	2026-03-17	2026-03-24	2026-04-01 14:21:00+00	2026-03-17 12:48:00+00	3	1	\N	\N	\N	\N
21	EMITIDA	DIR-SIS 056/2026	Corrección de actas de la materia Cálculo II	Solicita habilitar la corrección del acta del grupo SB por un error de transcripción.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Ing. Saúl Mendieta Cortez	Centro de Procesamiento de Datos	2026-04-08	\N	2026-04-08	2026-04-15	2026-04-13 17:49:00+00	2026-04-08 12:18:00+00	3	1	\N	\N	\N	\N
22	EMITIDA	DIR-SIS 059/2026	Respuesta a ADM 222/2026	Se remite el inventario con 128 equipos.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-04-13	\N	2026-04-13	\N	\N	2026-04-13 13:13:00+00	3	0	\N	\N	\N	\N
20	RECIBIDA	ADM 222/2026	Solicitud de inventario de equipos de computación	Solicita actualizar el inventario de equipos asignados a la carrera.	Lic. Óscar Tarradelles Peña	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección Administrativa y Financiera (Activos Fijos)	2026-04-01	2026-04-01	\N	\N	\N	2026-04-01 19:48:00+00	3	2	\N	\N	\N	\N
23	RECIBIDA	DEC 200/2026	Invitación al acto de aniversario de la facultad	Invita a participar del acto y solicita designar dos representantes de la carrera.	MSc. Rómulo Arandia Pinto	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Decanato FICCT	2026-04-14	2026-04-14	\N	\N	\N	2026-04-14 14:50:00+00	3	0	\N	\N	\N	\N
25	EMITIDA	DIR-SIS 061/2026	Respuesta a CES 96/2026	Se autoriza el uso de ambos ambientes.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Univ. Franz Altamirano Coca	Centro de Estudiantes de Sistemas	2026-04-24	\N	2026-04-24	\N	\N	2026-04-24 19:40:00+00	4	0	\N	\N	\N	\N
24	RECIBIDA	CES 96/2026	Solicitud de ambientes para el torneo de programación	Solicita el laboratorio 2 y el auditorio para el torneo interno de programación.	Univ. Franz Altamirano Coca	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Centro de Estudiantes de Sistemas	2026-04-20	2026-04-21	\N	\N	\N	2026-04-21 12:58:00+00	4	1	\N	\N	\N	\N
29	EMITIDA	DIR-SIS 072/2026	Respuesta a PLAN 131/2026	Se envían los indicadores del primer trimestre.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Ing. Gloria Canedo Soria	Dirección Universitaria de Planificación	2026-05-14	\N	2026-05-14	\N	\N	2026-05-14 20:25:00+00	3	0	\N	\N	\N	\N
27	RECIBIDA	PLAN 131/2026	Solicitud de indicadores de gestión del primer trimestre	Solicita los indicadores de titulación, eventos y ejecución del POA.	Ing. Gloria Canedo Soria	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección Universitaria de Planificación	2026-05-05	2026-05-05	\N	\N	\N	2026-05-05 12:28:00+00	3	1	\N	\N	\N	\N
30	EMITIDA	DIR-SIS 075/2026	Reiteración: mantenimiento de aires acondicionados	Se reitera lo solicitado en DIR-SIS 065/2026, que sigue sin respuesta.	\N	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-05-14	\N	2026-05-14	\N	\N	2026-05-14 20:36:00+00	3	0	\N	\N	\N	\N
28	EMITIDA	DIR-SIS 069/2026	Propuesta de mesas examinadoras 1-2026	Remite la propuesta de fechas, aulas y docentes para las mesas examinadoras.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-05-12	\N	2026-05-12	2026-05-22	2026-05-20 13:59:00+00	2026-05-12 18:14:00+00	3	1	\N	\N	\N	\N
26	EMITIDA	DIR-SIS 065/2026	Solicitud de mantenimiento de aires acondicionados	Solicita el mantenimiento de los equipos de aire de los laboratorios 2 y 4.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-04-28	\N	2026-04-28	2026-05-12	2026-05-22 13:50:00+00	2026-04-28 12:38:00+00	3	1	\N	\N	\N	\N
33	EMITIDA	DIR-SIS 082/2026	Respuesta a INF 178/2026	Se acuerdan dos grupos compartidos.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Nelson Arredondo Paz	Dirección de Carrera de Ingeniería Informática	2026-05-29	\N	2026-05-29	\N	\N	2026-05-29 16:43:00+00	4	0	\N	\N	\N	\N
31	RECIBIDA	INF 178/2026	Coordinación de grupos compartidos para 2-2026	Propone compartir grupos de Física I y Cálculo I entre ambas carreras.	MSc. Nelson Arredondo Paz	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección de Carrera de Ingeniería Informática	2026-05-18	2026-05-19	\N	\N	\N	2026-05-19 13:56:00+00	4	1	\N	\N	\N	\N
34	RECIBIDA	BIB 248/2026	Respuesta a DIR-SIS 078/2026	Habilitan el acceso para 12 docentes.	Lic. Dora Escóbar Rau	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Biblioteca Facultativa	2026-06-02	2026-06-02	\N	\N	\N	2026-06-02 13:10:00+00	3	0	\N	\N	\N	\N
32	EMITIDA	DIR-SIS 078/2026	Solicitud de acceso a la biblioteca digital para docentes	Solicita habilitar el acceso remoto a la biblioteca digital para docentes nuevos.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Dora Escóbar Rau	Biblioteca Facultativa	2026-05-26	\N	2026-05-26	2026-06-05	2026-06-02 13:13:00+00	2026-05-26 17:39:00+00	3	1	\N	\N	\N	\N
37	EMITIDA	DIR-SIS 086/2026	Respuesta a VD 363/2026	Se entrega el informe consolidado de avance.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-06-11	\N	2026-06-11	\N	\N	2026-06-11 14:32:00+00	3	0	\N	\N	\N	\N
35	RECIBIDA	VD 363/2026	Solicitud de informe de avance de materias	Solicita el porcentaje de avance de contenidos por materia.	MSc. Elvira Cronenbold Salas	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Vicedecanato FICCT	2026-06-01	2026-06-03	\N	\N	\N	2026-06-03 12:22:00+00	3	1	\N	\N	\N	\N
36	EMITIDA	DIR-SIS 084/2026	Remisión del plan de mesas examinadoras	Remite el plan aprobado de mesas examinadoras para su habilitación en el sistema.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Ing. Saúl Mendieta Cortez	Centro de Procesamiento de Datos	2026-06-10	\N	2026-06-10	2026-06-17	2026-06-12 17:26:00+00	2026-06-10 16:01:00+00	3	1	\N	\N	\N	\N
38	RECIBIDA	RYA 336/2026	Plazos de cambio de carrera y traspaso para 2-2026	Comunica los plazos de recepción y los formularios vigentes.	Lic. Noemí Barrientos Áñez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Registro y Admisiones	2026-06-16	2026-06-17	\N	\N	\N	2026-06-17 16:24:00+00	4	0	\N	\N	\N	\N
42	EMITIDA	DIR-SIS 092/2026	Respuesta a DUEE 423/2026	Se envía el informe con listas de seis eventos.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Teresa Montaño Gil	Extensión Universitaria	2026-07-09	\N	2026-07-09	\N	\N	2026-07-09 16:55:00+00	3	0	\N	\N	\N	\N
40	RECIBIDA	DUEE 423/2026	Solicitud de informe de actividades de extensión	Solicita el informe semestral de eventos con listas de asistencia.	Lic. Teresa Montaño Gil	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Extensión Universitaria	2026-06-30	2026-07-01	\N	\N	\N	2026-07-01 17:26:00+00	3	1	\N	\N	\N	\N
43	EMITIDA	DIR-SIS 096/2026	Respuesta a CES 247/2026	La Dirección amplía el plazo una semana.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Univ. Franz Altamirano Coca	Centro de Estudiantes de Sistemas	2026-07-14	\N	2026-07-14	\N	\N	2026-07-14 19:16:00+00	3	0	\N	\N	\N	\N
41	RECIBIDA	CES 247/2026	Solicitud de ampliación del plazo de cambio de carrera	Solicita ampliar el plazo por la demora en la entrega de certificados.	Univ. Franz Altamirano Coca	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Centro de Estudiantes de Sistemas	2026-07-07	2026-07-08	\N	\N	\N	2026-07-08 12:58:00+00	3	1	\N	\N	\N	\N
44	RECIBIDA	ADM 359/2026	Respuesta a DIR-SIS 088/2026	Orden de compra emitida.	Lic. Óscar Tarradelles Peña	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección Administrativa y Financiera	2026-07-14	2026-07-14	\N	\N	\N	2026-07-14 19:29:00+00	3	0	\N	\N	\N	\N
39	EMITIDA	DIR-SIS 088/2026	Compra de licencias de software académico	Solicita iniciar la compra de las cuatro licencias previstas en el POA.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-06-24	\N	2026-06-24	2026-07-08	2026-07-14 19:30:00+00	2026-06-24 18:38:00+00	3	1	\N	\N	\N	\N
45	EMITIDA	DIR-SIS 099/2026	Remisión de la oferta académica 2-2026 para aprobación	Remite la oferta del segundo semestre para su revisión y aprobación.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-07-15	\N	2026-07-15	2026-07-24	2026-07-23 20:00:00+00	2026-07-15 18:16:00+00	4	1	\N	\N	\N	\N
47	RECIBIDA	CPD 181/2026	Cronograma de inscripciones 2-2026	Comunica el cronograma de inscripción por orden de promedio.	Ing. Saúl Mendieta Cortez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Centro de Procesamiento de Datos	2026-07-28	2026-07-29	\N	\N	\N	2026-07-29 17:45:00+00	3	0	\N	\N	\N	\N
48	EMITIDA	DIR-SIS 101/2026	Respuesta a LAB 424/2026	Se autoriza el préstamo de un proyector.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Ing. Fausto Camargo Leigue	Jefatura de Laboratorios	2026-07-31	\N	2026-07-31	\N	\N	2026-07-31 17:25:00+00	3	0	\N	\N	\N	\N
46	RECIBIDA	LAB 424/2026	Informe del estado de los laboratorios	Informa el cambio de ocho discos y la falta de proyector en el laboratorio 3.	Ing. Fausto Camargo Leigue	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Jefatura de Laboratorios FICCT	2026-07-22	2026-07-22	\N	\N	\N	2026-07-22 18:58:00+00	3	2	\N	\N	\N	\N
50	EMITIDA	DIR-SIS 103/2026	Respuesta a RYA 90/2026	Se confirman cuatro plazas.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Noemí Barrientos Áñez	Registro y Admisiones	2026-08-10	\N	2026-08-10	\N	\N	2026-08-10 16:33:00+00	3	0	\N	\N	\N	\N
49	RECIBIDA	RYA 90/2026	Solicitud de confirmación de plazas para traspasos	Solicita confirmar las plazas disponibles para estudiantes de otras universidades.	Lic. Noemí Barrientos Áñez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Registro y Admisiones	2026-08-04	2026-08-04	\N	\N	\N	2026-08-04 17:02:00+00	3	1	\N	\N	\N	\N
52	RECIBIDA	VD 406/2026	Respuesta a DIR-SIS 106/2026	Autorizan la suplencia hasta fin de semestre.	MSc. Elvira Cronenbold Salas	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Vicedecanato FICCT	2026-08-17	2026-08-17	\N	\N	\N	2026-08-17 14:58:00+00	4	0	\N	\N	\N	\N
51	EMITIDA	DIR-SIS 106/2026	Solicitud de suplencia por licencia médica	Solicita autorizar la suplencia de un docente con licencia médica.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-08-11	\N	2026-08-11	2026-08-17	2026-08-17 15:01:00+00	2026-08-11 18:10:00+00	4	1	\N	\N	\N	\N
53	RECIBIDA	DICYT 347/2026	Resultados de la convocatoria de investigación	Comunica la aprobación de un perfil de investigación de la carrera.	Dra. Amparo Villagómez Ruiz	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección de Investigación	2026-08-17	2026-08-18	\N	\N	\N	2026-08-18 13:11:00+00	3	0	\N	\N	\N	\N
55	EMITIDA	DIR-SIS 110/2026	Respuesta a ADM 400/2026	Se remite el detalle de ejecución.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-09-02	\N	2026-09-02	\N	\N	2026-09-02 15:39:00+00	3	0	\N	\N	\N	\N
54	RECIBIDA	ADM 400/2026	Solicitud de ejecución presupuestaria al segundo trimestre	Solicita el detalle de ejecución del POA por actividad.	Lic. Óscar Tarradelles Peña	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección Administrativa y Financiera	2026-08-24	2026-08-25	\N	\N	\N	2026-08-25 20:01:00+00	3	1	\N	\N	\N	\N
56	EMITIDA	DIR-SIS 113/2026	Reserva de laboratorios para la semana de tecnología	Solicita la reserva de tres laboratorios para los talleres de la semana de tecnología.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Ing. Fausto Camargo Leigue	Jefatura de Laboratorios	2026-09-02	\N	2026-09-02	2026-09-09	2026-09-07 14:31:00+00	2026-09-02 17:19:00+00	3	1	\N	\N	\N	\N
59	EMITIDA	DIR-SIS 116/2026	Respuesta a CES 466/2026	Se mantiene el horario original.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Univ. Franz Altamirano Coca	Centro de Estudiantes de Sistemas	2026-09-21	\N	2026-09-21	\N	\N	2026-09-21 13:00:00+00	3	0	\N	\N	\N	\N
58	RECIBIDA	CES 466/2026	Reclamo por cambio de horario en Redes I	Estudiantes del grupo SA piden mantener el horario nocturno original.	Univ. Franz Altamirano Coca	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Centro de Estudiantes de Sistemas	2026-09-15	2026-09-16	\N	\N	\N	2026-09-16 18:51:00+00	3	1	\N	\N	\N	\N
61	EMITIDA	DIR-SIS 120/2026	Respuesta a PLAN 125/2026	Se envía el cronograma de trabajo de la comisión.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Ing. Gloria Canedo Soria	Dirección Universitaria de Planificación	2026-09-29	\N	2026-09-29	\N	\N	2026-09-29 20:04:00+00	4	0	\N	\N	\N	\N
57	RECIBIDA	PLAN 125/2026	Actualización del plan de estudios	Invita a presentar la propuesta de actualización curricular y su cronograma.	Ing. Gloria Canedo Soria	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección Universitaria de Planificación	2026-09-08	2026-09-09	\N	\N	\N	2026-09-09 14:56:00+00	4	1	\N	\N	\N	\N
62	EMITIDA	DIR-SIS 124/2026	Solicitud de refrigerios para el seminario de investigación	Solicita la contratación de refrigerios para 80 asistentes.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-09-30	\N	2026-09-30	2026-10-09	\N	2026-09-30 16:51:00+00	3	0	\N	\N	\N	\N
63	RECIBIDA	RYA 267/2026	Respuesta a DIR-SIS 118/2026	Confirman el registro de los cambios.	Lic. Noemí Barrientos Áñez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Registro y Admisiones	2026-10-05	2026-10-05	\N	\N	\N	2026-10-05 12:04:00+00	3	0	\N	\N	\N	\N
60	EMITIDA	DIR-SIS 118/2026	Remisión de solicitudes de cambio de carrera aprobadas	Remite las solicitudes aprobadas del segundo semestre para su registro.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Noemí Barrientos Áñez	Registro y Admisiones	2026-09-23	\N	2026-09-23	2026-10-05	2026-10-05 12:05:00+00	2026-09-23 19:21:00+00	3	1	\N	\N	\N	\N
65	EMITIDA	DIR-SIS 127/2026	Reiteración: refrigerios para el seminario	Se reitera lo solicitado en DIR-SIS 124/2026, que sigue sin respuesta.	\N	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-10-12	\N	2026-10-12	\N	\N	2026-10-12 17:04:00+00	3	0	\N	\N	\N	\N
67	EMITIDA	DIR-SIS 133/2026	Respuesta a DEC 32/2026	Se remite la propuesta de tribunales.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Rómulo Arandia Pinto	Decanato FICCT	2026-10-14	\N	2026-10-14	\N	\N	2026-10-14 20:05:00+00	4	0	\N	\N	\N	\N
64	RECIBIDA	DEC 32/2026	Conformación de tribunales de grado	Solicita proponer tribunales para las defensas del último trimestre.	MSc. Rómulo Arandia Pinto	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Decanato FICCT	2026-10-05	2026-10-07	\N	\N	\N	2026-10-07 18:01:00+00	4	1	\N	\N	\N	\N
66	EMITIDA	DIR-SIS 131/2026	Propuesta de mesas examinadoras 2-2026	Remite la propuesta de mesas del segundo semestre.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-10-14	\N	2026-10-14	2026-10-23	2026-11-03 13:27:00+00	2026-10-14 19:52:00+00	3	1	\N	\N	\N	\N
68	RECIBIDA	BIB 466/2026	Devolución pendiente de material bibliográfico	Remite la lista de docentes con libros en préstamo vencido.	Lic. Dora Escóbar Rau	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Biblioteca Facultativa	2026-10-20	2026-10-21	\N	2026-10-30	\N	2026-10-21 13:25:00+00	3	0	\N	\N	\N	\N
69	RECIBIDA	INF 76/2026	Propuesta de jornada académica conjunta	Propone organizar una jornada conjunta de inteligencia artificial en abril.	MSc. Nelson Arredondo Paz	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección de Carrera de Ingeniería Informática	2026-10-26	2026-10-28	\N	\N	\N	2026-10-28 15:39:00+00	3	0	\N	\N	\N	\N
70	EMITIDA	DIR-SIS 135/2026	Solicitud de reposición de proyectores	Solicita la reposición de dos proyectores dados de baja.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-11-04	\N	2026-11-04	2026-11-18	\N	2026-11-04 19:18:00+00	4	0	\N	\N	\N	\N
72	RECIBIDA	RYA 221/2026	Consulta sobre convalidación de materias	Consulta el estado de tres solicitudes de convalidación remitidas en octubre.	Lic. Noemí Barrientos Áñez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Registro y Admisiones	2026-11-13	2026-11-13	\N	2026-11-27	\N	2026-11-13 13:00:00+00	3	0	\N	\N	\N	\N
73	RECIBIDA	CPD 417/2026	Cronograma de cierre de actas 2-2026	Comunica las fechas límite para el cierre de actas del semestre.	Ing. Saúl Mendieta Cortez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Centro de Procesamiento de Datos	2026-11-17	2026-11-17	\N	\N	\N	2026-11-17 18:18:00+00	3	0	\N	\N	\N	\N
74	EMITIDA	DIR-SIS 138/2026	Respuesta a VD 88/2026	Se remite la propuesta con cinco materias.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-11-19	\N	2026-11-19	\N	\N	2026-11-19 14:53:00+00	3	0	\N	\N	\N	\N
71	RECIBIDA	VD 88/2026	Solicitud de propuesta de cursos de verano 2027	Solicita las materias propuestas para los cursos de verano.	MSc. Elvira Cronenbold Salas	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Vicedecanato FICCT	2026-11-08	2026-11-10	\N	\N	\N	2026-11-10 20:29:00+00	3	1	\N	\N	\N	\N
75	EMITIDA	DIR-SIS 142/2026	Solicitud de certificados para la semana de tecnología	Solicita la emisión de certificados para 96 asistentes.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Lic. Teresa Montaño Gil	Extensión Universitaria	2026-11-20	\N	2026-11-20	2026-12-04	\N	2026-11-20 20:23:00+00	4	0	\N	\N	\N	\N
76	EMITIDA	DIR-SIS 144/2026	Reiteración: reposición de proyectores	Se reitera lo solicitado en DIR-SIS 135/2026, que sigue sin respuesta.	\N	Lic. Óscar Tarradelles Peña	Dirección Administrativa y Financiera	2026-11-23	\N	2026-11-23	\N	\N	2026-11-23 19:28:00+00	4	0	\N	\N	\N	\N
78	EMITIDA	DIR-SIS 148/2026	Remisión de la oferta académica 1-2027 para aprobación	Remite la propuesta de oferta del primer semestre de 2027.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	MSc. Elvira Cronenbold Salas	Vicedecanato FICCT	2026-11-27	\N	2026-11-27	2026-12-11	\N	2026-11-27 16:33:00+00	3	0	\N	\N	\N	\N
79	RECIBIDA	PLAN 467/2026	Evaluación del POA 2026 y formulación 2027	Solicita la evaluación final del POA y el anteproyecto de la siguiente gestión.	Ing. Gloria Canedo Soria	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección Universitaria de Planificación	2026-11-29	2026-12-01	\N	2026-12-18	\N	2026-12-01 15:23:00+00	3	0	\N	\N	\N	\N
80	EMITIDA	DIR-SIS 151/2026	Respuesta a CES 256/2026	Se autoriza la mesa extraordinaria.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Univ. Franz Altamirano Coca	Centro de Estudiantes de Sistemas	2026-12-02	\N	2026-12-02	\N	\N	2026-12-02 17:35:00+00	3	0	\N	\N	\N	\N
77	RECIBIDA	CES 256/2026	Solicitud de mesa extraordinaria para estudiantes de último semestre	Solicita una mesa extraordinaria para estudiantes con una sola materia pendiente.	Univ. Franz Altamirano Coca	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Centro de Estudiantes de Sistemas	2026-11-22	2026-11-24	\N	\N	\N	2026-11-24 14:09:00+00	3	1	\N	\N	\N	\N
81	RECIBIDA	RYA 160/2026	Plazos de cambio de carrera para 1-2027	Comunica el plazo de recepción de solicitudes de cambio de carrera.	Lic. Noemí Barrientos Áñez	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Registro y Admisiones	2026-12-01	2026-12-03	\N	\N	\N	2026-12-03 14:08:00+00	4	0	\N	\N	\N	\N
82	EMITIDA	DIR-SIS 153/2026	Inventario de equipos antes del receso	Solicita el inventario de equipos y llaves antes del receso de fin de año.	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Ing. Fausto Camargo Leigue	Jefatura de Laboratorios	2026-12-07	\N	2026-12-07	2026-12-21	\N	2026-12-07 15:56:00+00	3	0	\N	\N	\N	\N
83	RECIBIDA	DEC 45/2026	Invitación al acto de colación de grado	Invita al acto de colación y solicita la lista de titulados de la gestión.	MSc. Rómulo Arandia Pinto	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Decanato FICCT	2026-12-08	2026-12-09	\N	2026-12-16	\N	2026-12-09 16:52:00+00	3	0	\N	\N	\N	\N
84	RECIBIDA	DICYT 255/2026	Informe final del proyecto de investigación	Solicita el informe final del proyecto aprobado en agosto.	Dra. Amparo Villagómez Ruiz	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Dirección de Investigación	2026-12-09	2026-12-10	\N	2026-12-22	\N	2026-12-10 12:19:00+00	3	0	\N	\N	\N	\N
85	RECIBIDA	CES 420/2026	Solicitud de uso del auditorio en enero	Solicita el auditorio para el curso de nivelación de nuevos estudiantes.	Univ. Franz Altamirano Coca	Marcelo Antelo Rivero, Dirección de Carrera de Ingeniería en Sistemas	Centro de Estudiantes de Sistemas	2026-12-09	2026-12-11	\N	\N	\N	2026-12-11 20:11:00+00	4	0	\N	\N	\N	\N
\.


--
-- Data for Name: correspondencia_actuacion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.correspondencia_actuacion (id, correspondencia_id, tipo, fecha_actuacion, descripcion, origen_externo, adjunto_id, correspondencia_relacionada_id, valor_anterior, valor_nuevo, registrado_en, registrado_por_id) FROM stdin;
1	1	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-02-04 13:33:00+00	3
2	1	ADJUNTO_AGREGADO	\N	\N	\N	1	\N	\N	\N	2026-02-04 13:36:00+00	3
3	2	REGISTRO	\N	\N	\N	\N	\N	\N	2026-02-16	2026-02-05 14:20:00+00	3
4	1	ACTUACION	2026-02-06	Calendario publicado en el panel de la carrera y enviado a los docentes.	\N	\N	\N	\N	\N	2026-02-06 12:38:00+00	3
5	3	REGISTRO	\N	\N	\N	\N	\N	\N	2026-02-20	2026-02-09 15:30:00+00	3
6	3	ADJUNTO_AGREGADO	\N	\N	\N	2	\N	\N	\N	2026-02-09 15:34:00+00	3
7	4	REGISTRO	\N	\N	\N	\N	\N	\N	2026-02-18	2026-02-11 19:39:00+00	4
8	4	ADJUNTO_AGREGADO	\N	\N	\N	3	\N	\N	\N	2026-02-11 19:41:00+00	4
9	3	ACTUACION	2026-02-12	Se reunió a Coordinación y Jefatura de laboratorio para revisar las actividades.	\N	\N	\N	\N	\N	2026-02-12 17:24:00+00	3
10	5	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-02-13 14:32:00+00	3
11	2	RESPUESTA_EXTERNA	2026-02-13	Remiten el listado en formato digital.	Registro y Admisiones	\N	5	\N	\N	2026-02-13 14:34:00+00	3
12	6	REGISTRO	\N	\N	\N	\N	\N	\N	2026-02-20	2026-02-13 19:05:00+00	3
13	4	RESPUESTA_EXTERNA	2026-02-16	Vicedecanato aprueba la oferta 1-2026.	Vicedecanato FICCT	\N	\N	\N	\N	2026-02-16 16:03:00+00	4
14	6	ACTUACION	2026-02-16	Coordinación revisó los horarios nocturnos disponibles.	\N	\N	\N	\N	\N	2026-02-16 17:58:00+00	2
15	7	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-02-17 19:18:00+00	3
16	6	RELACION_REGISTRADA	\N	\N	\N	\N	7	\N	\N	2026-02-17 19:19:00+00	3
17	7	RELACION_REGISTRADA	\N	\N	\N	\N	6	\N	\N	2026-02-17 19:19:00+00	3
18	6	ACTUACION	2026-02-17	Se comunica la apertura del grupo SF de Programación I.	\N	\N	\N	\N	\N	2026-02-17 19:20:00+00	3
19	6	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-02-20	\N	2026-02-17 19:22:00+00	3
20	8	REGISTRO	\N	\N	\N	\N	\N	\N	2026-02-25	2026-02-18 18:24:00+00	3
21	9	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-02-18 19:56:00+00	3
22	3	RELACION_REGISTRADA	\N	\N	\N	\N	9	\N	\N	2026-02-18 19:58:00+00	3
23	9	RELACION_REGISTRADA	\N	\N	\N	\N	3	\N	\N	2026-02-18 19:58:00+00	3
24	3	ACTUACION	2026-02-18	Reciben el POA reformulado en plazo.	\N	\N	\N	\N	\N	2026-02-18 20:00:00+00	3
25	3	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-02-20	\N	2026-02-18 20:03:00+00	3
26	10	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-02-24 12:55:00+00	3
27	11	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-02-24 14:50:00+00	3
28	8	RESPUESTA_EXTERNA	2026-02-24	Confirman la reserva de los laboratorios 1, 2 y 4.	Jefatura de Laboratorios	\N	11	\N	\N	2026-02-24 14:54:00+00	3
29	12	REGISTRO	\N	\N	\N	\N	\N	\N	2026-03-12	2026-03-03 16:42:00+00	4
30	12	ADJUNTO_AGREGADO	\N	\N	\N	4	\N	\N	\N	2026-03-03 16:44:00+00	4
31	12	ACTUACION	2026-03-05	Se contactó a los estudiantes observados.	\N	\N	\N	\N	\N	2026-03-05 14:15:00+00	2
32	13	REGISTRO	\N	\N	\N	\N	\N	\N	2026-03-16	2026-03-06 18:33:00+00	3
33	14	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-03-10 17:19:00+00	4
34	12	RELACION_REGISTRADA	\N	\N	\N	\N	14	\N	\N	2026-03-10 17:22:00+00	4
35	14	RELACION_REGISTRADA	\N	\N	\N	\N	12	\N	\N	2026-03-10 17:22:00+00	4
36	12	ACTUACION	2026-03-10	Se remiten los expedientes corregidos.	\N	\N	\N	\N	\N	2026-03-10 17:24:00+00	4
37	12	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-03-12	\N	2026-03-10 17:25:00+00	4
38	15	REGISTRO	\N	\N	\N	\N	\N	\N	2026-03-27	2026-03-11 15:23:00+00	3
39	15	ACTUACION	2026-03-16	Se pidió la lista a los docentes de cada materia.	\N	\N	\N	\N	\N	2026-03-16 13:26:00+00	3
40	13	RESPUESTA_EXTERNA	2026-03-16	Otorgan el aval y confirman la difusión.	Extensión Universitaria	\N	\N	\N	\N	2026-03-16 20:18:00+00	3
41	16	REGISTRO	\N	\N	\N	\N	\N	\N	2026-03-24	2026-03-17 12:48:00+00	3
42	16	ADJUNTO_AGREGADO	\N	\N	\N	5	\N	\N	\N	2026-03-17 12:49:00+00	3
43	17	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-03-23 15:24:00+00	4
44	18	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-03-25 12:05:00+00	3
45	15	RELACION_REGISTRADA	\N	\N	\N	\N	18	\N	\N	2026-03-25 12:06:00+00	3
46	18	RELACION_REGISTRADA	\N	\N	\N	\N	15	\N	\N	2026-03-25 12:06:00+00	3
47	15	ACTUACION	2026-03-25	Se envía la bibliografía de 24 materias.	\N	\N	\N	\N	\N	2026-03-25 12:08:00+00	3
48	15	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-03-27	\N	2026-03-25 12:09:00+00	3
49	19	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-03-26 12:00:00+00	3
50	16	REITERATIVA_REGISTRADA	\N	\N	\N	\N	19	\N	\N	2026-03-26 12:00:00+00	3
51	17	ACTUACION	2026-03-30	Convocatoria difundida. Tres docentes manifestaron interés.	\N	\N	\N	\N	\N	2026-03-30 13:58:00+00	2
52	16	RESPUESTA_EXTERNA	2026-04-01	Emiten las dos resoluciones de designación.	Vicedecanato FICCT	\N	\N	\N	\N	2026-04-01 14:21:00+00	3
53	20	REGISTRO	\N	\N	\N	\N	\N	\N	2026-04-15	2026-04-01 19:48:00+00	3
54	20	CORRECCION	\N	Se transcribió mal la unidad al registrar el oficio.	\N	\N	\N	\N	\N	2026-04-02 15:29:00+00	3
55	21	REGISTRO	\N	\N	\N	\N	\N	\N	2026-04-15	2026-04-08 12:18:00+00	3
56	22	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-04-13 13:13:00+00	3
57	20	RELACION_REGISTRADA	\N	\N	\N	\N	22	\N	\N	2026-04-13 13:14:00+00	3
58	22	RELACION_REGISTRADA	\N	\N	\N	\N	20	\N	\N	2026-04-13 13:14:00+00	3
59	20	ACTUACION	2026-04-13	Se remite el inventario con 128 equipos.	\N	\N	\N	\N	\N	2026-04-13 13:16:00+00	3
60	20	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-04-15	\N	2026-04-13 13:17:00+00	3
61	21	RESPUESTA_EXTERNA	2026-04-13	Habilitan la corrección por 48 horas.	Centro de Procesamiento de Datos	\N	\N	\N	\N	2026-04-13 17:49:00+00	3
62	23	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-04-14 14:50:00+00	3
63	23	ACTUACION	2026-04-16	Se designó a dos representantes estudiantiles.	\N	\N	\N	\N	\N	2026-04-16 13:58:00+00	3
64	24	REGISTRO	\N	\N	\N	\N	\N	\N	2026-04-28	2026-04-21 12:58:00+00	4
65	25	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-04-24 19:40:00+00	4
66	24	RELACION_REGISTRADA	\N	\N	\N	\N	25	\N	\N	2026-04-24 19:42:00+00	4
67	25	RELACION_REGISTRADA	\N	\N	\N	\N	24	\N	\N	2026-04-24 19:42:00+00	4
68	24	ACTUACION	2026-04-24	Se autoriza el uso de ambos ambientes.	\N	\N	\N	\N	\N	2026-04-24 19:45:00+00	4
69	24	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-04-28	\N	2026-04-24 19:46:00+00	4
70	26	REGISTRO	\N	\N	\N	\N	\N	\N	2026-05-12	2026-04-28 12:38:00+00	3
71	27	REGISTRO	\N	\N	\N	\N	\N	\N	2026-05-15	2026-05-05 12:28:00+00	3
72	27	ADJUNTO_AGREGADO	\N	\N	\N	6	\N	\N	\N	2026-05-05 12:32:00+00	3
73	27	ACTUACION	2026-05-08	Se reunieron las cifras de titulados y eventos.	\N	\N	\N	\N	\N	2026-05-08 15:41:00+00	3
74	28	REGISTRO	\N	\N	\N	\N	\N	\N	2026-05-22	2026-05-12 18:14:00+00	3
75	28	ADJUNTO_AGREGADO	\N	\N	\N	7	\N	\N	\N	2026-05-12 18:15:00+00	3
76	29	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-05-14 20:25:00+00	3
77	27	RELACION_REGISTRADA	\N	\N	\N	\N	29	\N	\N	2026-05-14 20:27:00+00	3
78	29	RELACION_REGISTRADA	\N	\N	\N	\N	27	\N	\N	2026-05-14 20:27:00+00	3
79	27	ACTUACION	2026-05-14	Se envían los indicadores del primer trimestre.	\N	\N	\N	\N	\N	2026-05-14 20:31:00+00	3
80	27	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-05-15	\N	2026-05-14 20:34:00+00	3
81	30	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-05-14 20:36:00+00	3
82	26	REITERATIVA_REGISTRADA	\N	\N	\N	\N	30	\N	\N	2026-05-14 20:36:00+00	3
83	31	REGISTRO	\N	\N	\N	\N	\N	\N	2026-05-29	2026-05-19 13:56:00+00	4
84	28	RESPUESTA_EXTERNA	2026-05-20	Aprueban la propuesta sin observaciones.	Vicedecanato FICCT	\N	\N	\N	\N	2026-05-20 13:59:00+00	3
85	26	RESPUESTA_EXTERNA	2026-05-22	Programan el mantenimiento para la última semana de mayo.	Dirección Administrativa y Financiera	\N	\N	\N	\N	2026-05-22 13:50:00+00	3
86	31	ACTUACION	2026-05-25	Reunión de coordinación entre ambas direcciones.	\N	\N	\N	\N	\N	2026-05-25 17:37:00+00	3
87	32	REGISTRO	\N	\N	\N	\N	\N	\N	2026-06-05	2026-05-26 17:39:00+00	3
88	33	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-05-29 16:43:00+00	4
89	31	RELACION_REGISTRADA	\N	\N	\N	\N	33	\N	\N	2026-05-29 16:45:00+00	4
90	33	RELACION_REGISTRADA	\N	\N	\N	\N	31	\N	\N	2026-05-29 16:45:00+00	4
91	31	ACTUACION	2026-05-29	Se acuerdan dos grupos compartidos.	\N	\N	\N	\N	\N	2026-05-29 16:46:00+00	4
92	31	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-05-29	\N	2026-05-29 16:47:00+00	4
93	34	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-06-02 13:10:00+00	3
94	32	RESPUESTA_EXTERNA	2026-06-02	Habilitan el acceso para 12 docentes.	Biblioteca Facultativa	\N	34	\N	\N	2026-06-02 13:13:00+00	3
95	35	REGISTRO	\N	\N	\N	\N	\N	\N	2026-06-12	2026-06-03 12:22:00+00	3
96	36	REGISTRO	\N	\N	\N	\N	\N	\N	2026-06-17	2026-06-10 16:01:00+00	3
97	37	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-06-11 14:32:00+00	3
98	35	RELACION_REGISTRADA	\N	\N	\N	\N	37	\N	\N	2026-06-11 14:35:00+00	3
99	37	RELACION_REGISTRADA	\N	\N	\N	\N	35	\N	\N	2026-06-11 14:35:00+00	3
100	35	ACTUACION	2026-06-11	Se entrega el informe consolidado de avance.	\N	\N	\N	\N	\N	2026-06-11 14:37:00+00	3
101	35	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-06-12	\N	2026-06-11 14:39:00+00	3
102	36	RESPUESTA_EXTERNA	2026-06-12	Confirman la habilitación de las mesas.	Centro de Procesamiento de Datos	\N	\N	\N	\N	2026-06-12 17:26:00+00	3
103	38	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-06-17 16:24:00+00	4
104	38	ADJUNTO_AGREGADO	\N	\N	\N	8	\N	\N	\N	2026-06-17 16:25:00+00	4
105	38	ACTUACION	2026-06-18	Plazos publicados. Se abrirán las temporadas de recepción.	\N	\N	\N	\N	\N	2026-06-18 13:30:00+00	2
106	39	REGISTRO	\N	\N	\N	\N	\N	\N	2026-07-08	2026-06-24 18:38:00+00	3
107	39	ACTUACION	2026-06-30	Se adjuntó la cotización de tres proveedores.	\N	\N	\N	\N	\N	2026-06-30 17:26:00+00	2
108	40	REGISTRO	\N	\N	\N	\N	\N	\N	2026-07-10	2026-07-01 17:26:00+00	3
109	41	REGISTRO	\N	\N	\N	\N	\N	\N	2026-07-15	2026-07-08 12:58:00+00	3
110	42	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-07-09 16:55:00+00	3
111	40	RELACION_REGISTRADA	\N	\N	\N	\N	42	\N	\N	2026-07-09 16:59:00+00	3
112	42	RELACION_REGISTRADA	\N	\N	\N	\N	40	\N	\N	2026-07-09 16:59:00+00	3
113	40	ACTUACION	2026-07-09	Se envía el informe con listas de seis eventos.	\N	\N	\N	\N	\N	2026-07-09 17:01:00+00	3
114	40	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-07-10	\N	2026-07-09 17:03:00+00	3
115	43	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-07-14 19:16:00+00	3
116	41	RELACION_REGISTRADA	\N	\N	\N	\N	43	\N	\N	2026-07-14 19:20:00+00	3
117	43	RELACION_REGISTRADA	\N	\N	\N	\N	41	\N	\N	2026-07-14 19:20:00+00	3
118	41	ACTUACION	2026-07-14	La Dirección amplía el plazo una semana.	\N	\N	\N	\N	\N	2026-07-14 19:21:00+00	3
119	41	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-07-15	\N	2026-07-14 19:25:00+00	3
120	44	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-07-14 19:29:00+00	3
121	39	RESPUESTA_EXTERNA	2026-07-14	Orden de compra emitida.	Dirección Administrativa y Financiera	\N	44	\N	\N	2026-07-14 19:30:00+00	3
122	45	REGISTRO	\N	\N	\N	\N	\N	\N	2026-07-24	2026-07-15 18:16:00+00	4
123	45	ADJUNTO_AGREGADO	\N	\N	\N	9	\N	\N	\N	2026-07-15 18:17:00+00	4
124	46	REGISTRO	\N	\N	\N	\N	\N	\N	2026-07-31	2026-07-22 18:58:00+00	3
125	46	CORRECCION	\N	Se transcribió mal la unidad al registrar el oficio.	\N	\N	\N	\N	\N	2026-07-23 15:22:00+00	3
126	45	RESPUESTA_EXTERNA	2026-07-23	Aprueban la oferta y piden revisar un grupo con capacidad alta.	Vicedecanato FICCT	\N	\N	\N	\N	2026-07-23 20:00:00+00	4
127	46	ACTUACION	2026-07-27	Se incluyó el proyector en el requerimiento de compras.	\N	\N	\N	\N	\N	2026-07-27 19:37:00+00	3
128	47	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-07-29 17:45:00+00	3
129	47	ACTUACION	2026-07-30	Cronograma difundido a los estudiantes.	\N	\N	\N	\N	\N	2026-07-30 12:28:00+00	2
130	48	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-07-31 17:25:00+00	3
131	46	RELACION_REGISTRADA	\N	\N	\N	\N	48	\N	\N	2026-07-31 17:28:00+00	3
132	48	RELACION_REGISTRADA	\N	\N	\N	\N	46	\N	\N	2026-07-31 17:28:00+00	3
133	46	ACTUACION	2026-07-31	Se autoriza el préstamo de un proyector.	\N	\N	\N	\N	\N	2026-07-31 17:30:00+00	3
134	46	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-07-31	\N	2026-07-31 17:31:00+00	3
135	49	REGISTRO	\N	\N	\N	\N	\N	\N	2026-08-12	2026-08-04 17:02:00+00	3
136	50	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-08-10 16:33:00+00	3
137	49	RELACION_REGISTRADA	\N	\N	\N	\N	50	\N	\N	2026-08-10 16:34:00+00	3
138	50	RELACION_REGISTRADA	\N	\N	\N	\N	49	\N	\N	2026-08-10 16:34:00+00	3
139	49	ACTUACION	2026-08-10	Se confirman cuatro plazas.	\N	\N	\N	\N	\N	2026-08-10 16:37:00+00	3
140	49	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-08-12	\N	2026-08-10 16:40:00+00	3
141	51	REGISTRO	\N	\N	\N	\N	\N	\N	2026-08-17	2026-08-11 18:10:00+00	4
142	52	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-08-17 14:58:00+00	4
143	51	RESPUESTA_EXTERNA	2026-08-17	Autorizan la suplencia hasta fin de semestre.	Vicedecanato FICCT	\N	52	\N	\N	2026-08-17 15:01:00+00	4
144	53	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-08-18 13:11:00+00	3
145	53	ADJUNTO_AGREGADO	\N	\N	\N	10	\N	\N	\N	2026-08-18 13:15:00+00	3
146	53	ACTUACION	2026-08-20	Se notificó al docente responsable.	\N	\N	\N	\N	\N	2026-08-20 20:03:00+00	2
147	54	REGISTRO	\N	\N	\N	\N	\N	\N	2026-09-04	2026-08-25 20:01:00+00	3
148	55	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-09-02 15:39:00+00	3
149	54	RELACION_REGISTRADA	\N	\N	\N	\N	55	\N	\N	2026-09-02 15:43:00+00	3
150	55	RELACION_REGISTRADA	\N	\N	\N	\N	54	\N	\N	2026-09-02 15:43:00+00	3
151	54	ACTUACION	2026-09-02	Se remite el detalle de ejecución.	\N	\N	\N	\N	\N	2026-09-02 15:47:00+00	3
152	54	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-09-04	\N	2026-09-02 15:51:00+00	3
153	56	REGISTRO	\N	\N	\N	\N	\N	\N	2026-09-09	2026-09-02 17:19:00+00	3
154	56	RESPUESTA_EXTERNA	2026-09-07	Confirman la reserva.	Jefatura de Laboratorios	\N	\N	\N	\N	2026-09-07 14:31:00+00	3
155	57	REGISTRO	\N	\N	\N	\N	\N	\N	2026-09-30	2026-09-09 14:56:00+00	4
156	57	ADJUNTO_AGREGADO	\N	\N	\N	11	\N	\N	\N	2026-09-09 14:59:00+00	4
157	57	ACTUACION	2026-09-16	Se conformó la comisión curricular.	\N	\N	\N	\N	\N	2026-09-16 16:15:00+00	3
158	58	REGISTRO	\N	\N	\N	\N	\N	\N	2026-09-22	2026-09-16 18:51:00+00	3
159	58	ACTUACION	2026-09-18	Reunión con el docente y los delegados del grupo.	\N	\N	\N	\N	\N	2026-09-18 13:09:00+00	3
160	59	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-09-21 13:00:00+00	3
161	58	RELACION_REGISTRADA	\N	\N	\N	\N	59	\N	\N	2026-09-21 13:02:00+00	3
162	59	RELACION_REGISTRADA	\N	\N	\N	\N	58	\N	\N	2026-09-21 13:02:00+00	3
163	58	ACTUACION	2026-09-21	Se mantiene el horario original.	\N	\N	\N	\N	\N	2026-09-21 13:04:00+00	3
164	58	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-09-22	\N	2026-09-21 13:06:00+00	3
165	60	REGISTRO	\N	\N	\N	\N	\N	\N	2026-10-05	2026-09-23 19:21:00+00	3
166	61	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-09-29 20:04:00+00	4
167	57	RELACION_REGISTRADA	\N	\N	\N	\N	61	\N	\N	2026-09-29 20:08:00+00	4
168	61	RELACION_REGISTRADA	\N	\N	\N	\N	57	\N	\N	2026-09-29 20:08:00+00	4
169	57	ACTUACION	2026-09-29	Se envía el cronograma de trabajo de la comisión.	\N	\N	\N	\N	\N	2026-09-29 20:09:00+00	4
170	57	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-09-30	\N	2026-09-29 20:13:00+00	4
171	62	REGISTRO	\N	\N	\N	\N	\N	\N	2026-10-09	2026-09-30 16:51:00+00	3
172	63	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-10-05 12:04:00+00	3
173	60	RESPUESTA_EXTERNA	2026-10-05	Confirman el registro de los cambios.	Registro y Admisiones	\N	63	\N	\N	2026-10-05 12:05:00+00	3
174	64	REGISTRO	\N	\N	\N	\N	\N	\N	2026-10-16	2026-10-07 18:01:00+00	4
175	65	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-10-12 17:04:00+00	3
176	62	REITERATIVA_REGISTRADA	\N	\N	\N	\N	65	\N	\N	2026-10-12 17:04:00+00	3
177	66	REGISTRO	\N	\N	\N	\N	\N	\N	2026-10-23	2026-10-14 19:52:00+00	3
178	66	ADJUNTO_AGREGADO	\N	\N	\N	12	\N	\N	\N	2026-10-14 19:54:00+00	3
179	67	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-10-14 20:05:00+00	4
180	64	RELACION_REGISTRADA	\N	\N	\N	\N	67	\N	\N	2026-10-14 20:08:00+00	4
181	67	RELACION_REGISTRADA	\N	\N	\N	\N	64	\N	\N	2026-10-14 20:08:00+00	4
182	64	ACTUACION	2026-10-14	Se remite la propuesta de tribunales.	\N	\N	\N	\N	\N	2026-10-14 20:10:00+00	4
183	64	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-10-16	\N	2026-10-14 20:11:00+00	4
184	68	REGISTRO	\N	\N	\N	\N	\N	\N	2026-10-30	2026-10-21 13:25:00+00	3
185	66	ACTUACION	2026-10-22	Vicedecanato observó el cruce de un docente. Se prepara una versión corregida.	\N	\N	\N	\N	\N	2026-10-22 19:38:00+00	3
186	68	ACTUACION	2026-10-26	Se notificó a los cinco docentes de la lista.	\N	\N	\N	\N	\N	2026-10-26 15:40:00+00	2
187	69	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-10-28 15:39:00+00	3
188	66	RESPUESTA_EXTERNA	2026-11-03	Aprueban la versión corregida.	Vicedecanato FICCT	\N	\N	\N	\N	2026-11-03 13:27:00+00	3
189	70	REGISTRO	\N	\N	\N	\N	\N	\N	2026-11-18	2026-11-04 19:18:00+00	4
190	70	ADJUNTO_AGREGADO	\N	\N	\N	13	\N	\N	\N	2026-11-04 19:21:00+00	4
191	70	ACTUACION	2026-11-09	Se entregó el informe técnico de baja.	\N	\N	\N	\N	\N	2026-11-09 15:49:00+00	3
192	71	REGISTRO	\N	\N	\N	\N	\N	\N	2026-11-20	2026-11-10 20:29:00+00	3
193	72	REGISTRO	\N	\N	\N	\N	\N	\N	2026-11-27	2026-11-13 13:00:00+00	3
194	73	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-11-17 18:18:00+00	3
195	73	ADJUNTO_AGREGADO	\N	\N	\N	14	\N	\N	\N	2026-11-17 18:22:00+00	3
196	73	ACTUACION	2026-11-18	Cronograma enviado a todos los docentes.	\N	\N	\N	\N	\N	2026-11-18 19:43:00+00	3
197	74	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-11-19 14:53:00+00	3
198	71	RELACION_REGISTRADA	\N	\N	\N	\N	74	\N	\N	2026-11-19 14:55:00+00	3
199	74	RELACION_REGISTRADA	\N	\N	\N	\N	71	\N	\N	2026-11-19 14:55:00+00	3
200	71	ACTUACION	2026-11-19	Se remite la propuesta con cinco materias.	\N	\N	\N	\N	\N	2026-11-19 14:56:00+00	3
201	71	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-11-20	\N	2026-11-19 15:00:00+00	3
202	75	REGISTRO	\N	\N	\N	\N	\N	\N	2026-12-04	2026-11-20 20:23:00+00	4
203	76	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-11-23 19:28:00+00	4
204	70	REITERATIVA_REGISTRADA	\N	\N	\N	\N	76	\N	\N	2026-11-23 19:28:00+00	4
205	75	ACTUACION	2026-11-24	Se entregó la lista de asistencia firmada.	\N	\N	\N	\N	\N	2026-11-24 12:46:00+00	2
206	77	REGISTRO	\N	\N	\N	\N	\N	\N	2026-12-02	2026-11-24 14:09:00+00	3
207	78	REGISTRO	\N	\N	\N	\N	\N	\N	2026-12-11	2026-11-27 16:33:00+00	3
208	78	ADJUNTO_AGREGADO	\N	\N	\N	15	\N	\N	\N	2026-11-27 16:35:00+00	3
209	77	ACTUACION	2026-11-27	Se reunieron las cartas de los estudiantes interesados.	\N	\N	\N	\N	\N	2026-11-27 19:06:00+00	3
210	79	REGISTRO	\N	\N	\N	\N	\N	\N	2026-12-18	2026-12-01 15:23:00+00	3
211	79	ADJUNTO_AGREGADO	\N	\N	\N	16	\N	\N	\N	2026-12-01 15:24:00+00	3
212	80	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-12-02 17:35:00+00	3
213	77	RELACION_REGISTRADA	\N	\N	\N	\N	80	\N	\N	2026-12-02 17:36:00+00	3
214	80	RELACION_REGISTRADA	\N	\N	\N	\N	77	\N	\N	2026-12-02 17:36:00+00	3
215	77	ACTUACION	2026-12-02	Se autoriza la mesa extraordinaria.	\N	\N	\N	\N	\N	2026-12-02 17:38:00+00	3
216	77	SEGUIMIENTO_ACTUALIZADO	\N	\N	\N	\N	\N	2026-12-02	\N	2026-12-02 17:41:00+00	3
217	78	ACTUACION	2026-12-02	Vicedecanato pidió ampliar un grupo de Programación II.	\N	\N	\N	\N	\N	2026-12-02 18:08:00+00	2
218	81	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-12-03 14:08:00+00	4
219	81	ACTUACION	2026-12-04	Temporada de recepción abierta hasta el 23 de diciembre.	\N	\N	\N	\N	\N	2026-12-04 14:17:00+00	2
220	79	ACTUACION	2026-12-07	Se solicitaron los avances finales a los responsables.	\N	\N	\N	\N	\N	2026-12-07 14:55:00+00	2
221	82	REGISTRO	\N	\N	\N	\N	\N	\N	2026-12-21	2026-12-07 15:56:00+00	3
222	83	REGISTRO	\N	\N	\N	\N	\N	\N	2026-12-16	2026-12-09 16:52:00+00	3
223	84	REGISTRO	\N	\N	\N	\N	\N	\N	2026-12-22	2026-12-10 12:19:00+00	3
224	85	REGISTRO	\N	\N	\N	\N	\N	\N	\N	2026-12-11 20:11:00+00	4
\.


--
-- Data for Name: correspondencia_adjunto; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.correspondencia_adjunto (id, correspondencia_id, nombre_original, formato, tipo_contenido, tamano_bytes, sha256, clave_almacenamiento, cargado_en, cargado_por_id) FROM stdin;
1	1	calendario-academico-de-la-gestion-2026.pdf	PDF	application/pdf	68346	84536057409a1daf19a0b5b52f6e1a4f60acaf7a148a3ec264f15a1b6c441b7d	f3/f3f837ab-5ec3-4ffa-948a-0e5e85c7ae0f	2026-02-04 13:36:00+00	3
2	3	cronograma-para-la-elaboracion-del-poa-reformulado.pdf	PDF	application/pdf	70842	b744ed3ecd59e5f5f64e6571690ce71d2b00783f7d13b18de141407cd7b30b7b	01/01a9e5c0-9cb4-47ba-83d5-069e310f092a	2026-02-09 15:34:00+00	3
3	4	remision-de-la-oferta-academica-1-2026-para-aproba.pdf	PDF	application/pdf	72468	5414e9e16f39716383c9ed577a08fa423894519ab7be200a44e860ac2b51d2c9	0b/0bee89de-cbfa-481f-ab8a-dd361ac0a2fe	2026-02-11 19:41:00+00	4
4	12	observaciones-a-expedientes-de-cambio-de-carrera.jpg	JPEG	image/jpeg	63986	c9a682a77e6d64742d69a8990a3338f5d0d5f322fa2b5a589f70c6debd409e61	fc/fc606d88-d776-428a-8a82-430562385299	2026-03-03 16:44:00+00	4
5	16	solicitud-de-designacion-de-docentes-interinos.pdf	PDF	application/pdf	71818	3a007fa1d45b17431310f1563a92fea584af6726e982d804cc66f848bb26bf60	e3/e303173d-cb1b-4437-8e4c-9045901fcf49	2026-03-17 12:49:00+00	3
6	27	solicitud-de-indicadores-de-gestion-del-primer-tri.pdf	PDF	application/pdf	69721	867c2fd42096e2cba40b860d31ab4d509a213fa687bef77f2b9b60c251300521	e3/e3912356-c68c-4623-aeda-ab0f8f1ab3a7	2026-05-05 12:32:00+00	3
7	28	propuesta-de-mesas-examinadoras-1-2026.pdf	PDF	application/pdf	73248	3860de8b7820689f2417d3570973db1641f237e59a6924fe34ea04e082f6df03	88/88b62ef3-682f-4fc9-a530-0b4517e876f7	2026-05-12 18:15:00+00	3
8	38	plazos-de-cambio-de-carrera-y-traspaso-para-2-2026.pdf	PDF	application/pdf	69085	9c08dcac9dc26592c6e5c05e0540889f4286c961a56c7ff76c5a2cdb371f46db	38/38872739-b67f-4b9d-807e-5d65e7b43056	2026-06-17 16:25:00+00	4
9	45	remision-de-la-oferta-academica-2-2026-para-aproba.pdf	PDF	application/pdf	72731	243d4d3c47e696699cde18c32946220466d8ed15d1c035603ec107dcb20d53cb	02/027b12de-64df-4f79-b1fc-393e5b657b2f	2026-07-15 18:17:00+00	4
10	53	resultados-de-la-convocatoria-de-investigacion.pdf	PDF	application/pdf	69054	427a4f091f8ad2fe141b20069c9233411018d4cab28ccf639b0bb27d88f7a939	2b/2b0eabff-1142-403f-8c0f-e0b882e8f066	2026-08-18 13:15:00+00	3
11	57	actualizacion-del-plan-de-estudios.pdf	PDF	application/pdf	68608	d50f7d79eb8b84b9d0b5c9c365b2158b1dd3727f88ac178033b60c3d6ed3d322	9c/9c5ef4f7-8ea5-432a-8db6-96954fd62f67	2026-09-09 14:59:00+00	4
12	66	propuesta-de-mesas-examinadoras-2-2026.pdf	PDF	application/pdf	72744	92337ed458c2b41e953f8b02e2e833230e57c001a0632a40e13eb2f536d3f288	ff/ff5944d8-fe2b-423f-ac06-8c187eb56d2b	2026-10-14 19:54:00+00	3
13	70	solicitud-de-reposicion-de-proyectores.pdf	PDF	application/pdf	72377	1ec47237482ee201bd4609090891f5a71e139bba28029a4e51cd1ee916bbbd51	a6/a640c340-a979-4957-9a96-a045859f1646	2026-11-04 19:21:00+00	4
14	73	cronograma-de-cierre-de-actas-2-2026.pdf	PDF	application/pdf	67969	0d3fe981d9869f0791ba8b39bff221035f9a42783f7004d45305da67a845841b	68/68a668ee-1276-473f-a3c9-e9da52055097	2026-11-17 18:22:00+00	3
15	78	remision-de-la-oferta-academica-1-2027-para-aproba.pdf	PDF	application/pdf	72743	beff901cec7fa16829f0c99640997c0fceaacc7ec49e1756ceae5c6dbcd713a4	79/79f60d87-3d8c-466b-8d01-08a3f71e57d7	2026-11-27 16:35:00+00	3
16	79	evaluacion-del-poa-2026-y-formulacion-2027.pdf	PDF	application/pdf	69122	f9a1c48a4d318c86345f547951c40f28bcb74422ac52215029bf8f01e6a4f205	78/780faff6-1413-4ccd-9304-6d1789e09002	2026-12-01 15:24:00+00	3
\.


--
-- Data for Name: correspondencia_correccion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.correspondencia_correccion (id, correspondencia_id, actuacion_id, campo, valor_anterior, valor_nuevo, motivo, corregido_en, corregido_por_id) FROM stdin;
1	20	54	UNIDAD_RELACIONADA	Dirección Administrativa y Financiera	Dirección Administrativa y Financiera (Activos Fijos)	Se transcribió mal la unidad al registrar el oficio.	2026-04-02 15:29:00+00	3
2	46	125	UNIDAD_RELACIONADA	Jefatura de Laboratorios	Jefatura de Laboratorios FICCT	Se transcribió mal la unidad al registrar el oficio.	2026-07-23 15:22:00+00	3
\.


--
-- Data for Name: correspondencia_relacion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.correspondencia_relacion (id, origen_id, destino_id, tipo, registrado_en, registrado_por_id) FROM stdin;
1	5	2	RELACIONADA_CON	2026-02-13 14:34:00+00	3
2	6	7	RELACIONADA_CON	2026-02-17 19:19:00+00	3
3	3	9	RELACIONADA_CON	2026-02-18 19:58:00+00	3
4	11	8	RELACIONADA_CON	2026-02-24 14:54:00+00	3
5	12	14	RELACIONADA_CON	2026-03-10 17:22:00+00	4
6	15	18	RELACIONADA_CON	2026-03-25 12:06:00+00	3
7	19	16	REITERATIVA_DE	2026-03-26 12:00:00+00	3
8	20	22	RELACIONADA_CON	2026-04-13 13:14:00+00	3
9	24	25	RELACIONADA_CON	2026-04-24 19:42:00+00	4
10	27	29	RELACIONADA_CON	2026-05-14 20:27:00+00	3
11	30	26	REITERATIVA_DE	2026-05-14 20:36:00+00	3
12	31	33	RELACIONADA_CON	2026-05-29 16:45:00+00	4
13	34	32	RELACIONADA_CON	2026-06-02 13:13:00+00	3
14	35	37	RELACIONADA_CON	2026-06-11 14:35:00+00	3
15	40	42	RELACIONADA_CON	2026-07-09 16:59:00+00	3
16	41	43	RELACIONADA_CON	2026-07-14 19:20:00+00	3
17	44	39	RELACIONADA_CON	2026-07-14 19:30:00+00	3
18	46	48	RELACIONADA_CON	2026-07-31 17:28:00+00	3
19	49	50	RELACIONADA_CON	2026-08-10 16:34:00+00	3
20	52	51	RELACIONADA_CON	2026-08-17 15:01:00+00	4
21	54	55	RELACIONADA_CON	2026-09-02 15:43:00+00	3
22	58	59	RELACIONADA_CON	2026-09-21 13:02:00+00	3
23	57	61	RELACIONADA_CON	2026-09-29 20:08:00+00	4
24	63	60	RELACIONADA_CON	2026-10-05 12:05:00+00	3
25	65	62	REITERATIVA_DE	2026-10-12 17:04:00+00	3
26	64	67	RELACIONADA_CON	2026-10-14 20:08:00+00	4
27	71	74	RELACIONADA_CON	2026-11-19 14:55:00+00	3
28	76	70	REITERATIVA_DE	2026-11-23 19:28:00+00	4
29	77	80	RELACIONADA_CON	2026-12-02 17:36:00+00	3
\.


--
-- Data for Name: cupo_referencia; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.cupo_referencia (id, periodo, materia, grupo, cupos_disponibles, origen, observacion, registrado_en, registrado_por_id) FROM stdin;
\.


--
-- Data for Name: cupo_tramite; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.cupo_tramite (id, periodo, tipo_tramite, cupos, origen, observacion, registrado_en, registrado_por_id) FROM stdin;
\.


--
-- Data for Name: docente; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.docente (id, nombre_completo, identificador, registrado_en, registrado_por_id) FROM stdin;
1	Urquiza Moreno Denisse	4100	2026-02-03 12:14:00+00	2
2	Landívar Choque Carolina	4107	2026-02-03 12:18:00+00	2
3	Parada Céspedes Yesenia	4114	2026-02-03 12:20:00+00	2
4	Terrazas Durán Joaquín Rafael	4121	2026-02-03 12:21:00+00	2
5	Melgar Peinado Irene	4128	2026-02-03 12:25:00+00	2
6	Choque Landívar Melany	4135	2026-02-03 12:29:00+00	2
7	Melgar Ibáñez Fabricio José	4142	2026-02-03 12:31:00+00	2
8	Mamani Egüez Tomás	4149	2026-02-03 12:32:00+00	2
9	Durán Choque Cristian Andrés	4156	2026-02-03 12:36:00+00	2
10	Céspedes Flores Nicolás Miguel	4163	2026-02-03 12:40:00+00	2
11	Durán Ibáñez Wálter José	4170	2026-02-03 12:43:00+00	2
12	Flores Ribera Tatiana	4177	2026-02-03 12:47:00+00	2
13	Flores Zabala Fabiola	4184	2026-02-03 12:48:00+00	2
14	Zabala Balcázar Tatiana	4191	2026-02-03 12:52:00+00	2
15	Flores Heredia Pablo	4198	2026-02-03 12:55:00+00	2
16	Hurtado Franco Erick Luis	4205	2026-02-03 12:56:00+00	2
17	Guzmán Choque Daniela Cecilia	4212	2026-02-03 12:57:00+00	2
18	Durán Ortiz Camila María	4219	2026-02-03 13:01:00+00	2
19	Hurtado Egüez Erick	4226	2026-02-03 13:05:00+00	2
20	Justiniano Gutiérrez Ernesto	4233	2026-02-03 13:06:00+00	2
21	Peinado Saucedo Yesenia Belén	4240	2026-02-03 13:09:00+00	2
22	Ribera Flores Gabriela del Carmen	4247	2026-02-03 13:12:00+00	2
23	Vaca Roca Bruno	4254	2026-02-03 13:13:00+00	2
24	Vaca Balcázar Dante Enrique	4261	2026-02-03 13:15:00+00	2
25	Egüez Balcázar Jhonatan Luis	4268	2026-02-03 13:16:00+00	2
26	Durán Yabeta Iván Enrique	4275	2026-02-03 13:17:00+00	2
27	Velarde Landívar Diego	4282	2026-02-03 13:18:00+00	2
28	Yabeta Zabala Adrián	4289	2026-02-03 13:22:00+00	2
29	Saucedo Aguilera Erick Luis	4296	2026-02-03 13:23:00+00	2
30	Arteaga Núñez Silvana Paola	4303	2026-02-03 13:27:00+00	2
31	Roca Parada Tatiana Cecilia	4310	2026-02-03 13:28:00+00	2
32	Saucedo Núñez Daniela	4317	2026-02-03 13:29:00+00	2
33	Zabala Encinas Gabriela	4324	2026-02-03 13:33:00+00	2
34	Quiroga Zabala Nicolás	4331	2026-02-03 13:34:00+00	2
35	Salvatierra Ibáñez Camilo David	4338	2026-02-03 13:38:00+00	2
36	Cuéllar Saucedo Limbert Javier	4345	2026-02-03 13:39:00+00	2
37	Heredia Oliva Alejandra	4352	2026-02-03 13:41:00+00	2
38	Limpias Landívar Olivia Belén	4359	2026-02-03 13:42:00+00	2
39	Limpias Urquiza Tomás Miguel	4366	2026-02-03 13:44:00+00	2
40	Arteaga Choque Camila Cecilia	4373	2026-02-03 13:46:00+00	2
41	Aguilera Mamani Beatriz Luz	4380	2026-02-03 13:48:00+00	2
42	Yabeta Durán Ernesto Enrique	4387	2026-02-03 13:52:00+00	2
43	Limpias Yabeta Gonzalo	4394	2026-02-03 13:53:00+00	2
44	Terrazas Céspedes Bruno	4401	2026-02-03 13:54:00+00	2
45	Parada Tórrez Ignacio David	4408	2026-02-03 13:57:00+00	2
46	Aguilera Moreno Jhonatan Enrique	4415	2026-02-03 13:58:00+00	2
47	Moreno Céspedes Ivana Sofía	4422	2026-02-03 14:01:00+00	2
48	Franco Aguilera Cristian José	4429	2026-02-03 14:04:00+00	2
49	Peinado Heredia Denisse Luz	4436	2026-02-03 14:05:00+00	2
50	Aguilera Cuéllar Vicente José	4443	2026-02-03 14:08:00+00	2
51	Flores Vaca Ernesto David	4450	2026-02-03 14:11:00+00	2
52	Balcázar Limpias Franco	4457	2026-02-03 14:13:00+00	2
53	Roca Franco Alejandra	4601	2026-03-06 12:51:00+00	1
54	Ibáñez Terrazas Tomás Andrés	4602	2026-03-06 12:54:00+00	1
55	Mamani Guzmán Wálter	4609	2026-07-31 16:46:00+00	1
56	Saucedo Ribera Camila Isabel	4610	2026-07-31 16:52:00+00	1
\.


--
-- Data for Name: docente_datos; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.docente_datos (id, docente_id, correo_institucional, categoria, fuente, registrado_en, registrado_por_id) FROM stdin;
1	1	denisse.urquiza46@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:14:00+00	2
2	2	carolina.landivar97@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:18:00+00	2
3	3	yesenia.parada10@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:20:00+00	2
4	4	joaquin.terrazas38@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 12:21:00+00	2
5	5	irene.melgar22@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 12:25:00+00	2
6	6	melany.choque75@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:29:00+00	2
7	7	fabricio.melgar38@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:31:00+00	2
8	8	tomas.mamani16@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:32:00+00	2
9	9	cristian.duran78@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 12:36:00+00	2
10	10	nicolas.cespedes84@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 12:40:00+00	2
11	11	walter.duran12@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:43:00+00	2
12	12	tatiana.flores86@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:47:00+00	2
13	13	fabiola.flores42@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:48:00+00	2
14	14	tatiana.zabala77@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 12:52:00+00	2
15	15	pablo.flores92@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 12:55:00+00	2
16	16	erick.hurtado38@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:56:00+00	2
17	17	daniela.guzman32@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 12:57:00+00	2
18	18	camila.duran88@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:01:00+00	2
19	19	erick.hurtado39@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 13:05:00+00	2
20	20	ernesto.justiniano30@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 13:06:00+00	2
21	21	yesenia.peinado56@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:09:00+00	2
22	22	gabriela.ribera86@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:12:00+00	2
23	23	bruno.vaca98@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:13:00+00	2
24	24	dante.vaca75@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 13:15:00+00	2
25	25	jhonatan.eguez17@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 13:16:00+00	2
26	26	ivan.duran73@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:17:00+00	2
27	27	diego.velarde86@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:18:00+00	2
28	28	adrian.yabeta76@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:22:00+00	2
29	29	erick.saucedo62@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 13:23:00+00	2
30	30	silvana.arteaga19@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 13:27:00+00	2
31	31	tatiana.roca69@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:28:00+00	2
32	32	daniela.saucedo41@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:29:00+00	2
33	33	gabriela.zabala79@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:33:00+00	2
34	34	nicolas.quiroga30@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 13:34:00+00	2
35	35	camilo.salvatierra29@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 13:38:00+00	2
36	36	limbert.cuellar76@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:39:00+00	2
37	37	alejandra.heredia55@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:41:00+00	2
38	38	olivia.limpias16@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:42:00+00	2
39	39	tomas.limpias14@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 13:44:00+00	2
40	40	camila.arteaga44@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 13:46:00+00	2
41	41	beatriz.aguilera46@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:48:00+00	2
42	42	ernesto.yabeta54@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:52:00+00	2
43	43	gonzalo.limpias64@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:53:00+00	2
44	44	bruno.terrazas65@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 13:54:00+00	2
45	45	ignacio.parada74@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 13:57:00+00	2
46	46	jhonatan.aguilera43@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 13:58:00+00	2
47	47	ivana.moreno68@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 14:01:00+00	2
48	48	cristian.franco35@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 14:04:00+00	2
49	49	denisse.peinado25@docentes.example	INTERINO	Plantel docente de la gestión 2026	2026-02-03 14:05:00+00	2
50	50	vicente.aguilera39@docentes.example	INVITADO	Plantel docente de la gestión 2026	2026-02-03 14:08:00+00	2
51	51	ernesto.flores90@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 14:11:00+00	2
52	52	franco.balcazar34@docentes.example	TITULAR	Plantel docente de la gestión 2026	2026-02-03 14:13:00+00	2
53	53	alejandra.roca41@docentes.example	INVITADO	Resultado de la convocatoria docente 1-2026	2026-03-06 12:51:00+00	1
54	54	tomas.ibanez31@docentes.example	INVITADO	Resultado de la convocatoria docente 1-2026	2026-03-06 12:54:00+00	1
55	4	joaquin.terrazas38@docentes.example	TITULAR	Resultado del examen de competencia 2026	2026-07-20 17:44:00+00	2
56	14	tatiana.zabala77@docentes.example	TITULAR	Resultado del examen de competencia 2026	2026-07-20 17:45:00+00	2
57	55	walter.mamani44@docentes.example	INVITADO	Resultado de la convocatoria docente 2-2026	2026-07-31 16:46:00+00	1
58	56	camila.saucedo27@docentes.example	INVITADO	Resultado de la convocatoria docente 2-2026	2026-07-31 16:52:00+00	1
\.


--
-- Data for Name: docente_origen_postulacion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.docente_origen_postulacion (id, docente_id, postulacion_id, registrado_en, registrado_por_id) FROM stdin;
1	53	1	2026-03-06 12:51:00+00	1
2	54	2	2026-03-06 12:54:00+00	1
3	55	9	2026-07-31 16:46:00+00	1
4	56	10	2026-07-31 16:52:00+00	1
\.


--
-- Data for Name: docente_vigencia; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.docente_vigencia (id, docente_id, estado, desde, fuente, registrado_en, registrado_por_id) FROM stdin;
1	1	ACTIVO	2018-02-01	Plantel docente de la gestión 2026	2026-02-03 12:14:00+00	2
2	2	ACTIVO	2018-04-01	Plantel docente de la gestión 2026	2026-02-03 12:18:00+00	2
3	3	ACTIVO	2012-02-01	Plantel docente de la gestión 2026	2026-02-03 12:20:00+00	2
4	4	ACTIVO	2019-06-01	Plantel docente de la gestión 2026	2026-02-03 12:21:00+00	2
5	5	ACTIVO	2010-05-01	Plantel docente de la gestión 2026	2026-02-03 12:25:00+00	2
6	6	ACTIVO	2013-08-01	Plantel docente de la gestión 2026	2026-02-03 12:29:00+00	2
7	7	ACTIVO	2020-05-01	Plantel docente de la gestión 2026	2026-02-03 12:31:00+00	2
8	8	ACTIVO	2024-03-01	Plantel docente de la gestión 2026	2026-02-03 12:32:00+00	2
9	9	ACTIVO	2012-02-01	Plantel docente de la gestión 2026	2026-02-03 12:36:00+00	2
10	10	ACTIVO	2021-08-01	Plantel docente de la gestión 2026	2026-02-03 12:40:00+00	2
11	11	ACTIVO	2008-07-01	Plantel docente de la gestión 2026	2026-02-03 12:43:00+00	2
12	12	ACTIVO	2009-08-01	Plantel docente de la gestión 2026	2026-02-03 12:47:00+00	2
13	13	ACTIVO	2011-06-01	Plantel docente de la gestión 2026	2026-02-03 12:48:00+00	2
14	14	ACTIVO	2021-08-01	Plantel docente de la gestión 2026	2026-02-03 12:52:00+00	2
15	15	ACTIVO	2010-02-01	Plantel docente de la gestión 2026	2026-02-03 12:55:00+00	2
16	16	ACTIVO	2009-02-01	Plantel docente de la gestión 2026	2026-02-03 12:56:00+00	2
17	17	ACTIVO	2010-03-01	Plantel docente de la gestión 2026	2026-02-03 12:57:00+00	2
18	18	ACTIVO	2020-02-01	Plantel docente de la gestión 2026	2026-02-03 13:01:00+00	2
19	19	ACTIVO	2024-03-01	Plantel docente de la gestión 2026	2026-02-03 13:05:00+00	2
20	20	ACTIVO	2009-03-01	Plantel docente de la gestión 2026	2026-02-03 13:06:00+00	2
21	21	ACTIVO	2025-02-01	Plantel docente de la gestión 2026	2026-02-03 13:09:00+00	2
22	22	ACTIVO	2023-03-01	Plantel docente de la gestión 2026	2026-02-03 13:12:00+00	2
23	23	ACTIVO	2013-03-01	Plantel docente de la gestión 2026	2026-02-03 13:13:00+00	2
24	24	ACTIVO	2020-04-01	Plantel docente de la gestión 2026	2026-02-03 13:15:00+00	2
25	25	ACTIVO	2022-08-01	Plantel docente de la gestión 2026	2026-02-03 13:16:00+00	2
26	26	ACTIVO	2023-05-01	Plantel docente de la gestión 2026	2026-02-03 13:17:00+00	2
27	27	ACTIVO	2011-03-01	Plantel docente de la gestión 2026	2026-02-03 13:18:00+00	2
28	28	ACTIVO	2019-03-01	Plantel docente de la gestión 2026	2026-02-03 13:22:00+00	2
29	29	ACTIVO	2014-02-01	Plantel docente de la gestión 2026	2026-02-03 13:23:00+00	2
30	30	ACTIVO	2011-07-01	Plantel docente de la gestión 2026	2026-02-03 13:27:00+00	2
31	31	ACTIVO	2025-06-01	Plantel docente de la gestión 2026	2026-02-03 13:28:00+00	2
32	32	ACTIVO	2021-08-01	Plantel docente de la gestión 2026	2026-02-03 13:29:00+00	2
33	33	ACTIVO	2022-08-01	Plantel docente de la gestión 2026	2026-02-03 13:33:00+00	2
34	34	ACTIVO	2025-02-01	Plantel docente de la gestión 2026	2026-02-03 13:34:00+00	2
35	35	ACTIVO	2017-08-01	Plantel docente de la gestión 2026	2026-02-03 13:38:00+00	2
36	36	ACTIVO	2014-04-01	Plantel docente de la gestión 2026	2026-02-03 13:39:00+00	2
37	37	ACTIVO	2012-07-01	Plantel docente de la gestión 2026	2026-02-03 13:41:00+00	2
38	38	ACTIVO	2019-03-01	Plantel docente de la gestión 2026	2026-02-03 13:42:00+00	2
39	39	ACTIVO	2014-03-01	Plantel docente de la gestión 2026	2026-02-03 13:44:00+00	2
40	40	ACTIVO	2023-08-01	Plantel docente de la gestión 2026	2026-02-03 13:46:00+00	2
41	41	ACTIVO	2015-03-01	Plantel docente de la gestión 2026	2026-02-03 13:48:00+00	2
42	42	ACTIVO	2020-05-01	Plantel docente de la gestión 2026	2026-02-03 13:52:00+00	2
43	43	ACTIVO	2022-04-01	Plantel docente de la gestión 2026	2026-02-03 13:53:00+00	2
44	44	ACTIVO	2017-04-01	Plantel docente de la gestión 2026	2026-02-03 13:54:00+00	2
45	45	ACTIVO	2021-07-01	Plantel docente de la gestión 2026	2026-02-03 13:57:00+00	2
46	46	ACTIVO	2011-03-01	Plantel docente de la gestión 2026	2026-02-03 13:58:00+00	2
47	47	ACTIVO	2008-08-01	Plantel docente de la gestión 2026	2026-02-03 14:01:00+00	2
48	48	ACTIVO	2018-08-01	Plantel docente de la gestión 2026	2026-02-03 14:04:00+00	2
49	49	ACTIVO	2008-07-01	Plantel docente de la gestión 2026	2026-02-03 14:05:00+00	2
50	50	ACTIVO	2010-03-01	Plantel docente de la gestión 2026	2026-02-03 14:08:00+00	2
51	51	ACTIVO	2021-06-01	Plantel docente de la gestión 2026	2026-02-03 14:11:00+00	2
52	52	ACTIVO	2008-08-01	Plantel docente de la gestión 2026	2026-02-03 14:13:00+00	2
53	53	ACTIVO	2026-03-06	Resultado de la convocatoria docente 1-2026	2026-03-06 12:51:00+00	1
54	54	ACTIVO	2026-03-06	Resultado de la convocatoria docente 1-2026	2026-03-06 12:54:00+00	1
55	51	INACTIVO	2026-07-20	Carta de renuncia del 17 de julio de 2026	2026-07-20 17:40:00+00	2
56	52	INACTIVO	2026-07-20	Resolución de jubilación 88/2026	2026-07-20 17:42:00+00	2
57	55	ACTIVO	2026-07-31	Resultado de la convocatoria docente 2-2026	2026-07-31 16:46:00+00	1
58	56	ACTIVO	2026-07-31	Resultado de la convocatoria docente 2-2026	2026-07-31 16:52:00+00	1
\.


--
-- Data for Name: evento; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.evento (id, nombre, tipo, fecha_inicio, fecha_fin, lugar_o_enlace, expositor, participantes_estimados, registrado_en, registrado_por_id) FROM stdin;
1	Seminario de metodología de la investigación	Seminario	2025-10-24	2025-10-25	Aula magna	Ing. Renato Siles Montenegro	60	2026-02-06 12:36:00+00	2
2	Semana de la tecnología 2025	Congreso	2025-09-22	2025-09-26	Auditorio de la facultad	Comisión organizadora de la carrera	180	2026-02-06 13:07:00+00	2
3	Curso corto de desarrollo móvil	Curso	2025-08-18	2025-08-22	Laboratorio 1	Dra. Miriam Calderón Tapia	28	2026-02-06 14:35:00+00	2
4	Feria de proyectos estudiantiles 2-2025	Feria	2025-11-28	2025-11-28	Patio central de la facultad	Comisión organizadora de la carrera	150	2026-02-06 14:39:00+00	2
5	Conferencia: datos abiertos para ciudades inteligentes	Conferencia	2025-05-16	2025-05-16	Auditorio de la facultad	MSc. Claudia Ferrufino Luján	85	2026-02-06 15:09:00+00	2
6	Feria de proyectos estudiantiles 1-2025	Feria	2025-06-20	2025-06-20	Patio central de la facultad	Comisión organizadora de la carrera	140	2026-02-06 18:33:00+00	2
7	Taller de introducción a Git y trabajo colaborativo	Taller	2025-04-11	2025-04-11	Laboratorio 2	Ing. Renato Siles Montenegro	32	2026-02-06 19:45:00+00	2
8	Jornada de inducción para nuevos estudiantes	Jornada	2026-02-27	2026-02-27	Auditorio de la facultad	Ing. Esteban Oropeza Vidal	120	2026-02-13 18:13:00+00	2
9	Taller de contenedores con Docker	Taller	2026-03-20	2026-03-20	Laboratorio 2	Dra. Miriam Calderón Tapia	30	2026-03-06 17:29:00+00	2
10	Conferencia: mujeres en la ingeniería de software	Conferencia	2026-03-27	2026-03-27	Auditorio de la facultad	Lic. Jorge Luis Antezana Roig	90	2026-03-13 17:50:00+00	2
11	Curso corto de análisis de datos con Python	Curso	2026-04-13	2026-04-17	Laboratorio 4	Ing. Renato Siles Montenegro	30	2026-03-30 18:38:00+00	2
12	Torneo interno de programación	Competencia	2026-05-08	2026-05-08	Laboratorio 2	Comisión organizadora de la carrera	48	2026-04-24 19:06:00+00	2
13	Seminario de ciberseguridad para pequeñas empresas	Seminario	2026-05-22	2026-05-23	https://reunion.example/ciberseguridad	Ing. Esteban Oropeza Vidal	70	2026-05-08 12:28:00+00	2
14	Feria de proyectos estudiantiles 1-2026	Feria	2026-06-19	2026-06-19	Patio central de la facultad	Comisión organizadora de la carrera	160	2026-06-05 16:35:00+00	2
15	Conferencia: pagos digitales y banca abierta	Conferencia	2026-07-03	2026-07-03	Auditorio de la facultad	Lic. Jorge Luis Antezana Roig	75	2026-06-19 13:26:00+00	2
16	Taller de pruebas automatizadas	Taller	2026-08-14	2026-08-14	Laboratorio 1	Ing. Renato Siles Montenegro	28	2026-07-31 12:48:00+00	2
17	Charla de orientación sobre modalidades de titulación	Charla	2026-08-28	2026-08-28	Aula magna	MSc. Claudia Ferrufino Luján	65	2026-08-14 17:16:00+00	2
18	Semana de la tecnología 2026	Congreso	2026-09-21	2026-09-25	Auditorio de la facultad	Comisión organizadora de la carrera	200	2026-09-07 16:49:00+00	2
19	Curso corto de arquitectura de software	Curso	2026-10-05	2026-10-09	Laboratorio 4	Dra. Miriam Calderón Tapia	26	2026-09-21 20:07:00+00	2
20	Seminario de investigación en sistemas	Seminario	2026-10-30	2026-10-31	Aula magna	Lic. Jorge Luis Antezana Roig	80	2026-10-16 16:03:00+00	2
21	Conferencia: agricultura de precisión con sensores	Conferencia	2026-11-13	2026-11-13	Auditorio de la facultad	Ing. Renato Siles Montenegro	70	2026-10-30 16:05:00+00	2
22	Feria de proyectos estudiantiles 2-2026	Feria	2026-11-27	2026-11-27	Patio central de la facultad	Comisión organizadora de la carrera	170	2026-11-13 14:46:00+00	2
23	Taller de redacción de perfiles de grado	Taller	2026-12-04	2026-12-04	Aula 12	Ing. Esteban Oropeza Vidal	35	2026-11-20 15:59:00+00	2
24	Curso de nivelación para nuevos estudiantes	Curso	2027-01-18	2027-01-29	Auditorio de la facultad	Comisión organizadora de la carrera	90	2026-11-30 16:05:00+00	2
\.


--
-- Data for Name: evento_documento; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.evento_documento (id, evento_id, tipo, participante_id, documento_id, registrado_en, registrado_por_id) FROM stdin;
1	4	LISTA_ASISTENCIA	\N	2	2026-02-09 14:12:00+00	3
2	5	LISTA_ASISTENCIA	\N	3	2026-02-09 15:02:00+00	3
3	3	LISTA_ASISTENCIA	\N	4	2026-02-09 15:26:00+00	3
4	3	CERTIFICADO	39	5	2026-02-09 15:28:00+00	3
5	3	CERTIFICADO	40	6	2026-02-09 15:29:00+00	3
6	6	LISTA_ASISTENCIA	\N	7	2026-02-09 19:26:00+00	3
7	2	LISTA_ASISTENCIA	\N	8	2026-02-09 20:47:00+00	3
8	2	CERTIFICADO	69	9	2026-02-09 20:48:00+00	3
9	2	CERTIFICADO	70	10	2026-02-09 20:52:00+00	3
10	7	LISTA_ASISTENCIA	\N	11	2026-02-09 21:17:00+00	3
11	1	LISTA_ASISTENCIA	\N	12	2026-02-09 22:00:00+00	3
12	1	CERTIFICADO	100	13	2026-02-09 22:02:00+00	3
13	1	CERTIFICADO	101	14	2026-02-09 22:03:00+00	3
14	8	LISTA_ASISTENCIA	\N	80	2026-03-02 21:43:00+00	3
15	9	LISTA_ASISTENCIA	\N	88	2026-03-23 12:36:00+00	3
16	10	LISTA_ASISTENCIA	\N	90	2026-03-30 20:39:00+00	3
17	11	LISTA_ASISTENCIA	\N	94	2026-04-20 18:28:00+00	3
18	11	CERTIFICADO	159	95	2026-04-20 18:32:00+00	3
19	11	CERTIFICADO	160	96	2026-04-20 18:35:00+00	3
20	12	LISTA_ASISTENCIA	\N	101	2026-05-11 21:23:00+00	3
21	13	LISTA_ASISTENCIA	\N	106	2026-05-25 13:02:00+00	3
22	13	CERTIFICADO	178	107	2026-05-25 13:03:00+00	3
23	13	CERTIFICADO	179	108	2026-05-25 13:05:00+00	3
24	14	LISTA_ASISTENCIA	\N	119	2026-06-22 19:47:00+00	3
25	15	LISTA_ASISTENCIA	\N	122	2026-07-06 21:15:00+00	3
26	16	LISTA_ASISTENCIA	\N	136	2026-08-17 16:50:00+00	3
27	17	LISTA_ASISTENCIA	\N	138	2026-08-31 19:10:00+00	3
28	18	LISTA_ASISTENCIA	\N	143	2026-09-28 13:17:00+00	3
29	18	CERTIFICADO	250	144	2026-09-28 13:18:00+00	3
30	18	CERTIFICADO	251	145	2026-09-28 13:19:00+00	3
31	19	LISTA_ASISTENCIA	\N	146	2026-10-12 19:42:00+00	3
32	19	CERTIFICADO	272	147	2026-10-12 19:46:00+00	3
33	19	CERTIFICADO	273	148	2026-10-12 19:50:00+00	3
34	20	LISTA_ASISTENCIA	\N	152	2026-11-02 20:59:00+00	3
35	20	CERTIFICADO	280	153	2026-11-02 21:02:00+00	3
36	20	CERTIFICADO	281	154	2026-11-02 21:06:00+00	3
37	21	LISTA_ASISTENCIA	\N	159	2026-11-16 12:48:00+00	3
38	22	LISTA_ASISTENCIA	\N	172	2026-11-30 13:09:00+00	3
39	23	LISTA_ASISTENCIA	\N	176	2026-12-07 14:51:00+00	3
\.


--
-- Data for Name: evento_participante; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.evento_participante (id, evento_id, nombre_completo, registro_universitario, correo, celular, registrado_en, registrado_por_id) FROM stdin;
1	4	Mariana Cecilia Tórrez Hurtado	\N	mariana.torrez32@correo.example	77738937	2026-02-09 13:17:00+00	3
2	4	Valeria Sofía Ribera Landívar	\N	valeria.ribera93@correo.example	\N	2026-02-09 13:18:00+00	4
3	4	Joaquín José Ribera Guzmán	225083067	joaquin.ribera87@correo.example	72061585	2026-02-09 13:22:00+00	4
4	4	Lorena Cuéllar Quiroga	224099568	lorena.cuellar52@correo.example	\N	2026-02-09 13:26:00+00	3
5	4	Ivana Céspedes Heredia	225012651	ivana.cespedes74@correo.example	\N	2026-02-09 13:29:00+00	4
6	4	Álvaro Cuéllar Zabala	224084188	alvaro.cuellar50@correo.example	\N	2026-02-09 13:30:00+00	3
7	4	Germán Arteaga Guzmán	221014058	german.arteaga20@correo.example	\N	2026-02-09 13:32:00+00	3
8	4	Vicente Gutiérrez Durán	222067139	vicente.gutierrez83@correo.example	\N	2026-02-09 13:35:00+00	3
9	4	Leandro Limpias Zabala	\N	leandro.limpias97@correo.example	\N	2026-02-09 13:37:00+00	3
10	4	Sebastián Javier Roca Urquiza	222060406	sebastian.roca20@correo.example	\N	2026-02-09 13:40:00+00	3
11	4	Irene Ibáñez Encinas	222077212	irene.ibanez70@correo.example	71481540	2026-02-09 13:41:00+00	3
12	4	Limbert Luis Velarde Ibáñez	219024366	limbert.velarde71@correo.example	74229231	2026-02-09 13:45:00+00	4
13	4	Sebastián David Heredia Flores	221056579	sebastian.heredia38@correo.example	\N	2026-02-09 13:49:00+00	4
14	4	Ernesto Ibáñez Parada	224089585	ernesto.ibanez36@correo.example	72334076	2026-02-09 13:53:00+00	3
15	4	Hernán Javier Choque Núñez	\N	hernan.choque90@correo.example	76161564	2026-02-09 13:54:00+00	3
16	4	Hernán Salvatierra Ortiz	222042870	hernan.salvatierra32@correo.example	\N	2026-02-09 13:55:00+00	3
17	4	Mauricio Heredia Moreno	220067174	mauricio.heredia51@correo.example	76796084	2026-02-09 13:58:00+00	4
18	4	Ignacio Enrique Saucedo Quiroga	224099248	ignacio.saucedo48@correo.example	\N	2026-02-09 14:01:00+00	4
19	4	Hernán Salvatierra Mamani	222077856	hernan.salvatierra45@correo.example	\N	2026-02-09 14:02:00+00	4
20	4	Gisela Belén Vaca Landívar	219090301	gisela.vaca73@correo.example	77675919	2026-02-09 14:03:00+00	3
21	4	Vicente Limpias Céspedes	220095694	vicente.limpias35@correo.example	72273524	2026-02-09 14:07:00+00	4
22	4	Carolina Belén Limpias Durán	\N	carolina.limpias94@correo.example	\N	2026-02-09 14:09:00+00	4
23	5	Cristian José Ribera Parada	222042339	cristian.ribera60@correo.example	\N	2026-02-09 14:25:00+00	3
24	5	Estefanía Peinado Quiroga	222026210	estefania.peinado61@correo.example	\N	2026-02-09 14:27:00+00	3
25	5	Ignacio Egüez Justiniano	220082027	ignacio.eguez75@correo.example	\N	2026-02-09 14:31:00+00	4
26	5	Valeria Yabeta Núñez	222032022	valeria.yabeta98@correo.example	\N	2026-02-09 14:32:00+00	4
27	5	Daniela María Choque Arteaga	219060865	daniela.choque25@correo.example	\N	2026-02-09 14:34:00+00	4
28	5	Yesenia Paola Flores Choque	219032492	yesenia.flores24@correo.example	\N	2026-02-09 14:37:00+00	3
29	5	Cristian Ortiz Saucedo	\N	cristian.ortiz75@correo.example	78405036	2026-02-09 14:38:00+00	3
30	5	Olivia Guzmán Zabala	222044980	olivia.guzman99@correo.example	\N	2026-02-09 14:42:00+00	3
31	5	Adrián Flores Franco	224038069	adrian.flores23@correo.example	\N	2026-02-09 14:45:00+00	3
32	5	Sebastián Melgar Guzmán	225028476	sebastian.melgar38@correo.example	71646202	2026-02-09 14:48:00+00	3
33	5	Joaquín José Ribera Ortiz	220085897	joaquin.ribera71@correo.example	79276898	2026-02-09 14:50:00+00	4
34	5	Ivana Cecilia Saucedo Terrazas	220053762	ivana.saucedo12@correo.example	73625413	2026-02-09 14:53:00+00	3
35	5	Ximena Aguilera Arteaga	221038167	ximena.aguilera50@correo.example	76517226	2026-02-09 14:55:00+00	4
36	5	Nicolás Andrés Durán Ortiz	219043278	nicolas.duran18@correo.example	74825479	2026-02-09 14:56:00+00	3
37	5	Jhonatan Javier Núñez Quiroga	220043806	jhonatan.nunez66@correo.example	\N	2026-02-09 14:57:00+00	3
38	5	Dante Roca Justiniano	224032590	dante.roca33@correo.example	72961406	2026-02-09 14:58:00+00	4
39	3	Jimena Cecilia Durán Justiniano	220041241	jimena.duran69@correo.example	\N	2026-02-09 15:03:00+00	4
40	3	Helen Choque Saucedo	222036305	helen.choque18@correo.example	\N	2026-02-09 15:07:00+00	4
41	3	Iván David Aguilera Mamani	219046773	ivan.aguilera86@correo.example	\N	2026-02-09 15:10:00+00	3
42	3	Lorena Isabel Moreno Barbery	225067194	lorena.moreno77@correo.example	\N	2026-02-09 15:14:00+00	4
43	3	Gabriela del Carmen Barbery Ibáñez	\N	gabriela.barbery75@correo.example	\N	2026-02-09 15:17:00+00	4
44	3	Adrián Justiniano Quiroga	\N	adrian.justiniano12@correo.example	78914635	2026-02-09 15:19:00+00	3
45	3	Lorena Cecilia Quiroga Peinado	\N	lorena.quiroga81@correo.example	\N	2026-02-09 15:20:00+00	3
46	3	Ivana Belén Zabala Salvatierra	223064577	ivana.zabala49@correo.example	\N	2026-02-09 15:23:00+00	3
47	6	Elena Salvatierra Moreno	223026376	elena.salvatierra72@correo.example	77099455	2026-02-09 18:35:00+00	3
48	6	Leandro Luis Salvatierra Roca	223055668	leandro.salvatierra83@correo.example	73005022	2026-02-09 18:38:00+00	3
49	6	Melany Choque Terrazas	224031504	melany.choque72@correo.example	71292763	2026-02-09 18:41:00+00	3
50	6	Jimena del Carmen Cuéllar Urquiza	222033658	jimena.cuellar15@correo.example	77183820	2026-02-09 18:43:00+00	3
51	6	Bruno José Justiniano Yabeta	\N	bruno.justiniano47@correo.example	\N	2026-02-09 18:46:00+00	3
52	6	Luciana Luz Barbery Tórrez	225029426	luciana.barbery43@correo.example	74107365	2026-02-09 18:50:00+00	4
53	6	Gonzalo David Núñez Terrazas	219029904	gonzalo.nunez54@correo.example	72373160	2026-02-09 18:53:00+00	4
54	6	Bruno Rafael Choque Egüez	221035614	bruno.choque16@correo.example	78390100	2026-02-09 18:55:00+00	4
55	6	Leandro Guzmán Núñez	219027232	leandro.guzman47@correo.example	\N	2026-02-09 18:58:00+00	4
56	6	Adrián Miguel Aguilera Heredia	224085657	adrian.aguilera16@correo.example	79961254	2026-02-09 18:59:00+00	4
57	6	Ernesto Mamani Balcázar	\N	ernesto.mamani43@correo.example	\N	2026-02-09 19:01:00+00	4
58	6	Adrián José Cuéllar Quiroga	219048894	adrian.cuellar73@correo.example	\N	2026-02-09 19:05:00+00	3
59	6	Iván Luis Núñez Encinas	221078566	ivan.nunez23@correo.example	77623943	2026-02-09 19:08:00+00	4
60	6	Mauricio David Moreno Justiniano	223069287	mauricio.moreno80@correo.example	71320504	2026-02-09 19:11:00+00	4
61	6	Gabriela del Carmen Ortiz Landívar	223043121	gabriela.ortiz17@correo.example	73590846	2026-02-09 19:12:00+00	4
62	6	Lorena Isabel Flores Saucedo	224096716	lorena.flores69@correo.example	\N	2026-02-09 19:14:00+00	3
63	6	Silvana Paola Guzmán Arteaga	\N	silvana.guzman57@correo.example	75859053	2026-02-09 19:17:00+00	4
64	6	Beatriz Paola Limpias Tórrez	\N	beatriz.limpias68@correo.example	\N	2026-02-09 19:20:00+00	3
65	6	Ramiro Ribera Melgar	224020308	ramiro.ribera94@correo.example	76534857	2026-02-09 19:22:00+00	4
66	6	Daniela Quiroga Zabala	225059015	daniela.quiroga95@correo.example	\N	2026-02-09 19:23:00+00	3
67	6	Andrea Franco Céspedes	222047894	andrea.franco45@correo.example	\N	2026-02-09 19:24:00+00	3
68	6	Vicente Enrique Cuéllar Céspedes	219050291	vicente.cuellar19@correo.example	\N	2026-02-09 19:25:00+00	4
69	2	Alejandra Saucedo Ribera	\N	alejandra.saucedo54@correo.example	75175558	2026-02-09 19:58:00+00	4
70	2	Alejandra Yabeta Urquiza	224035009	alejandra.yabeta41@correo.example	\N	2026-02-09 20:01:00+00	4
71	2	Camilo Saucedo Yabeta	225073318	camilo.saucedo58@correo.example	71348470	2026-02-09 20:05:00+00	3
72	2	Karen Núñez Tórrez	\N	karen.nunez97@correo.example	\N	2026-02-09 20:06:00+00	3
73	2	Vicente Landívar Durán	\N	vicente.landivar80@correo.example	\N	2026-02-09 20:08:00+00	4
74	2	Gonzalo Roca Quiroga	219098074	gonzalo.roca75@correo.example	\N	2026-02-09 20:10:00+00	3
75	2	Camila del Carmen Mamani Oliva	224063222	camila.mamani33@correo.example	\N	2026-02-09 20:14:00+00	4
76	2	Erick Luis Saucedo Moreno	222097910	erick.saucedo19@correo.example	74524540	2026-02-09 20:15:00+00	3
77	2	Camilo Ribera Durán	\N	camilo.ribera42@correo.example	\N	2026-02-09 20:16:00+00	4
78	2	Luciana Vaca Flores	222037908	luciana.vaca60@correo.example	\N	2026-02-09 20:19:00+00	4
79	2	Ramiro Gutiérrez Melgar	222030179	ramiro.gutierrez38@correo.example	73157263	2026-02-09 20:21:00+00	4
80	2	Carolina Belén Terrazas Velarde	222040767	carolina.terrazas47@correo.example	72614840	2026-02-09 20:22:00+00	4
81	2	Leandro Luis Hurtado Velarde	223033315	leandro.hurtado61@correo.example	76778711	2026-02-09 20:26:00+00	4
82	2	Ernesto José Flores Moreno	225061808	ernesto.flores71@correo.example	72383538	2026-02-09 20:27:00+00	3
83	2	Fabricio Rafael Yabeta Zabala	222042115	fabricio.yabeta21@correo.example	71562246	2026-02-09 20:29:00+00	3
84	2	Denisse Yabeta Zabala	223095349	denisse.yabeta86@correo.example	\N	2026-02-09 20:31:00+00	4
85	2	Germán Andrés Urquiza Peinado	222028063	german.urquiza93@correo.example	\N	2026-02-09 20:32:00+00	4
86	2	Camila Isabel Mamani Gutiérrez	223047386	camila.mamani15@correo.example	\N	2026-02-09 20:34:00+00	4
87	2	Bruno Miguel Heredia Limpias	224072977	bruno.heredia36@correo.example	\N	2026-02-09 20:35:00+00	4
88	2	Camila Hurtado Ribera	219042235	camila.hurtado94@correo.example	73411613	2026-02-09 20:39:00+00	4
89	2	Gisela Moreno Velarde	221083573	gisela.moreno79@correo.example	79032262	2026-02-09 20:41:00+00	4
90	2	Ernesto Javier Zabala Ibáñez	225071427	ernesto.zabala30@correo.example	78397564	2026-02-09 20:43:00+00	3
91	7	Jimena Isabel Hurtado Roca	\N	jimena.hurtado86@correo.example	77052646	2026-02-09 20:54:00+00	3
92	7	Álvaro Núñez Quiroga	\N	alvaro.nunez42@correo.example	\N	2026-02-09 20:57:00+00	3
93	7	Álvaro Miguel Yabeta Balcázar	222021202	alvaro.yabeta48@correo.example	\N	2026-02-09 20:59:00+00	4
94	7	Bruno Guzmán Oliva	224093337	bruno.guzman15@correo.example	74951663	2026-02-09 21:01:00+00	4
95	7	Luciana Belén Céspedes Urquiza	221081932	luciana.cespedes72@correo.example	72222557	2026-02-09 21:03:00+00	3
96	7	Mauricio Egüez Melgar	222069034	mauricio.eguez74@correo.example	\N	2026-02-09 21:06:00+00	4
97	7	Nicolás Urquiza Quiroga	223047634	nicolas.urquiza49@correo.example	\N	2026-02-09 21:09:00+00	4
98	7	Diego Javier Ibáñez Landívar	223054073	diego.ibanez83@correo.example	\N	2026-02-09 21:12:00+00	3
99	7	Mauricio José Limpias Céspedes	219031461	mauricio.limpias71@correo.example	\N	2026-02-09 21:14:00+00	4
100	1	Patricia Ribera Landívar	221043189	patricia.ribera51@correo.example	\N	2026-02-09 21:25:00+00	4
101	1	Lorena Tórrez Balcázar	219096998	lorena.torrez16@correo.example	76266650	2026-02-09 21:28:00+00	4
102	1	Tatiana Paola Encinas Melgar	\N	tatiana.encinas69@correo.example	74895425	2026-02-09 21:29:00+00	4
103	1	Tatiana Heredia Yabeta	\N	tatiana.heredia24@correo.example	77464762	2026-02-09 21:32:00+00	4
104	1	Natalia Luz Ibáñez Egüez	224098273	natalia.ibanez12@correo.example	\N	2026-02-09 21:35:00+00	4
105	1	Ernesto Yabeta Ribera	225030899	ernesto.yabeta39@correo.example	\N	2026-02-09 21:39:00+00	4
106	1	Franco Luis Salvatierra Yabeta	221047647	franco.salvatierra66@correo.example	\N	2026-02-09 21:41:00+00	4
107	1	Fabricio Salvatierra Justiniano	223022166	fabricio.salvatierra28@correo.example	\N	2026-02-09 21:42:00+00	4
108	1	Ximena Belén Choque Justiniano	220071963	ximena.choque51@correo.example	\N	2026-02-09 21:46:00+00	3
109	1	Wálter Núñez Mamani	224054101	walter.nunez67@correo.example	\N	2026-02-09 21:50:00+00	4
110	1	Diego Vaca Barbery	219087594	diego.vaca39@correo.example	77686048	2026-02-09 21:54:00+00	4
111	1	Camila Balcázar Encinas	219076749	camila.balcazar27@correo.example	\N	2026-02-09 21:56:00+00	3
112	1	Olivia Gutiérrez Tórrez	\N	olivia.gutierrez39@correo.example	\N	2026-02-09 21:58:00+00	4
113	8	Adrián Yabeta Urquiza	\N	adrian.yabeta44@correo.example	79015331	2026-03-02 20:41:00+00	4
114	8	Alejandra María Urquiza Egüez	222081185	alejandra.urquiza16@correo.example	\N	2026-03-02 20:44:00+00	3
115	8	Ramiro Melgar Céspedes	224097310	ramiro.melgar37@correo.example	\N	2026-03-02 20:48:00+00	4
116	8	Fabiola Isabel Tórrez Landívar	\N	fabiola.torrez11@correo.example	77543914	2026-03-02 20:52:00+00	4
117	8	Hernán Terrazas Saucedo	219070553	hernan.terrazas93@correo.example	78699817	2026-03-02 20:56:00+00	3
118	8	Adrián Andrés Velarde Vaca	222035983	adrian.velarde78@correo.example	\N	2026-03-02 20:59:00+00	3
119	8	Hernán Aguilera Guzmán	219012998	hernan.aguilera74@correo.example	\N	2026-03-02 21:03:00+00	3
120	8	Gisela Sofía Hurtado Arteaga	220059833	gisela.hurtado46@correo.example	75833766	2026-03-02 21:06:00+00	4
121	8	Tomás José Franco Landívar	225035494	tomas.franco15@correo.example	75832035	2026-03-02 21:10:00+00	4
122	8	Mariana Peinado Mamani	224090998	mariana.peinado24@correo.example	78977856	2026-03-02 21:12:00+00	4
123	8	Fabricio Céspedes Aguilera	\N	fabricio.cespedes24@correo.example	71769914	2026-03-02 21:13:00+00	4
124	8	Bruno David Melgar Choque	223026249	bruno.melgar83@correo.example	73101105	2026-03-02 21:16:00+00	3
125	8	Joaquín David Arteaga Choque	225097169	joaquin.arteaga94@correo.example	\N	2026-03-02 21:19:00+00	4
126	8	Germán Heredia Durán	222097563	german.heredia34@correo.example	76297486	2026-03-02 21:20:00+00	3
127	8	Valeria Paola Limpias Yabeta	\N	valeria.limpias42@correo.example	\N	2026-03-02 21:23:00+00	3
128	8	Ivana María Durán Oliva	221025569	ivana.duran51@correo.example	75864083	2026-03-02 21:25:00+00	4
129	8	Luciana Ibáñez Heredia	223055136	luciana.ibanez82@correo.example	\N	2026-03-02 21:28:00+00	3
130	8	Germán Durán Franco	223016073	german.duran60@correo.example	77251021	2026-03-02 21:30:00+00	3
131	8	Alejandra Paola Choque Tórrez	223044609	alejandra.choque70@correo.example	74516757	2026-03-02 21:34:00+00	3
132	8	Tomás David Moreno Peinado	222084591	tomas.moreno98@correo.example	\N	2026-03-02 21:38:00+00	4
133	8	Jhonatan Barbery Hurtado	222011770	jhonatan.barbery65@correo.example	73970746	2026-03-02 21:39:00+00	4
134	9	Adrián Rafael Ortiz Parada	221085485	adrian.ortiz41@correo.example	\N	2026-03-23 12:19:00+00	4
135	9	Wálter Hurtado Aguilera	224079002	walter.hurtado83@correo.example	77522082	2026-03-23 12:20:00+00	4
136	9	Gisela Ribera Terrazas	221032621	gisela.ribera65@correo.example	\N	2026-03-23 12:23:00+00	3
137	9	Alejandra Egüez Céspedes	220054691	alejandra.eguez99@correo.example	\N	2026-03-23 12:24:00+00	4
138	9	Adrián Rafael Heredia Moreno	225014443	adrian.heredia25@correo.example	\N	2026-03-23 12:27:00+00	3
139	9	Natalia María Aguilera Gutiérrez	223021007	natalia.aguilera53@correo.example	\N	2026-03-23 12:29:00+00	3
140	9	Fabricio Miguel Peinado Saucedo	222075733	fabricio.peinado20@correo.example	72167939	2026-03-23 12:32:00+00	4
141	9	Cristian Javier Roca Yabeta	222060135	cristian.roca46@correo.example	79846591	2026-03-23 12:33:00+00	3
142	10	Marcos José Aguilera Oliva	\N	marcos.aguilera28@correo.example	\N	2026-03-30 20:03:00+00	3
143	10	Camila Cecilia Choque Urquiza	225059568	camila.choque94@correo.example	\N	2026-03-30 20:07:00+00	3
144	10	Lorena Roca Landívar	223079835	lorena.roca67@correo.example	\N	2026-03-30 20:08:00+00	4
145	10	Yesenia Paola Arteaga Flores	222087462	yesenia.arteaga64@correo.example	76673605	2026-03-30 20:12:00+00	4
146	10	Erick Miguel Choque Ribera	220092289	erick.choque73@correo.example	\N	2026-03-30 20:13:00+00	4
147	10	Gabriela del Carmen Urquiza Peinado	223014277	gabriela.urquiza44@correo.example	\N	2026-03-30 20:14:00+00	4
148	10	Leandro Núñez Ortiz	220055552	leandro.nunez21@correo.example	\N	2026-03-30 20:17:00+00	4
149	10	Ximena Roca Balcázar	220083811	ximena.roca18@correo.example	\N	2026-03-30 20:18:00+00	4
150	10	Dante Urquiza Cuéllar	\N	dante.urquiza66@correo.example	\N	2026-03-30 20:19:00+00	4
151	10	Germán Parada Terrazas	\N	german.parada78@correo.example	\N	2026-03-30 20:22:00+00	4
152	10	Carolina Isabel Roca Parada	\N	carolina.roca54@correo.example	\N	2026-03-30 20:25:00+00	3
153	10	Irene Hurtado Justiniano	221057825	irene.hurtado55@correo.example	\N	2026-03-30 20:26:00+00	3
154	10	Vicente Moreno Durán	220038679	vicente.moreno48@correo.example	\N	2026-03-30 20:28:00+00	4
155	10	Estefanía Oliva Saucedo	221026798	estefania.oliva88@correo.example	71523206	2026-03-30 20:32:00+00	3
156	10	Helen Roca Salvatierra	219092379	helen.roca27@correo.example	79272127	2026-03-30 20:34:00+00	4
157	10	Limbert Yabeta Moreno	223061194	limbert.yabeta10@correo.example	72017075	2026-03-30 20:35:00+00	3
158	10	Franco Flores Ribera	219070996	franco.flores91@correo.example	\N	2026-03-30 20:36:00+00	3
159	11	Alejandra Roca Peinado	221020734	alejandra.roca29@correo.example	\N	2026-04-20 18:10:00+00	3
160	11	Limbert Zabala Terrazas	223091260	limbert.zabala35@correo.example	76395967	2026-04-20 18:14:00+00	3
161	11	Marcos Javier Zabala Oliva	\N	marcos.zabala85@correo.example	\N	2026-04-20 18:16:00+00	4
162	11	Iván Barbery Gutiérrez	224034291	ivan.barbery79@correo.example	\N	2026-04-20 18:17:00+00	4
163	11	Natalia Sofía Ibáñez Núñez	222074161	natalia.ibanez86@correo.example	\N	2026-04-20 18:18:00+00	3
164	11	Hernán Velarde Oliva	\N	hernan.velarde24@correo.example	79293200	2026-04-20 18:22:00+00	3
165	11	Rocío Mamani Limpias	219023361	rocio.mamani64@correo.example	77798692	2026-04-20 18:23:00+00	4
166	11	Mauricio Durán Oliva	225039485	mauricio.duran26@correo.example	79519629	2026-04-20 18:26:00+00	3
167	12	Tatiana Cecilia Salvatierra Saucedo	224063930	tatiana.salvatierra17@correo.example	\N	2026-05-11 20:55:00+00	3
168	12	Estefanía Saucedo Vaca	\N	estefania.saucedo25@correo.example	\N	2026-05-11 20:57:00+00	4
169	12	Ivana Egüez Justiniano	225040552	ivana.eguez10@correo.example	\N	2026-05-11 21:01:00+00	3
170	12	Natalia Núñez Balcázar	222028402	natalia.nunez54@correo.example	\N	2026-05-11 21:02:00+00	4
171	12	Beatriz Paola Salvatierra Justiniano	219055659	beatriz.salvatierra80@correo.example	\N	2026-05-11 21:03:00+00	3
172	12	Óscar Mamani Urquiza	222062276	oscar.mamani63@correo.example	\N	2026-05-11 21:06:00+00	4
173	12	Denisse Parada Quiroga	225024477	denisse.parada63@correo.example	71861650	2026-05-11 21:10:00+00	3
174	12	Germán Andrés Salvatierra Choque	221070147	german.salvatierra64@correo.example	\N	2026-05-11 21:11:00+00	3
175	12	Patricia Sofía Limpias Saucedo	\N	patricia.limpias48@correo.example	\N	2026-05-11 21:15:00+00	4
176	12	Beatriz Luz Cuéllar Oliva	219098916	beatriz.cuellar30@correo.example	\N	2026-05-11 21:18:00+00	4
177	12	Mauricio Salvatierra Franco	222013714	mauricio.salvatierra51@correo.example	\N	2026-05-11 21:19:00+00	4
178	13	Estefanía Cecilia Quiroga Heredia	220092736	estefania.quiroga79@correo.example	\N	2026-05-25 12:36:00+00	4
179	13	Tatiana María Hurtado Núñez	220026390	tatiana.hurtado84@correo.example	\N	2026-05-25 12:38:00+00	4
180	13	Gisela Cecilia Yabeta Núñez	\N	gisela.yabeta21@correo.example	74620574	2026-05-25 12:39:00+00	4
241	17	Iván Terrazas Moreno	223055794	ivan.terrazas23@correo.example	72365572	2026-08-31 18:48:00+00	4
181	13	Valeria Isabel Encinas Peinado	219037256	valeria.encinas85@correo.example	\N	2026-05-25 12:40:00+00	4
182	13	Sebastián Encinas Ribera	224062277	sebastian.encinas13@correo.example	\N	2026-05-25 12:42:00+00	3
183	13	Camilo José Parada Ibáñez	225030114	camilo.parada92@correo.example	\N	2026-05-25 12:46:00+00	3
184	13	Beatriz Cecilia Céspedes Parada	220027402	beatriz.cespedes55@correo.example	77605723	2026-05-25 12:47:00+00	3
185	13	Karen Isabel Parada Durán	221054926	karen.parada41@correo.example	\N	2026-05-25 12:48:00+00	4
186	13	Dante Franco Melgar	223040457	dante.franco37@correo.example	\N	2026-05-25 12:51:00+00	4
187	13	Ernesto Encinas Guzmán	225022202	ernesto.encinas22@correo.example	\N	2026-05-25 12:53:00+00	3
188	13	Nicolás Choque Parada	222086794	nicolas.choque69@correo.example	\N	2026-05-25 12:55:00+00	4
189	13	Olivia del Carmen Flores Zabala	220024386	olivia.flores22@correo.example	72708713	2026-05-25 12:57:00+00	3
190	13	Mauricio Rafael Peinado Céspedes	225084050	mauricio.peinado45@correo.example	\N	2026-05-25 13:00:00+00	3
191	13	Ramiro Luis Peinado Ribera	219029481	ramiro.peinado70@correo.example	\N	2026-05-25 13:01:00+00	3
192	14	Hernán Quiroga Núñez	219016692	hernan.quiroga36@correo.example	\N	2026-06-22 18:56:00+00	4
193	14	Hernán Luis Peinado Heredia	224070523	hernan.peinado25@correo.example	\N	2026-06-22 18:58:00+00	4
194	14	Ximena María Landívar Urquiza	225034851	ximena.landivar89@correo.example	71009292	2026-06-22 19:01:00+00	4
195	14	Leandro Rafael Tórrez Parada	219014692	leandro.torrez14@correo.example	78361778	2026-06-22 19:02:00+00	4
196	14	Hernán David Ribera Limpias	\N	hernan.ribera81@correo.example	\N	2026-06-22 19:03:00+00	3
197	14	Fabricio David Moreno Roca	224062947	fabricio.moreno68@correo.example	\N	2026-06-22 19:04:00+00	4
198	14	Gabriela María Roca Balcázar	225045944	gabriela.roca12@correo.example	\N	2026-06-22 19:06:00+00	3
199	14	Camilo Enrique Saucedo Mamani	219037635	camilo.saucedo19@correo.example	\N	2026-06-22 19:09:00+00	3
200	14	Tatiana Yabeta Melgar	225088055	tatiana.yabeta18@correo.example	\N	2026-06-22 19:12:00+00	4
201	14	Diego Limpias Yabeta	221010371	diego.limpias10@correo.example	\N	2026-06-22 19:15:00+00	3
202	14	Karen Isabel Ribera Tórrez	223062866	karen.ribera35@correo.example	\N	2026-06-22 19:18:00+00	3
203	14	Mauricio Oliva Choque	225041526	mauricio.oliva56@correo.example	\N	2026-06-22 19:20:00+00	3
204	14	Germán Luis Limpias Justiniano	\N	german.limpias37@correo.example	\N	2026-06-22 19:24:00+00	4
205	14	Sebastián Andrés Peinado Melgar	\N	sebastian.peinado27@correo.example	72765774	2026-06-22 19:27:00+00	4
206	14	Lorena Hurtado Arteaga	225062399	lorena.hurtado26@correo.example	\N	2026-06-22 19:29:00+00	3
207	14	Gonzalo Rafael Mamani Tórrez	222090277	gonzalo.mamani96@correo.example	77682227	2026-06-22 19:30:00+00	3
208	14	Limbert Encinas Flores	223060368	limbert.encinas67@correo.example	79933990	2026-06-22 19:31:00+00	4
209	14	Valeria del Carmen Saucedo Oliva	225020886	valeria.saucedo24@correo.example	\N	2026-06-22 19:32:00+00	3
210	14	Luciana Núñez Aguilera	223055526	luciana.nunez54@correo.example	\N	2026-06-22 19:36:00+00	3
211	14	Olivia Arteaga Céspedes	223053987	olivia.arteaga34@correo.example	79742176	2026-06-22 19:40:00+00	3
212	14	Elena Terrazas Barbery	225058724	elena.terrazas14@correo.example	\N	2026-06-22 19:44:00+00	3
213	14	Dante Miguel Oliva Guzmán	221031066	dante.oliva48@correo.example	\N	2026-06-22 19:45:00+00	3
214	15	Iván Céspedes Cuéllar	224089684	ivan.cespedes86@correo.example	76975896	2026-07-06 20:40:00+00	4
215	15	Ernesto Parada Yabeta	\N	ernesto.parada61@correo.example	\N	2026-07-06 20:42:00+00	3
216	15	Beatriz Hurtado Parada	224079377	beatriz.hurtado38@correo.example	79506902	2026-07-06 20:45:00+00	4
217	15	Denisse María Peinado Tórrez	223051973	denisse.peinado17@correo.example	76923125	2026-07-06 20:46:00+00	4
218	15	Jimena Isabel Hurtado Tórrez	224022842	jimena.hurtado11@correo.example	\N	2026-07-06 20:49:00+00	4
219	15	Irene Isabel Roca Peinado	\N	irene.roca66@correo.example	\N	2026-07-06 20:53:00+00	4
220	15	Ernesto Urquiza Arteaga	220051437	ernesto.urquiza32@correo.example	71637947	2026-07-06 20:56:00+00	3
221	15	Rocío Durán Choque	224052116	rocio.duran69@correo.example	78770289	2026-07-06 20:57:00+00	4
222	15	Vicente Rafael Ibáñez Urquiza	224072469	vicente.ibanez21@correo.example	\N	2026-07-06 20:59:00+00	4
223	15	Joaquín David Flores Justiniano	220037146	joaquin.flores88@correo.example	\N	2026-07-06 21:00:00+00	3
224	15	Joaquín Balcázar Heredia	223014569	joaquin.balcazar45@correo.example	77122985	2026-07-06 21:03:00+00	4
225	15	Iván Egüez Aguilera	224034085	ivan.eguez85@correo.example	\N	2026-07-06 21:04:00+00	4
226	15	Álvaro José Saucedo Núñez	219040043	alvaro.saucedo47@correo.example	\N	2026-07-06 21:07:00+00	3
227	15	Joaquín Rafael Tórrez Terrazas	220018566	joaquin.torrez65@correo.example	72617561	2026-07-06 21:11:00+00	3
228	15	Iván David Salvatierra Aguilera	225097809	ivan.salvatierra40@correo.example	71724986	2026-07-06 21:13:00+00	3
229	16	Ximena María Hurtado Tórrez	223020728	ximena.hurtado35@correo.example	\N	2026-08-17 16:28:00+00	3
230	16	Vicente Terrazas Gutiérrez	221075979	vicente.terrazas46@correo.example	\N	2026-08-17 16:31:00+00	3
231	16	Ximena Isabel Cuéllar Choque	\N	ximena.cuellar15@correo.example	72779137	2026-08-17 16:35:00+00	3
232	16	Tatiana Cecilia Céspedes Landívar	220040561	tatiana.cespedes85@correo.example	\N	2026-08-17 16:37:00+00	3
233	16	Yesenia Belén Justiniano Encinas	225045971	yesenia.justiniano59@correo.example	76098151	2026-08-17 16:38:00+00	4
234	16	Vicente Miguel Gutiérrez Limpias	\N	vicente.gutierrez95@correo.example	\N	2026-08-17 16:42:00+00	4
235	16	Camila Melgar Yabeta	225055519	camila.melgar17@correo.example	\N	2026-08-17 16:43:00+00	3
236	16	Ignacio Miguel Ortiz Limpias	224074845	ignacio.ortiz88@correo.example	\N	2026-08-17 16:46:00+00	4
237	17	Diego Balcázar Encinas	223075972	diego.balcazar67@correo.example	\N	2026-08-31 18:41:00+00	3
238	17	Óscar Landívar Cuéllar	223044266	oscar.landivar94@correo.example	\N	2026-08-31 18:42:00+00	3
239	17	Dante Miguel Guzmán Urquiza	219012615	dante.guzman46@correo.example	77386239	2026-08-31 18:46:00+00	3
240	17	Yesenia Balcázar Arteaga	222095874	yesenia.balcazar73@correo.example	\N	2026-08-31 18:47:00+00	3
242	17	Vicente Gutiérrez Choque	\N	vicente.gutierrez27@correo.example	75414954	2026-08-31 18:50:00+00	4
243	17	Camila Isabel Velarde Saucedo	\N	camila.velarde83@correo.example	\N	2026-08-31 18:52:00+00	4
244	17	Germán Enrique Flores Yabeta	222029236	german.flores31@correo.example	\N	2026-08-31 18:56:00+00	4
245	17	Rocío Tórrez Franco	224096364	rocio.torrez51@correo.example	\N	2026-08-31 18:58:00+00	4
246	17	Dante Andrés Gutiérrez Velarde	225052244	dante.gutierrez26@correo.example	\N	2026-08-31 18:59:00+00	3
247	17	Pablo Enrique Balcázar Gutiérrez	221058338	pablo.balcazar92@correo.example	79062429	2026-08-31 19:02:00+00	4
248	17	Ramiro Luis Guzmán Terrazas	225086556	ramiro.guzman35@correo.example	73755269	2026-08-31 19:06:00+00	3
249	17	Patricia Roca Franco	219022470	patricia.roca15@correo.example	79507575	2026-08-31 19:08:00+00	3
250	18	Valeria Belén Oliva Vaca	219063989	valeria.oliva55@correo.example	\N	2026-09-28 12:15:00+00	4
251	18	Bruno David Saucedo Tórrez	223069271	bruno.saucedo78@correo.example	73220185	2026-09-28 12:16:00+00	4
252	18	Elena Ortiz Encinas	225023900	elena.ortiz31@correo.example	\N	2026-09-28 12:19:00+00	4
253	18	Camilo Ortiz Parada	\N	camilo.ortiz74@correo.example	\N	2026-09-28 12:23:00+00	3
254	18	Bruno Aguilera Oliva	221012100	bruno.aguilera56@correo.example	\N	2026-09-28 12:26:00+00	3
255	18	Luciana Isabel Aguilera Velarde	222026773	luciana.aguilera35@correo.example	\N	2026-09-28 12:27:00+00	4
256	18	Ignacio José Cuéllar Balcázar	\N	ignacio.cuellar67@correo.example	79067050	2026-09-28 12:29:00+00	4
257	18	Irene del Carmen Quiroga Encinas	224049165	irene.quiroga94@correo.example	\N	2026-09-28 12:32:00+00	3
258	18	Natalia Paola Choque Tórrez	\N	natalia.choque66@correo.example	\N	2026-09-28 12:35:00+00	3
259	18	Ignacio Enrique Roca Melgar	224062332	ignacio.roca80@correo.example	73938334	2026-09-28 12:39:00+00	3
260	18	Karen Isabel Quiroga Terrazas	221055185	karen.quiroga62@correo.example	\N	2026-09-28 12:42:00+00	3
261	18	Andrea Cecilia Núñez Terrazas	225023371	andrea.nunez72@correo.example	\N	2026-09-28 12:44:00+00	4
262	18	Fabricio Arteaga Melgar	223080982	fabricio.arteaga44@correo.example	\N	2026-09-28 12:48:00+00	4
263	18	Valeria María Franco Egüez	220068457	valeria.franco61@correo.example	\N	2026-09-28 12:51:00+00	3
264	18	Estefanía del Carmen Gutiérrez Peinado	222015674	estefania.gutierrez60@correo.example	\N	2026-09-28 12:55:00+00	3
265	18	Valeria Belén Aguilera Velarde	\N	valeria.aguilera27@correo.example	72111556	2026-09-28 12:56:00+00	4
266	18	Bruno David Flores Encinas	221077440	bruno.flores91@correo.example	76004194	2026-09-28 12:59:00+00	3
267	18	Camilo Núñez Oliva	\N	camilo.nunez55@correo.example	71679075	2026-09-28 13:00:00+00	4
268	18	Rocío Terrazas Salvatierra	\N	rocio.terrazas12@correo.example	74887244	2026-09-28 13:04:00+00	3
269	18	Fabricio Rafael Gutiérrez Melgar	222021961	fabricio.gutierrez64@correo.example	\N	2026-09-28 13:06:00+00	3
270	18	Diego Saucedo Encinas	225092866	diego.saucedo18@correo.example	\N	2026-09-28 13:09:00+00	4
271	18	Melany Barbery Cuéllar	223062161	melany.barbery13@correo.example	\N	2026-09-28 13:13:00+00	3
272	19	Karen Sofía Salvatierra Justiniano	224093504	karen.salvatierra24@correo.example	76366106	2026-10-12 19:26:00+00	3
273	19	Lorena Cecilia Parada Saucedo	222062621	lorena.parada72@correo.example	\N	2026-10-12 19:28:00+00	3
274	19	Camila Balcázar Velarde	219094273	camila.balcazar13@correo.example	\N	2026-10-12 19:32:00+00	4
275	19	Helen Luz Parada Arteaga	\N	helen.parada96@correo.example	\N	2026-10-12 19:36:00+00	4
276	19	Nicolás Andrés Roca Heredia	220068127	nicolas.roca46@correo.example	73660797	2026-10-12 19:37:00+00	3
277	19	Carolina María Quiroga Vaca	225096652	carolina.quiroga55@correo.example	\N	2026-10-12 19:38:00+00	4
278	19	Tomás Javier Encinas Landívar	\N	tomas.encinas55@correo.example	71012831	2026-10-12 19:39:00+00	4
279	19	Marcos Enrique Aguilera Terrazas	\N	marcos.aguilera95@correo.example	\N	2026-10-12 19:40:00+00	4
280	20	Denisse del Carmen Céspedes Terrazas	221030876	denisse.cespedes28@correo.example	\N	2026-11-02 20:23:00+00	3
281	20	Erick Oliva Céspedes	219037725	erick.oliva54@correo.example	75108645	2026-11-02 20:26:00+00	3
282	20	Carolina María Aguilera Guzmán	225031404	carolina.aguilera99@correo.example	72440556	2026-11-02 20:28:00+00	4
283	20	Iván Ortiz Mamani	\N	ivan.ortiz66@correo.example	\N	2026-11-02 20:30:00+00	3
284	20	Ignacio Choque Roca	224083007	ignacio.choque51@correo.example	\N	2026-11-02 20:32:00+00	4
285	20	Fabricio Rafael Saucedo Landívar	222022590	fabricio.saucedo91@correo.example	75122001	2026-11-02 20:33:00+00	4
286	20	Gabriela Paola Barbery Melgar	222029515	gabriela.barbery72@correo.example	79922012	2026-11-02 20:35:00+00	3
287	20	Irene del Carmen Melgar Céspedes	220032423	irene.melgar89@correo.example	\N	2026-11-02 20:38:00+00	3
288	20	Leandro Limpias Moreno	221060877	leandro.limpias51@correo.example	73406772	2026-11-02 20:39:00+00	4
289	20	Fabricio José Landívar Choque	\N	fabricio.landivar40@correo.example	\N	2026-11-02 20:41:00+00	3
290	20	Yesenia Hurtado Landívar	219096535	yesenia.hurtado96@correo.example	\N	2026-11-02 20:44:00+00	3
291	20	Erick Rafael Yabeta Oliva	\N	erick.yabeta11@correo.example	\N	2026-11-02 20:48:00+00	4
292	20	Ernesto Ibáñez Franco	225048744	ernesto.ibanez28@correo.example	74439698	2026-11-02 20:49:00+00	3
293	20	Olivia Isabel Peinado Moreno	225077825	olivia.peinado11@correo.example	\N	2026-11-02 20:51:00+00	3
294	20	Daniela Tórrez Egüez	220095779	daniela.torrez75@correo.example	71982532	2026-11-02 20:55:00+00	4
295	21	Elena Tórrez Vaca	220092855	elena.torrez92@correo.example	78260979	2026-11-16 12:11:00+00	3
296	21	Álvaro Javier Barbery Oliva	\N	alvaro.barbery84@correo.example	\N	2026-11-16 12:15:00+00	3
297	21	Erick Guzmán Núñez	223073127	erick.guzman11@correo.example	76791885	2026-11-16 12:19:00+00	3
298	21	Vicente Rafael Arteaga Ibáñez	224095151	vicente.arteaga12@correo.example	78725700	2026-11-16 12:20:00+00	4
299	21	Valeria Vaca Mamani	\N	valeria.vaca61@correo.example	\N	2026-11-16 12:22:00+00	3
300	21	Yesenia Paola Franco Quiroga	222076105	yesenia.franco34@correo.example	74454496	2026-11-16 12:25:00+00	4
301	21	Alejandra Isabel Ibáñez Heredia	225084385	alejandra.ibanez88@correo.example	73676650	2026-11-16 12:27:00+00	4
302	21	Jimena Paola Ibáñez Zabala	223039026	jimena.ibanez53@correo.example	75255983	2026-11-16 12:28:00+00	4
303	21	Rocío Tórrez Roca	224061803	rocio.torrez63@correo.example	\N	2026-11-16 12:32:00+00	3
304	21	Jhonatan Hurtado Gutiérrez	222046256	jhonatan.hurtado47@correo.example	\N	2026-11-16 12:35:00+00	3
305	21	Tomás Miguel Parada Ribera	224070726	tomas.parada32@correo.example	\N	2026-11-16 12:39:00+00	3
306	21	Cristian Salvatierra Ribera	\N	cristian.salvatierra24@correo.example	\N	2026-11-16 12:42:00+00	4
307	21	Gabriela Roca Núñez	224089784	gabriela.roca41@correo.example	\N	2026-11-16 12:43:00+00	4
308	21	Camila Yabeta Balcázar	220033754	camila.yabeta10@correo.example	\N	2026-11-16 12:46:00+00	4
309	22	Jimena Durán Gutiérrez	223043678	jimena.duran77@correo.example	\N	2026-11-30 12:13:00+00	4
310	22	Rocío Choque Núñez	\N	rocio.choque84@correo.example	\N	2026-11-30 12:17:00+00	4
311	22	Adrián Ribera Barbery	223046778	adrian.ribera11@correo.example	\N	2026-11-30 12:21:00+00	4
312	22	Limbert Choque Egüez	\N	limbert.choque17@correo.example	\N	2026-11-30 12:23:00+00	3
313	22	Valeria Paola Balcázar Durán	224011991	valeria.balcazar14@correo.example	\N	2026-11-30 12:25:00+00	4
314	22	Alejandra Terrazas Durán	219031932	alejandra.terrazas38@correo.example	72901168	2026-11-30 12:29:00+00	3
315	22	Gisela Paola Encinas Justiniano	222086528	gisela.encinas27@correo.example	\N	2026-11-30 12:33:00+00	4
316	22	Daniela Ibáñez Encinas	223058694	daniela.ibanez82@correo.example	\N	2026-11-30 12:35:00+00	4
317	22	Valeria Franco Saucedo	\N	valeria.franco21@correo.example	78046867	2026-11-30 12:38:00+00	4
318	22	Franco Javier Yabeta Velarde	221076372	franco.yabeta31@correo.example	73304614	2026-11-30 12:39:00+00	3
319	22	Ximena Aguilera Núñez	223050934	ximena.aguilera39@correo.example	77962769	2026-11-30 12:40:00+00	4
320	22	Dante Enrique Balcázar Landívar	224046429	dante.balcazar12@correo.example	79471256	2026-11-30 12:42:00+00	3
321	22	Camila Choque Moreno	219080049	camila.choque85@correo.example	\N	2026-11-30 12:45:00+00	3
322	22	Franco Luis Encinas Roca	224058223	franco.encinas27@correo.example	\N	2026-11-30 12:49:00+00	4
323	22	Silvana Melgar Ortiz	219091325	silvana.melgar40@correo.example	\N	2026-11-30 12:51:00+00	4
324	22	Patricia Isabel Choque Balcázar	\N	patricia.choque30@correo.example	\N	2026-11-30 12:55:00+00	4
325	22	Daniela María Urquiza Landívar	224023063	daniela.urquiza23@correo.example	\N	2026-11-30 12:59:00+00	4
326	22	Denisse Sofía Saucedo Mamani	220078388	denisse.saucedo93@correo.example	\N	2026-11-30 13:00:00+00	3
327	22	Mariana del Carmen Yabeta Flores	\N	mariana.yabeta10@correo.example	\N	2026-11-30 13:03:00+00	3
328	22	Yesenia Ortiz Saucedo	\N	yesenia.ortiz39@correo.example	\N	2026-11-30 13:04:00+00	3
329	22	Camilo Encinas Velarde	222077663	camilo.encinas53@correo.example	\N	2026-11-30 13:07:00+00	4
330	22	Camila Sofía Parada Ibáñez	225049867	camila.parada72@correo.example	73507638	2026-11-30 13:08:00+00	4
331	23	Lorena Luz Barbery Heredia	222012084	lorena.barbery67@correo.example	\N	2026-12-07 14:31:00+00	4
332	23	Elena Justiniano Ibáñez	220040332	elena.justiniano54@correo.example	71669745	2026-12-07 14:33:00+00	4
333	23	Tomás Heredia Mamani	220052295	tomas.heredia29@correo.example	\N	2026-12-07 14:36:00+00	3
334	23	Jhonatan Flores Landívar	\N	jhonatan.flores88@correo.example	72088188	2026-12-07 14:38:00+00	3
335	23	Fabiola Peinado Durán	225096127	fabiola.peinado69@correo.example	\N	2026-12-07 14:41:00+00	3
336	23	Álvaro Andrés Cuéllar Flores	221045036	alvaro.cuellar92@correo.example	79984794	2026-12-07 14:42:00+00	3
337	23	Mauricio Ribera Parada	221073221	mauricio.ribera35@correo.example	\N	2026-12-07 14:43:00+00	3
338	23	Vicente Saucedo Ortiz	222035132	vicente.saucedo28@correo.example	79557640	2026-12-07 14:44:00+00	3
339	23	Rocío María Parada Franco	224081776	rocio.parada84@correo.example	\N	2026-12-07 14:47:00+00	4
\.


--
-- Data for Name: flyway_schema_history; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) FROM stdin;
1	1	cuentas y bitacora auditoria	SQL	V1__cuentas_y_bitacora_auditoria.sql	543853587	postgres	2026-12-13 11:31:33.029473	35	t
2	2	correspondencia y adjuntos	SQL	V2__correspondencia_y_adjuntos.sql	2089495351	postgres	2026-12-13 11:31:33.113067	48	t
3	3	correspondencia correccion anulacion responsable	SQL	V3__correspondencia_correccion_anulacion_responsable.sql	-1061281327	postgres	2026-12-13 11:31:33.195614	19	t
4	4	solicitudes y casos especiales	SQL	V4__solicitudes_y_casos_especiales.sql	378534263	postgres	2026-12-13 11:31:33.234579	51	t
5	5	malla curricular	SQL	V5__malla_curricular.sql	1240411388	postgres	2026-12-13 11:31:33.31256	22	t
6	6	malla duracion y documento	SQL	V6__malla_duracion_y_documento.sql	-2093918667	postgres	2026-12-13 11:31:33.354211	12	t
7	7	docentes y oferta	SQL	V7__docentes_y_oferta.sql	914892716	postgres	2026-12-13 11:31:33.383548	43	t
8	8	mesas y cursos	SQL	V8__mesas_y_cursos.sql	89286307	postgres	2026-12-13 11:31:33.445592	29	t
9	9	convocatorias y postulaciones docentes	SQL	V9__convocatorias_y_postulaciones_docentes.sql	-1615225784	postgres	2026-12-13 11:31:33.491401	20	t
10	10	convocatoria sin fuente	SQL	V10__convocatoria_sin_fuente.sql	-144717658	postgres	2026-12-13 11:31:33.52587	5	t
11	11	planes compartidas cartas y cobertura	SQL	V11__planes_compartidas_cartas_y_cobertura.sql	-1266198711	postgres	2026-12-13 11:31:33.543466	34	t
12	12	malla vigente equivalencias docentes oficios	SQL	V12__malla_vigente_equivalencias_docentes_oficios.sql	458395037	postgres	2026-12-13 11:31:33.594324	29	t
13	13	cierre incremento 4	SQL	V13__cierre_incremento_4.sql	-2028844354	postgres	2026-12-13 11:31:33.638538	15	t
14	14	postulantes estados y datos	SQL	V14__postulantes_estados_y_datos.sql	-1131499305	postgres	2026-12-13 11:31:33.667863	15	t
15	15	poa	SQL	V15__poa.sql	-1541702267	postgres	2026-12-13 11:31:33.698903	17	t
16	16	memoria institucional	SQL	V16__memoria_institucional.sql	1717493899	postgres	2026-12-13 11:31:33.730952	40	t
17	17	ocr y busqueda documental	SQL	V17__ocr_y_busqueda_documental.sql	-689761085	postgres	2026-12-13 11:31:33.788316	36	t
18	18	solicitudes determinaciones y recepcion	SQL	V18__solicitudes_determinaciones_y_recepcion.sql	-1691306646	postgres	2026-12-13 11:31:33.840128	54	t
19	19	temporadas de recepcion	SQL	V19__temporadas_de_recepcion.sql	1627380226	postgres	2026-12-13 11:31:33.9159	15	t
20	20	documento de la temporada	SQL	V20__documento_de_la_temporada.sql	414265696	postgres	2026-12-13 11:31:33.946716	6	t
21	21	borradores de malla	SQL	V21__borradores_de_malla.sql	-137343809	postgres	2026-12-13 11:31:33.968027	14	t
22	22	poa documentos y partidas	SQL	V22__poa_documentos_y_partidas.sql	-199364804	postgres	2026-12-13 11:31:33.997338	19	t
23	23	atencion de alertas	SQL	V23__atencion_de_alertas.sql	-1286687568	postgres	2026-12-13 11:31:34.032431	11	t
\.


--
-- Data for Name: malla_borrador; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.malla_borrador (id, contenido, version, basada_en_id, creado_en, creado_por_id, actualizado_en, actualizado_por_id, registrada_como_id, descartado_en) FROM stdin;
1	{"materias": [{"area": "Física", "clave": "m0", "sigla": "FIS100", "nombre": "Física I", "mencion": null, "electiva": false, "semestre": 1, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Matemática", "clave": "m1", "sigla": "MAT101", "nombre": "Cálculo I", "mencion": null, "electiva": false, "semestre": 1, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Computación", "clave": "m2", "sigla": "INF119", "nombre": "Estructuras Discretas", "mencion": null, "electiva": false, "semestre": 1, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Computación", "clave": "m3", "sigla": "INF110", "nombre": "Introducción a la Informática", "mencion": null, "electiva": false, "semestre": 1, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Idiomas", "clave": "m4", "sigla": "LIN100", "nombre": "Inglés Técnico I", "mencion": null, "electiva": false, "semestre": 1, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Física", "clave": "m5", "sigla": "FIS102", "nombre": "Física II", "mencion": null, "electiva": false, "semestre": 2, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m0"}]}, {"area": "Matemática", "clave": "m6", "sigla": "MAT102", "nombre": "Cálculo II", "mencion": null, "electiva": false, "semestre": 2, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m1"}]}, {"area": "Matemática", "clave": "m7", "sigla": "MAT103", "nombre": "Álgebra Lineal", "mencion": null, "electiva": false, "semestre": 2, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m2"}]}, {"area": "Computación", "clave": "m8", "sigla": "INF120", "nombre": "Programación I", "mencion": null, "electiva": false, "semestre": 2, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m3"}]}, {"area": "Física", "clave": "m9", "sigla": "FIS200", "nombre": "Física III", "mencion": null, "electiva": false, "semestre": 3, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m5"}]}, {"area": "Matemática", "clave": "m10", "sigla": "MAT207", "nombre": "Ecuaciones Diferenciales", "mencion": null, "electiva": false, "semestre": 3, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m6"}]}, {"area": "Computación", "clave": "m11", "sigla": "INF210", "nombre": "Programación II", "mencion": null, "electiva": false, "semestre": 3, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m7"}, {"nota": null, "clave": "m8"}]}, {"area": "Computación", "clave": "m12", "sigla": "INF211", "nombre": "Arquitectura de Computadoras", "mencion": null, "electiva": false, "semestre": 3, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m8"}]}, {"area": "Administración", "clave": "m13", "sigla": "ADM100", "nombre": "Administración", "mencion": null, "electiva": false, "semestre": 3, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Matemática", "clave": "m14", "sigla": "MAT205", "nombre": "Métodos Numéricos", "mencion": null, "electiva": false, "semestre": 4, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m10"}]}, {"area": "Matemática", "clave": "m15", "sigla": "MAT202", "nombre": "Probabilidades y Estadística I", "mencion": null, "electiva": false, "semestre": 4, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m6"}]}, {"area": "Computación", "clave": "m16", "sigla": "INF220", "nombre": "Estructura de Datos I", "mencion": null, "electiva": false, "semestre": 4, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m1"}, {"nota": null, "clave": "m11"}]}, {"area": "Administración", "clave": "m17", "sigla": "ADM200", "nombre": "Contabilidad", "mencion": null, "electiva": false, "semestre": 4, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m13"}]}, {"area": "Matemática", "clave": "m18", "sigla": "MAT302", "nombre": "Probabilidades y Estadística II", "mencion": null, "electiva": false, "semestre": 5, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m15"}]}, {"area": "Computación", "clave": "m19", "sigla": "INF312", "nombre": "Base de Datos I", "mencion": null, "electiva": false, "semestre": 5, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m16"}]}, {"area": "Computación", "clave": "m20", "sigla": "INF310", "nombre": "Estructuras de Datos II", "mencion": null, "electiva": false, "semestre": 5, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m16"}]}, {"area": "Economía", "clave": "m21", "sigla": "ECO300", "nombre": "Economía para la Gestión", "mencion": null, "electiva": false, "semestre": 5, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m17"}]}, {"area": "Administración", "clave": "m22", "sigla": "ADM330", "nombre": "Organización y Métodos", "mencion": null, "electiva": false, "semestre": 5, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m17"}]}, {"area": "Matemática", "clave": "m23", "sigla": "MAT329", "nombre": "Investigación Operativa I", "mencion": null, "electiva": false, "semestre": 6, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m18"}]}, {"area": "Computación", "clave": "m24", "sigla": "INF342", "nombre": "Sistemas de Información I", "mencion": null, "electiva": false, "semestre": 6, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m19"}]}, {"area": "Computación", "clave": "m25", "sigla": "INF322", "nombre": "Base de Datos II", "mencion": null, "electiva": false, "semestre": 6, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m19"}]}, {"area": "Computación", "clave": "m26", "sigla": "INF323", "nombre": "Sistemas Operativos I", "mencion": null, "electiva": false, "semestre": 6, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m20"}]}, {"area": "Administración", "clave": "m27", "sigla": "ADM320", "nombre": "Finanzas para la Empresa", "mencion": null, "electiva": false, "semestre": 6, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m22"}]}, {"area": "Matemática", "clave": "m28", "sigla": "MAT419", "nombre": "Investigación Operativa II", "mencion": null, "electiva": false, "semestre": 7, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m23"}]}, {"area": "Computación", "clave": "m29", "sigla": "INF412", "nombre": "Sistemas de Información II", "mencion": null, "electiva": false, "semestre": 7, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m24"}, {"nota": null, "clave": "m25"}]}, {"area": "Computación", "clave": "m30", "sigla": "INF432", "nombre": "Sistemas para el Soporte a la Toma de Decisiones", "mencion": null, "electiva": false, "semestre": 7, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m25"}, {"nota": null, "clave": "m24"}]}, {"area": "Computación", "clave": "m31", "sigla": "INF413", "nombre": "Sistemas Operativos II", "mencion": null, "electiva": false, "semestre": 7, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m26"}]}, {"area": "Computación", "clave": "m32", "sigla": "INF433", "nombre": "Redes I", "mencion": null, "electiva": false, "semestre": 7, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m26"}]}, {"area": "Economía", "clave": "m33", "sigla": "ECO449", "nombre": "Preparación y Evaluación de Proyectos", "mencion": null, "electiva": false, "semestre": 8, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m28"}]}, {"area": "Computación", "clave": "m34", "sigla": "INF422", "nombre": "Ingeniería de Software I", "mencion": null, "electiva": false, "semestre": 8, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m29"}]}, {"area": "Computación", "clave": "m35", "sigla": "INF442", "nombre": "Sistemas de Información Geográfica", "mencion": null, "electiva": false, "semestre": 8, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m29"}]}, {"area": "Computación", "clave": "m36", "sigla": "INF462", "nombre": "Auditoría Informática", "mencion": null, "electiva": false, "semestre": 8, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m27"}, {"nota": null, "clave": "m29"}, {"nota": null, "clave": "m31"}]}, {"area": "Computación", "clave": "m37", "sigla": "INF423", "nombre": "Redes II", "mencion": null, "electiva": false, "semestre": 8, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Computación", "clave": "m38", "sigla": "INF511", "nombre": "Taller de Grado I", "mencion": null, "electiva": false, "semestre": 9, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m33"}, {"nota": null, "clave": "m34"}, {"nota": null, "clave": "m35"}, {"nota": null, "clave": "m36"}, {"nota": null, "clave": "m37"}]}, {"area": "Computación", "clave": "m39", "sigla": "INF512", "nombre": "Ingeniería de Software II", "mencion": null, "electiva": false, "semestre": 9, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m33"}, {"nota": null, "clave": "m34"}, {"nota": null, "clave": "m35"}, {"nota": null, "clave": "m36"}, {"nota": null, "clave": "m37"}]}, {"area": "Computación", "clave": "m40", "sigla": "INF513", "nombre": "Tecnología Web", "mencion": null, "electiva": false, "semestre": 9, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m33"}, {"nota": null, "clave": "m34"}, {"nota": null, "clave": "m35"}, {"nota": null, "clave": "m36"}, {"nota": null, "clave": "m37"}]}, {"area": "Computación", "clave": "m41", "sigla": "INF552", "nombre": "Arquitectura de Software", "mencion": null, "electiva": false, "semestre": 9, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m33"}, {"nota": null, "clave": "m34"}, {"nota": null, "clave": "m35"}, {"nota": null, "clave": "m36"}, {"nota": null, "clave": "m37"}]}, {"area": "Titulación", "clave": "m42", "sigla": "GRL001", "nombre": "Modalidad de Titulación", "mencion": null, "electiva": false, "semestre": 10, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": [{"nota": null, "clave": "m38"}, {"nota": null, "clave": "m39"}, {"nota": null, "clave": "m40"}, {"nota": null, "clave": "m41"}]}, {"area": "Electivas", "clave": "m43", "sigla": "ELC001", "nombre": "Administración de Recursos Humanos", "mencion": null, "electiva": true, "semestre": null, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Electivas", "clave": "m44", "sigla": "ELC002", "nombre": "Costos y Presupuestos", "mencion": null, "electiva": true, "semestre": null, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Electivas", "clave": "m45", "sigla": "ELC003", "nombre": "Producción y Marketing", "mencion": null, "electiva": true, "semestre": null, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Electivas", "clave": "m46", "sigla": "ELC004", "nombre": "Reingeniería", "mencion": null, "electiva": true, "semestre": null, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Electivas", "clave": "m47", "sigla": "ELC005", "nombre": "Ingeniería de la Calidad", "mencion": null, "electiva": true, "semestre": null, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Electivas", "clave": "m48", "sigla": "ELC007", "nombre": "Introducción a la Macroeconomía", "mencion": null, "electiva": true, "semestre": null, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Electivas", "clave": "m49", "sigla": "ELC008", "nombre": "Legislación en Ciencias de la Computación", "mencion": null, "electiva": true, "semestre": null, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Computación", "clave": "m50", "sigla": "INF225", "nombre": "Diseño Centrado en el Usuario", "mencion": null, "electiva": false, "semestre": 4, "porComprobar": false, "grupoElectivo": null, "prerrequisitos": []}, {"area": "Computación", "clave": "m51", "sigla": "", "nombre": "Práctica Profesional Supervisada", "mencion": null, "electiva": false, "semestre": 9, "porComprobar": true, "grupoElectivo": null, "prerrequisitos": []}], "planCodigo": "187-4", "vigenteDesde": null, "carreraCodigo": "SIS", "carreraNombre": "Ingeniería en Sistemas", "duracionAnios": 5, "cantidadSemestres": 10}	1	2	2026-12-02 18:23:00+00	1	2026-12-02 18:23:00+00	1	\N	\N
\.


--
-- Data for Name: malla_documento; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.malla_documento (id, version_id, nombre_original, formato, tipo_contenido, tamano_bytes, sha256, clave_almacenamiento, registrado_en, registrado_por_id) FROM stdin;
1	1	malla-sistemas-187-3.pdf	PDF	application/pdf	75037	272eea8da14c93c59e68a03bae0bbc107668f35fca8af6bafde1b8b15bfaf314	16/1651ba1b-de52-4c8d-af52-fa33ac5174df	2026-02-02 13:00:00+00	1
2	2	propuesta-plan-187-4.pdf	PDF	application/pdf	75230	9022a9b4c24411f6a8bbefe5e3fe568879731b9adae53a97f8022d5c280f5418	af/af79789d-6c1b-4362-8163-971d2ee7defe	2026-11-16 19:56:00+00	1
\.


--
-- Data for Name: malla_equivalencia; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.malla_equivalencia (id, materia_origen_id, materia_destino_id, resolucion, observacion, registrado_en, registrado_por_id) FROM stdin;
1	19	72	Resolución facultativa 112/2026	Cambia el nombre de la materia; el contenido mínimo se mantiene.	2026-11-16 20:02:00+00	1
2	35	88	Resolución facultativa 158/2026	Cambia el nombre de la materia; el contenido mínimo se mantiene.	2026-11-16 20:03:00+00	1
3	40	93	Resolución facultativa 126/2026	Cambia el nombre de la materia; el contenido mínimo se mantiene.	2026-11-16 20:04:00+00	1
4	43	96	Resolución facultativa 182/2026	Cambia el nombre de la materia; el contenido mínimo se mantiene.	2026-11-16 20:08:00+00	1
5	9	62	Resolución facultativa 159/2026	\N	2026-11-16 20:11:00+00	1
6	23	76	Resolución facultativa 117/2026	\N	2026-11-16 20:14:00+00	1
\.


--
-- Data for Name: malla_equivalencia_anulacion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.malla_equivalencia_anulacion (id, equivalencia_id, motivo, registrado_en, registrado_por_id) FROM stdin;
\.


--
-- Data for Name: malla_materia; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.malla_materia (id, version_id, orden, sigla, nombre, semestre, electiva, grupo_electivo, area, mencion) FROM stdin;
1	1	1	FIS100	Física I	1	f	\N	Física	\N
2	1	2	MAT101	Cálculo I	1	f	\N	Matemática	\N
3	1	3	INF119	Estructuras Discretas	1	f	\N	Computación	\N
4	1	4	INF110	Introducción a la Informática	1	f	\N	Computación	\N
5	1	5	LIN100	Inglés Técnico I	1	f	\N	Idiomas	\N
6	1	6	FIS102	Física II	2	f	\N	Física	\N
7	1	7	MAT102	Cálculo II	2	f	\N	Matemática	\N
8	1	8	MAT103	Álgebra Lineal	2	f	\N	Matemática	\N
9	1	9	INF120	Programación I	2	f	\N	Computación	\N
10	1	10	LIN101	Inglés Técnico II	2	f	\N	Idiomas	\N
11	1	11	FIS200	Física III	3	f	\N	Física	\N
12	1	12	MAT207	Ecuaciones Diferenciales	3	f	\N	Matemática	\N
13	1	13	INF210	Programación II	3	f	\N	Computación	\N
14	1	14	INF211	Arquitectura de Computadoras	3	f	\N	Computación	\N
15	1	15	ADM100	Administración	3	f	\N	Administración	\N
16	1	16	MAT205	Métodos Numéricos	4	f	\N	Matemática	\N
17	1	17	MAT202	Probabilidades y Estadística I	4	f	\N	Matemática	\N
18	1	18	INF220	Estructura de Datos I	4	f	\N	Computación	\N
19	1	19	INF221	Programación Ensamblador	4	f	\N	Computación	\N
20	1	20	ADM200	Contabilidad	4	f	\N	Administración	\N
21	1	21	MAT302	Probabilidades y Estadística II	5	f	\N	Matemática	\N
22	1	22	INF312	Base de Datos I	5	f	\N	Computación	\N
23	1	23	INF310	Estructuras de Datos II	5	f	\N	Computación	\N
24	1	24	ECO300	Economía para la Gestión	5	f	\N	Economía	\N
25	1	25	ADM330	Organización y Métodos	5	f	\N	Administración	\N
26	1	26	MAT329	Investigación Operativa I	6	f	\N	Matemática	\N
27	1	27	INF342	Sistemas de Información I	6	f	\N	Computación	\N
28	1	28	INF322	Base de Datos II	6	f	\N	Computación	\N
29	1	29	INF323	Sistemas Operativos I	6	f	\N	Computación	\N
30	1	30	ADM320	Finanzas para la Empresa	6	f	\N	Administración	\N
31	1	31	MAT419	Investigación Operativa II	7	f	\N	Matemática	\N
32	1	32	INF412	Sistemas de Información II	7	f	\N	Computación	\N
33	1	33	INF432	Sistemas para el Soporte a la Toma de Decisiones	7	f	\N	Computación	\N
34	1	34	INF413	Sistemas Operativos II	7	f	\N	Computación	\N
35	1	35	INF433	Redes I	7	f	\N	Computación	\N
36	1	36	ECO449	Preparación y Evaluación de Proyectos	8	f	\N	Economía	\N
37	1	37	INF422	Ingeniería de Software I	8	f	\N	Computación	\N
38	1	38	INF442	Sistemas de Información Geográfica	8	f	\N	Computación	\N
39	1	39	INF462	Auditoría Informática	8	f	\N	Computación	\N
40	1	40	INF423	Redes II	8	f	\N	Computación	\N
41	1	41	INF511	Taller de Grado I	9	f	\N	Computación	\N
42	1	42	INF512	Ingeniería de Software II	9	f	\N	Computación	\N
43	1	43	INF513	Tecnología Web	9	f	\N	Computación	\N
44	1	44	INF552	Arquitectura de Software	9	f	\N	Computación	\N
45	1	45	GRL001	Modalidad de Titulación	10	f	\N	Titulación	\N
46	1	46	ELC001	Administración de Recursos Humanos	\N	t	\N	Electivas	\N
47	1	47	ELC002	Costos y Presupuestos	\N	t	\N	Electivas	\N
48	1	48	ELC003	Producción y Marketing	\N	t	\N	Electivas	\N
49	1	49	ELC004	Reingeniería	\N	t	\N	Electivas	\N
50	1	50	ELC005	Ingeniería de la Calidad	\N	t	\N	Electivas	\N
51	1	51	ELC006	Benchmarking	\N	t	\N	Electivas	\N
52	1	52	ELC007	Introducción a la Macroeconomía	\N	t	\N	Electivas	\N
53	1	53	ELC008	Legislación en Ciencias de la Computación	\N	t	\N	Electivas	\N
54	2	1	FIS100	Física I	1	f	\N	Física	\N
55	2	2	MAT101	Cálculo I	1	f	\N	Matemática	\N
56	2	3	INF119	Estructuras Discretas	1	f	\N	Computación	\N
57	2	4	INF110	Introducción a la Informática	1	f	\N	Computación	\N
58	2	5	LIN100	Inglés Técnico I	1	f	\N	Idiomas	\N
59	2	6	FIS102	Física II	2	f	\N	Física	\N
60	2	7	MAT102	Cálculo II	2	f	\N	Matemática	\N
61	2	8	MAT103	Álgebra Lineal	2	f	\N	Matemática	\N
62	2	9	INF120	Programación I	2	f	\N	Computación	\N
63	2	10	LIN101	Inglés Técnico II	2	f	\N	Idiomas	\N
64	2	11	FIS200	Física III	3	f	\N	Física	\N
65	2	12	MAT207	Ecuaciones Diferenciales	3	f	\N	Matemática	\N
66	2	13	INF210	Programación II	3	f	\N	Computación	\N
67	2	14	INF211	Arquitectura de Computadoras	3	f	\N	Computación	\N
68	2	15	ADM100	Administración	3	f	\N	Administración	\N
69	2	16	MAT205	Métodos Numéricos	4	f	\N	Matemática	\N
70	2	17	MAT202	Probabilidades y Estadística I	4	f	\N	Matemática	\N
71	2	18	INF220	Estructura de Datos I	4	f	\N	Computación	\N
72	2	19	INF221	Programación Web I	4	f	\N	Computación	\N
73	2	20	ADM200	Contabilidad	4	f	\N	Administración	\N
74	2	21	MAT302	Probabilidades y Estadística II	5	f	\N	Matemática	\N
75	2	22	INF312	Base de Datos I	5	f	\N	Computación	\N
76	2	23	INF310	Estructuras de Datos II	5	f	\N	Computación	\N
77	2	24	ECO300	Economía para la Gestión	5	f	\N	Economía	\N
78	2	25	ADM330	Organización y Métodos	5	f	\N	Administración	\N
79	2	26	MAT329	Investigación Operativa I	6	f	\N	Matemática	\N
80	2	27	INF342	Sistemas de Información I	6	f	\N	Computación	\N
81	2	28	INF322	Base de Datos II	6	f	\N	Computación	\N
82	2	29	INF323	Sistemas Operativos I	6	f	\N	Computación	\N
83	2	30	ADM320	Finanzas para la Empresa	6	f	\N	Administración	\N
84	2	31	MAT419	Investigación Operativa II	7	f	\N	Matemática	\N
85	2	32	INF412	Sistemas de Información II	7	f	\N	Computación	\N
86	2	33	INF432	Sistemas para el Soporte a la Toma de Decisiones	7	f	\N	Computación	\N
87	2	34	INF413	Sistemas Operativos II	7	f	\N	Computación	\N
88	2	35	INF433	Redes y Comunicaciones I	7	f	\N	Computación	\N
89	2	36	ECO449	Preparación y Evaluación de Proyectos	8	f	\N	Economía	\N
90	2	37	INF422	Ingeniería de Software I	8	f	\N	Computación	\N
91	2	38	INF442	Sistemas de Información Geográfica	8	f	\N	Computación	\N
92	2	39	INF462	Auditoría Informática	8	f	\N	Computación	\N
93	2	40	INF423	Redes y Comunicaciones II	8	f	\N	Computación	\N
94	2	41	INF511	Taller de Grado I	9	f	\N	Computación	\N
95	2	42	INF512	Ingeniería de Software II	9	f	\N	Computación	\N
96	2	43	INF513	Desarrollo de Aplicaciones en la Nube	9	f	\N	Computación	\N
97	2	44	INF552	Arquitectura de Software	9	f	\N	Computación	\N
98	2	45	GRL001	Modalidad de Titulación	10	f	\N	Titulación	\N
99	2	46	ELC001	Administración de Recursos Humanos	\N	t	\N	Electivas	\N
100	2	47	ELC002	Costos y Presupuestos	\N	t	\N	Electivas	\N
101	2	48	ELC003	Producción y Marketing	\N	t	\N	Electivas	\N
102	2	49	ELC004	Reingeniería	\N	t	\N	Electivas	\N
103	2	50	ELC005	Ingeniería de la Calidad	\N	t	\N	Electivas	\N
104	2	51	ELC006	Benchmarking	\N	t	\N	Electivas	\N
105	2	52	ELC007	Introducción a la Macroeconomía	\N	t	\N	Electivas	\N
106	2	53	ELC008	Legislación en Ciencias de la Computación	\N	t	\N	Electivas	\N
107	2	54	INF450	Inteligencia Artificial	8	f	\N	Computación	\N
108	2	55	INF560	Seguridad de la Información	9	f	\N	Computación	\N
109	2	56	ELC009	Ciencia de Datos Aplicada	\N	t	\N	Electivas	\N
\.


--
-- Data for Name: malla_relacion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.malla_relacion (id, version_id, tipo, materia_origen_id, materia_destino_id, nota) FROM stdin;
1	1	PRERREQUISITO	1	6	\N
2	1	PRERREQUISITO	6	11	\N
3	1	PRERREQUISITO	2	7	\N
4	1	PRERREQUISITO	2	18	\N
5	1	PRERREQUISITO	7	12	\N
6	1	PRERREQUISITO	7	17	\N
7	1	PRERREQUISITO	3	8	\N
8	1	PRERREQUISITO	8	13	\N
9	1	PRERREQUISITO	4	9	\N
10	1	PRERREQUISITO	9	13	\N
11	1	PRERREQUISITO	9	14	\N
12	1	PRERREQUISITO	5	10	\N
13	1	PRERREQUISITO	12	16	\N
14	1	PRERREQUISITO	13	18	\N
15	1	PRERREQUISITO	14	19	\N
16	1	PRERREQUISITO	15	20	\N
17	1	PRERREQUISITO	17	21	\N
18	1	PRERREQUISITO	18	22	\N
19	1	PRERREQUISITO	18	23	\N
20	1	PRERREQUISITO	20	24	\N
21	1	PRERREQUISITO	20	25	\N
22	1	PRERREQUISITO	21	26	\N
23	1	PRERREQUISITO	22	27	\N
24	1	PRERREQUISITO	22	28	\N
25	1	PRERREQUISITO	23	29	\N
26	1	PRERREQUISITO	25	30	\N
27	1	PRERREQUISITO	26	31	\N
28	1	PRERREQUISITO	27	32	\N
29	1	PRERREQUISITO	28	33	\N
30	1	PRERREQUISITO	29	34	\N
31	1	PRERREQUISITO	29	35	\N
32	1	PRERREQUISITO	30	39	\N
33	1	PRERREQUISITO	31	36	\N
34	1	PRERREQUISITO	32	37	\N
35	1	PRERREQUISITO	32	38	\N
36	1	PRERREQUISITO	32	39	\N
37	1	PRERREQUISITO	34	39	\N
38	1	PRERREQUISITO	41	45	\N
39	1	PRERREQUISITO	42	45	\N
40	1	PRERREQUISITO	43	45	\N
41	1	PRERREQUISITO	44	45	\N
42	1	PRERREQUISITO	28	32	\N
43	1	PRERREQUISITO	27	33	\N
44	1	PRERREQUISITO	36	41	\N
45	1	PRERREQUISITO	36	42	\N
46	1	PRERREQUISITO	36	43	\N
47	1	PRERREQUISITO	36	44	\N
48	1	PRERREQUISITO	37	41	\N
49	1	PRERREQUISITO	37	42	\N
50	1	PRERREQUISITO	37	43	\N
51	1	PRERREQUISITO	37	44	\N
52	1	PRERREQUISITO	38	41	\N
53	1	PRERREQUISITO	38	42	\N
54	1	PRERREQUISITO	38	43	\N
55	1	PRERREQUISITO	38	44	\N
56	1	PRERREQUISITO	39	41	\N
57	1	PRERREQUISITO	39	42	\N
58	1	PRERREQUISITO	39	43	\N
59	1	PRERREQUISITO	39	44	\N
60	1	PRERREQUISITO	40	41	\N
61	1	PRERREQUISITO	40	42	\N
62	1	PRERREQUISITO	40	43	\N
63	1	PRERREQUISITO	40	44	\N
64	2	PRERREQUISITO	54	59	\N
65	2	PRERREQUISITO	59	64	\N
66	2	PRERREQUISITO	55	60	\N
67	2	PRERREQUISITO	55	71	\N
68	2	PRERREQUISITO	60	65	\N
69	2	PRERREQUISITO	60	70	\N
70	2	PRERREQUISITO	56	61	\N
71	2	PRERREQUISITO	61	66	\N
72	2	PRERREQUISITO	57	62	\N
73	2	PRERREQUISITO	62	66	\N
74	2	PRERREQUISITO	62	67	\N
75	2	PRERREQUISITO	58	63	\N
76	2	PRERREQUISITO	65	69	\N
77	2	PRERREQUISITO	66	71	\N
78	2	PRERREQUISITO	67	72	\N
79	2	PRERREQUISITO	68	73	\N
80	2	PRERREQUISITO	70	74	\N
81	2	PRERREQUISITO	71	75	\N
82	2	PRERREQUISITO	71	76	\N
83	2	PRERREQUISITO	73	77	\N
84	2	PRERREQUISITO	73	78	\N
85	2	PRERREQUISITO	74	79	\N
86	2	PRERREQUISITO	75	80	\N
87	2	PRERREQUISITO	75	81	\N
88	2	PRERREQUISITO	76	82	\N
89	2	PRERREQUISITO	78	83	\N
90	2	PRERREQUISITO	79	84	\N
91	2	PRERREQUISITO	80	85	\N
92	2	PRERREQUISITO	81	86	\N
93	2	PRERREQUISITO	82	87	\N
94	2	PRERREQUISITO	82	88	\N
95	2	PRERREQUISITO	83	92	\N
96	2	PRERREQUISITO	84	89	\N
97	2	PRERREQUISITO	85	90	\N
98	2	PRERREQUISITO	85	91	\N
99	2	PRERREQUISITO	85	92	\N
100	2	PRERREQUISITO	87	92	\N
101	2	PRERREQUISITO	94	98	\N
102	2	PRERREQUISITO	95	98	\N
103	2	PRERREQUISITO	96	98	\N
104	2	PRERREQUISITO	97	98	\N
105	2	PRERREQUISITO	81	85	\N
106	2	PRERREQUISITO	80	86	\N
107	2	PRERREQUISITO	89	94	\N
108	2	PRERREQUISITO	89	95	\N
109	2	PRERREQUISITO	89	96	\N
110	2	PRERREQUISITO	89	97	\N
111	2	PRERREQUISITO	90	94	\N
112	2	PRERREQUISITO	90	95	\N
113	2	PRERREQUISITO	90	96	\N
114	2	PRERREQUISITO	90	97	\N
115	2	PRERREQUISITO	91	94	\N
116	2	PRERREQUISITO	91	95	\N
117	2	PRERREQUISITO	91	96	\N
118	2	PRERREQUISITO	91	97	\N
119	2	PRERREQUISITO	92	94	\N
120	2	PRERREQUISITO	92	95	\N
121	2	PRERREQUISITO	92	96	\N
122	2	PRERREQUISITO	92	97	\N
123	2	PRERREQUISITO	93	94	\N
124	2	PRERREQUISITO	93	95	\N
125	2	PRERREQUISITO	93	96	\N
126	2	PRERREQUISITO	93	97	\N
127	2	PRERREQUISITO	74	107	\N
128	2	PRERREQUISITO	93	108	\N
\.


--
-- Data for Name: malla_version; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.malla_version (id, carrera_codigo, carrera_nombre, plan_codigo, numero, fuente, vigente_desde, observacion, basada_en_id, registrado_en, registrado_por_id, duracion_anios, cantidad_semestres) FROM stdin;
1	SIS	Ingeniería en Sistemas	187-3	1	Documento fuente: malla-sistemas-187-3.pdf	2016-02-01	\N	\N	2026-02-02 13:00:00+00	1	5	10
2	SIS	Ingeniería en Sistemas	187-4	2	Documento fuente: propuesta-plan-187-4.pdf	2027-02-01	\N	1	2026-11-16 19:56:00+00	1	5	10
\.


--
-- Data for Name: malla_vigencia; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.malla_vigencia (id, carrera_codigo, plan_codigo, version_id, motivo, registrado_en, registrado_por_id) FROM stdin;
1	SIS	187-3	1	Plan con el que está inscrita la mayoría de los estudiantes.	2026-02-02 13:04:00+00	1
2	SIS	187-4	2	Plan actualizado por la comisión curricular para los ingresos de 2027.	2026-11-16 19:59:00+00	1
\.


--
-- Data for Name: mesa_curso; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.mesa_curso (id, tipo, carrera_codigo, periodo, malla_version_id, registrado_en, registrado_por_id) FROM stdin;
1	MESA_EXAMINADORA	SIS	1-2026	1	2026-05-11 12:52:00+00	2
2	MESA_EXAMINADORA	SIS	2-2026	1	2026-10-13 13:38:00+00	2
3	CURSO_VERANO	SIS	VERANO 2027	1	2026-11-18 12:01:00+00	2
4	MESA_EXTRAORDINARIA	SIS	2-2026	1	2026-12-03 20:22:00+00	2
\.


--
-- Data for Name: mesa_curso_docente; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.mesa_curso_docente (id, version_id, sesion_id, orden, docente_id) FROM stdin;
1	1	1	1	5
2	1	1	2	46
3	1	2	1	37
4	1	2	2	47
5	1	3	1	21
6	1	3	2	44
7	1	4	1	2
8	1	4	2	44
9	1	5	1	5
10	1	5	2	46
11	1	6	1	27
12	1	6	2	47
13	1	7	1	2
14	1	7	2	44
15	1	8	1	5
16	1	8	2	46
17	1	9	1	42
18	1	9	2	44
19	1	10	1	5
20	1	10	2	46
21	1	11	1	22
22	1	11	2	44
23	1	12	1	36
24	1	12	2	46
25	1	13	1	5
26	1	13	2	46
27	1	14	1	33
28	1	14	2	44
29	1	15	1	3
30	1	15	2	44
31	2	16	1	15
32	2	16	2	46
33	2	17	1	27
34	2	17	2	47
35	2	18	1	11
36	2	18	2	44
37	2	19	1	12
38	2	19	2	44
39	2	20	1	6
40	2	20	2	46
41	2	21	1	37
42	2	21	2	47
43	2	22	1	2
44	2	22	2	44
45	2	23	1	45
46	2	23	2	46
47	2	24	1	32
48	2	24	2	44
49	2	25	1	35
50	2	25	2	46
51	2	26	1	21
52	2	26	2	44
53	2	27	1	26
54	2	27	2	46
55	2	28	1	26
56	2	28	2	46
57	2	29	1	32
58	2	29	2	44
59	2	30	1	12
60	2	30	2	44
61	3	31	1	15
62	3	31	2	46
63	3	32	1	27
64	3	32	2	47
65	3	33	1	11
66	3	33	2	44
67	3	34	1	12
68	3	34	2	44
69	3	35	1	6
70	3	35	2	46
71	3	36	1	37
72	3	36	2	47
73	3	37	1	2
74	3	37	2	44
75	3	38	1	45
76	3	38	2	46
77	3	39	1	32
78	3	39	2	44
79	3	40	1	35
80	3	40	2	46
81	3	41	1	21
82	3	41	2	44
83	3	42	1	26
84	3	42	2	46
85	3	43	1	26
86	3	43	2	46
87	3	44	1	32
88	3	44	2	44
89	3	45	1	12
90	3	45	2	44
91	5	51	1	1
92	5	51	2	44
93	5	52	1	21
94	5	52	2	44
95	5	53	1	2
96	5	53	2	44
97	5	54	1	19
98	5	54	2	49
\.


--
-- Data for Name: mesa_curso_documento; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.mesa_curso_documento (id, mesa_curso_id, nombre_original, formato, tipo_contenido, tamano_bytes, sha256, clave_almacenamiento, registrado_en, registrado_por_id) FROM stdin;
1	4	autorizacion-mesa-extraordinaria.pdf	PDF	application/pdf	68137	b7f2ec8cbb76de02a5b619314dbacd4c7d7e43f880ddf51f977b0cc7a7a002f1	9a/9abf28a7-a92b-46d3-8d3b-68f0b9fe3799	2026-12-03 20:22:00+00	2
\.


--
-- Data for Name: mesa_curso_oficio; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.mesa_curso_oficio (id, version_id, codigo, fecha, observacion, registrado_en, registrado_por_id) FROM stdin;
1	1	DIR-SIS 118/2026	2026-06-10	Remitido al CPD para habilitar las mesas.	2026-06-10 19:26:00+00	2
2	3	DIR-SIS 241/2026	2026-11-05	\N	2026-11-05 17:10:00+00	2
\.


--
-- Data for Name: mesa_curso_sesion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.mesa_curso_sesion (id, version_id, malla_version_id, materia_id, orden, fecha, hora_inicio, hora_fin, aula, aplica_a) FROM stdin;
1	1	1	2	1	2026-06-29	08:00:00	10:00:00	Aula 12	TODOS
2	1	1	1	2	2026-06-29	10:30:00	12:30:00	Aula 12	TODOS
3	1	1	4	3	2026-06-29	14:30:00	16:30:00	Aula 14	REPITENTES
4	1	1	3	4	2026-06-30	08:00:00	10:00:00	Aula 14	TODOS
5	1	1	7	5	2026-06-30	10:30:00	12:30:00	Aula 21	REPITENTES
6	1	1	6	6	2026-06-30	14:30:00	16:30:00	Aula 23	TODOS
7	1	1	9	7	2026-07-01	08:00:00	10:00:00	Aula magna	TODOS
8	1	1	8	8	2026-07-01	10:30:00	12:30:00	Aula 23	REPITENTES
9	1	1	13	9	2026-07-01	14:30:00	16:30:00	Aula 14	TODOS
10	1	1	12	10	2026-07-02	08:00:00	10:00:00	Aula magna	TODOS
11	1	1	18	11	2026-07-02	10:30:00	12:30:00	Aula 12	TODOS
12	1	1	17	12	2026-07-02	14:30:00	16:30:00	Aula 23	TODOS
13	1	1	16	13	2026-07-03	08:00:00	10:00:00	Laboratorio 1	TODOS
14	1	1	23	14	2026-07-03	10:30:00	12:30:00	Aula 12	TODOS
15	1	1	22	15	2026-07-03	14:30:00	16:30:00	Aula 23	TODOS
16	2	1	2	1	2026-12-07	08:00:00	10:00:00	Aula 12	TODOS
17	2	1	1	2	2026-12-07	10:30:00	12:30:00	Aula 12	TODOS
18	2	1	4	3	2026-12-07	14:30:00	16:30:00	Aula 14	REPITENTES
19	2	1	3	4	2026-12-08	08:00:00	10:00:00	Aula 14	TODOS
20	2	1	7	5	2026-12-08	10:30:00	12:30:00	Aula 21	TODOS
21	2	1	6	6	2026-12-08	14:30:00	16:30:00	Aula 23	TODOS
22	2	1	9	7	2026-12-09	08:00:00	10:00:00	Aula magna	TODOS
23	2	1	8	8	2026-12-09	10:30:00	12:30:00	Aula 23	TODOS
24	2	1	13	9	2026-12-09	14:30:00	16:30:00	Aula 14	TODOS
25	2	1	12	10	2026-12-10	08:00:00	10:00:00	Aula magna	REPITENTES
26	2	1	18	11	2026-12-10	10:30:00	12:30:00	Aula 12	TODOS
27	2	1	17	12	2026-12-10	14:30:00	16:30:00	Aula 23	TODOS
28	2	1	16	13	2026-12-11	08:00:00	10:00:00	Laboratorio 1	REPITENTES
29	2	1	27	14	2026-12-11	10:30:00	12:30:00	Aula 21	TODOS
30	2	1	28	15	2026-12-11	14:30:00	16:30:00	Aula 23	TODOS
31	3	1	2	1	2026-12-07	08:00:00	10:00:00	Aula 12	TODOS
32	3	1	1	2	2026-12-07	10:30:00	12:30:00	Aula 12	TODOS
33	3	1	4	3	2026-12-07	14:30:00	16:30:00	Aula 14	REPITENTES
34	3	1	3	4	2026-12-08	08:00:00	10:00:00	Aula 14	TODOS
35	3	1	7	5	2026-12-08	10:30:00	12:30:00	Aula 21	TODOS
36	3	1	6	6	2026-12-08	14:30:00	16:30:00	Aula 23	TODOS
37	3	1	9	7	2026-12-09	08:00:00	10:00:00	Aula magna	TODOS
38	3	1	8	8	2026-12-09	10:30:00	12:30:00	Aula 23	TODOS
39	3	1	13	9	2026-12-09	14:30:00	16:30:00	Aula 14	TODOS
40	3	1	12	10	2026-12-10	08:00:00	10:00:00	Aula magna	REPITENTES
41	3	1	18	11	2026-12-10	10:30:00	12:30:00	Aula 12	TODOS
42	3	1	17	12	2026-12-10	14:30:00	16:30:00	Aula 23	TODOS
43	3	1	16	13	2026-12-11	08:00:00	10:00:00	Laboratorio 1	REPITENTES
44	3	1	27	14	2026-12-11	10:30:00	12:30:00	Aula 21	TODOS
45	3	1	28	15	2026-12-11	18:30:00	20:30:00	Aula 23	TODOS
46	4	1	2	1	\N	\N	\N	\N	TODOS
47	4	1	9	2	\N	\N	\N	\N	TODOS
48	4	1	1	3	\N	\N	\N	\N	TODOS
49	4	1	13	4	\N	\N	\N	\N	TODOS
50	4	1	17	5	\N	\N	\N	\N	TODOS
51	5	1	37	1	2026-12-16	08:00:00	10:00:00	Aula 14	TODOS
52	5	1	38	2	2026-12-16	10:30:00	12:30:00	Aula 21	TODOS
53	5	1	39	3	2026-12-17	08:00:00	10:00:00	Aula 14	TODOS
54	5	1	36	4	2026-12-17	10:30:00	12:30:00	Aula 21	REPITENTES
\.


--
-- Data for Name: mesa_curso_version; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.mesa_curso_version (id, mesa_curso_id, malla_version_id, numero, documento_id, motivo_cambio, registrado_en, registrado_por_id) FROM stdin;
1	1	1	1	\N	\N	2026-05-11 12:52:00+00	2
2	2	1	1	\N	\N	2026-10-13 13:38:00+00	2
3	2	1	2	\N	Se cambió el horario de Base de Datos II para evitar el cruce observado.	2026-10-27 20:58:00+00	2
4	3	1	1	\N	\N	2026-11-18 12:01:00+00	2
5	4	1	1	1	\N	2026-12-03 20:22:00+00	2
\.


--
-- Data for Name: mesa_extraordinaria_carta; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.mesa_extraordinaria_carta (id, estudiante_nombre, estudiante_registro, fecha, documento_id, registrado_en, registrado_por_id) FROM stdin;
1	Sebastián Terrazas Egüez	220050732	2026-06-08	110	2026-06-08 14:40:00+00	3
2	Camilo Luis Landívar Yabeta	219089578	2026-06-09	111	2026-06-09 17:26:00+00	3
3	Tomás Peinado Terrazas	218018106	2026-06-10	112	2026-06-10 15:58:00+00	3
4	Silvana Luz Velarde Mamani	219082285	2026-06-11	113	2026-06-11 16:44:00+00	3
5	Fabiola María Urquiza Gutiérrez	221033475	2026-06-12	114	2026-06-12 15:18:00+00	3
6	Lorena Cecilia Parada Cuéllar	220037117	2026-06-15	115	2026-06-15 17:22:00+00	3
7	Erick Ribera Mamani	221080523	2026-11-23	161	2026-11-23 14:12:00+00	3
8	Silvana Belén Saucedo Limpias	218019494	2026-11-23	162	2026-11-23 14:46:00+00	3
9	Valeria Isabel Barbery Moreno	220092223	2026-11-24	165	2026-11-24 13:12:00+00	3
10	Camila Moreno Saucedo	221038415	2026-11-24	166	2026-11-24 15:17:00+00	3
11	Fabiola María Ortiz Arteaga	221045647	2026-11-25	167	2026-11-25 17:41:00+00	3
12	Natalia Céspedes Balcázar	220046312	2026-11-26	168	2026-11-26 13:06:00+00	3
13	Alejandra Belén Cuéllar Vaca	218098709	2026-11-27	171	2026-11-27 19:02:00+00	3
14	Dante Javier Egüez Quiroga	219075685	2026-11-30	173	2026-11-30 14:32:00+00	3
\.


--
-- Data for Name: modalidad; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.modalidad (codigo, nombre, habilitada) FROM stdin;
PRESENCIAL	Presencial	t
VIRTUAL	Virtual	f
\.


--
-- Data for Name: ocr_procesamiento; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.ocr_procesamiento (id, origen, correspondencia_id, adjunto_id, sha256_original, estado, codigo_error, mensaje_error, motor, paginas, solicitado_en, solicitado_por_id, iniciado_en, finalizado_en, validado_en, validado_por_id) FROM stdin;
1	CORRESPONDENCIA_ADJUNTO	1	1	84536057409a1daf19a0b5b52f6e1a4f60acaf7a148a3ec264f15a1b6c441b7d	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-02-04 13:38:00+00	3	2026-02-04 13:38:00+00	2026-02-04 13:41:00+00	2026-02-04 13:41:00+00	3
2	CORRESPONDENCIA_ADJUNTO	3	2	b744ed3ecd59e5f5f64e6571690ce71d2b00783f7d13b18de141407cd7b30b7b	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-02-09 15:38:00+00	3	2026-02-09 15:38:00+00	2026-02-09 15:39:00+00	2026-02-09 15:39:00+00	3
3	CORRESPONDENCIA_ADJUNTO	4	3	5414e9e16f39716383c9ed577a08fa423894519ab7be200a44e860ac2b51d2c9	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-02-11 19:43:00+00	3	2026-02-11 19:43:00+00	2026-02-11 19:44:00+00	2026-02-11 19:44:00+00	3
4	CORRESPONDENCIA_ADJUNTO	12	4	c9a682a77e6d64742d69a8990a3338f5d0d5f322fa2b5a589f70c6debd409e61	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-03-03 16:45:00+00	3	2026-03-03 16:45:00+00	2026-03-03 16:48:00+00	2026-03-03 16:52:00+00	3
5	CORRESPONDENCIA_ADJUNTO	16	5	3a007fa1d45b17431310f1563a92fea584af6726e982d804cc66f848bb26bf60	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-03-17 12:52:00+00	3	2026-03-17 12:52:00+00	2026-03-17 12:55:00+00	2026-03-17 12:59:00+00	3
6	CORRESPONDENCIA_ADJUNTO	27	6	867c2fd42096e2cba40b860d31ab4d509a213fa687bef77f2b9b60c251300521	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-05-05 12:33:00+00	3	2026-05-05 12:33:00+00	2026-05-05 12:35:00+00	2026-05-05 12:35:00+00	3
7	CORRESPONDENCIA_ADJUNTO	28	7	3860de8b7820689f2417d3570973db1641f237e59a6924fe34ea04e082f6df03	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-05-12 18:17:00+00	3	2026-05-12 18:17:00+00	2026-05-12 18:18:00+00	2026-05-12 18:18:00+00	3
8	CORRESPONDENCIA_ADJUNTO	38	8	9c08dcac9dc26592c6e5c05e0540889f4286c961a56c7ff76c5a2cdb371f46db	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-06-17 16:27:00+00	3	2026-06-17 16:27:00+00	2026-06-17 16:31:00+00	2026-06-17 16:31:00+00	3
9	CORRESPONDENCIA_ADJUNTO	45	9	243d4d3c47e696699cde18c32946220466d8ed15d1c035603ec107dcb20d53cb	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-07-15 18:18:00+00	3	2026-07-15 18:18:00+00	2026-07-15 18:20:00+00	2026-07-15 18:20:00+00	3
10	CORRESPONDENCIA_ADJUNTO	53	10	427a4f091f8ad2fe141b20069c9233411018d4cab28ccf639b0bb27d88f7a939	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-08-18 13:18:00+00	3	2026-08-18 13:18:00+00	2026-08-18 13:20:00+00	2026-08-18 13:20:00+00	3
11	CORRESPONDENCIA_ADJUNTO	57	11	d50f7d79eb8b84b9d0b5c9c365b2158b1dd3727f88ac178033b60c3d6ed3d322	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-09-09 15:01:00+00	3	2026-09-09 15:01:00+00	2026-09-09 15:03:00+00	2026-09-09 15:03:00+00	3
12	CORRESPONDENCIA_ADJUNTO	66	12	92337ed458c2b41e953f8b02e2e833230e57c001a0632a40e13eb2f536d3f288	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-10-14 19:58:00+00	3	2026-10-14 19:58:00+00	2026-10-14 20:01:00+00	2026-10-14 20:01:00+00	3
13	CORRESPONDENCIA_ADJUNTO	70	13	1ec47237482ee201bd4609090891f5a71e139bba28029a4e51cd1ee916bbbd51	VALIDADO	\N	\N	tesseract 5.5.0	1	2026-11-04 19:24:00+00	3	2026-11-04 19:24:00+00	2026-11-04 19:26:00+00	2026-11-04 19:26:00+00	3
14	CORRESPONDENCIA_ADJUNTO	73	14	0d3fe981d9869f0791ba8b39bff221035f9a42783f7004d45305da67a845841b	EXTRAIDO	\N	\N	tesseract 5.5.0	1	2026-11-17 18:25:00+00	3	2026-11-17 18:25:00+00	2026-11-17 18:27:00+00	\N	\N
15	CORRESPONDENCIA_ADJUNTO	78	15	beff901cec7fa16829f0c99640997c0fceaacc7ec49e1756ceae5c6dbcd713a4	EXTRAIDO	\N	\N	tesseract 5.5.0	1	2026-11-27 16:39:00+00	3	2026-11-27 16:39:00+00	2026-11-27 16:40:00+00	\N	\N
16	CORRESPONDENCIA_ADJUNTO	79	16	f9a1c48a4d318c86345f547951c40f28bcb74422ac52215029bf8f01e6a4f205	EXTRAIDO	\N	\N	tesseract 5.5.0	1	2026-12-01 15:27:00+00	3	2026-12-01 15:27:00+00	2026-12-01 15:30:00+00	\N	\N
\.


--
-- Data for Name: ocr_segmento; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.ocr_segmento (id, procesamiento_id, pagina, orden, texto, confianza) FROM stdin;
1	1	1	1	Vicedecanato FICCT	92.73
2	1	1	2	Santa Cruz de la Sierra, 3 de febrero de 2026	96.61
3	1	1	3	VD 121/2026	96.67
4	1	1	4	Señor(a):	91.74
5	1	1	5	Marcelo Antelo Rivero	96.73
6	1	1	6	Director de Carrera de Ingeniería en Sistemas	96.67
7	1	1	7	Presente	96.78
8	1	1	8	Ref.: Calendario académico de la gestión 2026	96.01
9	1	1	9	De mi consideración:	96.62
10	1	1	10	Remite el calendario académico aprobado y solicita difundirlo entre docentes y estudiantes de	96.64
11	1	1	11	la carrera.	96.34
12	1	1	12	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
13	1	1	13	Sin otro particular, saludo a usted atentamente.	96.65
14	1	1	14	MSc. Elvira Cronenbold Salas	92.19
15	1	1	15	Vicedecanato FICCT	91.81
16	1	1	16	Documento de demostración del sistema. Personas y datos inventados.	96.50
17	2	1	1	Dirección Administrativa y Financiera	96.64
18	2	1	2	Santa Cruz de la Sierra, 7 de febrero de 2026	96.69
19	2	1	3	ADM 446/2026	96.71
20	2	1	4	Señor(a):	91.74
21	2	1	5	Marcelo Antelo Rivero	96.73
22	2	1	6	Director de Carrera de Ingeniería en Sistemas	96.67
23	2	1	7	Presente	96.78
24	2	1	8	Ref.: Cronograma para la elaboración del POA reformulado 2026	94.63
25	2	1	9	De mi consideración:	96.62
26	2	1	10	Fija las fechas de entrega del POA reformulado y los formatos que debe usar cada unidad.	95.91
27	2	1	11	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
28	2	1	12	Sin otro particular, saludo a usted atentamente.	96.65
29	2	1	13	Lic. Óscar Tarradelles Peña	94.84
30	2	1	14	Dirección Administrativa y Financiera	96.67
31	2	1	15	Documento de demostración del sistema. Personas y datos inventados.	96.50
32	3	1	1	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones	95.87
33	3	1	2	Dirección de Carrera de Ingeniería en Sistemas	96.37
34	3	1	3	Santa Cruz de la Sierra, 11 de febrero de 2026	96.62
35	3	1	4	DIR-SIS 027/2026	94.04
36	3	1	5	Señor(a):	91.55
37	3	1	6	MSc. Elvira Cronenbold Salas	91.76
38	3	1	7	Vicedecanato FICCT	91.75
39	3	1	8	Presente	96.52
40	3	1	9	Ref.: Remisión de la oferta académica 1-2026 para aprobación	95.34
41	3	1	10	De mi consideración:	96.35
42	3	1	11	Remite la oferta de grupos, horarios y docentes del primer semestre para su aprobación.	96.56
43	3	1	12	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
44	3	1	13	Sin otro particular, saludo a usted atentamente.	96.65
45	3	1	14	Marcelo Antelo Rivero	96.25
46	3	1	15	Director de Carrera de Ingeniería en Sistemas	96.59
47	3	1	16	Documento de demostración del sistema. Personas y datos inventados.	96.50
48	4	1	1	Registro y Admisiones	94.25
49	4	1	2	Santa Cruz de la Sierra, 2 de marzo de 2026	96.46
50	4	1	3	RYA 168/2026	94.51
51	4	1	4	Señor(a):	92.40
52	4	1	5	Marcelo Antelo Rivero	96.40
53	4	1	6	Director de Carrera de Ingeniería en Sistemas	96.90
54	4	1	7	Presente	96.99
55	4	1	8	Ref.: Observaciones a expedientes de cambio de carrera	96.04
56	4	1	9	De mi consideración:	96.93
57	4	1	10	Devuelve cuatro expedientes con observaciones en el certificado de no deudor.	96.72
58	4	1	11	Agradezco considerar los plazos indicados y quedo a disposición para cualquier	96.60
59	4	1	12	consulta.	96.69
60	4	1	13	Sin otro particular, saludo a usted atentamente.	96.93
61	4	1	14	Lic. Noemí Barrientos Áñez	94.36
62	4	1	15	Registro y Admisiones	96.63
63	5	1	1	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones	95.87
64	5	1	2	Dirección de Carrera de Ingeniería en Sistemas	96.37
65	5	1	3	Santa Cruz de la Sierra, 17 de marzo de 2026	96.53
66	5	1	4	DIR-SIS 046/2026	94.63
67	5	1	5	Señor(a):	91.55
68	5	1	6	MSc. Elvira Cronenbold Salas	91.76
69	5	1	7	Vicedecanato FICCT	91.75
70	5	1	8	Presente	96.52
71	5	1	9	Ref.: Solicitud de designación de docentes interinos	95.70
72	5	1	10	De mi consideración:	96.35
73	5	1	11	Solicita la designación de dos docentes interinos para cubrir grupos sin docente.	96.46
74	5	1	12	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
75	5	1	13	Sin otro particular, saludo a usted atentamente.	96.65
76	5	1	14	Marcelo Antelo Rivero	96.25
77	5	1	15	Director de Carrera de Ingeniería en Sistemas	96.59
78	5	1	16	Documento de demostración del sistema. Personas y datos inventados.	96.50
79	6	1	1	Dirección Universitaria de Planificación	96.65
80	6	1	2	Santa Cruz de la Sierra, 5 de mayo de 2026	96.48
81	6	1	3	PLAN 131/2026	96.83
82	6	1	4	Señor(a):	91.74
83	6	1	5	Marcelo Antelo Rivero	96.73
84	6	1	6	Director de Carrera de Ingeniería en Sistemas	96.67
85	6	1	7	Presente	96.78
86	6	1	8	Ref.: Solicitud de indicadores de gestión del primer trimestre	95.95
87	6	1	9	De mi consideración:	96.35
88	6	1	10	Solicita los indicadores de titulación, eventos y ejecución del POA.	91.69
89	6	1	11	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
90	6	1	12	Sin otro particular, saludo a usted atentamente.	96.65
91	6	1	13	Ing. Gloria Canedo Soria	96.67
92	6	1	14	Dirección Universitaria de Planificación	96.62
93	6	1	15	Documento de demostración del sistema. Personas y datos inventados.	96.50
94	7	1	1	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones	95.87
95	7	1	2	Dirección de Carrera de Ingeniería en Sistemas	96.37
96	7	1	3	Santa Cruz de la Sierra, 12 de mayo de 2026	96.33
97	7	1	4	DIR-SIS 069/2026	94.50
98	7	1	5	Señor(a):	91.55
99	7	1	6	MSc. Elvira Cronenbold Salas	91.76
100	7	1	7	Vicedecanato FICCT	91.75
101	7	1	8	Presente	96.52
102	7	1	9	Ref.: Propuesta de mesas examinadoras 1-2026	93.48
103	7	1	10	De mi consideración:	96.35
104	7	1	11	Remite la propuesta de fechas, aulas y docentes para las mesas examinadoras.	96.08
105	7	1	12	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
106	7	1	13	Sin otro particular, saludo a usted atentamente.	96.65
107	7	1	14	Marcelo Antelo Rivero	96.25
108	7	1	15	Director de Carrera de Ingeniería en Sistemas	96.59
109	7	1	16	Documento de demostración del sistema. Personas y datos inventados.	96.50
110	8	1	1	Registro y Admisiones	95.89
111	8	1	2	Santa Cruz de la Sierra, 16 de junio de 2026	96.63
112	8	1	3	RYA 336/2026	94.54
113	8	1	4	Señor(a):	91.74
114	8	1	5	Marcelo Antelo Rivero	96.73
115	8	1	6	Director de Carrera de Ingeniería en Sistemas	96.67
116	8	1	7	Presente	96.78
117	8	1	8	Ref.: Plazos de cambio de carrera y traspaso para 2-2026	95.35
118	8	1	9	De mi consideración:	96.35
119	8	1	10	Comunica los plazos de recepción y los formularios vigentes.	96.65
120	8	1	11	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
121	8	1	12	Sin otro particular, saludo a usted atentamente.	96.65
122	8	1	13	Lic. Noemí Barrientos Áñez	94.77
123	8	1	14	Registro y Admisiones	96.35
124	8	1	15	Documento de demostración del sistema. Personas y datos inventados.	96.50
125	9	1	1	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones	95.87
126	9	1	2	Dirección de Carrera de Ingeniería en Sistemas	96.37
127	9	1	3	Santa Cruz de la Sierra, 15 de julio de 2026	96.84
128	9	1	4	DIR-SIS 099/2026	94.42
129	9	1	5	Señor(a):	91.55
130	9	1	6	MSc. Elvira Cronenbold Salas	91.76
131	9	1	7	Vicedecanato FICCT	91.75
132	9	1	8	Presente	96.52
133	9	1	9	Ref.: Remisión de la oferta académica 2-2026 para aprobación	95.15
134	9	1	10	De mi consideración:	96.35
135	9	1	11	Remite la oferta del segundo semestre para su revisión y aprobación.	96.68
136	9	1	12	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
137	9	1	13	Sin otro particular, saludo a usted atentamente.	96.65
138	9	1	14	Marcelo Antelo Rivero	96.25
139	9	1	15	Director de Carrera de Ingeniería en Sistemas	96.59
140	9	1	16	Documento de demostración del sistema. Personas y datos inventados.	96.50
141	10	1	1	Dirección de Investigación	96.52
142	10	1	2	Santa Cruz de la Sierra, 17 de agosto de 2026	96.56
143	10	1	3	DICYT 347/2026	94.24
144	10	1	4	Señor(a):	91.74
145	10	1	5	Marcelo Antelo Rivero	96.73
146	10	1	6	Director de Carrera de Ingeniería en Sistemas	96.67
147	10	1	7	Presente	96.78
148	10	1	8	Ref.: Resultados de la convocatoria de investigación	95.80
149	10	1	9	De mi consideración:	96.35
150	10	1	10	Comunica la aprobación de un perfil de investigación de la carrera.	96.56
151	10	1	11	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
152	10	1	12	Sin otro particular, saludo a usted atentamente.	96.65
153	10	1	13	Dra. Amparo Villagómez Ruiz	95.78
154	10	1	14	Dirección de Investigación	96.59
155	10	1	15	Documento de demostración del sistema. Personas y datos inventados.	96.50
156	11	1	1	Dirección Universitaria de Planificación	96.65
157	11	1	2	Santa Cruz de la Sierra, 8 de septiembre de 2026	96.69
158	11	1	3	PLAN 125/2026	96.84
159	11	1	4	Señor(a):	91.74
160	11	1	5	Marcelo Antelo Rivero	96.73
161	11	1	6	Director de Carrera de Ingeniería en Sistemas	96.67
162	11	1	7	Presente	96.78
163	11	1	8	Ref.: Actualización del plan de estudios	95.74
164	11	1	9	De mi consideración:	96.35
165	11	1	10	Invita a presentar la propuesta de actualización curricular y su cronograma.	96.57
166	11	1	11	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
167	11	1	12	Sin otro particular, saludo a usted atentamente.	96.65
168	11	1	13	Ing. Gloria Canedo Soria	96.67
169	11	1	14	Dirección Universitaria de Planificación	96.62
170	11	1	15	Documento de demostración del sistema. Personas y datos inventados.	96.50
171	12	1	1	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones	95.87
172	12	1	2	Dirección de Carrera de Ingeniería en Sistemas	96.37
173	12	1	3	Santa Cruz de la Sierra, 14 de octubre de 2026	96.56
174	12	1	4	DIR-SIS 131/2026	90.21
175	12	1	5	Señor(a):	91.55
176	12	1	6	MSc. Elvira Cronenbold Salas	91.76
177	12	1	7	Vicedecanato FICCT	91.75
178	12	1	8	Presente	96.52
179	12	1	9	Ref.: Propuesta de mesas examinadoras 2-2026	93.42
180	12	1	10	De mi consideración:	96.35
181	12	1	11	Remite la propuesta de mesas del segundo semestre.	96.37
182	12	1	12	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
183	12	1	13	Sin otro particular, saludo a usted atentamente.	96.65
184	12	1	14	Marcelo Antelo Rivero	96.25
185	12	1	15	Director de Carrera de Ingeniería en Sistemas	96.59
186	12	1	16	Documento de demostración del sistema. Personas y datos inventados.	96.50
187	13	1	1	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones	95.87
188	13	1	2	Dirección de Carrera de Ingeniería en Sistemas	96.37
189	13	1	3	Santa Cruz de la Sierra, 4 de noviembre de 2026	96.55
190	13	1	4	DIR-SIS 135/2026	94.14
191	13	1	5	Señor(a):	91.55
192	13	1	6	Lic. Óscar Tarradelles Peña	94.52
193	13	1	7	Dirección Administrativa y Financiera	96.81
194	13	1	8	Presente	96.78
195	13	1	9	Ref.: Solicitud de reposición de proyectores	95.51
196	13	1	10	De mi consideración:	96.35
197	13	1	11	Solicita la reposición de dos proyectores dados de baja.	96.59
198	13	1	12	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
199	13	1	13	Sin otro particular, saludo a usted atentamente.	96.65
200	13	1	14	Marcelo Antelo Rivero	96.25
201	13	1	15	Director de Carrera de Ingeniería en Sistemas	96.59
202	13	1	16	Documento de demostración del sistema. Personas y datos inventados.	96.50
203	14	1	1	Centro de Procesamiento de Datos	96.56
204	14	1	2	Santa Cruz de la Sierra, 17 de noviembre de 2026	96.53
205	14	1	3	CPD 417/2026	94.31
206	14	1	4	Señor(a):	91.74
207	14	1	5	Marcelo Antelo Rivero	96.73
208	14	1	6	Director de Carrera de Ingeniería en Sistemas	96.67
209	14	1	7	Presente	96.78
210	14	1	8	Ref.: Cronograma de cierre de actas 2-2026	94.45
211	14	1	9	De mi consideración:	96.35
212	14	1	10	Comunica las fechas límite para el cierre de actas del semestre.	96.64
213	14	1	11	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
214	14	1	12	Sin otro particular, saludo a usted atentamente.	96.65
215	14	1	13	Ing. Saúl Mendieta Cortez	96.52
216	14	1	14	Centro de Procesamiento de Datos	96.53
217	14	1	15	Documento de demostración del sistema. Personas y datos inventados.	96.50
218	15	1	1	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones	95.87
219	15	1	2	Dirección de Carrera de Ingeniería en Sistemas	96.37
220	15	1	3	Santa Cruz de la Sierra, 27 de noviembre de 2026	96.71
221	15	1	4	DIR-SIS 148/2026	93.52
222	15	1	5	Señor(a):	91.55
223	15	1	6	MSc. Elvira Cronenbold Salas	91.76
224	15	1	7	Vicedecanato FICCT	91.75
225	15	1	8	Presente	96.52
226	15	1	9	Ref.: Remisión de la oferta académica 1-2027 para aprobación	95.25
227	15	1	10	De mi consideración:	96.35
228	15	1	11	Remite la propuesta de oferta del primer semestre de 2027.	96.40
229	15	1	12	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
230	15	1	13	Sin otro particular, saludo a usted atentamente.	96.65
231	15	1	14	Marcelo Antelo Rivero	96.25
232	15	1	15	Director de Carrera de Ingeniería en Sistemas	96.59
233	15	1	16	Documento de demostración del sistema. Personas y datos inventados.	96.50
234	16	1	1	Dirección Universitaria de Planificación	96.65
235	16	1	2	Santa Cruz de la Sierra, 29 de noviembre de 2026	96.56
236	16	1	3	PLAN 467/2026	96.42
237	16	1	4	Señor(a):	91.74
238	16	1	5	Marcelo Antelo Rivero	96.73
239	16	1	6	Director de Carrera de Ingeniería en Sistemas	96.67
240	16	1	7	Presente	96.78
241	16	1	8	Ref.: Evaluación del POA 2026 y formulación 2027	94.94
242	16	1	9	De mi consideración:	96.35
243	16	1	10	Solicita la evaluación final del POA y el anteproyecto de la siguiente gestión.	95.99
244	16	1	11	Agradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.	96.50
245	16	1	12	Sin otro particular, saludo a usted atentamente.	96.65
246	16	1	13	Ing. Gloria Canedo Soria	96.67
247	16	1	14	Dirección Universitaria de Planificación	96.62
248	16	1	15	Documento de demostración del sistema. Personas y datos inventados.	96.50
\.


--
-- Data for Name: ocr_texto; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.ocr_texto (id, procesamiento_id, numero, origen, texto, registrado_en, registrado_por_id) FROM stdin;
1	1	1	MOTOR	Vicedecanato FICCT\n\nSanta Cruz de la Sierra, 3 de febrero de 2026\nVD 121/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Calendario académico de la gestión 2026\nDe mi consideración:\n\nRemite el calendario académico aprobado y solicita difundirlo entre docentes y estudiantes de\n\nla carrera.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-02-04 13:41:00+00	\N
2	2	1	MOTOR	Dirección Administrativa y Financiera\n\nSanta Cruz de la Sierra, 7 de febrero de 2026\nADM 446/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Cronograma para la elaboración del POA reformulado 2026\n\nDe mi consideración:\n\nFija las fechas de entrega del POA reformulado y los formatos que debe usar cada unidad.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nLic. Óscar Tarradelles Peña\n\nDirección Administrativa y Financiera\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-02-09 15:39:00+00	\N
3	3	1	MOTOR	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 11 de febrero de 2026\nDIR-SIS 027/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Remisión de la oferta académica 1-2026 para aprobación\n\nDe mi consideración:\n\nRemite la oferta de grupos, horarios y docentes del primer semestre para su aprobación.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-02-11 19:44:00+00	\N
4	4	1	MOTOR	Registro y Admisiones\n\nSanta Cruz de la Sierra, 2 de marzo de 2026\nRYA 168/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Observaciones a expedientes de cambio de carrera\nDe mi consideración:\n\nDevuelve cuatro expedientes con observaciones en el certificado de no deudor.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier\nconsulta.\n\nSin otro particular, saludo a usted atentamente.\n\nLic. Noemí Barrientos Áñez\nRegistro y Admisiones	2026-03-03 16:48:00+00	\N
5	4	2	CORRECCION	Registro y Admisiones\nSanta Cruz de la Sierra, 2 de marzo de 2026\nRYA 168/2026\nSeñor(a):\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\nPresente\nRef.: Observaciones a expedientes de cambio de carrera\nDe mi consideración:\nDevuelve cuatro expedientes con observaciones en el certificado de no deudor.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier\nconsulta.\nSin otro particular, saludo a usted atentamente.\nLic. Noemí Barrientos Áñez\nRegistro y Admisiones\n	2026-03-03 16:48:00+00	3
6	5	1	MOTOR	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 17 de marzo de 2026\nDIR-SIS 046/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Solicitud de designación de docentes interinos\n\nDe mi consideración:\n\nSolicita la designación de dos docentes interinos para cubrir grupos sin docente.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-03-17 12:55:00+00	\N
7	5	2	CORRECCION	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\nSanta Cruz de la Sierra, 17 de marzo de 2026\nDIR-SIS 046/2026\nSeñor(a):\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\nPresente\nRef.: Solicitud de designación de docentes interinos\nDe mi consideración:\nSolicita la designación de dos docentes interinos para cubrir grupos sin docente.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\nSin otro particular, saludo a usted atentamente.\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\nDocumento de demostración del sistema. Personas y datos inventados.\n	2026-03-17 12:55:00+00	3
8	6	1	MOTOR	Dirección Universitaria de Planificación\n\nSanta Cruz de la Sierra, 5 de mayo de 2026\nPLAN 131/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Solicitud de indicadores de gestión del primer trimestre\n\nDe mi consideración:\n\nSolicita los indicadores de titulación, eventos y ejecución del POA.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nIng. Gloria Canedo Soria\n\nDirección Universitaria de Planificación\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-05-05 12:35:00+00	\N
9	7	1	MOTOR	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 12 de mayo de 2026\nDIR-SIS 069/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Propuesta de mesas examinadoras 1-2026\n\nDe mi consideración:\n\nRemite la propuesta de fechas, aulas y docentes para las mesas examinadoras.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-05-12 18:18:00+00	\N
10	8	1	MOTOR	Registro y Admisiones\n\nSanta Cruz de la Sierra, 16 de junio de 2026\nRYA 336/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Plazos de cambio de carrera y traspaso para 2-2026\n\nDe mi consideración:\n\nComunica los plazos de recepción y los formularios vigentes.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nLic. Noemí Barrientos Áñez\nRegistro y Admisiones\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-06-17 16:31:00+00	\N
11	9	1	MOTOR	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 15 de julio de 2026\nDIR-SIS 099/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Remisión de la oferta académica 2-2026 para aprobación\n\nDe mi consideración:\n\nRemite la oferta del segundo semestre para su revisión y aprobación.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-07-15 18:20:00+00	\N
12	10	1	MOTOR	Dirección de Investigación\n\nSanta Cruz de la Sierra, 17 de agosto de 2026\nDICYT 347/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Resultados de la convocatoria de investigación\n\nDe mi consideración:\n\nComunica la aprobación de un perfil de investigación de la carrera.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nDra. Amparo Villagómez Ruiz\n\nDirección de Investigación\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-08-18 13:20:00+00	\N
13	11	1	MOTOR	Dirección Universitaria de Planificación\n\nSanta Cruz de la Sierra, 8 de septiembre de 2026\nPLAN 125/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Actualización del plan de estudios\n\nDe mi consideración:\n\nInvita a presentar la propuesta de actualización curricular y su cronograma.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nIng. Gloria Canedo Soria\n\nDirección Universitaria de Planificación\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-09-09 15:03:00+00	\N
14	12	1	MOTOR	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 14 de octubre de 2026\nDIR-SIS 131/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Propuesta de mesas examinadoras 2-2026\n\nDe mi consideración:\n\nRemite la propuesta de mesas del segundo semestre.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-10-14 20:01:00+00	\N
15	13	1	MOTOR	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 4 de noviembre de 2026\nDIR-SIS 135/2026\n\nSeñor(a):\nLic. Óscar Tarradelles Peña\nDirección Administrativa y Financiera\n\nPresente\n\nRef.: Solicitud de reposición de proyectores\n\nDe mi consideración:\n\nSolicita la reposición de dos proyectores dados de baja.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-11-04 19:26:00+00	\N
16	14	1	MOTOR	Centro de Procesamiento de Datos\n\nSanta Cruz de la Sierra, 17 de noviembre de 2026\nCPD 417/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Cronograma de cierre de actas 2-2026\n\nDe mi consideración:\n\nComunica las fechas límite para el cierre de actas del semestre.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nIng. Saúl Mendieta Cortez\nCentro de Procesamiento de Datos\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-11-17 18:27:00+00	\N
17	15	1	MOTOR	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 27 de noviembre de 2026\nDIR-SIS 148/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Remisión de la oferta académica 1-2027 para aprobación\n\nDe mi consideración:\n\nRemite la propuesta de oferta del primer semestre de 2027.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-11-27 16:40:00+00	\N
18	16	1	MOTOR	Dirección Universitaria de Planificación\n\nSanta Cruz de la Sierra, 29 de noviembre de 2026\nPLAN 467/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Evaluación del POA 2026 y formulación 2027\n\nDe mi consideración:\n\nSolicita la evaluación final del POA y el anteproyecto de la siguiente gestión.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nIng. Gloria Canedo Soria\n\nDirección Universitaria de Planificación\n\nDocumento de demostración del sistema. Personas y datos inventados.	2026-12-01 15:30:00+00	\N
\.


--
-- Data for Name: oferta_documento; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.oferta_documento (id, oferta_id, tipo, documento_id) FROM stdin;
1	2	CRONOGRAMA	46
2	3	APROBACION_VICEDECANO	130
\.


--
-- Data for Name: oferta_grupo; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.oferta_grupo (id, oferta_id, malla_version_id, materia_id, orden, codigo, modalidad, capacidad, capacidad_origen, docente_id) FROM stdin;
1	1	1	1	1	SA	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	27
2	1	1	1	2	SB	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	17
3	1	1	1	3	SC	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	27
4	1	1	1	4	SD	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	27
5	1	1	2	5	SA	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	45
6	1	1	2	6	SB	PRESENCIAL	\N	\N	26
7	1	1	2	7	SC	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	6
8	1	1	2	8	SD	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	16
9	1	1	3	9	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	41
10	1	1	3	10	SB	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	13
11	1	1	3	11	SC	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	13
12	1	1	3	12	SD	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	44
13	1	1	4	13	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	12
14	1	1	4	14	SB	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	41
15	1	1	4	15	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	2
16	1	1	4	16	SD	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	51
17	1	1	5	17	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	50
18	1	1	5	18	SB	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	40
19	1	1	5	19	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	50
20	1	1	5	20	SD	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	50
21	1	1	6	21	SA	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	47
22	1	1	6	22	SB	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	27
23	1	1	6	23	SC	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	47
24	1	1	6	24	SD	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	17
25	1	1	7	25	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	46
26	1	1	7	26	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	35
27	1	1	7	27	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	15
28	1	1	7	28	SD	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	6
29	1	1	8	29	SA	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	6
30	1	1	8	30	SB	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	15
31	1	1	8	31	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	45
32	1	1	8	32	SD	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	46
33	1	1	9	33	SA	PRESENCIAL	95	Planificación de Coordinación según el tamaño del aula	32
34	1	1	9	34	SB	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	33
35	1	1	9	35	SC	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	13
36	1	1	9	36	SD	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	34
37	1	1	10	37	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	50
38	1	1	10	38	SB	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	50
39	1	1	10	39	SC	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	40
40	1	1	10	40	SD	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	10
41	1	1	11	41	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	37
42	1	1	11	42	SB	PRESENCIAL	\N	\N	47
43	1	1	11	43	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	17
44	1	1	12	44	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	36
45	1	1	12	45	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	16
46	1	1	12	46	SC	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	26
47	1	1	13	47	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	11
48	1	1	13	48	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	2
49	1	1	13	49	SC	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	34
50	1	1	14	50	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	23
51	1	1	14	51	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	11
52	1	1	14	52	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	31
53	1	1	15	53	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	18
54	1	1	15	54	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	38
55	1	1	15	55	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	48
56	1	1	16	56	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	15
57	1	1	16	57	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	35
58	1	1	16	58	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	25
59	1	1	17	59	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	15
60	1	1	17	60	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	46
61	1	1	17	61	SC	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	25
62	1	1	18	62	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	33
63	1	1	18	63	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	22
64	1	1	18	64	SC	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	2
65	1	1	19	65	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	11
66	1	1	19	66	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	41
67	1	1	19	67	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	2
68	1	1	20	68	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	48
69	1	1	20	69	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	8
70	1	1	20	70	SC	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	18
71	1	1	21	71	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	6
72	1	1	21	72	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	45
73	1	1	22	73	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	23
74	1	1	22	74	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	41
75	1	1	23	75	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	32
76	1	1	23	76	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	11
77	1	1	24	77	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	29
78	1	1	24	78	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	9
79	1	1	25	79	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	28
80	1	1	25	80	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	48
81	1	1	26	81	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	25
82	1	1	26	82	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	25
83	1	1	27	83	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	42
84	1	1	27	84	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	14
85	1	1	28	85	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	1
86	1	1	28	86	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	13
87	1	1	29	87	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	22
88	1	1	29	88	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	42
89	1	1	30	89	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	18
90	1	1	30	90	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	\N
91	1	1	31	91	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	6
92	1	1	31	92	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	5
93	1	1	32	93	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	24
94	1	1	32	94	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	44
95	1	1	33	95	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	24
96	1	1	33	96	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	22
97	1	1	34	97	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	11
98	1	1	34	98	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	2
99	1	1	35	99	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	33
100	1	1	35	100	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	24
101	1	1	36	101	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	29
102	1	1	36	102	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	\N
103	1	1	37	103	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	51
104	1	1	37	104	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	\N
105	1	1	38	105	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	33
106	1	1	38	106	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	4
107	1	1	39	107	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	32
108	1	1	39	108	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	52
109	1	1	40	109	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	33
110	1	1	40	110	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	34
111	1	1	41	111	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	34
112	1	1	41	112	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	34
113	1	1	42	113	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	44
114	1	1	42	114	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	42
115	1	1	43	115	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	43
116	1	1	43	116	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	23
117	1	1	44	117	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	51
118	1	1	44	118	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	23
119	1	1	45	119	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	52
120	1	1	46	120	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	24
121	1	1	47	121	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	21
122	1	1	50	122	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	1
123	1	1	53	123	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	52
124	2	1	1	1	SA	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	27
125	2	1	1	2	SB	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	27
126	2	1	1	3	SC	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	37
127	2	1	1	4	SD	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	47
128	2	1	2	5	SA	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	15
129	2	1	2	6	SB	PRESENCIAL	\N	\N	36
130	2	1	2	7	SC	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	15
131	2	1	2	8	SD	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	16
132	2	1	3	9	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	44
133	2	1	3	10	SB	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	23
134	2	1	3	11	SC	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	31
135	2	1	3	12	SD	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	2
136	2	1	4	13	SA	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	3
137	2	1	4	14	SB	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	1
138	2	1	4	15	SC	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	32
139	2	1	4	16	SD	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	32
140	2	1	5	17	SA	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	20
141	2	1	5	18	SB	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	20
142	2	1	5	19	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	50
143	2	1	5	20	SD	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	40
144	2	1	6	21	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	37
145	2	1	6	22	SB	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	37
146	2	1	6	23	SC	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	17
147	2	1	6	24	SD	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	7
148	2	1	7	25	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	35
149	2	1	7	26	SB	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	45
150	2	1	7	27	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	26
151	2	1	7	28	SD	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	15
152	2	1	8	29	SA	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	35
153	2	1	8	30	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	36
154	2	1	8	31	SC	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	35
155	2	1	8	32	SD	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	5
156	2	1	9	33	SA	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	21
157	2	1	9	34	SB	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	21
158	2	1	9	35	SC	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	33
159	2	1	9	36	SD	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	44
160	2	1	10	37	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	30
161	2	1	10	38	SB	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	30
162	2	1	10	39	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	50
163	2	1	10	40	SD	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	10
164	2	1	11	41	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	37
165	2	1	11	42	SB	PRESENCIAL	\N	\N	37
166	2	1	11	43	SC	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	17
167	2	1	12	44	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	6
168	2	1	12	45	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	45
169	2	1	12	46	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	25
170	2	1	13	47	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	1
171	2	1	13	48	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	22
172	2	1	13	49	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	24
173	2	1	14	50	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	1
174	2	1	14	51	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	44
175	2	1	14	52	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	2
176	2	1	15	53	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	18
177	2	1	15	54	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	48
178	2	1	15	55	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	28
179	2	1	16	56	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	45
180	2	1	16	57	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	45
181	2	1	16	58	SC	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	16
182	2	1	17	59	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	46
183	2	1	17	60	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	46
184	2	1	17	61	SC	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	6
185	2	1	18	62	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	21
186	2	1	18	63	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	52
187	2	1	18	64	SC	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	32
188	2	1	19	65	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	21
189	2	1	19	66	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	41
190	2	1	19	67	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	52
191	2	1	20	68	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	38
192	2	1	20	69	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	38
193	2	1	20	70	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	8
194	2	1	21	71	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	36
195	2	1	21	72	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	26
196	2	1	22	73	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	51
197	2	1	22	74	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	32
198	2	1	23	75	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	24
199	2	1	23	76	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	1
200	2	1	24	77	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	9
201	2	1	24	78	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	\N
202	2	1	25	79	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	8
203	2	1	25	80	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	8
204	2	1	26	81	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	45
205	2	1	26	82	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	46
206	2	1	27	83	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	11
207	2	1	27	84	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	4
208	2	1	28	85	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	12
209	2	1	28	86	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	34
210	2	1	29	87	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	11
211	2	1	29	88	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	\N
212	2	1	30	89	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	48
213	2	1	30	90	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	48
214	2	1	31	91	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	25
215	2	1	31	92	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	15
216	2	1	32	93	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	24
217	2	1	32	94	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	43
218	2	1	33	95	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	44
219	2	1	33	96	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	1
220	2	1	34	97	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	12
221	2	1	34	98	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	22
222	2	1	35	99	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	11
223	2	1	35	100	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	32
224	2	1	36	101	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	29
225	2	1	36	102	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	19
226	2	1	37	103	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	44
227	2	1	37	104	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	24
228	2	1	38	105	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	51
229	2	1	38	106	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	2
230	2	1	39	107	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	13
231	2	1	39	108	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	14
232	2	1	40	109	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	52
233	2	1	40	110	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	11
234	2	1	41	111	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	2
235	2	1	41	112	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	21
236	2	1	42	113	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	43
237	2	1	42	114	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	12
238	2	1	43	115	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	14
239	2	1	43	116	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	11
240	2	1	44	117	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	23
241	2	1	44	118	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	51
242	2	1	45	119	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	52
243	2	1	46	120	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	31
244	2	1	47	121	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	4
245	2	1	50	122	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	\N
246	2	1	53	123	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	14
247	3	1	1	1	SA	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	17
248	3	1	1	2	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	27
249	3	1	1	3	SC	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	17
250	3	1	1	4	SD	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	47
251	3	1	2	5	SA	PRESENCIAL	120	Planificación de Coordinación según el tamaño del aula	16
252	3	1	2	6	SB	PRESENCIAL	\N	\N	15
253	3	1	2	7	SC	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	46
254	3	1	2	8	SD	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	26
255	3	1	3	9	SA	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	21
256	3	1	3	10	SB	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	34
257	3	1	3	11	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	1
258	3	1	3	12	SD	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	12
259	3	1	4	13	SA	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	11
260	3	1	4	14	SB	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	23
261	3	1	4	15	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	21
262	3	1	4	16	SD	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	44
263	3	1	5	17	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	40
264	3	1	5	18	SB	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	20
265	3	1	5	19	SC	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	50
266	3	1	5	20	SD	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	20
267	3	1	6	21	SA	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	7
268	3	1	6	22	SB	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	37
269	3	1	6	23	SC	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	17
270	3	1	6	24	SD	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	37
271	3	1	7	25	SA	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	46
272	3	1	7	26	SB	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	5
273	3	1	7	27	SC	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	25
274	3	1	7	28	SD	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	35
275	3	1	8	29	SA	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	25
276	3	1	8	30	SB	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	6
277	3	1	8	31	SC	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	5
278	3	1	8	32	SD	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	35
279	3	1	9	33	SA	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	1
280	3	1	9	34	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	41
281	3	1	9	35	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	1
282	3	1	9	36	SD	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	32
283	3	1	10	37	SA	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	10
284	3	1	10	38	SB	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	20
285	3	1	10	39	SC	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	50
286	3	1	10	40	SD	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	10
287	3	1	11	41	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	27
288	3	1	11	42	SB	PRESENCIAL	\N	\N	7
289	3	1	11	43	SC	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	47
290	3	1	12	44	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	45
291	3	1	12	45	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	5
292	3	1	12	46	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	45
293	3	1	13	47	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	24
294	3	1	13	48	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	44
295	3	1	13	49	SC	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	31
296	3	1	14	50	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	43
297	3	1	14	51	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	33
298	3	1	14	52	SC	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	33
299	3	1	15	53	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	48
300	3	1	15	54	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	28
301	3	1	15	55	SC	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	28
302	3	1	16	56	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	45
303	3	1	16	57	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	25
304	3	1	16	58	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	35
305	3	1	17	59	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	5
306	3	1	17	60	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	45
307	3	1	17	61	SC	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	15
308	3	1	18	62	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	3
309	3	1	18	63	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	4
310	3	1	18	64	SC	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	22
311	3	1	19	65	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	44
312	3	1	19	66	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	33
313	3	1	19	67	SC	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	3
314	3	1	20	68	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	28
315	3	1	20	69	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	8
316	3	1	20	70	SC	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	28
317	3	1	21	71	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	26
318	3	1	21	72	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	36
319	3	1	22	73	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	32
320	3	1	22	74	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	22
321	3	1	23	75	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	24
322	3	1	23	76	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	\N
323	3	1	24	77	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	39
324	3	1	24	78	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	19
325	3	1	25	79	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	38
326	3	1	25	80	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	48
327	3	1	26	81	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	25
328	3	1	26	82	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	16
329	3	1	27	83	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	32
330	3	1	27	84	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	3
331	3	1	28	85	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	21
332	3	1	28	86	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	12
333	3	1	29	87	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	21
334	3	1	29	88	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	13
335	3	1	30	89	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	38
336	3	1	30	90	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	8
337	3	1	31	91	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	25
338	3	1	31	92	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	36
339	3	1	32	93	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	42
340	3	1	32	94	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	14
341	3	1	33	95	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	42
342	3	1	33	96	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	31
343	3	1	34	97	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	32
344	3	1	34	98	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	14
345	3	1	35	99	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	12
346	3	1	35	100	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	\N
347	3	1	36	101	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	29
348	3	1	36	102	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	19
349	3	1	37	103	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	34
350	3	1	37	104	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	34
351	3	1	38	105	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	11
352	3	1	38	106	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	1
353	3	1	39	107	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	31
354	3	1	39	108	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	13
355	3	1	40	109	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	11
356	3	1	40	110	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	23
357	3	1	41	111	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	2
358	3	1	41	112	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	43
359	3	1	42	113	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	23
360	3	1	42	114	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	44
361	3	1	43	115	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	\N
362	3	1	43	116	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	\N
363	3	1	44	117	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	3
364	3	1	44	118	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	2
365	3	1	45	119	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	13
366	3	1	46	120	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	14
367	3	1	47	121	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	24
368	3	1	50	122	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	31
369	3	1	53	123	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	13
370	4	1	1	1	SA	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	17
371	4	1	1	2	SB	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	7
372	4	1	1	3	SC	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	7
373	4	1	1	4	SD	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	7
374	4	1	2	5	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	26
375	4	1	2	6	SB	PRESENCIAL	\N	\N	25
376	4	1	2	7	SC	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	46
377	4	1	2	8	SD	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	25
378	4	1	3	9	SA	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	3
379	4	1	3	10	SB	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	41
380	4	1	3	11	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	1
381	4	1	3	12	SD	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	24
382	4	1	4	13	SA	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	42
383	4	1	4	14	SB	PRESENCIAL	130	Planificación de Coordinación según el tamaño del aula	3
384	4	1	4	15	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	43
385	4	1	4	16	SD	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	24
386	4	1	5	17	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	50
387	4	1	5	18	SB	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	30
388	4	1	5	19	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	50
389	4	1	5	20	SD	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	40
390	4	1	6	21	SA	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	47
391	4	1	6	22	SB	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	17
392	4	1	6	23	SC	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	27
393	4	1	6	24	SD	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	27
394	4	1	7	25	SA	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	35
395	4	1	7	26	SB	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	46
396	4	1	7	27	SC	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	45
397	4	1	7	28	SD	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	5
398	4	1	8	29	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	15
399	4	1	8	30	SB	PRESENCIAL	80	Planificación de Coordinación según el tamaño del aula	15
400	4	1	8	31	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	16
401	4	1	8	32	SD	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	16
402	4	1	9	33	SA	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	34
403	4	1	9	34	SB	PRESENCIAL	60	Planificación de Coordinación según el tamaño del aula	22
404	4	1	9	35	SC	PRESENCIAL	65	Planificación de Coordinación según el tamaño del aula	4
405	4	1	9	36	SD	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	2
406	4	1	10	37	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	10
407	4	1	10	38	SB	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	10
408	4	1	10	39	SC	PRESENCIAL	70	Planificación de Coordinación según el tamaño del aula	50
409	4	1	10	40	SD	PRESENCIAL	75	Planificación de Coordinación según el tamaño del aula	50
410	4	1	11	41	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	17
411	4	1	11	42	SB	PRESENCIAL	\N	\N	7
412	4	1	11	43	SC	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	17
413	4	1	12	44	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	26
414	4	1	12	45	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	35
415	4	1	12	46	SC	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	15
416	4	1	13	47	SA	PRESENCIAL	110	Planificación de Coordinación según el tamaño del aula	4
417	4	1	13	48	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	43
418	4	1	13	49	SC	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	41
419	4	1	14	50	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	3
420	4	1	14	51	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	2
421	4	1	14	52	SC	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	43
422	4	1	15	53	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	8
423	4	1	15	54	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	48
424	4	1	15	55	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	48
425	4	1	16	56	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	46
426	4	1	16	57	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	5
427	4	1	16	58	SC	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	16
428	4	1	17	59	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	15
429	4	1	17	60	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	5
430	4	1	17	61	SC	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	36
431	4	1	18	62	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	31
432	4	1	18	63	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	\N
433	4	1	18	64	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	13
434	4	1	19	65	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	22
435	4	1	19	66	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	24
436	4	1	19	67	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	14
437	4	1	20	68	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	18
438	4	1	20	69	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	8
439	4	1	20	70	SC	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	38
440	4	1	21	71	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	25
441	4	1	21	72	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	36
442	4	1	22	73	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	21
443	4	1	22	74	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	33
444	4	1	23	75	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	2
445	4	1	23	76	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	34
446	4	1	24	77	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	29
447	4	1	24	78	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	19
448	4	1	25	79	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	8
449	4	1	25	80	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	\N
450	4	1	26	81	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	46
451	4	1	26	82	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	26
452	4	1	27	83	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	43
453	4	1	27	84	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	33
454	4	1	28	85	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	41
455	4	1	28	86	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	21
456	4	1	29	87	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	44
457	4	1	29	88	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	1
458	4	1	30	89	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	\N
459	4	1	30	90	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	38
460	4	1	31	91	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	35
461	4	1	31	92	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	26
462	4	1	32	93	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	34
463	4	1	32	94	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	1
464	4	1	33	95	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	42
465	4	1	33	96	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	21
466	4	1	34	97	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	14
467	4	1	34	98	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	13
468	4	1	35	99	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	11
469	4	1	35	100	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	\N
470	4	1	36	101	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	49
471	4	1	36	102	SB	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	39
472	4	1	37	103	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	\N
473	4	1	37	104	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	1
474	4	1	38	105	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	31
475	4	1	38	106	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	1
476	4	1	39	107	SA	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	3
477	4	1	39	108	SB	PRESENCIAL	30	Planificación de Coordinación según el tamaño del aula	13
478	4	1	40	109	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	12
479	4	1	40	110	SB	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	\N
480	4	1	41	111	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	22
481	4	1	41	112	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	12
482	4	1	42	113	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	31
483	4	1	42	114	SB	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	32
484	4	1	43	115	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	41
485	4	1	43	116	SB	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	44
486	4	1	44	117	SA	PRESENCIAL	50	Planificación de Coordinación según el tamaño del aula	2
487	4	1	44	118	SB	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	3
488	4	1	45	119	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	12
489	4	1	46	120	SA	PRESENCIAL	45	Planificación de Coordinación según el tamaño del aula	23
490	4	1	47	121	SA	PRESENCIAL	55	Planificación de Coordinación según el tamaño del aula	21
491	4	1	50	122	SA	PRESENCIAL	35	Planificación de Coordinación según el tamaño del aula	21
492	4	1	53	123	SA	PRESENCIAL	40	Planificación de Coordinación según el tamaño del aula	34
\.


--
-- Data for Name: oferta_grupo_compartido; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.oferta_grupo_compartido (grupo_id, unidad, dicta) FROM stdin;
4	Ingeniería Informática	ESTA_CARRERA
8	Ingeniería Informática	OTRA_UNIDAD
127	Ingeniería Informática	ESTA_CARRERA
131	Ingeniería Informática	OTRA_UNIDAD
250	Ingeniería Informática	ESTA_CARRERA
254	Ingeniería Informática	OTRA_UNIDAD
373	Ingeniería Informática	ESTA_CARRERA
377	Ingeniería Informática	OTRA_UNIDAD
\.


--
-- Data for Name: oferta_sesion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.oferta_sesion (id, oferta_id, grupo_id, dia, hora_inicio, hora_fin) FROM stdin;
1	1	1	2	09:15:00	11:30:00
2	1	1	4	09:15:00	11:30:00
3	1	2	2	18:15:00	20:30:00
4	1	2	4	18:15:00	20:30:00
5	1	3	2	07:00:00	09:15:00
6	1	3	4	07:00:00	09:15:00
7	1	4	1	11:30:00	13:00:00
8	1	4	3	11:30:00	13:00:00
9	1	4	5	11:30:00	13:00:00
10	1	5	1	10:00:00	11:30:00
11	1	5	3	10:00:00	11:30:00
12	1	5	5	10:00:00	11:30:00
13	1	6	2	07:00:00	09:15:00
14	1	6	4	07:00:00	09:15:00
15	1	7	2	09:15:00	11:30:00
16	1	7	4	09:15:00	11:30:00
17	1	8	2	09:15:00	11:30:00
18	1	8	4	09:15:00	11:30:00
19	1	9	1	11:30:00	13:00:00
20	1	9	3	11:30:00	13:00:00
21	1	9	5	11:30:00	13:00:00
22	1	10	2	14:00:00	16:15:00
23	1	10	4	14:00:00	16:15:00
24	1	11	2	18:15:00	20:30:00
25	1	11	4	18:15:00	20:30:00
26	1	12	1	08:30:00	10:00:00
27	1	12	3	08:30:00	10:00:00
28	1	12	5	08:30:00	10:00:00
29	1	13	2	09:15:00	11:30:00
30	1	13	4	09:15:00	11:30:00
31	1	14	1	11:30:00	13:00:00
32	1	14	3	11:30:00	13:00:00
33	1	14	5	11:30:00	13:00:00
34	1	15	1	07:00:00	08:30:00
35	1	15	3	07:00:00	08:30:00
36	1	15	5	07:00:00	08:30:00
37	1	16	1	18:15:00	19:45:00
38	1	16	3	18:15:00	19:45:00
39	1	16	5	18:15:00	19:45:00
40	1	17	1	10:00:00	11:30:00
41	1	17	3	10:00:00	11:30:00
42	1	17	5	10:00:00	11:30:00
43	1	18	1	11:30:00	13:00:00
44	1	18	3	11:30:00	13:00:00
45	1	18	5	11:30:00	13:00:00
46	1	19	1	18:15:00	19:45:00
47	1	19	3	18:15:00	19:45:00
48	1	19	5	18:15:00	19:45:00
49	1	20	1	11:30:00	13:00:00
50	1	20	3	11:30:00	13:00:00
51	1	20	5	11:30:00	13:00:00
52	1	21	1	11:30:00	13:00:00
53	1	21	3	11:30:00	13:00:00
54	1	21	5	11:30:00	13:00:00
55	1	22	2	18:15:00	20:30:00
56	1	22	4	18:15:00	20:30:00
57	1	23	2	07:00:00	09:15:00
58	1	23	4	07:00:00	09:15:00
59	1	24	1	10:00:00	11:30:00
60	1	24	3	10:00:00	11:30:00
61	1	24	5	10:00:00	11:30:00
62	1	25	2	14:00:00	16:15:00
63	1	25	4	14:00:00	16:15:00
64	1	26	1	14:00:00	15:30:00
65	1	26	3	14:00:00	15:30:00
66	1	26	5	14:00:00	15:30:00
67	1	27	2	07:00:00	09:15:00
68	1	27	4	07:00:00	09:15:00
69	1	28	2	14:00:00	16:15:00
70	1	28	4	14:00:00	16:15:00
71	1	29	1	10:00:00	11:30:00
72	1	29	3	10:00:00	11:30:00
73	1	29	5	10:00:00	11:30:00
74	1	30	1	11:30:00	13:00:00
75	1	30	3	11:30:00	13:00:00
76	1	30	5	11:30:00	13:00:00
77	1	31	1	11:30:00	13:00:00
78	1	31	3	11:30:00	13:00:00
79	1	31	5	11:30:00	13:00:00
80	1	32	2	07:00:00	09:15:00
81	1	32	4	07:00:00	09:15:00
82	1	33	2	09:15:00	11:30:00
83	1	33	4	09:15:00	11:30:00
84	1	34	1	07:00:00	08:30:00
85	1	34	3	07:00:00	08:30:00
86	1	34	5	07:00:00	08:30:00
87	1	35	1	18:15:00	19:45:00
88	1	35	3	18:15:00	19:45:00
89	1	35	5	18:15:00	19:45:00
90	1	36	1	08:30:00	10:00:00
91	1	36	3	08:30:00	10:00:00
92	1	36	5	08:30:00	10:00:00
93	1	37	2	14:00:00	16:15:00
94	1	37	4	14:00:00	16:15:00
95	1	38	1	07:00:00	08:30:00
96	1	38	3	07:00:00	08:30:00
97	1	38	5	07:00:00	08:30:00
98	1	39	1	19:45:00	21:15:00
99	1	39	3	19:45:00	21:15:00
100	1	39	5	19:45:00	21:15:00
101	1	40	2	09:15:00	11:30:00
102	1	40	4	09:15:00	11:30:00
103	1	41	2	18:15:00	20:30:00
104	1	41	4	18:15:00	20:30:00
105	1	42	1	07:00:00	08:30:00
106	1	42	3	07:00:00	08:30:00
107	1	42	5	07:00:00	08:30:00
108	1	43	1	19:45:00	21:15:00
109	1	43	3	19:45:00	21:15:00
110	1	43	5	19:45:00	21:15:00
111	1	44	1	10:00:00	11:30:00
112	1	44	3	10:00:00	11:30:00
113	1	44	5	10:00:00	11:30:00
114	1	45	2	18:15:00	20:30:00
115	1	45	4	18:15:00	20:30:00
116	1	46	2	09:15:00	11:30:00
117	1	46	4	09:15:00	11:30:00
118	1	47	1	11:30:00	13:00:00
119	1	47	3	11:30:00	13:00:00
120	1	47	5	11:30:00	13:00:00
121	1	48	1	14:00:00	15:30:00
122	1	48	3	14:00:00	15:30:00
123	1	48	5	14:00:00	15:30:00
124	1	49	2	18:15:00	20:30:00
125	1	49	4	18:15:00	20:30:00
126	1	50	2	07:00:00	09:15:00
127	1	50	4	07:00:00	09:15:00
128	1	51	2	18:15:00	20:30:00
129	1	51	4	18:15:00	20:30:00
130	1	52	1	11:30:00	13:00:00
131	1	52	3	11:30:00	13:00:00
132	1	52	5	11:30:00	13:00:00
133	1	53	2	07:00:00	09:15:00
134	1	53	4	07:00:00	09:15:00
135	1	54	2	09:15:00	11:30:00
136	1	54	4	09:15:00	11:30:00
137	1	55	1	10:00:00	11:30:00
138	1	55	3	10:00:00	11:30:00
139	1	55	5	10:00:00	11:30:00
140	1	56	1	10:00:00	11:30:00
141	1	56	3	10:00:00	11:30:00
142	1	56	5	10:00:00	11:30:00
143	1	57	2	18:15:00	20:30:00
144	1	57	4	18:15:00	20:30:00
145	1	58	1	18:15:00	19:45:00
146	1	58	3	18:15:00	19:45:00
147	1	58	5	18:15:00	19:45:00
148	1	59	1	08:30:00	10:00:00
149	1	59	3	08:30:00	10:00:00
150	1	59	5	08:30:00	10:00:00
151	1	60	1	07:00:00	08:30:00
152	1	60	3	07:00:00	08:30:00
153	1	60	5	07:00:00	08:30:00
154	1	61	2	09:15:00	11:30:00
155	1	61	4	09:15:00	11:30:00
156	1	62	2	07:00:00	09:15:00
157	1	62	4	07:00:00	09:15:00
158	1	63	1	14:00:00	15:30:00
159	1	63	3	14:00:00	15:30:00
160	1	63	5	14:00:00	15:30:00
161	1	64	1	18:15:00	19:45:00
162	1	64	3	18:15:00	19:45:00
163	1	64	5	18:15:00	19:45:00
164	1	65	2	14:00:00	16:15:00
165	1	65	4	14:00:00	16:15:00
166	1	66	2	18:15:00	20:30:00
167	1	66	4	18:15:00	20:30:00
168	1	67	2	14:00:00	16:15:00
169	1	67	4	14:00:00	16:15:00
170	1	68	2	14:00:00	16:15:00
171	1	68	4	14:00:00	16:15:00
172	1	69	2	07:00:00	09:15:00
173	1	69	4	07:00:00	09:15:00
174	1	70	1	19:45:00	21:15:00
175	1	70	3	19:45:00	21:15:00
176	1	70	5	19:45:00	21:15:00
177	1	71	1	07:00:00	08:30:00
178	1	71	3	07:00:00	08:30:00
179	1	71	5	07:00:00	08:30:00
180	1	72	1	07:00:00	08:30:00
181	1	72	3	07:00:00	08:30:00
182	1	72	5	07:00:00	08:30:00
183	1	73	1	19:45:00	21:15:00
184	1	73	3	19:45:00	21:15:00
185	1	73	5	19:45:00	21:15:00
186	1	74	2	07:00:00	09:15:00
187	1	74	4	07:00:00	09:15:00
188	1	75	1	11:30:00	13:00:00
189	1	75	3	11:30:00	13:00:00
190	1	75	5	11:30:00	13:00:00
191	1	76	1	18:15:00	19:45:00
192	1	76	3	18:15:00	19:45:00
193	1	76	5	18:15:00	19:45:00
194	1	77	2	18:15:00	20:30:00
195	1	77	4	18:15:00	20:30:00
196	1	78	1	11:30:00	13:00:00
197	1	78	3	11:30:00	13:00:00
198	1	78	5	11:30:00	13:00:00
199	1	79	2	18:15:00	20:30:00
200	1	79	4	18:15:00	20:30:00
201	1	80	1	07:00:00	08:30:00
202	1	80	3	07:00:00	08:30:00
203	1	80	5	07:00:00	08:30:00
204	1	81	1	19:45:00	21:15:00
205	1	81	3	19:45:00	21:15:00
206	1	81	5	19:45:00	21:15:00
207	1	82	1	10:00:00	11:30:00
208	1	82	3	10:00:00	11:30:00
209	1	82	5	10:00:00	11:30:00
210	1	83	1	07:00:00	08:30:00
211	1	83	3	07:00:00	08:30:00
212	1	83	5	07:00:00	08:30:00
213	1	84	1	19:45:00	21:15:00
214	1	84	3	19:45:00	21:15:00
215	1	84	5	19:45:00	21:15:00
216	1	85	1	10:00:00	11:30:00
217	1	85	3	10:00:00	11:30:00
218	1	85	5	10:00:00	11:30:00
219	1	86	1	07:00:00	08:30:00
220	1	86	3	07:00:00	08:30:00
221	1	86	5	07:00:00	08:30:00
222	1	87	1	19:45:00	21:15:00
223	1	87	3	19:45:00	21:15:00
224	1	87	5	19:45:00	21:15:00
225	1	88	2	18:15:00	20:30:00
226	1	88	4	18:15:00	20:30:00
227	1	89	1	10:00:00	11:30:00
228	1	89	3	10:00:00	11:30:00
229	1	89	5	10:00:00	11:30:00
230	1	90	2	09:15:00	11:30:00
231	1	90	4	09:15:00	11:30:00
232	1	91	1	19:45:00	21:15:00
233	1	91	3	19:45:00	21:15:00
234	1	91	5	19:45:00	21:15:00
235	1	92	1	10:00:00	11:30:00
236	1	92	3	10:00:00	11:30:00
237	1	92	5	10:00:00	11:30:00
238	1	93	2	07:00:00	09:15:00
239	1	93	4	07:00:00	09:15:00
240	1	94	1	18:15:00	19:45:00
241	1	94	3	18:15:00	19:45:00
242	1	94	5	18:15:00	19:45:00
243	1	95	1	14:00:00	15:30:00
244	1	95	3	14:00:00	15:30:00
245	1	95	5	14:00:00	15:30:00
246	1	96	1	07:00:00	08:30:00
247	1	96	3	07:00:00	08:30:00
248	1	96	5	07:00:00	08:30:00
249	1	97	1	10:00:00	11:30:00
250	1	97	3	10:00:00	11:30:00
251	1	97	5	10:00:00	11:30:00
252	1	98	2	18:15:00	20:30:00
253	1	98	4	18:15:00	20:30:00
254	1	99	2	09:15:00	11:30:00
255	1	99	4	09:15:00	11:30:00
256	1	100	1	10:00:00	11:30:00
257	1	100	3	10:00:00	11:30:00
258	1	100	5	10:00:00	11:30:00
259	1	101	1	07:00:00	08:30:00
260	1	101	3	07:00:00	08:30:00
261	1	101	5	07:00:00	08:30:00
262	1	102	1	18:15:00	19:45:00
263	1	102	3	18:15:00	19:45:00
264	1	102	5	18:15:00	19:45:00
265	1	103	2	18:15:00	20:30:00
266	1	103	4	18:15:00	20:30:00
267	1	104	1	19:45:00	21:15:00
268	1	104	3	19:45:00	21:15:00
269	1	104	5	19:45:00	21:15:00
270	1	105	1	19:45:00	21:15:00
271	1	105	3	19:45:00	21:15:00
272	1	105	5	19:45:00	21:15:00
273	1	106	1	18:15:00	19:45:00
274	1	106	3	18:15:00	19:45:00
275	1	106	5	18:15:00	19:45:00
276	1	107	1	08:30:00	10:00:00
277	1	107	3	08:30:00	10:00:00
278	1	107	5	08:30:00	10:00:00
279	1	108	2	14:00:00	16:15:00
280	1	108	4	14:00:00	16:15:00
281	1	109	1	08:30:00	10:00:00
282	1	109	3	08:30:00	10:00:00
283	1	109	5	08:30:00	10:00:00
284	1	110	1	14:00:00	15:30:00
285	1	110	3	14:00:00	15:30:00
286	1	110	5	14:00:00	15:30:00
287	1	111	1	18:15:00	19:45:00
288	1	111	3	18:15:00	19:45:00
289	1	111	5	18:15:00	19:45:00
290	1	112	2	09:15:00	11:30:00
291	1	112	4	09:15:00	11:30:00
292	1	113	1	19:45:00	21:15:00
293	1	113	3	19:45:00	21:15:00
294	1	113	5	19:45:00	21:15:00
295	1	114	1	19:45:00	21:15:00
296	1	114	3	19:45:00	21:15:00
297	1	114	5	19:45:00	21:15:00
298	1	115	1	18:15:00	19:45:00
299	1	115	3	18:15:00	19:45:00
300	1	115	5	18:15:00	19:45:00
301	1	116	1	10:00:00	11:30:00
302	1	116	3	10:00:00	11:30:00
303	1	116	5	10:00:00	11:30:00
304	1	117	1	14:00:00	15:30:00
305	1	117	3	14:00:00	15:30:00
306	1	117	5	14:00:00	15:30:00
307	1	118	1	14:00:00	15:30:00
308	1	118	3	14:00:00	15:30:00
309	1	118	5	14:00:00	15:30:00
310	1	119	1	08:30:00	10:00:00
311	1	119	3	08:30:00	10:00:00
312	1	119	5	08:30:00	10:00:00
313	1	120	2	14:00:00	16:15:00
314	1	120	4	14:00:00	16:15:00
315	1	121	2	09:15:00	11:30:00
316	1	121	4	09:15:00	11:30:00
317	1	122	1	07:00:00	08:30:00
318	1	122	3	07:00:00	08:30:00
319	1	122	5	07:00:00	08:30:00
320	1	123	1	11:30:00	13:00:00
321	1	123	3	11:30:00	13:00:00
322	1	123	5	11:30:00	13:00:00
323	2	124	2	09:15:00	11:30:00
324	2	124	4	09:15:00	11:30:00
325	2	125	1	18:15:00	19:45:00
326	2	125	3	18:15:00	19:45:00
327	2	125	5	18:15:00	19:45:00
328	2	126	2	18:15:00	20:30:00
329	2	126	4	18:15:00	20:30:00
330	2	127	1	14:00:00	15:30:00
331	2	127	3	14:00:00	15:30:00
332	2	127	5	14:00:00	15:30:00
333	2	128	2	14:00:00	16:15:00
334	2	128	4	14:00:00	16:15:00
335	2	129	1	07:00:00	08:30:00
336	2	129	3	07:00:00	08:30:00
337	2	129	5	07:00:00	08:30:00
338	2	130	1	07:00:00	08:30:00
339	2	130	3	07:00:00	08:30:00
340	2	130	5	07:00:00	08:30:00
341	2	131	1	18:15:00	19:45:00
342	2	131	3	18:15:00	19:45:00
343	2	131	5	18:15:00	19:45:00
344	2	132	1	18:15:00	19:45:00
345	2	132	3	18:15:00	19:45:00
346	2	132	5	18:15:00	19:45:00
347	2	133	2	18:15:00	20:30:00
348	2	133	4	18:15:00	20:30:00
349	2	134	1	10:00:00	11:30:00
350	2	134	3	10:00:00	11:30:00
351	2	134	5	10:00:00	11:30:00
352	2	135	2	07:00:00	09:15:00
353	2	135	4	07:00:00	09:15:00
354	2	136	1	19:45:00	21:15:00
355	2	136	3	19:45:00	21:15:00
356	2	136	5	19:45:00	21:15:00
357	2	137	1	08:30:00	10:00:00
358	2	137	3	08:30:00	10:00:00
359	2	137	5	08:30:00	10:00:00
360	2	138	2	14:00:00	16:15:00
361	2	138	4	14:00:00	16:15:00
362	2	139	1	11:30:00	13:00:00
363	2	139	3	11:30:00	13:00:00
364	2	139	5	11:30:00	13:00:00
365	2	140	2	07:00:00	09:15:00
366	2	140	4	07:00:00	09:15:00
367	2	141	2	09:15:00	11:30:00
368	2	141	4	09:15:00	11:30:00
369	2	142	1	08:30:00	10:00:00
370	2	142	3	08:30:00	10:00:00
371	2	142	5	08:30:00	10:00:00
372	2	143	1	10:00:00	11:30:00
373	2	143	3	10:00:00	11:30:00
374	2	143	5	10:00:00	11:30:00
375	2	144	1	08:30:00	10:00:00
376	2	144	3	08:30:00	10:00:00
377	2	144	5	08:30:00	10:00:00
378	2	145	1	14:00:00	15:30:00
379	2	145	3	14:00:00	15:30:00
380	2	145	5	14:00:00	15:30:00
381	2	146	1	19:45:00	21:15:00
382	2	146	3	19:45:00	21:15:00
383	2	146	5	19:45:00	21:15:00
384	2	147	1	18:15:00	19:45:00
385	2	147	3	18:15:00	19:45:00
386	2	147	5	18:15:00	19:45:00
387	2	148	2	18:15:00	20:30:00
388	2	148	4	18:15:00	20:30:00
389	2	149	1	19:45:00	21:15:00
390	2	149	3	19:45:00	21:15:00
391	2	149	5	19:45:00	21:15:00
392	2	150	2	07:00:00	09:15:00
393	2	150	4	07:00:00	09:15:00
394	2	151	2	07:00:00	09:15:00
395	2	151	4	07:00:00	09:15:00
396	2	152	1	18:15:00	19:45:00
397	2	152	3	18:15:00	19:45:00
398	2	152	5	18:15:00	19:45:00
399	2	153	2	09:15:00	11:30:00
400	2	153	4	09:15:00	11:30:00
401	2	154	2	09:15:00	11:30:00
402	2	154	4	09:15:00	11:30:00
403	2	155	1	08:30:00	10:00:00
404	2	155	3	08:30:00	10:00:00
405	2	155	5	08:30:00	10:00:00
406	2	156	1	14:00:00	15:30:00
407	2	156	3	14:00:00	15:30:00
408	2	156	5	14:00:00	15:30:00
409	2	157	1	07:00:00	08:30:00
410	2	157	3	07:00:00	08:30:00
411	2	157	5	07:00:00	08:30:00
412	2	158	1	18:15:00	19:45:00
413	2	158	3	18:15:00	19:45:00
414	2	158	5	18:15:00	19:45:00
415	2	159	1	08:30:00	10:00:00
416	2	159	3	08:30:00	10:00:00
417	2	159	5	08:30:00	10:00:00
418	2	160	2	18:15:00	20:30:00
419	2	160	4	18:15:00	20:30:00
420	2	161	1	07:00:00	08:30:00
421	2	161	3	07:00:00	08:30:00
422	2	161	5	07:00:00	08:30:00
423	2	162	1	14:00:00	15:30:00
424	2	162	3	14:00:00	15:30:00
425	2	162	5	14:00:00	15:30:00
426	2	163	1	07:00:00	08:30:00
427	2	163	3	07:00:00	08:30:00
428	2	163	5	07:00:00	08:30:00
429	2	164	2	14:00:00	16:15:00
430	2	164	4	14:00:00	16:15:00
431	2	165	1	11:30:00	13:00:00
432	2	165	3	11:30:00	13:00:00
433	2	165	5	11:30:00	13:00:00
434	2	166	1	08:30:00	10:00:00
435	2	166	3	08:30:00	10:00:00
436	2	166	5	08:30:00	10:00:00
437	2	167	2	09:15:00	11:30:00
438	2	167	4	09:15:00	11:30:00
439	2	168	1	08:30:00	10:00:00
440	2	168	3	08:30:00	10:00:00
441	2	168	5	08:30:00	10:00:00
442	2	169	1	07:00:00	08:30:00
443	2	169	3	07:00:00	08:30:00
444	2	169	5	07:00:00	08:30:00
445	2	170	2	09:15:00	11:30:00
446	2	170	4	09:15:00	11:30:00
447	2	171	2	07:00:00	09:15:00
448	2	171	4	07:00:00	09:15:00
449	2	172	1	18:15:00	19:45:00
450	2	172	3	18:15:00	19:45:00
451	2	172	5	18:15:00	19:45:00
452	2	173	2	18:15:00	20:30:00
453	2	173	4	18:15:00	20:30:00
454	2	174	2	07:00:00	09:15:00
455	2	174	4	07:00:00	09:15:00
456	2	175	1	08:30:00	10:00:00
457	2	175	3	08:30:00	10:00:00
458	2	175	5	08:30:00	10:00:00
459	2	176	2	14:00:00	16:15:00
460	2	176	4	14:00:00	16:15:00
461	2	177	2	14:00:00	16:15:00
462	2	177	4	14:00:00	16:15:00
463	2	178	1	08:30:00	10:00:00
464	2	178	3	08:30:00	10:00:00
465	2	178	5	08:30:00	10:00:00
466	2	179	1	07:00:00	08:30:00
467	2	179	3	07:00:00	08:30:00
468	2	179	5	07:00:00	08:30:00
469	2	180	2	18:15:00	20:30:00
470	2	180	4	18:15:00	20:30:00
471	2	181	1	14:00:00	15:30:00
472	2	181	3	14:00:00	15:30:00
473	2	181	5	14:00:00	15:30:00
474	2	182	2	07:00:00	09:15:00
475	2	182	4	07:00:00	09:15:00
476	2	183	2	18:15:00	20:30:00
477	2	183	4	18:15:00	20:30:00
478	2	184	2	07:00:00	09:15:00
479	2	184	4	07:00:00	09:15:00
480	2	185	1	18:15:00	19:45:00
481	2	185	3	18:15:00	19:45:00
482	2	185	5	18:15:00	19:45:00
483	2	186	2	18:15:00	20:30:00
484	2	186	4	18:15:00	20:30:00
485	2	187	1	14:00:00	15:30:00
486	2	187	3	14:00:00	15:30:00
487	2	187	5	14:00:00	15:30:00
488	2	188	1	08:30:00	10:00:00
489	2	188	3	08:30:00	10:00:00
490	2	188	5	08:30:00	10:00:00
491	2	189	1	10:00:00	11:30:00
492	2	189	3	10:00:00	11:30:00
493	2	189	5	10:00:00	11:30:00
494	2	190	1	07:00:00	08:30:00
495	2	190	3	07:00:00	08:30:00
496	2	190	5	07:00:00	08:30:00
497	2	191	1	18:15:00	19:45:00
498	2	191	3	18:15:00	19:45:00
499	2	191	5	18:15:00	19:45:00
500	2	192	1	10:00:00	11:30:00
501	2	192	3	10:00:00	11:30:00
502	2	192	5	10:00:00	11:30:00
503	2	193	2	14:00:00	16:15:00
504	2	193	4	14:00:00	16:15:00
505	2	194	1	18:15:00	19:45:00
506	2	194	3	18:15:00	19:45:00
507	2	194	5	18:15:00	19:45:00
508	2	195	2	14:00:00	16:15:00
509	2	195	4	14:00:00	16:15:00
510	2	196	1	07:00:00	08:30:00
511	2	196	3	07:00:00	08:30:00
512	2	196	5	07:00:00	08:30:00
513	2	197	1	08:30:00	10:00:00
514	2	197	3	08:30:00	10:00:00
515	2	197	5	08:30:00	10:00:00
516	2	198	1	07:00:00	08:30:00
517	2	198	3	07:00:00	08:30:00
518	2	198	5	07:00:00	08:30:00
519	2	199	1	14:00:00	15:30:00
520	2	199	3	14:00:00	15:30:00
521	2	199	5	14:00:00	15:30:00
522	2	200	1	07:00:00	08:30:00
523	2	200	3	07:00:00	08:30:00
524	2	200	5	07:00:00	08:30:00
525	2	201	2	09:15:00	11:30:00
526	2	201	4	09:15:00	11:30:00
527	2	202	1	07:00:00	08:30:00
528	2	202	3	07:00:00	08:30:00
529	2	202	5	07:00:00	08:30:00
530	2	203	2	18:15:00	20:30:00
531	2	203	4	18:15:00	20:30:00
532	2	204	2	09:15:00	11:30:00
533	2	204	4	09:15:00	11:30:00
534	2	205	1	07:00:00	08:30:00
535	2	205	3	07:00:00	08:30:00
536	2	205	5	07:00:00	08:30:00
537	2	206	1	11:30:00	13:00:00
538	2	206	3	11:30:00	13:00:00
539	2	206	5	11:30:00	13:00:00
540	2	207	2	14:00:00	16:15:00
541	2	207	4	14:00:00	16:15:00
542	2	208	1	18:15:00	19:45:00
543	2	208	3	18:15:00	19:45:00
544	2	208	5	18:15:00	19:45:00
545	2	209	2	07:00:00	09:15:00
546	2	209	4	07:00:00	09:15:00
547	2	210	1	14:00:00	15:30:00
548	2	210	3	14:00:00	15:30:00
549	2	210	5	14:00:00	15:30:00
550	2	211	1	07:00:00	08:30:00
551	2	211	3	07:00:00	08:30:00
552	2	211	5	07:00:00	08:30:00
553	2	212	2	18:15:00	20:30:00
554	2	212	4	18:15:00	20:30:00
555	2	213	1	07:00:00	08:30:00
556	2	213	3	07:00:00	08:30:00
557	2	213	5	07:00:00	08:30:00
558	2	214	1	14:00:00	15:30:00
559	2	214	3	14:00:00	15:30:00
560	2	214	5	14:00:00	15:30:00
561	2	215	1	14:00:00	15:30:00
562	2	215	3	14:00:00	15:30:00
563	2	215	5	14:00:00	15:30:00
564	2	216	1	14:00:00	15:30:00
565	2	216	3	14:00:00	15:30:00
566	2	216	5	14:00:00	15:30:00
567	2	217	1	11:30:00	13:00:00
568	2	217	3	11:30:00	13:00:00
569	2	217	5	11:30:00	13:00:00
570	2	218	2	14:00:00	16:15:00
571	2	218	4	14:00:00	16:15:00
572	2	219	1	10:00:00	11:30:00
573	2	219	3	10:00:00	11:30:00
574	2	219	5	10:00:00	11:30:00
575	2	220	2	18:15:00	20:30:00
576	2	220	4	18:15:00	20:30:00
577	2	221	2	09:15:00	11:30:00
578	2	221	4	09:15:00	11:30:00
579	2	222	1	07:00:00	08:30:00
580	2	222	3	07:00:00	08:30:00
581	2	222	5	07:00:00	08:30:00
582	2	223	2	18:15:00	20:30:00
583	2	223	4	18:15:00	20:30:00
584	2	224	1	14:00:00	15:30:00
585	2	224	3	14:00:00	15:30:00
586	2	224	5	14:00:00	15:30:00
587	2	225	1	11:30:00	13:00:00
588	2	225	3	11:30:00	13:00:00
589	2	225	5	11:30:00	13:00:00
590	2	226	1	14:00:00	15:30:00
591	2	226	3	14:00:00	15:30:00
592	2	226	5	14:00:00	15:30:00
593	2	227	1	19:45:00	21:15:00
594	2	227	3	19:45:00	21:15:00
595	2	227	5	19:45:00	21:15:00
596	2	228	2	07:00:00	09:15:00
597	2	228	4	07:00:00	09:15:00
598	2	229	2	18:15:00	20:30:00
599	2	229	4	18:15:00	20:30:00
600	2	230	1	08:30:00	10:00:00
601	2	230	3	08:30:00	10:00:00
602	2	230	5	08:30:00	10:00:00
603	2	231	2	09:15:00	11:30:00
604	2	231	4	09:15:00	11:30:00
605	2	232	2	14:00:00	16:15:00
606	2	232	4	14:00:00	16:15:00
607	2	233	1	18:15:00	19:45:00
608	2	233	3	18:15:00	19:45:00
609	2	233	5	18:15:00	19:45:00
610	2	234	1	18:15:00	19:45:00
611	2	234	3	18:15:00	19:45:00
612	2	234	5	18:15:00	19:45:00
613	2	235	2	14:00:00	16:15:00
614	2	235	4	14:00:00	16:15:00
615	2	236	1	07:00:00	08:30:00
616	2	236	3	07:00:00	08:30:00
617	2	236	5	07:00:00	08:30:00
618	2	237	1	14:00:00	15:30:00
619	2	237	3	14:00:00	15:30:00
620	2	237	5	14:00:00	15:30:00
621	2	238	2	18:15:00	20:30:00
622	2	238	4	18:15:00	20:30:00
623	2	239	2	07:00:00	09:15:00
624	2	239	4	07:00:00	09:15:00
625	2	240	1	07:00:00	08:30:00
626	2	240	3	07:00:00	08:30:00
627	2	240	5	07:00:00	08:30:00
628	2	241	1	11:30:00	13:00:00
629	2	241	3	11:30:00	13:00:00
630	2	241	5	11:30:00	13:00:00
631	2	242	1	18:15:00	19:45:00
632	2	242	3	18:15:00	19:45:00
633	2	242	5	18:15:00	19:45:00
634	2	243	2	18:15:00	20:30:00
635	2	243	4	18:15:00	20:30:00
636	2	244	1	07:00:00	08:30:00
637	2	244	3	07:00:00	08:30:00
638	2	244	5	07:00:00	08:30:00
639	2	245	1	11:30:00	13:00:00
640	2	245	3	11:30:00	13:00:00
641	2	245	5	11:30:00	13:00:00
642	2	246	1	08:30:00	10:00:00
643	2	246	3	08:30:00	10:00:00
644	2	246	5	08:30:00	10:00:00
645	3	247	1	14:00:00	15:30:00
646	3	247	3	14:00:00	15:30:00
647	3	247	5	14:00:00	15:30:00
648	3	248	1	07:00:00	08:30:00
649	3	248	3	07:00:00	08:30:00
650	3	248	5	07:00:00	08:30:00
651	3	249	2	14:00:00	16:15:00
652	3	249	4	14:00:00	16:15:00
653	3	250	2	18:15:00	20:30:00
654	3	250	4	18:15:00	20:30:00
655	3	251	1	18:15:00	19:45:00
656	3	251	3	18:15:00	19:45:00
657	3	251	5	18:15:00	19:45:00
658	3	252	2	14:00:00	16:15:00
659	3	252	4	14:00:00	16:15:00
660	3	253	1	18:15:00	19:45:00
661	3	253	3	18:15:00	19:45:00
662	3	253	5	18:15:00	19:45:00
663	3	254	2	09:15:00	11:30:00
664	3	254	4	09:15:00	11:30:00
665	3	255	2	14:00:00	16:15:00
666	3	255	4	14:00:00	16:15:00
667	3	256	1	08:30:00	10:00:00
668	3	256	3	08:30:00	10:00:00
669	3	256	5	08:30:00	10:00:00
670	3	257	2	07:00:00	09:15:00
671	3	257	4	07:00:00	09:15:00
672	3	258	1	10:00:00	11:30:00
673	3	258	3	10:00:00	11:30:00
674	3	258	5	10:00:00	11:30:00
675	3	259	1	18:15:00	19:45:00
676	3	259	3	18:15:00	19:45:00
677	3	259	5	18:15:00	19:45:00
678	3	260	2	07:00:00	09:15:00
679	3	260	4	07:00:00	09:15:00
680	3	261	2	18:15:00	20:30:00
681	3	261	4	18:15:00	20:30:00
682	3	262	2	07:00:00	09:15:00
683	3	262	4	07:00:00	09:15:00
684	3	263	1	18:15:00	19:45:00
685	3	263	3	18:15:00	19:45:00
686	3	263	5	18:15:00	19:45:00
687	3	264	1	10:00:00	11:30:00
688	3	264	3	10:00:00	11:30:00
689	3	264	5	10:00:00	11:30:00
690	3	265	1	10:00:00	11:30:00
691	3	265	3	10:00:00	11:30:00
692	3	265	5	10:00:00	11:30:00
693	3	266	2	18:15:00	20:30:00
694	3	266	4	18:15:00	20:30:00
695	3	267	2	18:15:00	20:30:00
696	3	267	4	18:15:00	20:30:00
697	3	268	2	14:00:00	16:15:00
698	3	268	4	14:00:00	16:15:00
699	3	269	2	07:00:00	09:15:00
700	3	269	4	07:00:00	09:15:00
701	3	270	1	19:45:00	21:15:00
702	3	270	3	19:45:00	21:15:00
703	3	270	5	19:45:00	21:15:00
704	3	271	1	10:00:00	11:30:00
705	3	271	3	10:00:00	11:30:00
706	3	271	5	10:00:00	11:30:00
707	3	272	1	10:00:00	11:30:00
708	3	272	3	10:00:00	11:30:00
709	3	272	5	10:00:00	11:30:00
710	3	273	1	18:15:00	19:45:00
711	3	273	3	18:15:00	19:45:00
712	3	273	5	18:15:00	19:45:00
713	3	274	2	18:15:00	20:30:00
714	3	274	4	18:15:00	20:30:00
715	3	275	1	11:30:00	13:00:00
716	3	275	3	11:30:00	13:00:00
717	3	275	5	11:30:00	13:00:00
718	3	276	2	18:15:00	20:30:00
719	3	276	4	18:15:00	20:30:00
720	3	277	1	18:15:00	19:45:00
721	3	277	3	18:15:00	19:45:00
722	3	277	5	18:15:00	19:45:00
723	3	278	1	18:15:00	19:45:00
724	3	278	3	18:15:00	19:45:00
725	3	278	5	18:15:00	19:45:00
726	3	279	1	07:00:00	08:30:00
727	3	279	3	07:00:00	08:30:00
728	3	279	5	07:00:00	08:30:00
729	3	280	2	09:15:00	11:30:00
730	3	280	4	09:15:00	11:30:00
731	3	281	2	09:15:00	11:30:00
732	3	281	4	09:15:00	11:30:00
733	3	282	2	07:00:00	09:15:00
734	3	282	4	07:00:00	09:15:00
735	3	283	2	07:00:00	09:15:00
736	3	283	4	07:00:00	09:15:00
737	3	284	1	19:45:00	21:15:00
738	3	284	3	19:45:00	21:15:00
739	3	284	5	19:45:00	21:15:00
740	3	285	1	14:00:00	15:30:00
741	3	285	3	14:00:00	15:30:00
742	3	285	5	14:00:00	15:30:00
743	3	286	1	19:45:00	21:15:00
744	3	286	3	19:45:00	21:15:00
745	3	286	5	19:45:00	21:15:00
746	3	287	1	08:30:00	10:00:00
747	3	287	3	08:30:00	10:00:00
748	3	287	5	08:30:00	10:00:00
749	3	288	2	07:00:00	09:15:00
750	3	288	4	07:00:00	09:15:00
751	3	289	1	14:00:00	15:30:00
752	3	289	3	14:00:00	15:30:00
753	3	289	5	14:00:00	15:30:00
754	3	290	2	18:15:00	20:30:00
755	3	290	4	18:15:00	20:30:00
756	3	291	2	14:00:00	16:15:00
757	3	291	4	14:00:00	16:15:00
758	3	292	2	14:00:00	16:15:00
759	3	292	4	14:00:00	16:15:00
760	3	293	1	18:15:00	19:45:00
761	3	293	3	18:15:00	19:45:00
762	3	293	5	18:15:00	19:45:00
763	3	294	1	07:00:00	08:30:00
764	3	294	3	07:00:00	08:30:00
765	3	294	5	07:00:00	08:30:00
766	3	295	1	14:00:00	15:30:00
767	3	295	3	14:00:00	15:30:00
768	3	295	5	14:00:00	15:30:00
769	3	296	1	07:00:00	08:30:00
770	3	296	3	07:00:00	08:30:00
771	3	296	5	07:00:00	08:30:00
772	3	297	1	10:00:00	11:30:00
773	3	297	3	10:00:00	11:30:00
774	3	297	5	10:00:00	11:30:00
775	3	298	1	07:00:00	08:30:00
776	3	298	3	07:00:00	08:30:00
777	3	298	5	07:00:00	08:30:00
778	3	299	2	07:00:00	09:15:00
779	3	299	4	07:00:00	09:15:00
780	3	300	1	11:30:00	13:00:00
781	3	300	3	11:30:00	13:00:00
782	3	300	5	11:30:00	13:00:00
783	3	301	2	14:00:00	16:15:00
784	3	301	4	14:00:00	16:15:00
785	3	302	2	09:15:00	11:30:00
786	3	302	4	09:15:00	11:30:00
787	3	303	1	10:00:00	11:30:00
788	3	303	3	10:00:00	11:30:00
789	3	303	5	10:00:00	11:30:00
790	3	304	1	08:30:00	10:00:00
791	3	304	3	08:30:00	10:00:00
792	3	304	5	08:30:00	10:00:00
793	3	305	1	11:30:00	13:00:00
794	3	305	3	11:30:00	13:00:00
795	3	305	5	11:30:00	13:00:00
796	3	306	1	10:00:00	11:30:00
797	3	306	3	10:00:00	11:30:00
798	3	306	5	10:00:00	11:30:00
799	3	307	1	14:00:00	15:30:00
800	3	307	3	14:00:00	15:30:00
801	3	307	5	14:00:00	15:30:00
802	3	308	1	14:00:00	15:30:00
803	3	308	3	14:00:00	15:30:00
804	3	308	5	14:00:00	15:30:00
805	3	309	1	11:30:00	13:00:00
806	3	309	3	11:30:00	13:00:00
807	3	309	5	11:30:00	13:00:00
808	3	310	1	14:00:00	15:30:00
809	3	310	3	14:00:00	15:30:00
810	3	310	5	14:00:00	15:30:00
811	3	311	1	11:30:00	13:00:00
812	3	311	3	11:30:00	13:00:00
813	3	311	5	11:30:00	13:00:00
814	3	312	1	14:00:00	15:30:00
815	3	312	3	14:00:00	15:30:00
816	3	312	5	14:00:00	15:30:00
817	3	313	1	19:45:00	21:15:00
818	3	313	3	19:45:00	21:15:00
819	3	313	5	19:45:00	21:15:00
820	3	314	1	14:00:00	15:30:00
821	3	314	3	14:00:00	15:30:00
822	3	314	5	14:00:00	15:30:00
823	3	315	2	18:15:00	20:30:00
824	3	315	4	18:15:00	20:30:00
825	3	316	1	10:00:00	11:30:00
826	3	316	3	10:00:00	11:30:00
827	3	316	5	10:00:00	11:30:00
828	3	317	1	07:00:00	08:30:00
829	3	317	3	07:00:00	08:30:00
830	3	317	5	07:00:00	08:30:00
831	3	318	1	10:00:00	11:30:00
832	3	318	3	10:00:00	11:30:00
833	3	318	5	10:00:00	11:30:00
834	3	319	2	14:00:00	16:15:00
835	3	319	4	14:00:00	16:15:00
836	3	320	1	08:30:00	10:00:00
837	3	320	3	08:30:00	10:00:00
838	3	320	5	08:30:00	10:00:00
839	3	321	2	18:15:00	20:30:00
840	3	321	4	18:15:00	20:30:00
841	3	322	1	14:00:00	15:30:00
842	3	322	3	14:00:00	15:30:00
843	3	322	5	14:00:00	15:30:00
844	3	323	2	14:00:00	16:15:00
845	3	323	4	14:00:00	16:15:00
846	3	324	2	14:00:00	16:15:00
847	3	324	4	14:00:00	16:15:00
848	3	325	2	14:00:00	16:15:00
849	3	325	4	14:00:00	16:15:00
850	3	326	1	07:00:00	08:30:00
851	3	326	3	07:00:00	08:30:00
852	3	326	5	07:00:00	08:30:00
853	3	327	1	14:00:00	15:30:00
854	3	327	3	14:00:00	15:30:00
855	3	327	5	14:00:00	15:30:00
856	3	328	1	10:00:00	11:30:00
857	3	328	3	10:00:00	11:30:00
858	3	328	5	10:00:00	11:30:00
859	3	329	1	10:00:00	11:30:00
860	3	329	3	10:00:00	11:30:00
861	3	329	5	10:00:00	11:30:00
862	3	330	1	08:30:00	10:00:00
863	3	330	3	08:30:00	10:00:00
864	3	330	5	08:30:00	10:00:00
865	3	331	1	11:30:00	13:00:00
866	3	331	3	11:30:00	13:00:00
867	3	331	5	11:30:00	13:00:00
868	3	332	1	14:00:00	15:30:00
869	3	332	3	14:00:00	15:30:00
870	3	332	5	14:00:00	15:30:00
871	3	333	1	18:15:00	19:45:00
872	3	333	3	18:15:00	19:45:00
873	3	333	5	18:15:00	19:45:00
874	3	334	2	09:15:00	11:30:00
875	3	334	4	09:15:00	11:30:00
876	3	335	2	18:15:00	20:30:00
877	3	335	4	18:15:00	20:30:00
878	3	336	1	10:00:00	11:30:00
879	3	336	3	10:00:00	11:30:00
880	3	336	5	10:00:00	11:30:00
881	3	337	1	07:00:00	08:30:00
882	3	337	3	07:00:00	08:30:00
883	3	337	5	07:00:00	08:30:00
884	3	338	2	18:15:00	20:30:00
885	3	338	4	18:15:00	20:30:00
886	3	339	1	11:30:00	13:00:00
887	3	339	3	11:30:00	13:00:00
888	3	339	5	11:30:00	13:00:00
889	3	340	1	10:00:00	11:30:00
890	3	340	3	10:00:00	11:30:00
891	3	340	5	10:00:00	11:30:00
892	3	341	1	10:00:00	11:30:00
893	3	341	3	10:00:00	11:30:00
894	3	341	5	10:00:00	11:30:00
895	3	342	1	07:00:00	08:30:00
896	3	342	3	07:00:00	08:30:00
897	3	342	5	07:00:00	08:30:00
898	3	343	1	19:45:00	21:15:00
899	3	343	3	19:45:00	21:15:00
900	3	343	5	19:45:00	21:15:00
901	3	344	1	14:00:00	15:30:00
902	3	344	3	14:00:00	15:30:00
903	3	344	5	14:00:00	15:30:00
904	3	345	1	07:00:00	08:30:00
905	3	345	3	07:00:00	08:30:00
906	3	345	5	07:00:00	08:30:00
907	3	346	1	08:30:00	10:00:00
908	3	346	3	08:30:00	10:00:00
909	3	346	5	08:30:00	10:00:00
910	3	347	1	08:30:00	10:00:00
911	3	347	3	08:30:00	10:00:00
912	3	347	5	08:30:00	10:00:00
913	3	348	1	18:15:00	19:45:00
914	3	348	3	18:15:00	19:45:00
915	3	348	5	18:15:00	19:45:00
916	3	349	1	07:00:00	08:30:00
917	3	349	3	07:00:00	08:30:00
918	3	349	5	07:00:00	08:30:00
919	3	350	1	19:45:00	21:15:00
920	3	350	3	19:45:00	21:15:00
921	3	350	5	19:45:00	21:15:00
922	3	351	2	07:00:00	09:15:00
923	3	351	4	07:00:00	09:15:00
924	3	352	1	10:00:00	11:30:00
925	3	352	3	10:00:00	11:30:00
926	3	352	5	10:00:00	11:30:00
927	3	353	1	08:30:00	10:00:00
928	3	353	3	08:30:00	10:00:00
929	3	353	5	08:30:00	10:00:00
930	3	354	1	19:45:00	21:15:00
931	3	354	3	19:45:00	21:15:00
932	3	354	5	19:45:00	21:15:00
933	3	355	1	11:30:00	13:00:00
934	3	355	3	11:30:00	13:00:00
935	3	355	5	11:30:00	13:00:00
936	3	356	1	18:15:00	19:45:00
937	3	356	3	18:15:00	19:45:00
938	3	356	5	18:15:00	19:45:00
939	3	357	1	07:00:00	08:30:00
940	3	357	3	07:00:00	08:30:00
941	3	357	5	07:00:00	08:30:00
942	3	358	1	19:45:00	21:15:00
943	3	358	3	19:45:00	21:15:00
944	3	358	5	19:45:00	21:15:00
945	3	359	1	10:00:00	11:30:00
946	3	359	3	10:00:00	11:30:00
947	3	359	5	10:00:00	11:30:00
948	3	360	1	10:00:00	11:30:00
949	3	360	3	10:00:00	11:30:00
950	3	360	5	10:00:00	11:30:00
951	3	361	1	19:45:00	21:15:00
952	3	361	3	19:45:00	21:15:00
953	3	361	5	19:45:00	21:15:00
954	3	362	2	07:00:00	09:15:00
955	3	362	4	07:00:00	09:15:00
956	3	363	2	09:15:00	11:30:00
957	3	363	4	09:15:00	11:30:00
958	3	364	2	09:15:00	11:30:00
959	3	364	4	09:15:00	11:30:00
960	3	365	1	10:00:00	11:30:00
961	3	365	3	10:00:00	11:30:00
962	3	365	5	10:00:00	11:30:00
963	3	366	1	19:45:00	21:15:00
964	3	366	3	19:45:00	21:15:00
965	3	366	5	19:45:00	21:15:00
966	3	367	1	07:00:00	08:30:00
967	3	367	3	07:00:00	08:30:00
968	3	367	5	07:00:00	08:30:00
969	3	368	1	18:15:00	19:45:00
970	3	368	3	18:15:00	19:45:00
971	3	368	5	18:15:00	19:45:00
972	3	369	1	07:00:00	08:30:00
973	3	369	3	07:00:00	08:30:00
974	3	369	5	07:00:00	08:30:00
975	4	370	1	11:30:00	13:00:00
976	4	370	3	11:30:00	13:00:00
977	4	370	5	11:30:00	13:00:00
978	4	371	2	18:15:00	20:30:00
979	4	371	4	18:15:00	20:30:00
980	4	372	1	07:00:00	08:30:00
981	4	372	3	07:00:00	08:30:00
982	4	372	5	07:00:00	08:30:00
983	4	373	2	09:15:00	11:30:00
984	4	373	4	09:15:00	11:30:00
985	4	374	1	10:00:00	11:30:00
986	4	374	3	10:00:00	11:30:00
987	4	374	5	10:00:00	11:30:00
988	4	375	2	14:00:00	16:15:00
989	4	375	4	14:00:00	16:15:00
990	4	376	2	07:00:00	09:15:00
991	4	376	4	07:00:00	09:15:00
992	4	377	2	09:15:00	11:30:00
993	4	377	4	09:15:00	11:30:00
994	4	378	1	14:00:00	15:30:00
995	4	378	3	14:00:00	15:30:00
996	4	378	5	14:00:00	15:30:00
997	4	379	1	07:00:00	08:30:00
998	4	379	3	07:00:00	08:30:00
999	4	379	5	07:00:00	08:30:00
1000	4	380	1	11:30:00	13:00:00
1001	4	380	3	11:30:00	13:00:00
1002	4	380	5	11:30:00	13:00:00
1003	4	381	1	07:00:00	08:30:00
1004	4	381	3	07:00:00	08:30:00
1005	4	381	5	07:00:00	08:30:00
1006	4	382	2	09:15:00	11:30:00
1007	4	382	4	09:15:00	11:30:00
1008	4	383	1	14:00:00	15:30:00
1009	4	383	3	14:00:00	15:30:00
1010	4	383	5	14:00:00	15:30:00
1011	4	384	1	07:00:00	08:30:00
1012	4	384	3	07:00:00	08:30:00
1013	4	384	5	07:00:00	08:30:00
1014	4	385	1	08:30:00	10:00:00
1015	4	385	3	08:30:00	10:00:00
1016	4	385	5	08:30:00	10:00:00
1017	4	386	1	11:30:00	13:00:00
1018	4	386	3	11:30:00	13:00:00
1019	4	386	5	11:30:00	13:00:00
1020	4	387	1	10:00:00	11:30:00
1021	4	387	3	10:00:00	11:30:00
1022	4	387	5	10:00:00	11:30:00
1023	4	388	1	07:00:00	08:30:00
1024	4	388	3	07:00:00	08:30:00
1025	4	388	5	07:00:00	08:30:00
1026	4	389	2	09:15:00	11:30:00
1027	4	389	4	09:15:00	11:30:00
1028	4	390	2	18:15:00	20:30:00
1029	4	390	4	18:15:00	20:30:00
1030	4	391	2	18:15:00	20:30:00
1031	4	391	4	18:15:00	20:30:00
1032	4	392	2	18:15:00	20:30:00
1033	4	392	4	18:15:00	20:30:00
1034	4	393	1	07:00:00	08:30:00
1035	4	393	3	07:00:00	08:30:00
1036	4	393	5	07:00:00	08:30:00
1037	4	394	1	14:00:00	15:30:00
1038	4	394	3	14:00:00	15:30:00
1039	4	394	5	14:00:00	15:30:00
1040	4	395	1	18:15:00	19:45:00
1041	4	395	3	18:15:00	19:45:00
1042	4	395	5	18:15:00	19:45:00
1043	4	396	1	18:15:00	19:45:00
1044	4	396	3	18:15:00	19:45:00
1045	4	396	5	18:15:00	19:45:00
1046	4	397	1	18:15:00	19:45:00
1047	4	397	3	18:15:00	19:45:00
1048	4	397	5	18:15:00	19:45:00
1049	4	398	2	18:15:00	20:30:00
1050	4	398	4	18:15:00	20:30:00
1051	4	399	1	10:00:00	11:30:00
1052	4	399	3	10:00:00	11:30:00
1053	4	399	5	10:00:00	11:30:00
1054	4	400	1	18:15:00	19:45:00
1055	4	400	3	18:15:00	19:45:00
1056	4	400	5	18:15:00	19:45:00
1057	4	401	2	18:15:00	20:30:00
1058	4	401	4	18:15:00	20:30:00
1059	4	402	1	08:30:00	10:00:00
1060	4	402	3	08:30:00	10:00:00
1061	4	402	5	08:30:00	10:00:00
1062	4	403	2	09:15:00	11:30:00
1063	4	403	4	09:15:00	11:30:00
1064	4	404	1	18:15:00	19:45:00
1065	4	404	3	18:15:00	19:45:00
1066	4	404	5	18:15:00	19:45:00
1067	4	405	1	11:30:00	13:00:00
1068	4	405	3	11:30:00	13:00:00
1069	4	405	5	11:30:00	13:00:00
1070	4	406	1	07:00:00	08:30:00
1071	4	406	3	07:00:00	08:30:00
1072	4	406	5	07:00:00	08:30:00
1073	4	407	2	14:00:00	16:15:00
1074	4	407	4	14:00:00	16:15:00
1075	4	408	1	10:00:00	11:30:00
1076	4	408	3	10:00:00	11:30:00
1077	4	408	5	10:00:00	11:30:00
1078	4	409	2	14:00:00	16:15:00
1079	4	409	4	14:00:00	16:15:00
1080	4	410	1	07:00:00	08:30:00
1081	4	410	3	07:00:00	08:30:00
1082	4	410	5	07:00:00	08:30:00
1083	4	411	1	08:30:00	10:00:00
1084	4	411	3	08:30:00	10:00:00
1085	4	411	5	08:30:00	10:00:00
1086	4	412	1	14:00:00	15:30:00
1087	4	412	3	14:00:00	15:30:00
1088	4	412	5	14:00:00	15:30:00
1089	4	413	2	07:00:00	09:15:00
1090	4	413	4	07:00:00	09:15:00
1091	4	414	2	09:15:00	11:30:00
1092	4	414	4	09:15:00	11:30:00
1093	4	415	1	19:45:00	21:15:00
1094	4	415	3	19:45:00	21:15:00
1095	4	415	5	19:45:00	21:15:00
1096	4	416	2	18:15:00	20:30:00
1097	4	416	4	18:15:00	20:30:00
1098	4	417	1	10:00:00	11:30:00
1099	4	417	3	10:00:00	11:30:00
1100	4	417	5	10:00:00	11:30:00
1101	4	418	2	18:15:00	20:30:00
1102	4	418	4	18:15:00	20:30:00
1103	4	419	1	11:30:00	13:00:00
1104	4	419	3	11:30:00	13:00:00
1105	4	419	5	11:30:00	13:00:00
1106	4	420	1	18:15:00	19:45:00
1107	4	420	3	18:15:00	19:45:00
1108	4	420	5	18:15:00	19:45:00
1109	4	421	1	08:30:00	10:00:00
1110	4	421	3	08:30:00	10:00:00
1111	4	421	5	08:30:00	10:00:00
1112	4	422	1	08:30:00	10:00:00
1113	4	422	3	08:30:00	10:00:00
1114	4	422	5	08:30:00	10:00:00
1115	4	423	1	19:45:00	21:15:00
1116	4	423	3	19:45:00	21:15:00
1117	4	423	5	19:45:00	21:15:00
1118	4	424	1	11:30:00	13:00:00
1119	4	424	3	11:30:00	13:00:00
1120	4	424	5	11:30:00	13:00:00
1121	4	425	2	14:00:00	16:15:00
1122	4	425	4	14:00:00	16:15:00
1123	4	426	1	10:00:00	11:30:00
1124	4	426	3	10:00:00	11:30:00
1125	4	426	5	10:00:00	11:30:00
1126	4	427	2	14:00:00	16:15:00
1127	4	427	4	14:00:00	16:15:00
1128	4	428	2	14:00:00	16:15:00
1129	4	428	4	14:00:00	16:15:00
1130	4	429	2	09:15:00	11:30:00
1131	4	429	4	09:15:00	11:30:00
1132	4	430	1	08:30:00	10:00:00
1133	4	430	3	08:30:00	10:00:00
1134	4	430	5	08:30:00	10:00:00
1135	4	431	1	14:00:00	15:30:00
1136	4	431	3	14:00:00	15:30:00
1137	4	431	5	14:00:00	15:30:00
1138	4	432	1	07:00:00	08:30:00
1139	4	432	3	07:00:00	08:30:00
1140	4	432	5	07:00:00	08:30:00
1141	4	433	1	08:30:00	10:00:00
1142	4	433	3	08:30:00	10:00:00
1143	4	433	5	08:30:00	10:00:00
1144	4	434	2	18:15:00	20:30:00
1145	4	434	4	18:15:00	20:30:00
1146	4	435	1	14:00:00	15:30:00
1147	4	435	3	14:00:00	15:30:00
1148	4	435	5	14:00:00	15:30:00
1149	4	436	1	14:00:00	15:30:00
1150	4	436	3	14:00:00	15:30:00
1151	4	436	5	14:00:00	15:30:00
1152	4	437	2	18:15:00	20:30:00
1153	4	437	4	18:15:00	20:30:00
1154	4	438	1	19:45:00	21:15:00
1155	4	438	3	19:45:00	21:15:00
1156	4	438	5	19:45:00	21:15:00
1157	4	439	1	08:30:00	10:00:00
1158	4	439	3	08:30:00	10:00:00
1159	4	439	5	08:30:00	10:00:00
1160	4	440	1	11:30:00	13:00:00
1161	4	440	3	11:30:00	13:00:00
1162	4	440	5	11:30:00	13:00:00
1163	4	441	2	18:15:00	20:30:00
1164	4	441	4	18:15:00	20:30:00
1165	4	442	1	14:00:00	15:30:00
1166	4	442	3	14:00:00	15:30:00
1167	4	442	5	14:00:00	15:30:00
1168	4	443	2	09:15:00	11:30:00
1169	4	443	4	09:15:00	11:30:00
1170	4	444	1	14:00:00	15:30:00
1171	4	444	3	14:00:00	15:30:00
1172	4	444	5	14:00:00	15:30:00
1173	4	445	1	07:00:00	08:30:00
1174	4	445	3	07:00:00	08:30:00
1175	4	445	5	07:00:00	08:30:00
1176	4	446	1	07:00:00	08:30:00
1177	4	446	3	07:00:00	08:30:00
1178	4	446	5	07:00:00	08:30:00
1179	4	447	2	09:15:00	11:30:00
1180	4	447	4	09:15:00	11:30:00
1181	4	448	1	14:00:00	15:30:00
1182	4	448	3	14:00:00	15:30:00
1183	4	448	5	14:00:00	15:30:00
1184	4	449	2	14:00:00	16:15:00
1185	4	449	4	14:00:00	16:15:00
1186	4	450	1	07:00:00	08:30:00
1187	4	450	3	07:00:00	08:30:00
1188	4	450	5	07:00:00	08:30:00
1189	4	451	1	08:30:00	10:00:00
1190	4	451	3	08:30:00	10:00:00
1191	4	451	5	08:30:00	10:00:00
1192	4	452	1	11:30:00	13:00:00
1193	4	452	3	11:30:00	13:00:00
1194	4	452	5	11:30:00	13:00:00
1195	4	453	1	14:00:00	15:30:00
1196	4	453	3	14:00:00	15:30:00
1197	4	453	5	14:00:00	15:30:00
1198	4	454	1	14:00:00	15:30:00
1199	4	454	3	14:00:00	15:30:00
1200	4	454	5	14:00:00	15:30:00
1201	4	455	2	07:00:00	09:15:00
1202	4	455	4	07:00:00	09:15:00
1203	4	456	1	11:30:00	13:00:00
1204	4	456	3	11:30:00	13:00:00
1205	4	456	5	11:30:00	13:00:00
1206	4	457	1	14:00:00	15:30:00
1207	4	457	3	14:00:00	15:30:00
1208	4	457	5	14:00:00	15:30:00
1209	4	458	1	07:00:00	08:30:00
1210	4	458	3	07:00:00	08:30:00
1211	4	458	5	07:00:00	08:30:00
1212	4	459	1	19:45:00	21:15:00
1213	4	459	3	19:45:00	21:15:00
1214	4	459	5	19:45:00	21:15:00
1215	4	460	2	14:00:00	16:15:00
1216	4	460	4	14:00:00	16:15:00
1217	4	461	1	18:15:00	19:45:00
1218	4	461	3	18:15:00	19:45:00
1219	4	461	5	18:15:00	19:45:00
1220	4	462	1	14:00:00	15:30:00
1221	4	462	3	14:00:00	15:30:00
1222	4	462	5	14:00:00	15:30:00
1223	4	463	1	18:15:00	19:45:00
1224	4	463	3	18:15:00	19:45:00
1225	4	463	5	18:15:00	19:45:00
1226	4	464	2	07:00:00	09:15:00
1227	4	464	4	07:00:00	09:15:00
1228	4	465	2	18:15:00	20:30:00
1229	4	465	4	18:15:00	20:30:00
1230	4	466	1	18:15:00	19:45:00
1231	4	466	3	18:15:00	19:45:00
1232	4	466	5	18:15:00	19:45:00
1233	4	467	1	14:00:00	15:30:00
1234	4	467	3	14:00:00	15:30:00
1235	4	467	5	14:00:00	15:30:00
1236	4	468	1	11:30:00	13:00:00
1237	4	468	3	11:30:00	13:00:00
1238	4	468	5	11:30:00	13:00:00
1239	4	469	1	07:00:00	08:30:00
1240	4	469	3	07:00:00	08:30:00
1241	4	469	5	07:00:00	08:30:00
1242	4	470	1	11:30:00	13:00:00
1243	4	470	3	11:30:00	13:00:00
1244	4	470	5	11:30:00	13:00:00
1245	4	471	1	19:45:00	21:15:00
1246	4	471	3	19:45:00	21:15:00
1247	4	471	5	19:45:00	21:15:00
1248	4	472	1	18:15:00	19:45:00
1249	4	472	3	18:15:00	19:45:00
1250	4	472	5	18:15:00	19:45:00
1251	4	473	2	18:15:00	20:30:00
1252	4	473	4	18:15:00	20:30:00
1253	4	474	1	11:30:00	13:00:00
1254	4	474	3	11:30:00	13:00:00
1255	4	474	5	11:30:00	13:00:00
1256	4	475	1	07:00:00	08:30:00
1257	4	475	3	07:00:00	08:30:00
1258	4	475	5	07:00:00	08:30:00
1259	4	476	1	19:45:00	21:15:00
1260	4	476	3	19:45:00	21:15:00
1261	4	476	5	19:45:00	21:15:00
1262	4	477	1	10:00:00	11:30:00
1263	4	477	3	10:00:00	11:30:00
1264	4	477	5	10:00:00	11:30:00
1265	4	478	2	18:15:00	20:30:00
1266	4	478	4	18:15:00	20:30:00
1267	4	479	1	19:45:00	21:15:00
1268	4	479	3	19:45:00	21:15:00
1269	4	479	5	19:45:00	21:15:00
1270	4	480	2	07:00:00	09:15:00
1271	4	480	4	07:00:00	09:15:00
1272	4	481	1	11:30:00	13:00:00
1273	4	481	3	11:30:00	13:00:00
1274	4	481	5	11:30:00	13:00:00
1275	4	482	2	09:15:00	11:30:00
1276	4	482	4	09:15:00	11:30:00
1277	4	483	1	11:30:00	13:00:00
1278	4	483	3	11:30:00	13:00:00
1279	4	483	5	11:30:00	13:00:00
1280	4	484	1	11:30:00	13:00:00
1281	4	484	3	11:30:00	13:00:00
1282	4	484	5	11:30:00	13:00:00
1283	4	485	1	07:00:00	08:30:00
1284	4	485	3	07:00:00	08:30:00
1285	4	485	5	07:00:00	08:30:00
1286	4	486	1	19:45:00	21:15:00
1287	4	486	3	19:45:00	21:15:00
1288	4	486	5	19:45:00	21:15:00
1289	4	487	2	09:15:00	11:30:00
1290	4	487	4	09:15:00	11:30:00
1291	4	488	2	14:00:00	16:15:00
1292	4	488	4	14:00:00	16:15:00
1293	4	489	2	18:15:00	20:30:00
1294	4	489	4	18:15:00	20:30:00
1295	4	490	1	18:15:00	19:45:00
1296	4	490	3	18:15:00	19:45:00
1297	4	490	5	18:15:00	19:45:00
1298	4	491	1	07:00:00	08:30:00
1299	4	491	3	07:00:00	08:30:00
1300	4	491	5	07:00:00	08:30:00
1301	4	492	2	09:15:00	11:30:00
1302	4	492	4	09:15:00	11:30:00
\.


--
-- Data for Name: oferta_version; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.oferta_version (id, carrera_codigo, periodo, numero, malla_version_id, basada_en_id, fuente, registrado_en, registrado_por_id, oficio_correccion) FROM stdin;
1	SIS	1-2026	1	1	\N	Planificación de Coordinación del 9 de febrero de 2026	2026-02-10 17:40:00+00	2	\N
2	SIS	1-2026	2	1	1	Planificación de Coordinación, corregida según la observación del Vicedecanato	2026-02-13 16:54:00+00	2	\N
3	SIS	2-2026	1	1	2	Planificación de Coordinación del 20 de julio de 2026	2026-07-21 13:21:00+00	2	\N
4	SIS	1-2027	1	1	3	Propuesta de Coordinación del 25 de noviembre de 2026	2026-11-26 14:25:00+00	2	\N
\.


--
-- Data for Name: parametro_historial; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.parametro_historial (id, clave, valor, vigente_desde, motivo, fuente, registrado_en, registrado_por_id) FROM stdin;
1	CASOS_ESPECIALES_LIMITE_MATERIAS	5	2026-02-01	Valor provisional inicial; no hay normativa explícita identificada (DEC-F-003).	Reunión con autoridades del 7-dic-2026 (DEC-F-003)	2026-02-02 12:00:00+00	\N
\.


--
-- Data for Name: pasantia; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.pasantia (id, tipo, estudiante_nombre, estudiante_registro, empresa_destino, fecha_solicitud, carta_documento_id, registrado_en, registrado_por_id) FROM stdin;
1	TRABAJO_DIRIGIDO	Ivana Oliva Parada	220050218	Soluciones Curichi S.R.L.	2026-03-10	82	2026-03-10 14:31:00+00	3
2	TRABAJO_DIRIGIDO	Jimena Isabel Aguilera Franco	221078334	Distribuidora Cusis Ltda.	2026-03-19	87	2026-03-19 16:09:00+00	3
3	PASANTIA	Ignacio Rafael Núñez Encinas	222040537	Cooperativa Nueva Alborada	2026-04-13	92	2026-04-13 19:58:00+00	3
4	PASANTIA	Denisse Tórrez Moreno	219052287	Soluciones Curichi S.R.L.	2026-04-20	97	2026-04-20 19:48:00+00	3
5	PASANTIA	Denisse Isabel Terrazas Ribera	221019925	Agroindustrias El Tajibo S.A.	2026-05-12	102	2026-05-12 20:20:00+00	3
6	PASANTIA	Diego Parada Ibáñez	220026497	Cooperativa Nueva Alborada	2026-05-21	105	2026-05-21 15:15:00+00	3
7	TRABAJO_DIRIGIDO	Iván Miguel Mamani Tórrez	221097313	Clínica Los Jacarandás	2026-06-15	116	2026-06-15 18:15:00+00	3
8	PASANTIA	Bruno José Landívar Encinas	221060617	Logística Piraí Express	2026-07-14	127	2026-07-14 15:38:00+00	3
9	PASANTIA	Diego Roca Quiroga	221045858	Datacentro Guapay S.R.L.	2026-08-17	134	2026-08-17 12:58:00+00	3
10	TRABAJO_DIRIGIDO	Erick Miguel Saucedo Vaca	222069743	Constructora Paraba Azul	2026-09-16	140	2026-09-16 14:03:00+00	3
11	PASANTIA	Limbert Ibáñez Mamani	218092957	Editorial Toborochi	2026-10-19	149	2026-10-19 18:02:00+00	3
12	PASANTIA	Gonzalo Quiroga Guzmán	221053344	Financiera Horizonte Verde	2026-11-18	160	2026-11-18 15:15:00+00	3
13	TRABAJO_DIRIGIDO	Ramiro Roca Céspedes	220017997	Agroindustrias El Tajibo S.A.	2026-12-04	174	2026-12-04 13:56:00+00	3
14	PASANTIA	Gonzalo Miguel Vaca Núñez	219099058	Clínica Los Jacarandás	2026-12-07	175	2026-12-07 13:14:00+00	3
\.


--
-- Data for Name: pasantia_estado; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.pasantia_estado (id, pasantia_id, estado, observacion, documento_id, registrado_en, registrado_por_id) FROM stdin;
1	1	SOLICITADA	\N	\N	2026-03-10 14:31:00+00	3
2	1	CARTA_ENVIADA	\N	83	2026-03-13 15:08:00+00	3
3	2	SOLICITADA	\N	\N	2026-03-19 16:09:00+00	3
4	2	CARTA_ENVIADA	\N	89	2026-03-23 17:07:00+00	3
5	1	ACEPTADA_POR_EMPRESA	Inicia el lunes siguiente.	\N	2026-03-23 20:36:00+00	3
6	1	CON_VISTO_BUENO	Entrevista realizada con la Dirección.	\N	2026-03-26 13:47:00+00	1
7	2	ACEPTADA_POR_EMPRESA	Inicia el lunes siguiente.	\N	2026-03-31 14:35:00+00	3
8	2	CON_VISTO_BUENO	Entrevista realizada con la Dirección.	\N	2026-04-06 20:47:00+00	1
9	3	SOLICITADA	\N	\N	2026-04-13 19:58:00+00	3
10	3	CARTA_ENVIADA	\N	93	2026-04-16 19:13:00+00	3
11	4	SOLICITADA	\N	\N	2026-04-20 19:48:00+00	3
12	4	CARTA_ENVIADA	\N	99	2026-04-23 15:20:00+00	3
13	3	ACEPTADA_POR_EMPRESA	Inicia el lunes siguiente.	\N	2026-04-27 15:30:00+00	3
14	3	CON_VISTO_BUENO	Entrevista realizada con la Dirección.	\N	2026-04-29 20:24:00+00	1
15	4	ACEPTADA_POR_EMPRESA	Inicia el lunes siguiente.	\N	2026-05-04 13:52:00+00	3
16	5	SOLICITADA	\N	\N	2026-05-12 20:20:00+00	3
17	5	CARTA_ENVIADA	\N	103	2026-05-15 13:28:00+00	3
18	6	SOLICITADA	\N	\N	2026-05-21 15:15:00+00	3
19	5	ACEPTADA_POR_EMPRESA	Inicia el lunes siguiente.	\N	2026-05-25 16:55:00+00	3
20	6	CARTA_ENVIADA	\N	109	2026-05-25 18:56:00+00	3
21	5	CON_VISTO_BUENO	Entrevista realizada con la Dirección.	\N	2026-05-28 20:19:00+00	1
22	7	SOLICITADA	\N	\N	2026-06-15 18:15:00+00	3
23	7	CARTA_ENVIADA	\N	118	2026-06-18 17:39:00+00	3
24	7	ACEPTADA_POR_EMPRESA	Inicia el lunes siguiente.	\N	2026-06-29 20:01:00+00	3
25	7	CON_VISTO_BUENO	Entrevista realizada con la Dirección.	\N	2026-07-01 16:35:00+00	1
26	8	SOLICITADA	\N	\N	2026-07-14 15:38:00+00	3
27	8	CARTA_ENVIADA	\N	129	2026-07-17 17:50:00+00	3
28	8	RECHAZADA_POR_EMPRESA	La empresa no tiene vacantes este semestre.	\N	2026-07-27 13:57:00+00	3
29	9	SOLICITADA	\N	\N	2026-08-17 12:58:00+00	3
30	9	CARTA_ENVIADA	\N	137	2026-08-20 12:02:00+00	3
31	9	ACEPTADA_POR_EMPRESA	Inicia el lunes siguiente.	\N	2026-08-31 14:17:00+00	3
32	9	CON_VISTO_BUENO	Entrevista realizada con la Dirección.	\N	2026-09-02 19:55:00+00	1
33	10	SOLICITADA	\N	\N	2026-09-16 14:03:00+00	3
34	10	CARTA_ENVIADA	\N	142	2026-09-21 19:08:00+00	3
35	10	ACEPTADA_POR_EMPRESA	Inicia el lunes siguiente.	\N	2026-09-28 16:52:00+00	3
36	10	CON_VISTO_BUENO	Entrevista realizada con la Dirección.	\N	2026-10-02 16:43:00+00	1
37	11	SOLICITADA	\N	\N	2026-10-19 18:02:00+00	3
38	11	CARTA_ENVIADA	\N	150	2026-10-22 20:20:00+00	3
39	11	ACEPTADA_POR_EMPRESA	Inicia el lunes siguiente.	\N	2026-11-02 15:35:00+00	3
40	11	CON_VISTO_BUENO	Entrevista realizada con la Dirección.	\N	2026-11-04 17:30:00+00	1
41	12	SOLICITADA	\N	\N	2026-11-18 15:15:00+00	3
42	12	CARTA_ENVIADA	\N	164	2026-11-23 17:48:00+00	3
43	12	RECHAZADA_POR_EMPRESA	La empresa no tiene vacantes este semestre.	\N	2026-11-30 20:31:00+00	3
44	13	SOLICITADA	\N	\N	2026-12-04 13:56:00+00	3
45	14	SOLICITADA	\N	\N	2026-12-07 13:14:00+00	3
\.


--
-- Data for Name: planificacion_documento; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.planificacion_documento (id, nombre_original, tamano_bytes, sha256, clave_almacenamiento, registrado_en, registrado_por_id) FROM stdin;
1	comunicado-recepcion-1-2026.pdf	58664	105ae1d42455eb8ccaa493489d321dac830d85a3a5f934a052e31e11ef6a91bb	ae/aee7f5c8-545f-48d9-bcd8-f695c7eaf004	2026-02-02 12:06:00+00	2
2	asistencia-7.pdf	71078	cdcd50e873fc02eb102201c54a45d1229665b3e1cded3bd68cfc289b227e5001	87/8706c47a-e646-40a4-bd26-e503309a31c5	2026-02-09 14:12:00+00	3
3	asistencia-2.pdf	69942	2bd727ea5e6eb457fc48da3e5aa56151f7a70199cc4e8991513ae32c0026445d	b9/b99b4991-ed37-40ba-8e1c-34042e2a7222	2026-02-09 15:02:00+00	3
4	asistencia-4.pdf	66417	96645d97c086d0f3f7eb290c56a37b0ce920e18bd1a7e98aab08b462ac2d908b	7f/7f12478e-b5eb-495f-a45b-e3891170447d	2026-02-09 15:26:00+00	3
5	certificado-4-1.pdf	49490	6159d47cc722705c7cd686f328a3d872dd19c1347c33a4feb184276ea7273af7	2a/2abb0ba2-0529-4af3-ae82-728eb96a337e	2026-02-09 15:28:00+00	3
6	certificado-4-2.pdf	49093	06ede0517b0f548dd12ac47f9e4591d60dc505c1b57a8d81d500ceec768fb2ee	a9/a97e2440-2f82-41fe-8487-8118d608e104	2026-02-09 15:29:00+00	3
7	asistencia-3.pdf	71417	2b3c2a020c72f32c9b3f7c43484be6b58f9439718c6ef79729e3b10e2e5510f8	52/52de8652-40bf-4d39-aefa-ca1a80e1177a	2026-02-09 19:26:00+00	3
8	asistencia-5.pdf	71212	4daf245f512ca8eacbb601dcb7723f2194c088e38de718a12581f48b981d6db9	58/5800e0ec-235d-4df7-b3aa-065f0f176b61	2026-02-09 20:47:00+00	3
9	certificado-5-1.pdf	48814	96216857ad85f8dde52a446e5d2f86015c5d9221015bab0a6db89e7577e7ca71	e8/e8d02c67-c143-4619-ac46-2a1c90f3b2b1	2026-02-09 20:48:00+00	3
10	certificado-5-2.pdf	49012	4d706a3238b3f58e116f70351951c1c02354b09da6078d0530c463accf3da160	f5/f51c0d4f-936a-46f8-8d50-feb2d8e657f4	2026-02-09 20:52:00+00	3
11	asistencia-1.pdf	68658	14c523517213aa5d4a362258ecf27f72b2920799f9560e6fa78ed8e3f58b6e4e	c7/c7993197-bfed-4fda-8dd6-1380baf089c9	2026-02-09 21:17:00+00	3
12	asistencia-6.pdf	69340	a387cf43f3531a5322a5bc1e89afab62dee3c0812168be55ba209ae04cc56728	c7/c7226f0a-8ccd-4f95-b660-4c12ed1818a7	2026-02-09 22:00:00+00	3
13	certificado-6-1.pdf	49058	2dd9d7014e589b6d1ce3b4caf994bd5b90cb09d549c1b16975d061fa53013202	a5/a5ac7da3-c664-44da-abc6-b4ccc06fd882	2026-02-09 22:02:00+00	3
14	certificado-6-2.pdf	48729	85804509c55fa6fe3c6057ccb6e7e6f9944806329686d104e0a81f3ed8783ac1	cc/cc7f4cd7-efe8-4795-b704-a1beb164d944	2026-02-09 22:03:00+00	3
15	poa-2022-firmado.pdf	276486	aead6618c92111372643b4154b0a9e08548be630b036cd4c98bc57145e75d8b5	e7/e78a0c98-5aad-4918-8234-67f1459a418a	2026-02-10 18:42:00+00	1
16	poa-2022-digital.pdf	53181	0b4d92f20f9b602326d794c2d3a89a8d141556ae7cebcece49b2bc7329f3c9c5	c5/c5e96af4-726f-40ca-b831-57030fdd615f	2026-02-10 18:42:00+00	1
17	poa-2023-firmado.pdf	289652	9e2224215ccd54c7cbd0194da911d8fc268a052d7df00a7810d66e11b00c86bb	bd/bdf8d492-78f3-4b6e-b5c4-be53b25fad65	2026-02-11 18:57:00+00	1
18	poa-2024-digital.pdf	53868	6fa8ae89356cc309898e370b2c899e42d4c7a2a91f18b86c320889eb6d75b9eb	8f/8f666e3b-bd1f-49cd-90cc-80350e63e1cb	2026-02-12 18:49:00+00	1
19	poa-2025-firmado.pdf	287261	b1c6916fea6f50a719d2bb1c9be26d6fda2b1da3f2b031304dde237610e22d75	23/23762e70-e473-4cae-a203-fd7486da8506	2026-02-13 13:49:00+00	1
20	poa-2025-digital.pdf	55073	263b2c22b9e97ef98ad6057d08cca05e7e6d5232cf2d71b34fadaf6107cd6367	3a/3abbcfed-590f-4674-9ab1-def066d0c43b	2026-02-13 13:49:00+00	1
21	poa-2026-firmado.pdf	300281	0e536987c81678c4435d8b4f65ce86af11d5d1b0bc562723f4f1226a35d6857a	01/0151dadf-3a78-41ae-9dde-cbb3081a20fe	2026-02-14 14:19:00+00	1
22	poa-2026-digital.pdf	55800	c3ae0ef8368e4db51e7c573b38b5c964fb21a6a70169b8a48405eb46770ddddc	7a/7a12c23b-ea19-4d72-8dfe-63bf7152864c	2026-02-14 14:19:00+00	1
23	acta-218065211.pdf	66198	a17ec1446a228b87666f0afdbddcceb71befc563075e77cdc44aa251d2f0adce	01/019e0326-3595-43ba-a44a-cc508b8f0d57	2026-02-16 12:26:00+00	3
24	acta-220083122.pdf	64286	8a5153f20b3b28f977f39b610258cf40f828ff46f14400f41a1fdf75e3e8ec8c	05/0597cd36-c9e4-4aed-b916-ed8b6f50c806	2026-02-16 12:46:00+00	3
25	acta-217093590.pdf	64739	683f9eeccef2d253a18f8010fdffa3b152f0687b948da7babc145f7534b53a48	77/7752ec1d-95aa-47ee-a0a2-724617343eb6	2026-02-16 12:55:00+00	3
26	acta-219092134.pdf	65949	77743b58120b6a5c75369337234bf23ad2e0885c1f42033f39edf164b44cd2ae	13/13085ee7-ef88-4244-8fb9-6353061d3cb9	2026-02-16 13:40:00+00	3
27	acta-218033940.pdf	65837	a0768a19aa3eefbf00add6f077207388e373530917b42cfc81ca2390e6d2b45e	d5/d5755c36-fcc7-40cf-b103-626221a6c47e	2026-02-16 14:23:00+00	3
28	acta-220067601.pdf	64562	e3cf8a6fcea24d83ad4c2e0a02b7c1b9aa046b77f028f99671d80236b4376b75	71/7119344b-cc2e-4aad-899a-4eb537fa095a	2026-02-16 14:27:00+00	3
29	acta-220045720.pdf	64783	278456b0fb08a44099443ebd9f2dd4fb9afd16734d50f911242f39ed258f8883	6e/6ed3ca5c-3759-41ad-b961-c2adebaebc1b	2026-02-16 14:31:00+00	3
30	acta-218080486.pdf	66456	9a96e0fdb9b50b509960873c9c89cc34731c72422ba18deffa28b1af79d9c699	05/05dccb8a-cea9-4aec-84ae-5dfd0a0556e0	2026-02-16 15:04:00+00	3
31	acta-219043781.pdf	66188	29b93ff480584c154712cc5947817999d429c62b8fefbf9ef7a9b5862211948b	23/23037f7d-44ff-437f-9073-12b6f0c26c8e	2026-02-16 15:11:00+00	3
32	acta-220024468.pdf	64567	16ff894fd6362313f95b6227d197ac6256abe99e11e42cc5d282787931251b73	bc/bcbd1207-d60b-41f3-8c46-ea373575ef6b	2026-02-16 15:33:00+00	3
33	acta-217024353.pdf	64934	632c8ed5a05c1f7277b35a079dd3f20d49550027046077fe67ec33c753c9daa9	ff/fff74976-f5c8-4564-a3f2-dc6ba8208041	2026-02-16 15:57:00+00	3
34	acta-219081812.pdf	65194	eae81039118dbd549d97b20232f5d3688ec02432fe9d2decdca919466767f350	d5/d5053465-1dff-4e78-9566-340e2a3382e1	2026-02-16 16:05:00+00	3
35	acta-219085528.pdf	64741	46da7904160047542029191fa9b03b9c2c3127f3fdcbd58d18f6db66e69614f0	b2/b2c66c37-c6b1-4c96-951c-95f631b76625	2026-02-16 17:39:00+00	3
36	acta-217041463.pdf	66481	79be256a8c708e2faf51aab00f49980f6143fe59c300f1efe13acce8feb5b995	12/12b69b6c-5738-4db7-9a21-c57586830917	2026-02-16 18:59:00+00	3
37	acta-218072231.pdf	65597	5b6e5cea5dbbdb9c7520fae5be0933fa9087d6babb77fb895767c388b273978f	4c/4c1a51f0-1d4a-42f7-9c28-eae39465ca7d	2026-02-16 19:50:00+00	3
38	acta-213074643.pdf	65174	f26eeafee5e2f34d4c8e5d354c2e0f8dd8e70767b40c8d55bd1197730cb9e578	53/53871672-0929-43e4-af96-8ed4b6add813	2026-02-17 12:56:00+00	3
39	acta-213032432.pdf	65127	51c39dafc715c43a053d35e3cbb8e3124e5a1070f6d640b09ca0b92edcfb99c4	ae/ae0d832f-3ebd-4471-87f8-c872854a1f4f	2026-02-17 13:01:00+00	3
40	acta-216068380.pdf	65321	b0abf71d87f4b9ccefea7f932a5aa7cfd1bfec26a44affc8511f577692427dac	d1/d14df896-4d48-477d-a6d6-de76bad0e89d	2026-02-17 13:16:00+00	3
41	acta-214064521.pdf	64832	1a2fbe4c9191764886659b521a834fb81d22b07ef2a69af450a058db7e7a0b7e	ac/ac6019c6-a814-4e36-adc0-a969dba52d4b	2026-02-17 15:35:00+00	3
42	acta-214056284.pdf	65560	929cb63acd338aa7d8a340959d39f24e994e7544cf3b69134fc988b8f53f7ab6	6e/6e9ef993-b403-46ae-89cb-a52c59126e91	2026-02-17 15:55:00+00	3
43	acta-216026318.pdf	65626	05964ce73914f2e4cf2830dcbae73312696d23123644b46496da1a164b4ffa6d	c2/c2741af7-cf69-443f-915a-d7c0a95afad2	2026-02-17 17:17:00+00	3
44	acta-216084643.pdf	66619	a41e509d54f0a5a911d3f51d92be17a02a5455f44aafaef5b83538a0890734b8	23/235835d4-b80a-4301-ae5a-21daa0ac3bdd	2026-02-17 19:57:00+00	3
45	aprobacion-oferta-1-2026.pdf	68021	548941671c3649c562ba8a620c4f80e5f9f0e887a2ecb1609d30f616c03c3138	65/65ccd62e-b261-4ade-a3c2-9797e8fe16c6	2026-02-18 12:49:00+00	2
46	cronograma-inscripcion-1-2026.pdf	58993	e931e9928cd33fc90dc93e09b9c56ab4c709d6b9a550cef3cf026b2ea1c40b29	7a/7a1eed72-c1ff-49cf-bc6b-a5c173f2e214	2026-02-18 12:51:00+00	2
47	acta-215078264.pdf	63785	ba35ac5b3c8a761a08703650c895182bbc73afa838b1375d9e1c023c30d05d21	f0/f0f207fe-f6cf-4d65-b90b-3fd7a06ba0ed	2026-02-18 15:04:00+00	3
48	acta-216014683.pdf	65663	115bbbb39ba15db9daf9b0051938949e03025f80999e79d5fe88018c3f01359f	0c/0c4e1ea8-853c-4b63-a3f4-e4c098e114ad	2026-02-18 16:37:00+00	3
49	acta-217074759.pdf	64920	ff3611966e4a9a1099a28d54160378705e6281e5538e72d4e1ced449804a46fd	b8/b8b86312-c0bf-4f5f-8a96-24d2660d823c	2026-02-18 16:48:00+00	3
50	acta-216045523.pdf	64928	7eb42a28d8e423aea048893985f4e001efadcff961d63dd83625b8f10ac17a96	a4/a4678a9a-d3c8-4b58-a323-e2b4dd951310	2026-02-18 18:33:00+00	3
51	acta-217091715.pdf	65512	29c7a1762a5871a703b4d9df1e2f80f2d41c2b5e07cee26da5ddccdf11d5d845	28/28540781-4e68-41dd-82ca-ab12445c2f34	2026-02-18 18:37:00+00	3
52	acta-215038827.pdf	65026	348ad05993fd0d81de51bfe2e11c37459d868e3b8fcfc6e3d98a84b310a6aa37	f7/f73cc90f-5f77-4f52-bdb3-4a85ad5d01ad	2026-02-18 19:32:00+00	3
53	acta-215096071.pdf	65172	52103f1b36ded1972f662fedb22d28dbb44a7b217a60340aa4bf055d5fb78d91	18/18f87ac7-7caa-47f9-b47d-af9fd64b1394	2026-02-18 19:45:00+00	3
54	acta-216077327.pdf	65201	41e1ea2ac2ab44c509662198130d372c3a67ef4b6267d461de6f53ed05ec2f74	a9/a9792c70-d30c-478f-b159-048944049bd5	2026-02-18 20:41:00+00	3
55	acta-214094796.pdf	64724	4c89c8bd76c7685b257753828a6c6b75e5d8239f629e23ce9f5bc9955c356e55	7d/7dadda20-b3d9-46a5-a32d-251b3ee6a9b2	2026-02-18 21:00:00+00	3
56	comunicado-recepcion-1-2026.pdf	59765	98e7091431c603e9c4e65c427462b539a7da0dda926480cf60118aae6f3350c1	be/bedb8348-eeea-4a04-b383-092eec1a797b	2026-02-19 12:05:00+00	2
57	acta-215013693.pdf	65360	c2a9809be4088c266d29ff2539dc323710b6c57bf7aa84352b4abab11e77a67e	30/30f9a4bc-6fe8-46d8-b604-48944a367473	2026-02-19 12:09:00+00	3
58	acta-218064464.pdf	65817	aee68ca39ef9a50c51404fba445c27865c6a57cad7e983be309be83119ba69ed	01/01ee7cca-163f-4056-b831-fee871a0ae35	2026-02-19 12:29:00+00	3
59	acta-215085889.pdf	65168	0ad61ccd99595303a166a32efffdeb1ced1863c5636ea82db78531813d2f5674	11/11f3f6a1-1655-4c23-a75f-bfc5e6aa92b0	2026-02-19 13:21:00+00	3
60	acta-215047764.pdf	64273	42fe15c9a722090fc000817c2472cf7ff48beac04bfda5baaf654eb20cc9516f	be/be8e53f3-3d22-4433-a7c1-3161b6676c67	2026-02-19 14:18:00+00	3
61	acta-217034051.pdf	65380	dd307742286d04ff1881f28e44c89522f25e1178cec614b53bb2449f5f2f10c7	2c/2c2ad80c-c22d-4363-a7d6-dd2ad4a3a2be	2026-02-19 14:23:00+00	3
62	acta-215050231.pdf	64783	e10958a68de4839c4eeff0a7850a68930dabacd613b73bfe3328dadf18c20719	73/7364a98f-2012-4b60-88f4-4e4d89795e13	2026-02-19 14:41:00+00	3
63	acta-217088075.pdf	65815	0bdba6a7b62de62066387aedec60f4cd90654ce3772d6058b6ef0553b0d25097	e6/e60e9695-16d0-436b-9659-e2a9803f55d7	2026-02-19 15:10:00+00	3
64	acta-216039365.pdf	65154	b7b56c65f639031e533cda16efd4c25c1794c4d33111821550ce3865ce668c21	95/952743bd-7682-41ea-8a92-0657114913cf	2026-02-19 16:38:00+00	3
65	acta-215061069.pdf	65659	b7f04f3eaa45fc6da3737c1b05e64d896d094eb9736471cdd4dff8465a7a709d	17/176ed246-fd53-463e-95f1-908463746cac	2026-02-19 16:44:00+00	3
66	acta-215038179.pdf	66310	f63a9f7204b0721e21b2d2da4a881970e6f8e3f14f68661eae88dab4c63034e5	f7/f7b71d9c-14f2-4e0a-92f7-c7ebc4283435	2026-02-19 18:18:00+00	3
67	acta-217094820.pdf	66040	f8feb45b8f1c2d52a28f73718cc18a83716ddcb310dc67871bdc38a52e3712dc	dc/dc9a07f4-4175-4759-98f2-876bd56fa420	2026-02-19 18:28:00+00	3
68	acta-216031731.pdf	65518	05056922deba6b9573b276a740591ecb65e6fef406bb4b2438ea8dd91ddf3aed	4c/4c4dcabb-1ebe-4a9b-a1da-1e6bd7226f5d	2026-02-19 18:57:00+00	3
69	acta-218029024.pdf	66502	a0d42cd560df68531e913c45e1a14a729c570f6cede227d0e569861821d5f504	f9/f94324a9-1750-42f9-a7ef-4d298ba00644	2026-02-20 12:14:00+00	3
70	acta-218022151.pdf	64283	32ed43d42778d7ffe32c3e87773774f47e53365a0028129b5c184eb8ca1e2d34	ed/ed7e6362-8b29-41de-af28-a60e4719fdce	2026-02-20 13:39:00+00	3
71	acta-219031754.pdf	65887	33bb16a488e764cad4ec51512a480ad47365d88de6a4ab7818671bd443b24ce8	2a/2a060dfc-1c98-43c3-b6b7-241a0a23d3b8	2026-02-20 14:54:00+00	3
72	acta-217072315.pdf	65482	ad3b5b203e0d126ad6f455367bad8b1531e5a17e0a2d6270a9475e0557309d02	90/90968621-b378-4ccf-8b05-3401dccb569c	2026-02-20 15:02:00+00	3
73	acta-216035469.pdf	65344	ea007473aa8788d1188f17ae12bfc92de574e187ba023d90f215cbd9f5b7939f	64/64f58a09-3f44-443e-b6e1-37f8dc2b74ab	2026-02-20 16:31:00+00	3
74	acta-217055461.pdf	65801	09d3d3663024cb720d1c94cdf700fac3ecf55fabba1a64bd0b92953108f72069	90/90fc0492-f5e3-4584-807d-9084679bb7dc	2026-02-20 16:46:00+00	3
75	acta-216022494.pdf	64455	826c9ddcef85984f8c9c41e3bea0369e9959d93a3bcb4c244f7d51cf1173b31f	57/578ee61f-8386-48c2-9717-542253fefc5a	2026-02-20 17:29:00+00	3
76	acta-217076888.pdf	65689	c95fb2cfbfc2246b601c5f391cd43df799b82a14b741b05a97c951f6d010636d	f9/f9bc34cd-fe56-4acf-8ef2-5020a9448e88	2026-02-20 17:33:00+00	3
77	acta-217067548.pdf	66375	a4e4e63dd03731b94e45856d1690840b5fad0022ae773f63a2b1ab5aacded9d2	39/39283501-bb31-421d-989d-4caff1eb655b	2026-02-20 19:32:00+00	3
78	acta-218073474.pdf	64980	33a4300e991c13ccd9ab3633894c740dd3f4592b4160c8d109c867715d5e9dc7	f6/f657a909-6d21-4437-824c-ff5d4cf9e704	2026-02-20 20:03:00+00	3
79	acta-218086345.pdf	64516	2c77768b2056ebe1f9bde0289b34dc297c10302352fc71e24edab94a33bcb445	87/872be5d8-ff05-49d2-8e18-386d3adfe6b8	2026-02-20 20:09:00+00	3
80	asistencia-8.pdf	70327	7f7087d29e1430499ebddfe20c65ae1bc6a050abe72a58f61907123a89b83c03	2f/2f604dc1-8062-418d-a6a3-d0b4408521f6	2026-03-02 21:43:00+00	3
81	resolucion-designacion-1.pdf	65402	d32ecec360034ccdb288ec58a60480abc7eaed35b5b03dc700cbf18b810f33d9	e1/e1419a90-86ce-4dd2-b3c3-b622a8143cc9	2026-03-09 20:47:00+00	2
82	solicitud-220050218.pdf	64356	edebc79667264c856c5302e913067ed5faac2d8b718dc34a4be0fb8630cd06e2	43/43e4d608-5bd2-4a34-886e-d49bf149ea98	2026-03-10 14:31:00+00	3
83	presentacion-220050218.pdf	67731	bddc08d4f762b2f58cc1c83a02a09cb5634c862eb5387f20cd104fda6699ff25	89/89af1aaa-93bd-47a7-b982-0b366ef2a849	2026-03-13 15:08:00+00	3
84	acta-218050910.pdf	64814	fb251aa47a649594d73f54ce2b81f1a3ade3b2e122e8bd6a03d35a90aa976578	7f/7ff49298-62de-405b-984b-5e9afe356820	2026-03-18 17:22:00+00	3
85	resolucion-designacion-2.pdf	66111	55d572905ead4f223702f206260c9e6a7e91c6815399c325b2db1c8c7915e9c5	4f/4f6bed3d-43a5-4796-ae74-0f719d2febca	2026-03-18 17:32:00+00	2
86	acta-220019984.pdf	65605	be6dda41511d1ff8680c0e1c779d2aaf454912474e5f3efab12c53126b1ab737	6f/6f4481ac-ace6-424f-bac6-62d2fe846664	2026-03-19 12:57:00+00	3
87	solicitud-221078334.pdf	65593	213ca3815d0f784bf5e1d305183811b6bc90810af621b9e311fce85ea1206ab7	ef/ef7cb921-8163-405f-905c-67d63d30b4d6	2026-03-19 16:09:00+00	3
88	asistencia-9.pdf	67177	44578dd4fd1cd94c2636304d92e282e230a2fe1c6b5602dea04b9074dc61fa65	04/04801b0c-3445-46a7-b644-4828ec6d8b73	2026-03-23 12:36:00+00	3
89	presentacion-221078334.pdf	67941	d9b598f3bb1bc532c5be8836fe231b2bc845512e586e31657570db2a3282f5f6	46/46304b23-91c0-4183-91c4-83b01ea9c2c2	2026-03-23 17:07:00+00	3
90	asistencia-10.pdf	70920	2ad410a54bf178bff2303a5615193a552993101de55b06cffb7be9949e4a6082	b2/b211d786-b54d-43fe-ac7c-fc1c89d2351c	2026-03-30 20:39:00+00	3
91	acta-219035960.pdf	64546	51bdefce9142298d9a3a313b0a22debf519ac2d233f31c6dccb709f1dc1a2c63	18/18401cae-9854-4005-bc38-b157812b9294	2026-04-06 12:21:00+00	3
92	solicitud-222040537.pdf	65932	c15b65866a3042fdfda6050f022d0056fac26a465410ff4c2b5dd2c359ed4d28	d3/d3289790-80a9-413c-9480-7ff5a52c91c7	2026-04-13 19:58:00+00	3
93	presentacion-222040537.pdf	67957	cef63113eb99d7982472607988da55ff50380499f9a43cfdf7e8a48037bd43c2	5d/5d160bfc-a672-40f4-8c5d-e90129ec0b62	2026-04-16 19:13:00+00	3
94	asistencia-11.pdf	67891	d618cee577fcca86234ca119d032e014e868c103a3cae4fc6a4c253a5e317a57	89/89d41052-1ccf-4a52-8264-423c22a6f0e1	2026-04-20 18:28:00+00	3
95	certificado-11-1.pdf	49438	2a2c9a57bb00827b04a2864ccd4a74293910f9d2cc32b16090fcba12553df7e1	be/be2a842b-bab1-4d35-8df5-8c051eed7e9c	2026-04-20 18:32:00+00	3
96	certificado-11-2.pdf	50656	a8625a64cfce0d96971ba45e33becd2a2b3a9aae278ce907f72d7e531b9bd091	53/53c981c7-4fa5-4da5-a7b9-4bc9714e05c1	2026-04-20 18:35:00+00	3
97	solicitud-219052287.pdf	65449	ee1fcc488b5f0bbdfb909f755774defbc703be3090ff6e5b663e14217b3d646f	a7/a7ab5159-56d8-4cf9-9e99-f5378ac3c970	2026-04-20 19:48:00+00	3
98	acta-219066277.pdf	65651	9d223dcf7366155ec83025eb58ca286f1d6bc3bee599235b63f2ebeab75fcf2e	ba/ba2ea568-ed5b-49d3-8661-c30c48973991	2026-04-22 20:22:00+00	3
99	presentacion-219052287.pdf	67908	7d2d1043db932d3520c8b48f8b09371fc4c7032c79f3763e1e169df10006dbc3	c4/c4f569aa-8e43-44f9-9e1e-be26537f0300	2026-04-23 15:20:00+00	3
100	acta-220021588.pdf	65455	bf11772de507987121ecb0e1332d1a4c3a479c8dc76872b322821c76259a7737	1c/1c1f424a-7b97-47f8-8d45-13732ea28f25	2026-05-06 15:12:00+00	3
101	asistencia-12.pdf	68974	1e7fd8e2d3e13834e1e683806b79f1d9473b0eafe5add360c1ea3c49776a7b86	b0/b0f32535-1555-4f78-90f0-813c697fa978	2026-05-11 21:23:00+00	3
102	solicitud-221019925.pdf	65365	a5f56accdf97b1872e6419218e6a1e3dd3ee0f3e440016aef9c02c9d21ed8606	53/53b2fa41-6523-453a-900b-a349f1cac661	2026-05-12 20:20:00+00	3
103	presentacion-221019925.pdf	68611	3066094d720f43890409510e5ae21bb0b0a4de9156908eaa92c46795782eda93	fb/fb53cec4-5dfe-4036-bd55-ad983b58ffb3	2026-05-15 13:28:00+00	3
104	aprobacion-mesas-1-2026.pdf	67877	8d8713368f2997e86a277a6b74349d479f9f33222371fbc284becf84211e8b0d	86/86f1e9aa-da38-4341-bad6-1009822c2cd1	2026-05-20 12:46:00+00	2
105	solicitud-220026497.pdf	65059	38d196323d4885499a9aceede7326646dfea9b4a561af1df12541f40e659bb6f	62/62c26b05-1472-4441-874e-46000bba5d09	2026-05-21 15:15:00+00	3
106	asistencia-13.pdf	69934	b83c052835b6279fa83303682000eb8e120df55767aeb7bf6440de9da1f03f09	34/3487e00a-e5ad-4072-b010-82d6c7e3fb8c	2026-05-25 13:02:00+00	3
107	certificado-13-1.pdf	50045	2ee0c7edf6489ebaadff4cc2f4531c32a4e51aaa7762593f1b8f4cd40534e26b	6b/6b84bcd0-1f78-4bfd-9802-5c0b3d202660	2026-05-25 13:03:00+00	3
108	certificado-13-2.pdf	50141	6d5284b6580c2f17e5f026547a95f9c5c21d3d58cc462a5b2b62ce0fc719b572	ef/ef7a1924-33fa-496d-9019-96f151371a62	2026-05-25 13:05:00+00	3
109	presentacion-220026497.pdf	67717	e3bfff987979213ee1669ed9f3784ab89a1df7888f9e9830d24eaa721d40a879	bb/bb26116d-ad2d-4544-94d7-1b275cdb25dd	2026-05-25 18:56:00+00	3
110	carta-mesa-220050732.pdf	67284	9ad714e492a06873a604f670f1c9a69b8fd3bf7eb70a4affe256edfe1ad1d719	d9/d92c7b29-4ed8-43a4-b4dc-2d67714cb292	2026-06-08 14:40:00+00	3
111	carta-mesa-219089578.pdf	67079	fa6105fd023461cd8dfa929fca0ed0c4ccb50880aa7c10e00607d925d6b8bec0	73/739d44a0-b317-4528-ac45-edd9c3afe5f5	2026-06-09 17:26:00+00	3
112	carta-mesa-218018106.pdf	65627	4272f52961c1f6499c2a650885fc934d7a212eb94261d06d56d8767c5fd91419	84/840b742e-f1a1-4bdb-8611-a650e50c243e	2026-06-10 15:58:00+00	3
113	carta-mesa-219082285.pdf	67152	5569b4a1ead47341bfb8d8622f0348e591ac47f45550c5ae92ed2e101792e947	1c/1c439125-04de-4d0c-a2a3-cd0de89bf592	2026-06-11 16:44:00+00	3
114	carta-mesa-221033475.pdf	67955	68f402c18b025d46828923e1f4604701441ee5c0c9fc502c80cb6069a25c9b17	36/36b46fb0-8597-49ab-871d-4cd830cd2ec7	2026-06-12 15:18:00+00	3
115	carta-mesa-220037117.pdf	66194	639da0287f2cf0561763767afc2c604af5c68aecaf10ee572aef525540af5ba9	52/528d96e0-e6b0-4418-a632-05d50473b25e	2026-06-15 17:22:00+00	3
116	solicitud-221097313.pdf	65601	17ffbc882ba17bca4829bf71552b065677eb47b0377ccb8dc12ea081ad8e3134	c8/c8bc8811-e977-44a2-8b61-5a79b9ff61e5	2026-06-15 18:15:00+00	3
117	comunicado-recepcion-2-2026.pdf	58640	ed7fceb9dc5a3c550006879cd2fc2016203d604934d2bd54eb465f3595e78725	7b/7b1b1d9c-06f8-44f3-84a2-005e1bad3f47	2026-06-18 12:05:00+00	2
118	presentacion-221097313.pdf	68020	7fe2d63cc87739b14f3c2fbf831c3e6767498c86487ac56a58e95d4b846b3478	4e/4e9c9687-32f2-4f50-9ce3-d79e2aa8ebd2	2026-06-18 17:39:00+00	3
119	asistencia-14.pdf	71790	c84fc9fa8d7535968b2982df3223c31b749d43d4ece17debe75179c0eb2278bc	ba/bae25da9-f168-4ba5-8e0c-69a3d1d88af4	2026-06-22 19:47:00+00	3
120	comunicado-recepcion-2-2026.pdf	58346	49b58b8eff5eefc411724697ebe8f39042661a11561666a83773b64328536e93	74/74aed284-5ce4-4728-ae57-49c884bfe6a5	2026-07-02 12:05:00+00	2
121	acta-221049571.pdf	66032	02b37f3e03590b6067e14ae5f63787af4c3a44743692642bad16c54a2991666d	6f/6f2f43fa-5040-4cb9-ac36-87bfe9ed084d	2026-07-06 15:01:00+00	3
122	asistencia-15.pdf	70085	9e7f45729c7de799ffc58eb82f0cdeae6b32c6a866e3680d9946892116855718	bb/bbb3090b-cc8a-4bb6-8bb3-5c3689e19ffc	2026-07-06 21:15:00+00	3
123	acta-219038814.pdf	64636	cc5edd9039af116ce95160b48e69ae1597ffe89435b2ef1f28e032f8d6f99034	f2/f2ef05cc-7193-483e-b40a-cfbaec5177d5	2026-07-08 20:23:00+00	3
124	comunicado-recepcion-2-2026.pdf	58709	3d1da00d53e3b9fc3a04609d5ec1532740a10e88d6a439b2d623bcb7cb889d37	90/90f8a632-fd1d-4266-9d4d-abcd8210adf4	2026-07-09 12:05:00+00	2
125	comunicado-recepcion-2-2026.pdf	58709	3d1da00d53e3b9fc3a04609d5ec1532740a10e88d6a439b2d623bcb7cb889d37	df/dfbdabc7-f65f-4b44-8a58-058f4f002367	2026-07-09 12:09:00+00	2
126	ampliacion-plazo.pdf	56192	676fafa572d8857d57df8031cd761240f65017d6dcc58f54b957a173270a74b8	ed/ed08bbce-1901-4c82-812c-bbb532b0d1eb	2026-07-09 12:44:00+00	2
127	solicitud-221060617.pdf	65536	0a31ce1c35f9cc0c392a4bdf0150153e9701b8b7f4b5c767dc3b7594e80d19b2	22/22d3cd8d-87f5-4299-86d3-13522c2723ad	2026-07-14 15:38:00+00	3
128	acta-221047951.pdf	66330	bd72575a3b5a61e68968e18b2c2b021ebc106b199bf38ed49e26ace97a77af39	ac/ac0097f8-707a-4cca-a635-104f47cc4194	2026-07-15 15:12:00+00	3
129	presentacion-221060617.pdf	68896	f84a73525a7a44e8934dab6bcbcf5301d3c8bd66e252782ca8778d3fb797d808	35/356e5831-d84d-4af2-87b9-23ea196604c8	2026-07-17 17:50:00+00	3
130	aprobacion-capacidad-calculo-i.pdf	69045	f197e6661f6ed3d8fc403719947438eb88d91ece6109e01850789114c5ef0292	37/372c2355-e28b-48d7-8012-5d4502152e47	2026-07-23 19:03:00+00	2
131	aprobacion-oferta-2-2026.pdf	66893	1b859703086859bc04248d26e4a4c8d9f491a2a43e57657275bdbdceeac5af90	07/07727705-a031-4e2d-8486-6f9f8ee303cc	2026-07-23 19:05:00+00	2
132	comunicado-recepcion-2-2026.pdf	59225	96e6aab44563cf6ce9e8790a5fd7bd403beef4aebfdff03fd8c1887153e7809f	fc/fcb9f5a4-a239-4b1a-8dcc-506dcbee7917	2026-07-30 12:07:00+00	2
133	resolucion-designacion-3.pdf	65111	68a3abe4a4afdad971a3bbba6fba209e7ff23c2dc9e6878be1e682a3695b9f9b	2d/2d6a940f-6c9c-45ae-b7f5-3f798c3d47fa	2026-08-03 16:54:00+00	2
134	solicitud-221045858.pdf	65233	4b13bd88fc509127a0113319e9d56b13c71b4e3ce3c25aae6b0d1bf4da17a82b	af/af8c5a7f-a288-4b52-a595-657c7052f494	2026-08-17 12:58:00+00	3
135	resolucion-designacion-4.pdf	65394	d39e8267057f84bfe3fc0152ffd0cd690b55aaccfffbc2032781f2b31c8e39e0	cf/cfba16b3-f197-4399-8f02-62ed8f573eea	2026-08-17 13:00:00+00	2
136	asistencia-16.pdf	66052	9a6b054962b9b43b232b9c65a75fb526b981bddf39359aa6b60cca6a480176ac	47/4715337b-edae-40f6-9a88-4270c85fffb5	2026-08-17 16:50:00+00	3
137	presentacion-221045858.pdf	67641	e276493d86907cf080d59d6be3fa9b2defc7bfa607e2ca4c5f672f958754a255	57/5770cd69-8b99-4fba-a299-ae8e69ddb905	2026-08-20 12:02:00+00	3
138	asistencia-17.pdf	67934	98710418a29f1ef7c969c24bf8cfe7617de2c95e7213b3884553a4d1239f0608	1e/1ebe288e-9dd0-4044-964b-59605fa4ff71	2026-08-31 19:10:00+00	3
139	acta-218027221.pdf	64893	0ebdb87cf90374897606f84c747957c8de6188b890be8fab90135c96d8b3c2f2	dd/dddd16df-6f43-4fdf-95ed-ddd8a7c0b5af	2026-09-03 16:41:00+00	3
140	solicitud-222069743.pdf	65948	cf62f0bfaa6fc0805d8c6a74d76f1bf52e6d8cb5898e82985ec0db314a56fb5c	4c/4c062b2c-6d50-4c68-a792-958923056612	2026-09-16 14:03:00+00	3
141	acta-218078665.pdf	65905	120d5a7fdd4ca762e8988f4b70a7c68cb334570360ff012606e91ed940b6631d	a4/a460cab4-5240-44ae-adce-0bdcb5062a0d	2026-09-21 14:55:00+00	3
142	presentacion-222069743.pdf	68048	8a656c45aa040c7f165acdd9c8550bf02224851d2b731f32b8d74c78b3552047	41/41c58323-b699-4eef-9bb2-03492098f5ec	2026-09-21 19:08:00+00	3
143	asistencia-18.pdf	70020	ea4cd21eac07d60eaba612c9164cf4e76de486457e5ab3ed8eaeef8a128df587	00/00676b14-b327-4bad-98ce-d17302343d0a	2026-09-28 13:17:00+00	3
144	certificado-18-1.pdf	48507	cfd3b6960b5577f9e254b30ce926c7b60fd3e10d57b446a0a465f134891b7e70	5e/5e445a3c-b179-4779-b366-7937283dafbf	2026-09-28 13:18:00+00	3
145	certificado-18-2.pdf	49174	2613b4c0df8ad14618d5f9140bae6b579b6f307fde94e370745249a04e5467fd	ef/eff52ba9-ebbb-4b2d-bb80-af80fe1fe009	2026-09-28 13:19:00+00	3
146	asistencia-19.pdf	66772	0a6defc216df02211e8e49e4a78c70cdd55ac18d552a61d79338c0dc586f5d57	b3/b3829f2a-eba3-491c-a5e3-c14301b86f4a	2026-10-12 19:42:00+00	3
147	certificado-19-1.pdf	50664	a069bd0405ebf6088059ebfaba582fd3c8c700687b37b00a63237132545590ef	56/56e4b043-7137-4e45-aed7-00a065160c2d	2026-10-12 19:46:00+00	3
148	certificado-19-2.pdf	49099	a5b1a16b802e27dfd4abdc2a96e95ec92b1e78f227292b3f6565f06328affbc9	20/2033c56b-3c91-4fea-907f-366495bb1987	2026-10-12 19:50:00+00	3
149	solicitud-218092957.pdf	65806	d07ea27dcc50ead522b96ba63bcba2a74f0d185dd211c87728b1ff4cea0bc47c	f6/f662e742-09c9-4c38-8332-9c3b1c841040	2026-10-19 18:02:00+00	3
150	presentacion-218092957.pdf	67846	4d9ba89d847ffc55b5e085310d6f4ce28a7a226e7375396de7489966041c10bb	24/2469cda1-6d39-4300-b609-6a1af0a46149	2026-10-22 20:20:00+00	3
151	acta-220017840.pdf	65462	2c9511f7e31c0deb461607e401808b3754bbc2bf0331496003f0ba68aaeceffb	fb/fb47d361-faf9-46fa-8fd0-52ef176ad72b	2026-10-28 18:19:00+00	3
152	asistencia-20.pdf	69350	c5b4212ded8c9441ad0f70e8d446fe0cd4d2a9124e388d935e0bc8b0603f0b8c	23/239e72ec-0f6c-4954-bdc5-899b8ec49438	2026-11-02 20:59:00+00	3
153	certificado-20-1.pdf	49258	b91d11bfd0bb5ce0e251f7010e33bc06916db9d82e607d0b2587db26adcba2af	39/39fff49e-4a7c-408d-b807-6ed9f7ae6fb3	2026-11-02 21:02:00+00	3
154	certificado-20-2.pdf	49162	a2bf8fd850fc1a152a2db40cb7b405e3f8af40cc752fcf1d59e4a74756abdae9	85/85099809-aa52-4139-a3e3-3e79ea97b740	2026-11-02 21:06:00+00	3
155	aprobacion-mesas-2-2026.pdf	68311	8cc228f661cf6a4e27b30716d66e98c2e464fc7926a347d17f6b7bc9d03b5bcb	79/7976852d-c91a-4b27-a697-41d05a00397b	2026-11-03 13:45:00+00	2
156	acta-220014014.pdf	63941	d8a80f20c7e9b3302a4cbd1e747c7d21c1ec8e4aafb998ae828069c714a93536	d0/d02698d2-ed45-4504-a772-bd7d8460bbf1	2026-11-04 19:44:00+00	3
157	comunicado-recepcion-1-2027.pdf	59680	16a9284c27ef72a12700b528c182a02577690dbef8655a3096e550d1de909e94	a3/a33742b4-7db0-4b03-8264-a16e336d4604	2026-11-05 12:05:00+00	2
158	acta-221037525.pdf	65924	25b57f0fc682fb07c0805d8660ed80fc76c424ac6bb9b727ff3551458516dac9	0d/0d265b3a-6d58-47fb-b3ca-4dee5900a94d	2026-11-12 13:58:00+00	3
159	asistencia-21.pdf	70460	fa858536cc19ada11dcf3ca6e27eb49e4a1a3d4b22f4c9cee084dbb933beab5b	4b/4b71ff7a-216e-4e32-9199-6a584dbdfaf6	2026-11-16 12:48:00+00	3
160	solicitud-221053344.pdf	66353	e77fcc76553c548aef2b8b720fbaa711681e723a3b3d58912ef2d33ac5e0a54b	bf/bfb3e6fc-60b3-48cf-a229-d21acec875c2	2026-11-18 15:15:00+00	3
161	carta-mesa-221080523.pdf	67635	a28fbb43dfeaf29584fb821ddf7d6bbbba5a4444d3654eb7ca216c222ff0210c	83/83422c7c-096f-4abf-9f06-fc2ccb8e002a	2026-11-23 14:12:00+00	3
162	carta-mesa-218019494.pdf	67171	43a298ef899d4a77fb3e82c039359dd5ff3eee04a510164b1beef7ca2d778221	23/2335022c-5eaf-48a0-adf2-efa3e7d18251	2026-11-23 14:46:00+00	3
163	acta-219098484.pdf	65291	e8b48f6b083233f61c9443fdd656aaf3b3e565e50b4db6afc1b47e7a5404927b	8e/8e1af082-ce2f-4525-9d7f-3389437f28f3	2026-11-23 16:43:00+00	3
164	presentacion-221053344.pdf	68767	18517897f7c28ea256cfef9b69241bbacfa354672e84461ce759679a644eff2b	0e/0e3c2e2b-23bf-4918-8ecc-071ac13fb453	2026-11-23 17:48:00+00	3
165	carta-mesa-220092223.pdf	67108	91a8a838c100c12b24981e2d2dfa1b2a984a92c4a045623ccf5d9c622fd45c87	c6/c6b7ec7f-5c36-4959-856a-edc9182075cc	2026-11-24 13:12:00+00	3
166	carta-mesa-221038415.pdf	66653	fc1887e8f66e3a621ee39656de4f61045052c2fa446c0324c9eee61f7591f896	e3/e345e78f-2a5a-4f69-901d-be1a217f3c6b	2026-11-24 15:17:00+00	3
167	carta-mesa-221045647.pdf	67376	cedea7656cebb9f65d1f6384f14a66e6b98647551828c1fe91e7644cd6e39cad	c5/c51091f9-2fa6-44fd-bb4c-765e55561463	2026-11-25 17:41:00+00	3
168	carta-mesa-220046312.pdf	66343	a0a9a0d0c3d3c9477695fb8a464da32247c6b8d2198d5382ca5254aca2a2a402	7b/7b245e2f-e286-4dae-82f9-6f120f5ef04b	2026-11-26 13:06:00+00	3
169	comunicado-recepcion-1-2027.pdf	59130	322363300e690f2aad2f7977c1c6a7716a9415ed99fbbd2d557d50952dae9108	a5/a5c27a2d-08d6-4030-9845-bf1c75ab394e	2026-11-27 12:05:00+00	2
170	comunicado-recepcion-1-2027.pdf	59130	322363300e690f2aad2f7977c1c6a7716a9415ed99fbbd2d557d50952dae9108	2e/2e1c642d-cb97-4802-bfaa-0b2529da587b	2026-11-27 12:09:00+00	2
171	carta-mesa-218098709.pdf	67518	1aaa0cbdb13688f50253f2adb197bd3e56c878b72deced35bf91b5a268f94840	05/059e89d2-d3b1-4799-b80e-009617c32f61	2026-11-27 19:02:00+00	3
172	asistencia-22.pdf	70941	8c32d05672c0c5496bbb3b8328f5525d74b9e445f22e3dd647877886b8cf9d9c	0b/0b1242de-b7c2-421e-b007-13d4a467ab1f	2026-11-30 13:09:00+00	3
173	carta-mesa-219075685.pdf	67969	836b3ea936a3a7a8425586d426ba0473ad94fc1c7f30cc1e3b21032258f15358	11/111fd4c5-badf-44f0-93ae-52da826f6f9b	2026-11-30 14:32:00+00	3
174	solicitud-220017997.pdf	64914	5d5fe8a7d44c1db77e3f5001fc05b248fc882aa015becc6218be32bc5b2d161b	cf/cfdd57fc-0cd8-44e9-8660-999158aca50d	2026-12-04 13:56:00+00	3
175	solicitud-219099058.pdf	66301	c9a3103b00e0b31cfe21ee2c7dbffc9bc7468307637e1f7e4ec53df5d59b9708	ef/ef06cd15-b4cb-4f91-b2c5-dc7c15872731	2026-12-07 13:14:00+00	3
176	asistencia-23.pdf	67962	1fceca2876bd8f237ebbc489381c0c1dff2a37971c3c9b57035231b2b57568b9	7c/7ca238ca-5ae1-4ce7-8230-5545cf5508d7	2026-12-07 14:51:00+00	3
177	comunicado-recepcion-1-2027.pdf	58960	61d5b43634b9e79cf51987858fa81fdd244412a787a1f5b6c95c96224e626f2b	52/529f6f4d-2bc8-4dfb-8fbe-0f96e0fb01b6	2026-12-10 12:05:00+00	2
\.


--
-- Data for Name: planificacion_estado; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.planificacion_estado (id, mesa_version_id, oferta_id, secuencia, estado, observacion, documento_id, registrado_en, registrado_por_id) FROM stdin;
1	\N	1	1	EN_ESPERA	\N	\N	2026-02-10 17:42:00+00	2
2	\N	1	2	OBSERVADO	Hay un docente con dos grupos en el mismo horario.	\N	2026-02-12 13:48:00+00	2
3	\N	2	1	EN_ESPERA	\N	\N	2026-02-13 16:56:00+00	2
4	\N	2	2	ACEPTADO	\N	45	2026-02-18 12:49:00+00	2
5	\N	2	3	EN_CURSO	\N	\N	2026-03-02 12:33:00+00	1
6	1	\N	1	EN_ESPERA	\N	\N	2026-05-12 14:04:00+00	2
7	1	\N	2	ACEPTADO	\N	104	2026-05-20 12:46:00+00	2
8	\N	2	4	CERRADO	\N	\N	2026-07-10 20:53:00+00	1
9	\N	3	1	EN_ESPERA	\N	\N	2026-07-21 13:24:00+00	2
10	\N	3	2	ACEPTADO	\N	131	2026-07-23 19:05:00+00	2
11	\N	3	3	EN_CURSO	\N	\N	2026-08-03 14:19:00+00	1
12	2	\N	1	EN_ESPERA	\N	\N	2026-10-14 18:18:00+00	2
13	2	\N	2	OBSERVADO	Un docente figura en dos mesas el mismo día y hora.	\N	2026-10-22 20:24:00+00	2
14	3	\N	1	EN_ESPERA	\N	\N	2026-10-28 18:29:00+00	2
15	3	\N	2	ACEPTADO	\N	155	2026-11-03 13:45:00+00	2
16	4	\N	1	EN_ESPERA	\N	\N	2026-11-19 18:47:00+00	2
17	\N	4	1	EN_ESPERA	\N	\N	2026-11-26 14:29:00+00	2
18	5	\N	1	EN_ESPERA	\N	\N	2026-12-03 20:24:00+00	2
\.


--
-- Data for Name: poa_actividad; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.poa_actividad (id, gestion_id, orden, descripcion, meta, presupuesto_asignado, codigo, indicador, responsable) FROM stdin;
1	1	1	Equipamiento de laboratorios de computación	20 equipos	168000.00	1.1	Equipos instalados	Jefatura de laboratorio
2	1	2	Mantenimiento de laboratorios	4 laboratorios	42000.00	1.2	Laboratorios atendidos	Jefatura de laboratorio
3	1	3	Capacitación docente en herramientas digitales	30 docentes	28000.00	2.1	Docentes capacitados	Coordinación Académica
4	1	4	Actualización bibliográfica	60 títulos	24000.00	2.2	Títulos adquiridos	Coordinación Académica
5	1	5	Feria de proyectos estudiantiles	1 feria	18000.00	3.1	Ferias realizadas	Dirección de Carrera
6	1	6	Material de escritorio y suministros	2 entregas	20000.00	4.1	Entregas realizadas	Secretaría
7	2	1	Equipamiento de laboratorios de computación	24 equipos	186000.00	1.1	Equipos instalados	Jefatura de laboratorio
8	2	2	Mantenimiento de laboratorios	4 laboratorios	45000.00	1.2	Laboratorios atendidos	Jefatura de laboratorio
9	2	3	Capacitación docente en herramientas digitales	35 docentes	30000.00	2.1	Docentes capacitados	Coordinación Académica
10	2	4	Actualización bibliográfica	60 títulos	25000.00	2.2	Títulos adquiridos	Coordinación Académica
11	2	5	Feria de proyectos estudiantiles	1 feria	19500.00	3.1	Ferias realizadas	Dirección de Carrera
12	2	6	Seminario de investigación en sistemas	2 seminarios	16500.00	3.2	Seminarios realizados	Coordinación Académica
13	2	7	Material de escritorio y suministros	2 entregas	22000.00	4.1	Entregas realizadas	Secretaría
14	3	1	Equipamiento de laboratorios de computación	15 equipos	142000.00	1.1	Equipos instalados	Jefatura de laboratorio
15	3	2	Mantenimiento de laboratorios	5 laboratorios	52000.00	1.2	Laboratorios atendidos	Jefatura de laboratorio
16	3	3	Capacitación docente en herramientas digitales	35 docentes	32000.00	2.1	Docentes capacitados	Coordinación Académica
17	3	4	Actualización bibliográfica	40 títulos	18000.00	2.2	Títulos adquiridos	Coordinación Académica
18	3	5	Feria de proyectos estudiantiles	2 ferias	31000.00	3.1	Ferias realizadas	Dirección de Carrera
19	3	6	Seminario de investigación en sistemas	2 seminarios	17000.00	3.2	Seminarios realizados	Coordinación Académica
20	3	7	Material de escritorio y suministros	2 entregas	23000.00	4.1	Entregas realizadas	Secretaría
21	4	1	Equipamiento de laboratorios de computación	30 equipos	214000.00	1.1	Equipos instalados	Jefatura de laboratorio
22	4	2	Mantenimiento de laboratorios	5 laboratorios	55000.00	1.2	Laboratorios atendidos	Jefatura de laboratorio
23	4	3	Licencias de software académico	3 licencias	48000.00	1.3	Licencias vigentes	Jefatura de laboratorio
24	4	4	Capacitación docente en herramientas digitales	40 docentes	35000.00	2.1	Docentes capacitados	Coordinación Académica
25	4	5	Actualización bibliográfica	40 títulos	18500.00	2.2	Títulos adquiridos	Coordinación Académica
26	4	6	Feria de proyectos estudiantiles	2 ferias	33000.00	3.1	Ferias realizadas	Dirección de Carrera
27	4	7	Material de escritorio y suministros	2 entregas	24500.00	4.1	Entregas realizadas	Secretaría
28	5	1	Equipamiento de laboratorios de computación	28 equipos	205000.00	1.1	Equipos instalados	Jefatura de laboratorio
29	5	2	Mantenimiento de laboratorios	5 laboratorios	58000.00	1.2	Laboratorios atendidos	Jefatura de laboratorio
30	5	3	Licencias de software académico	4 licencias	61000.00	1.3	Licencias vigentes	Jefatura de laboratorio
31	5	4	Capacitación docente en herramientas digitales	40 docentes	36000.00	2.1	Docentes capacitados	Coordinación Académica
32	5	5	Actualización bibliográfica	40 títulos	19000.00	2.2	Títulos adquiridos	Coordinación Académica
33	5	6	Feria de proyectos estudiantiles	2 ferias	34000.00	3.1	Ferias realizadas	Dirección de Carrera
34	5	7	Seminario de investigación en sistemas	2 seminarios	18000.00	3.2	Seminarios realizados	Coordinación Académica
35	5	8	Material de escritorio y suministros	2 entregas	25000.00	4.1	Entregas realizadas	Secretaría
\.


--
-- Data for Name: poa_avance; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.poa_avance (id, actividad_id, fecha_corte, porcentaje_avance, monto_ejecutado, estado, observacion, documento_id, registrado_en, registrado_por_id) FROM stdin;
1	1	2022-06-30	50.00	68510.00	EN_CURSO	\N	\N	2026-02-10 18:44:00+00	1
2	2	2022-06-30	50.00	17573.96	EN_CURSO	\N	\N	2026-02-10 18:48:00+00	1
3	3	2022-06-30	40.00	9095.00	EN_CURSO	\N	\N	2026-02-10 18:50:00+00	1
4	4	2022-06-30	25.00	5015.00	EN_CURSO	\N	\N	2026-02-10 18:52:00+00	1
5	5	2022-06-30	50.00	7501.25	EN_CURSO	\N	\N	2026-02-10 18:56:00+00	1
6	6	2022-06-30	50.00	8415.00	EN_CURSO	\N	\N	2026-02-10 18:59:00+00	1
7	1	2022-12-15	100.00	161200.00	CUMPLIDA	\N	\N	2026-02-10 19:03:00+00	1
8	2	2022-12-15	100.00	41350.50	CUMPLIDA	\N	\N	2026-02-10 19:07:00+00	1
9	3	2022-12-15	80.00	21400.00	EN_CURSO	\N	\N	2026-02-10 19:10:00+00	1
10	4	2022-12-15	50.00	11800.00	EN_CURSO	\N	\N	2026-02-10 19:11:00+00	1
11	5	2022-12-15	100.00	17650.00	CUMPLIDA	\N	\N	2026-02-10 19:15:00+00	1
12	6	2022-12-15	100.00	19800.00	CUMPLIDA	\N	\N	2026-02-10 19:18:00+00	1
13	7	2023-06-30	50.00	78157.50	EN_CURSO	\N	\N	2026-02-11 18:59:00+00	1
14	8	2023-06-30	50.00	18742.50	EN_CURSO	\N	\N	2026-02-11 19:03:00+00	1
15	9	2023-06-30	50.00	12537.50	EN_CURSO	\N	\N	2026-02-11 19:07:00+00	1
16	10	2023-06-30	30.00	6035.00	EN_CURSO	\N	\N	2026-02-11 19:08:00+00	1
17	11	2023-06-30	50.00	8287.50	EN_CURSO	\N	\N	2026-02-11 19:12:00+00	1
18	12	2023-06-30	25.00	3357.50	EN_CURSO	\N	\N	2026-02-11 19:15:00+00	1
19	13	2023-06-30	50.00	9243.75	EN_CURSO	\N	\N	2026-02-11 19:19:00+00	1
20	7	2023-12-15	100.00	183900.00	CUMPLIDA	\N	\N	2026-02-11 19:20:00+00	1
21	8	2023-12-15	100.00	44100.00	CUMPLIDA	\N	\N	2026-02-11 19:23:00+00	1
22	9	2023-12-15	100.00	29500.00	CUMPLIDA	\N	\N	2026-02-11 19:26:00+00	1
23	10	2023-12-15	60.00	14200.00	EN_CURSO	\N	\N	2026-02-11 19:27:00+00	1
24	11	2023-12-15	100.00	19500.00	CUMPLIDA	\N	\N	2026-02-11 19:31:00+00	1
25	12	2023-12-15	50.00	7900.00	EN_CURSO	\N	\N	2026-02-11 19:34:00+00	1
26	13	2023-12-15	100.00	21750.00	CUMPLIDA	\N	\N	2026-02-11 19:36:00+00	1
27	14	2024-06-30	35.00	41012.50	EN_CURSO	\N	\N	2026-02-12 18:53:00+00	1
28	15	2024-06-30	50.00	21760.00	EN_CURSO	\N	\N	2026-02-12 18:55:00+00	1
29	16	2024-06-30	45.00	11815.00	EN_CURSO	\N	\N	2026-02-12 18:57:00+00	1
30	17	2024-06-30	50.00	7480.00	EN_CURSO	\N	\N	2026-02-12 19:01:00+00	1
31	18	2024-06-30	50.00	12920.00	EN_CURSO	\N	\N	2026-02-12 19:03:00+00	1
32	19	2024-06-30	50.00	6927.50	EN_CURSO	\N	\N	2026-02-12 19:04:00+00	1
33	20	2024-06-30	50.00	9732.50	EN_CURSO	\N	\N	2026-02-12 19:06:00+00	1
34	14	2024-12-15	70.00	96500.00	EN_CURSO	\N	\N	2026-02-12 19:08:00+00	1
35	15	2024-12-15	100.00	51200.00	CUMPLIDA	\N	\N	2026-02-12 19:12:00+00	1
36	16	2024-12-15	90.00	27800.00	EN_CURSO	\N	\N	2026-02-12 19:13:00+00	1
37	17	2024-12-15	100.00	17600.00	CUMPLIDA	\N	\N	2026-02-12 19:16:00+00	1
38	18	2024-12-15	100.00	30400.00	CUMPLIDA	\N	\N	2026-02-12 19:20:00+00	1
39	19	2024-12-15	100.00	16300.00	CUMPLIDA	\N	\N	2026-02-12 19:23:00+00	1
40	20	2024-12-15	100.00	22900.00	CUMPLIDA	\N	\N	2026-02-12 19:26:00+00	1
41	21	2025-06-30	50.00	89165.00	EN_CURSO	\N	\N	2026-02-13 13:52:00+00	1
42	22	2025-06-30	50.00	23077.50	EN_CURSO	\N	\N	2026-02-13 13:53:00+00	1
43	23	2025-06-30	50.00	20081.25	EN_CURSO	\N	\N	2026-02-13 13:55:00+00	1
44	24	2025-06-30	50.00	14705.00	EN_CURSO	\N	\N	2026-02-13 13:59:00+00	1
45	25	2025-06-30	20.00	2932.50	EN_CURSO	\N	\N	2026-02-13 14:03:00+00	1
46	26	2025-06-30	50.00	13961.25	EN_CURSO	\N	\N	2026-02-13 14:05:00+00	1
47	27	2025-06-30	50.00	10412.50	EN_CURSO	\N	\N	2026-02-13 14:08:00+00	1
48	21	2025-12-15	100.00	209800.00	CUMPLIDA	\N	\N	2026-02-13 14:10:00+00	1
49	22	2025-12-15	100.00	54300.00	CUMPLIDA	\N	\N	2026-02-13 14:13:00+00	1
50	23	2025-12-15	100.00	47250.00	CUMPLIDA	\N	\N	2026-02-13 14:17:00+00	1
51	24	2025-12-15	100.00	34600.00	CUMPLIDA	\N	\N	2026-02-13 14:20:00+00	1
52	25	2025-12-15	40.00	6900.00	EN_CURSO	\N	\N	2026-02-13 14:24:00+00	1
53	26	2025-12-15	100.00	32850.00	CUMPLIDA	\N	\N	2026-02-13 14:26:00+00	1
54	27	2025-12-15	100.00	24500.00	CUMPLIDA	\N	\N	2026-02-13 14:29:00+00	1
55	28	2026-03-31	15.00	25262.00	EN_CURSO	\N	\N	2026-04-02 20:00:00+00	1
56	29	2026-03-31	20.00	9673.00	EN_CURSO	\N	\N	2026-04-02 20:02:00+00	1
57	30	2026-03-31	20.00	10234.00	EN_CURSO	\N	\N	2026-04-02 20:03:00+00	1
58	31	2026-03-31	12.00	3366.00	EN_CURSO	\N	\N	2026-04-02 20:07:00+00	1
59	33	2026-03-31	20.00	5627.00	EN_CURSO	\N	\N	2026-04-02 20:11:00+00	1
60	34	2026-03-31	10.00	1479.00	EN_CURSO	\N	\N	2026-04-02 20:14:00+00	1
61	35	2026-03-31	20.00	4139.50	EN_CURSO	\N	\N	2026-04-02 20:16:00+00	1
62	28	2026-06-30	38.00	63155.00	EN_CURSO	\N	\N	2026-07-02 13:41:00+00	1
63	29	2026-06-30	50.00	24182.50	EN_CURSO	\N	\N	2026-07-02 13:42:00+00	1
64	30	2026-06-30	50.00	25585.00	EN_CURSO	\N	\N	2026-07-02 13:46:00+00	1
65	31	2026-06-30	30.00	8415.00	EN_CURSO	\N	\N	2026-07-02 13:47:00+00	1
66	33	2026-06-30	50.00	14067.50	EN_CURSO	\N	\N	2026-07-02 13:48:00+00	1
67	34	2026-06-30	25.00	3697.50	EN_CURSO	\N	\N	2026-07-02 13:51:00+00	1
68	35	2026-06-30	50.00	10348.75	EN_CURSO	\N	\N	2026-07-02 13:53:00+00	1
69	28	2026-09-30	56.00	94732.50	EN_CURSO	\N	\N	2026-10-02 19:50:00+00	1
70	29	2026-09-30	75.00	36273.75	EN_CURSO	\N	\N	2026-10-02 19:54:00+00	1
71	30	2026-09-30	75.00	38377.50	EN_CURSO	\N	\N	2026-10-02 19:56:00+00	1
72	31	2026-09-30	45.00	12622.50	EN_CURSO	\N	\N	2026-10-02 19:58:00+00	1
73	33	2026-09-30	75.00	21101.25	EN_CURSO	\N	\N	2026-10-02 20:00:00+00	1
74	34	2026-09-30	38.00	5546.25	EN_CURSO	\N	\N	2026-10-02 20:03:00+00	1
75	35	2026-09-30	75.00	15523.12	EN_CURSO	\N	\N	2026-10-02 20:05:00+00	1
76	28	2026-11-30	75.00	148600.00	EN_CURSO	\N	\N	2026-12-02 13:38:00+00	1
77	29	2026-11-30	100.00	56900.00	CUMPLIDA	\N	\N	2026-12-02 13:39:00+00	1
78	30	2026-11-30	100.00	60200.00	CUMPLIDA	\N	\N	2026-12-02 13:40:00+00	1
79	31	2026-11-30	60.00	19800.00	EN_CURSO	\N	\N	2026-12-02 13:43:00+00	1
80	33	2026-11-30	100.00	33100.00	CUMPLIDA	\N	\N	2026-12-02 13:45:00+00	1
81	34	2026-11-30	50.00	8700.00	EN_CURSO	\N	\N	2026-12-02 13:49:00+00	1
82	35	2026-11-30	100.00	24350.00	CUMPLIDA	\N	\N	2026-12-02 13:53:00+00	1
\.


--
-- Data for Name: poa_documento; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.poa_documento (id, gestion_id, tipo, documento_id, registrado_en, registrado_por_id) FROM stdin;
1	1	FIRMADO	15	2026-02-10 18:42:00+00	1
2	1	DIGITAL	16	2026-02-10 18:42:00+00	1
3	2	FIRMADO	17	2026-02-11 18:57:00+00	1
4	3	DIGITAL	18	2026-02-12 18:49:00+00	1
5	4	FIRMADO	19	2026-02-13 13:49:00+00	1
6	4	DIGITAL	20	2026-02-13 13:49:00+00	1
7	5	FIRMADO	21	2026-02-14 14:19:00+00	1
8	5	DIGITAL	22	2026-02-14 14:19:00+00	1
\.


--
-- Data for Name: poa_gestion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.poa_gestion (id, anio, presupuesto_total, documento_id, observacion, registrado_en, registrado_por_id) FROM stdin;
1	2022	300000.00	\N	\N	2026-02-10 18:42:00+00	1
2	2023	344000.00	\N	\N	2026-02-11 18:57:00+00	1
3	2024	315000.00	\N	\N	2026-02-12 18:49:00+00	1
4	2025	428000.00	\N	\N	2026-02-13 13:49:00+00	1
5	2026	456000.00	\N	\N	2026-02-14 14:19:00+00	1
\.


--
-- Data for Name: poa_partida; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.poa_partida (id, gestion_id, orden, codigo, descripcion, monto) FROM stdin;
1	1	1	20000	Servicios no personales	88000.00
2	1	2	30000	Materiales y suministros	44000.00
3	1	3	40000	Activos reales	168000.00
4	2	1	20000	Servicios no personales	111000.00
5	2	2	30000	Materiales y suministros	47000.00
6	2	3	40000	Activos reales	186000.00
7	3	1	20000	Servicios no personales	132000.00
8	3	2	30000	Materiales y suministros	41000.00
9	3	3	40000	Activos reales	142000.00
10	4	1	20000	Servicios no personales	171000.00
11	4	2	30000	Materiales y suministros	43000.00
12	4	3	40000	Activos reales	214000.00
13	5	1	20000	Servicios no personales	207000.00
14	5	2	30000	Materiales y suministros	44000.00
15	5	3	40000	Activos reales	205000.00
\.


--
-- Data for Name: postulacion_cv; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.postulacion_cv (id, postulacion_id, nombre_original, formato, tipo_contenido, tamano_bytes, sha256, clave_almacenamiento, registrado_en, registrado_por_id) FROM stdin;
1	1	cv-alejandra-roca-franco.pdf	PDF	application/pdf	57668	7060c9f2554632359160b50a0929b5fa0d319fa7276ee4cf3d2a8f3c72e6491e	90/902bb0d9-ce0d-45d8-a7dc-781796a4ece4	2026-02-09 16:23:00+00	3
2	2	cv-tomas-andres-ibanez-terrazas.pdf	PDF	application/pdf	59100	e468509fb34c7557044198faf531ebf7ae80278e348094593244a72c858c67b6	17/1770c7d3-0df3-4ab5-a0a2-244ca12890fb	2026-02-09 19:27:00+00	3
3	3	cv-franco-yabeta-justiniano.pdf	PDF	application/pdf	57747	d27e8454a7514a374963251b0f801b85a6fd2dc912da4a4c57ed8c5efcf7e068	16/16d32ddf-ebf4-4dd5-b4b4-3314c63d6a18	2026-02-11 15:47:00+00	1
4	4	cv-nicolas-justiniano-hurtado.pdf	PDF	application/pdf	58644	98b8ad7bd347c2ee81d62b90f11b4d93c6a5263e98f33ea921861c3e55fd9c04	72/726e5fd8-8f87-406e-be3f-2cbbe843b2b5	2026-02-12 18:17:00+00	3
5	5	cv-sebastian-andres-barbery-nunez.pdf	PDF	application/pdf	59951	3978d05a31ed1ca8ba820a9ce07fd292772128d9a81b6e9c331ff09587fcfc4e	85/858961a4-897d-465c-8600-c5ec8d0708a0	2026-02-16 13:36:00+00	1
6	6	cv-gisela-sofia-duran-melgar.pdf	PDF	application/pdf	59469	fe5f22094f6afca0b7a43491af23b23c0092511d4af99120ceb55b588c3c1eac	52/5287ccf2-e60f-414c-8bb9-43206914f249	2026-02-18 14:43:00+00	3
7	7	cv-carolina-cecilia-arteaga-choque.pdf	PDF	application/pdf	56511	4cd30c0bcc0b89f974fe7febb8d9c6591dc0c4517041ad208b5148d3bf9d82c4	b2/b2ed35e5-2bc2-4559-b210-ade87bd3d73b	2026-02-18 17:03:00+00	1
8	8	cv-walter-david-hurtado-salvatierra.pdf	PDF	application/pdf	57666	27aa2913f9a31b00dda46883d779e8beb8801d51c4ff27188f9f2ba1493e97a1	3d/3d1e741c-fc97-4a9c-a425-4b3e21663cd7	2026-02-23 16:59:00+00	3
9	9	cv-walter-mamani-guzman.pdf	PDF	application/pdf	58822	881801488e5385d59023111d079a4ceb4c651a8ca14b6adc13abab627eb0c0ca	e0/e01e16be-beb4-401c-9046-53b0e9770ba4	2026-07-06 16:48:00+00	3
10	10	cv-camila-isabel-saucedo-ribera.pdf	PDF	application/pdf	59173	02d799b2e7cecb5d23505ff6751afe4486e3beda35a25968451c90ac315540a2	74/74563541-cdac-40b0-9408-83e0dc6af8d6	2026-07-06 20:38:00+00	1
11	11	cv-estefania-belen-zabala-heredia.pdf	PDF	application/pdf	58934	bfa366dfc7f828ad8dbeba23f35dfb2b134752265fc897220c674b091d7dadb3	e7/e72d02ac-5fb7-4ff3-84a4-21c0b82878e7	2026-07-07 15:56:00+00	3
12	12	cv-oscar-balcazar-salvatierra.pdf	PDF	application/pdf	58975	d023e6fc8cc4bf81ca4967adcaf5efded04bae4ede9bb65262fec627aa29799e	20/200d83fd-43ce-409e-86c5-5179b904158a	2026-07-07 19:40:00+00	3
13	13	cv-luciana-paola-encinas-peinado.pdf	PDF	application/pdf	57516	4234b41cf1342ad0040e567dbd906b605f3b7388eb22956cc8851e573549a3d2	88/88ba4823-a809-419e-b578-8e27cb1221f5	2026-07-10 12:05:00+00	3
14	14	cv-mariana-gutierrez-moreno.pdf	PDF	application/pdf	58163	8f8406059d693e1be342c106cd6e9d104ef8be28c2ec0e9eaf2f2b7303dc0dcf	c9/c9382c91-826e-491f-92b5-82f2f9738225	2026-07-10 12:59:00+00	1
15	15	cv-melany-yabeta-cuellar.pdf	PDF	application/pdf	58307	6a360c5d690dbb46bd6ba7a69e3526639a7521166c28758f5a31c4d234fb9189	2f/2f58c9a6-c21b-41eb-820d-752a52d8be1d	2026-07-10 18:55:00+00	1
16	16	cv-tomas-duran-cuellar.pdf	PDF	application/pdf	57151	84b94cb3280d17e91a1be59426bd7458d1693f3769994a18fb996056e98ac3f7	c4/c451de8a-1c02-4e5e-8359-40cf8934ace6	2026-07-15 12:02:00+00	3
17	17	cv-helen-luz-vaca-moreno.pdf	PDF	application/pdf	57942	8de04ad2615d458ae3a53149b03a78e0721806bc596a43a38b4b56f8b3992b22	28/28eab5f4-d308-4747-8023-d985d892b9de	2026-07-15 15:22:00+00	3
18	18	cv-tatiana-cuellar-ibanez.pdf	PDF	application/pdf	57735	2741a701a162aa99f9a852d05fab763851355be130b4af5ac1997e6544eaf380	f4/f441ca5a-f367-49be-aa96-70aa51dafc85	2026-07-20 17:14:00+00	1
19	19	cv-cristian-choque-nunez.pdf	PDF	application/pdf	57786	6bcd454ef58f174a2a17e06ce7abb9f091b10b866d7607a24179482448a0ace6	bd/bd2b70d9-8e8c-428e-b212-6fad2cc3c553	2026-11-10 14:36:00+00	1
20	20	cv-dante-heredia-cuellar.pdf	PDF	application/pdf	56872	b06537a2c9ded686da687a1f37e81283fcc7fb0a5ffbc5f933d8b981ab6c7b6c	a3/a3bf9af9-e728-491a-a52a-e820d3b3db7a	2026-11-16 13:16:00+00	1
21	21	cv-fabiola-aguilera-moreno.pdf	PDF	application/pdf	58437	5a480844958f6e48077546587cff7388c69b89be55c3eb251b89e696a44e492d	4d/4d7446e4-a5b1-41bc-906d-6b9c481ad7d9	2026-11-16 14:23:00+00	3
22	22	cv-gisela-belen-melgar-duran.pdf	PDF	application/pdf	57895	f4cc2a57fa40020adc71cb548d13ae90d34eead3a02d8a9390deeb1adcd8a2c0	11/11ced130-cac8-4559-b15d-5d0c8f18bbff	2026-11-16 15:39:00+00	3
23	23	cv-alvaro-miguel-salvatierra-ibanez.pdf	PDF	application/pdf	59704	b896de201331854348b03dc8b056f261d459ff868844339ef7b65e7a8c6d94b3	6d/6d26f268-9e5a-4a82-9fb2-87cfb5c3977e	2026-11-23 13:27:00+00	3
24	24	cv-ivana-parada-cespedes.pdf	PDF	application/pdf	57948	c8e9f08079f28381b4fe4768d827650695aacfe00429664d1eeb3c726c62136c	2d/2d5cd203-3e54-4754-9b54-b97d5e648c55	2026-11-23 15:14:00+00	3
25	25	cv-estefania-cuellar-guzman.pdf	PDF	application/pdf	58781	eac35aeb81d243c33c12379a8984d766dd3441458c0d4281832c466258ce43ab	68/680373df-4dce-4881-99f1-cc51e143a439	2026-11-30 15:44:00+00	1
26	26	cv-gonzalo-enrique-duran-flores.pdf	PDF	application/pdf	57371	f2b36c0cb503044331c589d3d857139c5517ffcbdad0f688a35e0018f5e55b54	5c/5cb21a3a-3a89-4a16-9984-916aae66ff7b	2026-12-04 14:11:00+00	3
27	27	cv-mauricio-cuellar-oliva.pdf	PDF	application/pdf	57712	63be1645f4fdbe173222d194fedc00160de7df90eb0a59dff3c5e2d66302b88a	e0/e0dce92c-1f0f-4c66-8497-7c1a41ceb6ce	2026-12-07 16:14:00+00	1
28	28	cv-leandro-ribera-roca.pdf	PDF	application/pdf	55892	79ebd6e841b41daa8f9dc2bf4e3ec0f3aa17adcff74c264015d5a70111d32922	c7/c7aadbb3-9d43-4054-ab21-23e211b195c7	2026-12-07 17:57:00+00	3
29	29	cv-alejandra-saucedo-salvatierra.pdf	PDF	application/pdf	58655	a77755f56cd08613b1802c697f577ebfb6742c1843d57d392e0e4e6836428044	73/73c4c1c3-5def-4462-a568-dc5aba742ca0	2026-12-07 18:22:00+00	3
30	30	cv-tomas-moreno-cuellar.pdf	PDF	application/pdf	56765	a35b496dab5fb36fa7187195af3db5fe25497901d8b9ad830153bc624e272f05	62/62203c03-1414-4363-b298-2025409005ce	2026-12-08 14:42:00+00	1
31	31	cv-oscar-salvatierra-melgar.pdf	PDF	application/pdf	59262	564076c8882b63e9240307366c05feee76bb648dd31f8b72e9b425ac7fb87ca5	e4/e4932749-7191-4262-9f51-cf2e827afe20	2026-12-09 13:14:00+00	3
\.


--
-- Data for Name: postulacion_docente; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.postulacion_docente (id, convocatoria_id, nombre_postulante, fecha_recepcion, observacion, registrado_en, registrado_por_id, ci, correo, telefono, tiene_diplomado, tiene_maestria, area_interes) FROM stdin;
1	1	Alejandra Roca Franco	2026-02-09	Disponible en turno noche.	2026-02-09 16:23:00+00	3	4260263 SC	alejandra.roca71@correo.example	71931596	t	t	Ingeniería de software
2	1	Tomás Andrés Ibáñez Terrazas	2026-02-09	\N	2026-02-09 19:27:00+00	3	8093760 SC	tomas.ibanez49@correo.example	75214372	t	f	Bases de datos
3	1	Franco Yabeta Justiniano	2026-02-11	\N	2026-02-11 15:47:00+00	1	4660240 SC	franco.yabeta59@correo.example	79324775	t	t	Ciencia de datos
4	1	Nicolás Justiniano Hurtado	2026-02-12	\N	2026-02-12 18:17:00+00	3	9052656 SC	nicolas.justiniano35@correo.example	76692312	t	t	Redes de computadoras
5	1	Sebastián Andrés Barbery Núñez	2026-02-16	\N	2026-02-16 13:36:00+00	1	6523949 SC	sebastian.barbery90@correo.example	73542515	f	t	Seguridad informática
6	1	Gisela Sofía Durán Melgar	2026-02-18	\N	2026-02-18 14:43:00+00	3	6694312 SC	gisela.duran20@correo.example	77728824	t	f	Matemática aplicada
7	1	Carolina Cecilia Arteaga Choque	2026-02-18	Disponible en turno noche.	2026-02-18 17:03:00+00	1	6479871 SC	carolina.arteaga40@correo.example	71840823	f	f	Desarrollo web
8	1	Wálter David Hurtado Salvatierra	2026-02-23	\N	2026-02-23 16:59:00+00	3	4643922 SC	walter.hurtado72@correo.example	73998955	f	f	Desarrollo web
9	2	Wálter Mamani Guzmán	2026-07-06	\N	2026-07-06 16:48:00+00	3	9083570 SC	walter.mamani49@correo.example	78389219	t	f	Ciencia de datos
10	2	Camila Isabel Saucedo Ribera	2026-07-06	Disponible en turno noche.	2026-07-06 20:38:00+00	1	5960321 SC	camila.saucedo35@correo.example	73035570	f	t	Bases de datos
11	2	Estefanía Belén Zabala Heredia	2026-07-07	\N	2026-07-07 15:56:00+00	3	5393934 SC	estefania.zabala17@correo.example	77605047	t	t	Redes de computadoras
12	2	Óscar Balcázar Salvatierra	2026-07-07	\N	2026-07-07 19:40:00+00	3	4362983 SC	oscar.balcazar57@correo.example	73387408	t	f	Seguridad informática
13	2	Luciana Paola Encinas Peinado	2026-07-10	Disponible en turno noche.	2026-07-10 12:05:00+00	3	6484807 SC	luciana.encinas39@correo.example	71246324	t	t	Matemática aplicada
14	2	Mariana Gutiérrez Moreno	2026-07-10	\N	2026-07-10 12:59:00+00	1	6911454 SC	mariana.gutierrez84@correo.example	77149701	t	t	Desarrollo web
15	2	Melany Yabeta Cuéllar	2026-07-10	\N	2026-07-10 18:55:00+00	1	6018638 SC	melany.yabeta44@correo.example	74269744	f	t	Ingeniería de software
16	2	Tomás Durán Cuéllar	2026-07-15	\N	2026-07-15 12:02:00+00	3	5098609 SC	tomas.duran99@correo.example	75414787	t	f	Bases de datos
17	2	Helen Luz Vaca Moreno	2026-07-15	Disponible en turno noche.	2026-07-15 15:22:00+00	3	5801659 SC	helen.vaca56@correo.example	79525502	t	f	Redes de computadoras
18	2	Tatiana Cuéllar Ibáñez	2026-07-20	\N	2026-07-20 17:14:00+00	1	9547521 SC	tatiana.cuellar74@correo.example	78780395	f	t	Ciencia de datos
19	3	Cristian Choque Núñez	2026-11-10	\N	2026-11-10 14:36:00+00	1	9780002 SC	cristian.choque82@correo.example	77047052	f	f	Matemática aplicada
20	3	Dante Heredia Cuéllar	2026-11-16	Disponible en turno noche.	2026-11-16 13:16:00+00	1	9653998 SC	dante.heredia35@correo.example	76108374	f	f	Redes de computadoras
21	3	Fabiola Aguilera Moreno	2026-11-16	\N	2026-11-16 14:23:00+00	3	7322294 SC	fabiola.aguilera26@correo.example	79275616	t	f	Desarrollo web
22	3	Gisela Belén Melgar Durán	2026-11-16	Disponible en turno noche.	2026-11-16 15:39:00+00	3	9274772 SC	gisela.melgar77@correo.example	71782540	f	t	Seguridad informática
23	3	Álvaro Miguel Salvatierra Ibáñez	2026-11-23	\N	2026-11-23 13:27:00+00	3	7340231 SC	alvaro.salvatierra68@correo.example	79358614	t	f	Ciencia de datos
24	3	Ivana Parada Céspedes	2026-11-23	\N	2026-11-23 15:14:00+00	3	5824582 SC	ivana.parada48@correo.example	74918676	t	t	Ingeniería de software
25	3	Estefanía Cuéllar Guzmán	2026-11-30	\N	2026-11-30 15:44:00+00	1	5034975 SC	estefania.cuellar39@correo.example	73638718	t	t	Bases de datos
26	4	Gonzalo Enrique Durán Flores	2026-12-04	\N	2026-12-04 14:11:00+00	3	6750590 SC	gonzalo.duran82@correo.example	71512415	f	f	Ingeniería de software
27	4	Mauricio Cuéllar Oliva	2026-12-07	Disponible en turno noche.	2026-12-07 16:14:00+00	1	8682047 SC	mauricio.cuellar94@correo.example	77451391	t	t	Ciencia de datos
28	4	Leandro Ribera Roca	2026-12-07	\N	2026-12-07 17:57:00+00	3	4736770 SC	leandro.ribera15@correo.example	72290546	t	f	Matemática aplicada
29	4	Alejandra Saucedo Salvatierra	2026-12-07	Disponible en turno noche.	2026-12-07 18:22:00+00	3	6100715 SC	alejandra.saucedo50@correo.example	76301093	t	t	Desarrollo web
30	4	Tomás Moreno Cuéllar	2026-12-08	\N	2026-12-08 14:42:00+00	1	9268564 SC	tomas.moreno84@correo.example	75585029	t	f	Seguridad informática
31	4	Óscar Salvatierra Melgar	2026-12-09	\N	2026-12-09 13:14:00+00	3	6385907 SC	oscar.salvatierra22@correo.example	76667263	t	f	Bases de datos
\.


--
-- Data for Name: postulacion_estado; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.postulacion_estado (id, postulacion_id, estado, resultado, registrado_en, registrado_por_id) FROM stdin;
1	1	RECIBIDA	\N	2026-02-09 16:23:00+00	3
2	2	RECIBIDA	\N	2026-02-09 19:27:00+00	3
3	3	RECIBIDA	\N	2026-02-11 15:47:00+00	1
4	4	RECIBIDA	\N	2026-02-12 18:17:00+00	3
5	5	RECIBIDA	\N	2026-02-16 13:36:00+00	1
6	6	RECIBIDA	\N	2026-02-18 14:43:00+00	3
7	7	RECIBIDA	\N	2026-02-18 17:03:00+00	1
8	8	FUERA_DE_PLAZO	\N	2026-02-23 16:59:00+00	3
9	1	EN_EVALUACION	\N	2026-02-24 12:41:00+00	1
10	2	EN_EVALUACION	\N	2026-02-24 12:42:00+00	1
11	3	EN_EVALUACION	\N	2026-02-24 12:43:00+00	1
12	4	EN_EVALUACION	\N	2026-02-24 12:45:00+00	1
13	5	EN_EVALUACION	\N	2026-02-24 12:46:00+00	1
14	6	EN_EVALUACION	\N	2026-02-24 12:48:00+00	1
15	7	EN_EVALUACION	\N	2026-02-24 12:52:00+00	1
16	1	SELECCIONADA	Cumple el perfil. Se le asignará un grupo en el siguiente semestre.	2026-03-06 12:49:00+00	1
17	2	SELECCIONADA	Cumple el perfil. Se le asignará un grupo en el siguiente semestre.	2026-03-06 12:52:00+00	1
18	3	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-03-06 12:58:00+00	1
19	4	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-03-06 13:01:00+00	1
20	5	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-03-06 13:04:00+00	1
21	6	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-03-06 13:06:00+00	1
22	7	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-03-06 13:09:00+00	1
23	9	RECIBIDA	\N	2026-07-06 16:48:00+00	3
24	10	RECIBIDA	\N	2026-07-06 20:38:00+00	1
25	11	RECIBIDA	\N	2026-07-07 15:56:00+00	3
26	12	RECIBIDA	\N	2026-07-07 19:40:00+00	3
27	13	RECIBIDA	\N	2026-07-10 12:05:00+00	3
28	14	RECIBIDA	\N	2026-07-10 12:59:00+00	1
29	15	RECIBIDA	\N	2026-07-10 18:55:00+00	1
30	16	RECIBIDA	\N	2026-07-15 12:02:00+00	3
31	17	RECIBIDA	\N	2026-07-15 15:22:00+00	3
32	18	FUERA_DE_PLAZO	\N	2026-07-20 17:14:00+00	1
33	9	EN_EVALUACION	\N	2026-07-21 12:49:00+00	1
34	10	EN_EVALUACION	\N	2026-07-21 12:51:00+00	1
35	11	EN_EVALUACION	\N	2026-07-21 12:55:00+00	1
36	12	EN_EVALUACION	\N	2026-07-21 12:56:00+00	1
37	13	EN_EVALUACION	\N	2026-07-21 13:00:00+00	1
38	14	EN_EVALUACION	\N	2026-07-21 13:01:00+00	1
39	15	EN_EVALUACION	\N	2026-07-21 13:04:00+00	1
40	16	EN_EVALUACION	\N	2026-07-21 13:05:00+00	1
41	17	EN_EVALUACION	\N	2026-07-21 13:08:00+00	1
42	9	SELECCIONADA	Cumple el perfil. Se le asignará un grupo en el siguiente semestre.	2026-07-31 16:42:00+00	1
43	10	SELECCIONADA	Cumple el perfil. Se le asignará un grupo en el siguiente semestre.	2026-07-31 16:48:00+00	1
44	11	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-07-31 16:54:00+00	1
45	12	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-07-31 16:57:00+00	1
46	13	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-07-31 16:58:00+00	1
47	14	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-07-31 17:00:00+00	1
48	15	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-07-31 17:03:00+00	1
49	16	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-07-31 17:06:00+00	1
50	17	NO_SELECCIONADA	No fue seleccionado en esta convocatoria. Se agradeció su participación.	2026-07-31 17:10:00+00	1
51	19	RECIBIDA	\N	2026-11-10 14:36:00+00	1
52	20	RECIBIDA	\N	2026-11-16 13:16:00+00	1
53	21	RECIBIDA	\N	2026-11-16 14:23:00+00	3
54	22	RECIBIDA	\N	2026-11-16 15:39:00+00	3
55	23	RECIBIDA	\N	2026-11-23 13:27:00+00	3
56	24	RECIBIDA	\N	2026-11-23 15:14:00+00	3
57	25	FUERA_DE_PLAZO	\N	2026-11-30 15:44:00+00	1
58	19	EN_EVALUACION	\N	2026-12-01 20:41:00+00	1
59	20	EN_EVALUACION	\N	2026-12-01 20:44:00+00	1
60	21	EN_EVALUACION	\N	2026-12-01 20:46:00+00	1
61	22	EN_EVALUACION	\N	2026-12-01 20:49:00+00	1
62	23	EN_EVALUACION	\N	2026-12-01 20:50:00+00	1
63	24	EN_EVALUACION	\N	2026-12-01 20:53:00+00	1
64	26	RECIBIDA	\N	2026-12-04 14:11:00+00	3
65	27	RECIBIDA	\N	2026-12-07 16:14:00+00	1
66	28	RECIBIDA	\N	2026-12-07 17:57:00+00	3
67	29	RECIBIDA	\N	2026-12-07 18:22:00+00	3
68	30	RECIBIDA	\N	2026-12-08 14:42:00+00	1
69	31	RECIBIDA	\N	2026-12-09 13:14:00+00	3
\.


--
-- Data for Name: requisito; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.requisito (id, version_id, orden, descripcion, origen) FROM stdin;
1	1	1	Tener al menos cinco materias aprobadas o un semestre en la carrera de origen	BASE
2	1	2	Carta de solicitud de plaza de la universidad de origen	BASE
3	1	3	Formulario de traspaso emitido por Registro y Admisiones	BASE
4	1	4	Carta con los motivos del traspaso dirigida al Director de Carrera (dos copias)	LOCAL
5	1	5	Fotocopia del carnet de identidad	BASE
6	1	6	Histórico académico	LOCAL
7	2	1	Haber vencido un semestre en la carrera de origen	BASE
8	2	2	Certificado de No Deudor	BASE
9	2	3	Test vocacional (Orientación)	BASE
10	2	4	Formulario de cambio de carrera emitido por Registro y Admisiones	BASE
11	2	5	Carta de solicitud dirigida al Director de Carrera (dos copias)	LOCAL
12	2	6	Fotocopia del carnet de identidad	BASE
13	2	7	Histórico académico	LOCAL
14	3	1	Haber vencido cuatro semestres de la carrera de origen	BASE
15	3	2	Haber aprobado el 70 % de las materias del último periodo cursado	BASE
16	3	3	No tener otra carrera paralela	BASE
17	3	4	Formulario de carrera paralela emitido por el CPD facultativo	BASE
18	3	5	Carta dirigida al Director de Carrera con el motivo, que señale el 70 % aprobado y que no tiene otra carrera paralela	LOCAL
19	3	6	Fotocopia del carnet de identidad	BASE
20	3	7	Histórico académico simple	LOCAL
21	4	1	Carta con el motivo dirigida al Director de Carrera (dos copias)	LOCAL
22	4	2	Carta de solicitud a Registro y Admisiones	BASE
23	4	3	Formulario de Registro y Admisiones (tres copias)	BASE
24	4	4	Fotocopia legalizada del título profesional emitido por la UAGRM	BASE
25	4	5	Fotocopia del carnet de identidad	BASE
26	4	6	Histórico académico simple	LOCAL
27	5	1	Antigüedad según el ingreso: directo, seis semestres vencidos; CUP/PSA o bachiller destacado, un semestre vencido	BASE
28	5	2	Solicitud dirigida al Departamento de Registro y Trámites	BASE
29	5	3	Formulario de cambio de residencia (tres copias)	BASE
30	5	4	Certificado de No Deudor para cambio de residencia	BASE
31	5	5	Carta de solicitud dirigida al Director de Carrera (dos copias)	LOCAL
32	5	6	Fotocopia del carnet de identidad	BASE
33	5	7	Histórico académico simple	LOCAL
34	6	1	Haber vencido todas las materias hasta el segundo semestre de la carrera de origen	BASE
35	6	2	Formulario de cambio de carrera emitido por el CPD facultativo	BASE
36	6	3	Carta de solicitud dirigida al Director de Carrera (dos copias)	LOCAL
37	6	4	Fotocopia del carnet de identidad	BASE
38	6	5	Histórico académico	LOCAL
39	7	1	Las materias no dejan huecos en la malla	LOCAL
40	7	2	La inscripción no se puede hacer por la vía normal	LOCAL
41	7	3	No es un doble levantamiento	LOCAL
42	7	4	Carta de solicitud con las materias pedidas	LOCAL
43	7	5	Histórico académico	LOCAL
44	7	6	Fotocopia del carnet de identidad	BASE
45	7	7	Boleta de inscripción	BASE
\.


--
-- Data for Name: requisitos_version; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.requisitos_version (id, tipo_tramite, numero, fuente, vigente_desde, observacion, registrado_en, registrado_por_id) FROM stdin;
1	TRASPASO	1	Entrevistas con autoridades y Secretaría de Ingeniería en Sistemas	2026-02-01	Lista inicial, por confirmar con la Dirección de Carrera.	2026-02-02 12:00:00+00	\N
2	CAMBIO_CARRERA	1	Entrevistas con autoridades y Secretaría de Ingeniería en Sistemas	2026-02-01	Lista inicial, por confirmar con la Dirección de Carrera.	2026-02-02 12:00:00+00	\N
3	CARRERA_PARALELA	1	Entrevistas con autoridades y Secretaría de Ingeniería en Sistemas	2026-02-01	Lista inicial, por confirmar con la Dirección de Carrera.	2026-02-02 12:00:00+00	\N
4	EXENCION_CUP_PSA	1	Entrevistas con autoridades y Secretaría de Ingeniería en Sistemas	2026-02-01	Lista inicial, por confirmar con la Dirección de Carrera.	2026-02-02 12:00:00+00	\N
5	CAMBIO_RESIDENCIA	1	Entrevistas con autoridades y Secretaría de Ingeniería en Sistemas	2026-02-01	Lista inicial, por confirmar con la Dirección de Carrera.	2026-02-02 12:00:00+00	\N
6	CAMBIO_CARRERA_INTERNO	1	Entrevistas con autoridades y Secretaría de Ingeniería en Sistemas	2026-02-01	Lista inicial, por confirmar con la Dirección de Carrera.	2026-02-02 12:00:00+00	\N
7	CASO_ESPECIAL_ACADEMICO	1	Entrevistas con autoridades y Secretaría de Ingeniería en Sistemas	2026-02-01	Lista inicial, por confirmar con la Dirección de Carrera.	2026-02-02 12:00:00+00	\N
\.


--
-- Data for Name: solicitud; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.solicitud (id, tipo_tramite, estudiante_nombre, estudiante_registro, periodo, fecha_recepcion, descripcion, requisitos_version_id, ppa, limite_materias_id, creado_en, creado_por_id, procedencia, version, anulada_en, anulada_por_id, motivo_anulacion) FROM stdin;
1	CAMBIO_CARRERA	Andrea Ortiz Arteaga	223010218	1-2026	2026-02-05	Cursa Ingeniería Electromecánica y desea cambiarse por afinidad con el desarrollo de software.	2	71.84	\N	2026-02-05 16:13:00+00	3	\N	1	\N	\N	\N
2	CAMBIO_CARRERA	Tomás Peinado Arteaga	224055522	1-2026	2026-02-09	Cursa Administración de Empresas y desea cambiarse por afinidad con el desarrollo de software.	2	52.93	\N	2026-02-09 12:39:00+00	3	\N	1	\N	\N	\N
3	CAMBIO_CARRERA	Estefanía Mamani Moreno	222097922	1-2026	2026-02-09	Cursa Ingeniería Civil y desea cambiarse por afinidad con el desarrollo de software.	2	69.06	\N	2026-02-09 14:16:00+00	4	\N	1	\N	\N	\N
4	CAMBIO_CARRERA	Camila Céspedes Ortiz	221081451	1-2026	2026-02-09	Cursa Contaduría Pública y desea cambiarse por afinidad con el desarrollo de software.	2	50.44	\N	2026-02-09 19:43:00+00	3	\N	1	\N	\N	\N
5	CAMBIO_CARRERA	Rocío Yabeta Melgar	221057140	1-2026	2026-02-09	Cursa Ingeniería Industrial y desea cambiarse por afinidad con el desarrollo de software.	2	87.22	\N	2026-02-09 21:20:00+00	3	\N	1	\N	\N	\N
6	CAMBIO_CARRERA	Irene Barbery Limpias	222018516	1-2026	2026-02-13	Cursa Ingeniería Electromecánica y desea cambiarse por afinidad con el desarrollo de software.	2	48.95	\N	2026-02-13 14:57:00+00	4	\N	1	\N	\N	\N
7	CAMBIO_CARRERA	Joaquín Choque Quiroga	220013892	1-2026	2026-02-16	Cursa Administración de Empresas y desea cambiarse por afinidad con el desarrollo de software.	2	65.69	\N	2026-02-16 20:33:00+00	4	\N	1	\N	\N	\N
8	CAMBIO_CARRERA	Patricia Encinas Urquiza	220064029	1-2026	2026-02-17	Cursa Ingeniería Industrial y desea cambiarse por afinidad con el desarrollo de software.	2	49.89	\N	2026-02-17 19:48:00+00	4	\N	1	\N	\N	\N
9	CAMBIO_CARRERA	Lorena Guzmán Ibáñez	225047801	1-2026	2026-02-19	Cursa Economía y desea cambiarse por afinidad con el desarrollo de software.	2	49.87	\N	2026-02-19 17:08:00+00	3	\N	1	\N	\N	\N
10	CASO_ESPECIAL_ACADEMICO	Carolina Núñez Landívar	219093506	1-2026	2026-02-23	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	84.62	1	2026-02-23 13:32:00+00	4	\N	1	\N	\N	\N
11	CASO_ESPECIAL_ACADEMICO	Elena Arteaga Velarde	219097029	1-2026	2026-02-24	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	54.83	1	2026-02-24 15:02:00+00	4	\N	1	\N	\N	\N
12	CASO_ESPECIAL_ACADEMICO	Helen Luz Aguilera Oliva	222082772	1-2026	2026-02-24	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	84.17	1	2026-02-24 19:57:00+00	3	\N	1	\N	\N	\N
13	CASO_ESPECIAL_ACADEMICO	Ignacio Enrique Oliva Choque	218015839	1-2026	2026-02-25	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	56.60	1	2026-02-25 18:12:00+00	4	\N	1	\N	\N	\N
14	CASO_ESPECIAL_ACADEMICO	Gonzalo Enrique Heredia Velarde	221013023	1-2026	2026-02-26	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	81.03	1	2026-02-26 16:04:00+00	4	\N	1	\N	\N	\N
15	CASO_ESPECIAL_ACADEMICO	Jhonatan Oliva Peinado	221041953	1-2026	2026-02-26	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	65.94	1	2026-02-26 19:31:00+00	3	\N	1	\N	\N	\N
16	CASO_ESPECIAL_ACADEMICO	Patricia Limpias Encinas	221074698	1-2026	2026-02-27	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	64.39	1	2026-02-27 18:00:00+00	3	\N	1	\N	\N	\N
17	CASO_ESPECIAL_ACADEMICO	Joaquín Arteaga Durán	222067057	1-2026	2026-03-02	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	55.32	1	2026-03-02 13:46:00+00	3	\N	1	\N	\N	\N
18	CASO_ESPECIAL_ACADEMICO	Iván Miguel Ibáñez Justiniano	218050077	1-2026	2026-03-02	Le faltan estas materias para egresar y una se cruza con el horario normal.	7	57.32	1	2026-03-02 18:46:00+00	4	\N	1	\N	\N	\N
19	CASO_ESPECIAL_ACADEMICO	Nicolás Céspedes Hurtado	220016999	1-2026	2026-03-02	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	80.95	1	2026-03-02 20:11:00+00	4	\N	1	\N	\N	\N
20	CASO_ESPECIAL_ACADEMICO	Jimena Franco Oliva	217090376	1-2026	2026-03-04	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	73.90	1	2026-03-04 17:20:00+00	3	\N	1	\N	\N	\N
21	CAMBIO_CARRERA	Camila Gutiérrez Yabeta	222088584	2-2026	2026-06-22	Cursa Administración de Empresas y desea cambiarse por afinidad con el desarrollo de software.	2	74.94	\N	2026-06-22 17:34:00+00	4	\N	1	\N	\N	\N
23	CAMBIO_CARRERA	Helen Tórrez Melgar	220034615	2-2026	2026-06-29	Cursa Ingeniería Electromecánica y desea cambiarse por afinidad con el desarrollo de software.	2	88.85	\N	2026-06-29 16:21:00+00	4	\N	1	\N	\N	\N
24	CAMBIO_CARRERA	Wálter Rafael Landívar Oliva	225066255	2-2026	2026-06-29	Cursa Ingeniería Electromecánica y desea cambiarse por afinidad con el desarrollo de software.	2	65.68	\N	2026-06-29 17:07:00+00	3	\N	1	\N	\N	\N
25	CAMBIO_CARRERA	Gabriela Cecilia Tórrez Mamani	220036817	2-2026	2026-07-02	Cursa Matemáticas y desea cambiarse por afinidad con el desarrollo de software.	2	64.85	\N	2026-07-02 13:56:00+00	3	\N	1	\N	\N	\N
26	CAMBIO_CARRERA	Gonzalo Rafael Balcázar Landívar	225018868	2-2026	2026-07-03	Cursa Economía y desea cambiarse por afinidad con el desarrollo de software.	2	57.77	\N	2026-07-03 15:46:00+00	3	\N	1	\N	\N	\N
27	CAMBIO_CARRERA	Ximena Melgar Moreno	221042950	2-2026	2026-07-03	Cursa Administración de Empresas y desea cambiarse por afinidad con el desarrollo de software.	2	86.93	\N	2026-07-03 15:58:00+00	4	\N	1	\N	\N	\N
28	CAMBIO_CARRERA	Jhonatan Miguel Melgar Arteaga	221066817	2-2026	2026-07-06	Cursa Contaduría Pública y desea cambiarse por afinidad con el desarrollo de software.	2	88.58	\N	2026-07-06 16:30:00+00	3	\N	1	\N	\N	\N
29	CAMBIO_CARRERA	Tomás Enrique Zabala Terrazas	221034566	2-2026	2026-07-06	Cursa Administración de Empresas y desea cambiarse por afinidad con el desarrollo de software.	2	55.87	\N	2026-07-06 18:38:00+00	4	\N	1	\N	\N	\N
30	CARRERA_PARALELA	Camila Ribera Zabala	224033267	2-2026	2026-07-07	Cursa Administración de Empresas y solicita Ingeniería en Sistemas como carrera paralela.	3	52.28	\N	2026-07-07 15:14:00+00	4	\N	1	\N	\N	\N
31	CARRERA_PARALELA	Tatiana Parada Aguilera	220026058	2-2026	2026-07-08	Cursa Ingeniería Civil y solicita Ingeniería en Sistemas como carrera paralela.	3	60.09	\N	2026-07-08 13:53:00+00	4	\N	1	\N	\N	\N
32	CARRERA_PARALELA	Daniela del Carmen Heredia Roca	221016572	2-2026	2026-07-13	Cursa Ingeniería Industrial y solicita Ingeniería en Sistemas como carrera paralela.	3	48.44	\N	2026-07-13 13:28:00+00	3	\N	1	\N	\N	\N
33	CAMBIO_CARRERA	Dante Miguel Roca Justiniano	225076747	2-2026	2026-07-13	Cursa Ingeniería Electromecánica y desea cambiarse por afinidad con el desarrollo de software.	2	69.76	\N	2026-07-13 16:30:00+00	4	\N	1	\N	\N	\N
34	CAMBIO_RESIDENCIA	Ivana Sofía Limpias Aguilera	223039876	2-2026	2026-07-14	Solicita el cambio de residencia desde Universidad Andina del Sur por motivos laborales.	5	77.60	\N	2026-07-14 17:42:00+00	3	\N	1	\N	\N	\N
35	TRASPASO	Jhonatan Miguel Vaca Peinado	225048978	2-2026	2026-07-15	Solicita el traspaso desde Universidad del Valle Alto por cambio de domicilio familiar.	1	60.28	\N	2026-07-15 13:00:00+00	3	\N	1	\N	\N	\N
36	CARRERA_PARALELA	Jhonatan Céspedes Landívar	224024591	2-2026	2026-07-15	Cursa Ingeniería Civil y solicita Ingeniería en Sistemas como carrera paralela.	3	63.37	\N	2026-07-15 14:13:00+00	3	\N	1	\N	\N	\N
37	CAMBIO_CARRERA	Pablo Andrés Ortiz Terrazas	223090238	2-2026	2026-07-15	Cursa Administración de Empresas y desea cambiarse por afinidad con el desarrollo de software.	2	72.36	\N	2026-07-15 20:16:00+00	3	\N	1	\N	\N	\N
38	CARRERA_PARALELA	Mariana Mamani Franco	222058429	2-2026	2026-07-15	Cursa Ingeniería Química y solicita Ingeniería en Sistemas como carrera paralela.	3	61.96	\N	2026-07-15 20:38:00+00	4	\N	1	\N	\N	\N
22	CAMBIO_CARRERA	Yesenia Belén Limpias Guzmán	220029078	2-2026	2026-06-22	Cursa Ingeniería Química y desea cambiarse por afinidad con el desarrollo de software.	2	71.35	\N	2026-06-22 19:48:00+00	4	\N	2	\N	\N	\N
39	CAMBIO_CARRERA	Ximena Luz Céspedes Landívar	222029845	2-2026	2026-07-16	Cursa Economía y desea cambiarse por afinidad con el desarrollo de software.	2	71.31	\N	2026-07-16 16:14:00+00	4	\N	1	\N	\N	\N
40	CAMBIO_CARRERA	Ignacio Limpias Gutiérrez	224052035	2-2026	2026-07-16	Cursa Contaduría Pública y desea cambiarse por afinidad con el desarrollo de software.	2	67.31	\N	2026-07-16 18:54:00+00	3	\N	1	\N	\N	\N
41	CARRERA_PARALELA	Carolina Limpias Salvatierra	220058432	2-2026	2026-07-16	Cursa Matemáticas y solicita Ingeniería en Sistemas como carrera paralela.	3	87.94	\N	2026-07-16 19:04:00+00	3	\N	1	\N	\N	\N
42	TRASPASO	Ximena Paola Oliva Ortiz	222010145	2-2026	2026-07-17	Solicita el traspaso desde Universidad Pública de Los Llanos por cambio de domicilio familiar.	1	54.22	\N	2026-07-17 15:59:00+00	4	\N	1	\N	\N	\N
43	TRASPASO	Limbert Núñez Tórrez	222045209	2-2026	2026-07-17	Solicita el traspaso desde Universidad Pública de Los Llanos por cambio de domicilio familiar.	1	82.45	\N	2026-07-17 16:06:00+00	3	\N	1	\N	\N	\N
44	CARRERA_PARALELA	Dante Andrés Quiroga Guzmán	220070425	2-2026	2026-07-17	Cursa Ingeniería Industrial y solicita Ingeniería en Sistemas como carrera paralela.	3	83.10	\N	2026-07-17 16:24:00+00	4	\N	1	\N	\N	\N
45	TRASPASO	Denisse Heredia Egüez	223098730	2-2026	2026-07-21	Solicita el traspaso desde Universidad Técnica del Norte Cruceño por cambio de domicilio familiar.	1	82.62	\N	2026-07-21 17:41:00+00	4	\N	1	\N	\N	\N
46	CAMBIO_RESIDENCIA	Fabiola Melgar Franco	221044116	2-2026	2026-07-23	Solicita el cambio de residencia desde Universidad Andina del Sur por motivos laborales.	5	87.38	\N	2026-07-23 15:55:00+00	3	\N	1	\N	\N	\N
47	TRASPASO	Iván David Tórrez Choque	220025672	2-2026	2026-07-24	Solicita el traspaso desde Universidad Pública de Los Llanos por cambio de domicilio familiar.	1	54.31	\N	2026-07-24 17:52:00+00	3	\N	1	\N	\N	\N
48	CAMBIO_RESIDENCIA	Elena Egüez Melgar	224013700	2-2026	2026-07-28	Solicita el cambio de residencia desde Universidad Técnica del Norte Cruceño por motivos laborales.	5	84.04	\N	2026-07-28 14:43:00+00	4	\N	1	\N	\N	\N
49	CAMBIO_RESIDENCIA	Natalia María Terrazas Moreno	221019888	2-2026	2026-07-30	Solicita el cambio de residencia desde Universidad Técnica del Norte Cruceño por motivos laborales.	5	71.24	\N	2026-07-30 14:33:00+00	3	\N	1	\N	\N	\N
50	CASO_ESPECIAL_ACADEMICO	Fabricio Javier Zabala Heredia	221063811	2-2026	2026-08-03	Le faltan estas materias para egresar y una se cruza con el horario normal.	7	59.11	1	2026-08-03 19:54:00+00	3	\N	1	\N	\N	\N
51	CASO_ESPECIAL_ACADEMICO	Gonzalo Encinas Parada	222027775	2-2026	2026-08-10	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	64.91	1	2026-08-10 19:02:00+00	4	\N	1	\N	\N	\N
52	CASO_ESPECIAL_ACADEMICO	Karen Arteaga Saucedo	217087516	2-2026	2026-08-10	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	55.95	1	2026-08-10 20:20:00+00	4	\N	1	\N	\N	\N
53	CASO_ESPECIAL_ACADEMICO	Dante Hurtado Egüez	218064189	2-2026	2026-08-12	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	78.54	1	2026-08-12 15:24:00+00	3	\N	1	\N	\N	\N
54	CASO_ESPECIAL_ACADEMICO	Ramiro Javier Velarde Vaca	217014276	2-2026	2026-08-13	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	59.17	1	2026-08-13 12:36:00+00	3	\N	1	\N	\N	\N
55	CASO_ESPECIAL_ACADEMICO	Yesenia Sofía Oliva Urquiza	219032135	2-2026	2026-08-13	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	71.28	1	2026-08-13 19:08:00+00	3	\N	1	\N	\N	\N
56	CASO_ESPECIAL_ACADEMICO	Pablo Céspedes Mamani	218089468	2-2026	2026-08-17	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	69.09	1	2026-08-17 15:37:00+00	3	\N	1	\N	\N	\N
57	CASO_ESPECIAL_ACADEMICO	Fabricio Hurtado Velarde	222078720	2-2026	2026-08-17	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	50.24	1	2026-08-17 15:50:00+00	4	\N	1	\N	\N	\N
58	CASO_ESPECIAL_ACADEMICO	Fabricio Aguilera Cuéllar	221098552	2-2026	2026-08-17	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	76.03	1	2026-08-17 16:53:00+00	3	\N	1	\N	\N	\N
59	CASO_ESPECIAL_ACADEMICO	Álvaro Miguel Flores Guzmán	219058832	2-2026	2026-08-18	Trabaja en turno diurno y solo puede cursar los grupos nocturnos.	7	63.81	1	2026-08-18 16:54:00+00	3	\N	1	\N	\N	\N
60	CASO_ESPECIAL_ACADEMICO	Mauricio Moreno Ribera	220018130	2-2026	2026-08-18	Le faltan estas materias para egresar y una se cruza con el horario normal.	7	72.90	1	2026-08-18 18:12:00+00	4	\N	1	\N	\N	\N
61	CASO_ESPECIAL_ACADEMICO	Marcos Justiniano Parada	222075700	2-2026	2026-08-19	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	78.13	1	2026-08-19 14:27:00+00	3	\N	1	\N	\N	\N
62	CASO_ESPECIAL_ACADEMICO	Erick Mamani Arteaga	222043192	2-2026	2026-08-19	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	84.64	1	2026-08-19 18:07:00+00	3	\N	1	\N	\N	\N
63	CASO_ESPECIAL_ACADEMICO	Adrián Landívar Mamani	222058446	2-2026	2026-08-20	El sistema no habilitó la inscripción por un prerrequisito aprobado en mesa.	7	64.27	1	2026-08-20 14:21:00+00	3	\N	1	\N	\N	\N
64	EXENCION_CUP_PSA	Carolina Paola Salvatierra Cuéllar	224050318	1-2027	2026-11-09	Profesional titulado que solicita ingresar sin las pruebas de admisión.	4	85.57	\N	2026-11-09 20:34:00+00	4	\N	1	\N	\N	\N
65	EXENCION_CUP_PSA	Tatiana Gutiérrez Salvatierra	225072625	1-2027	2026-11-10	Profesional titulado que solicita ingresar sin las pruebas de admisión.	4	83.35	\N	2026-11-10 12:28:00+00	3	\N	1	\N	\N	\N
66	EXENCION_CUP_PSA	Fabricio Miguel Gutiérrez Salvatierra	223019306	1-2027	2026-11-12	Profesional titulado que solicita ingresar sin las pruebas de admisión.	4	66.37	\N	2026-11-12 15:16:00+00	3	\N	1	\N	\N	\N
67	EXENCION_CUP_PSA	Ivana Yabeta Salvatierra	223011585	1-2027	2026-11-16	Profesional titulado que solicita ingresar sin las pruebas de admisión.	4	83.89	\N	2026-11-16 18:49:00+00	4	\N	1	\N	\N	\N
68	EXENCION_CUP_PSA	Dante Andrés Yabeta Flores	221038663	1-2027	2026-11-23	Profesional titulado que solicita ingresar sin las pruebas de admisión.	4	61.54	\N	2026-11-23 15:18:00+00	3	\N	1	\N	\N	\N
70	CAMBIO_CARRERA	Adrián Luis Landívar Flores	221028386	1-2027	2026-12-01	Cursa Matemáticas y desea cambiarse por afinidad con el desarrollo de software.	2	72.53	\N	2026-12-01 17:38:00+00	3	\N	1	\N	\N	\N
71	CAMBIO_CARRERA_INTERNO	Mauricio Egüez Hurtado	221058902	1-2027	2026-12-02	Cursa Ingeniería Informática y solicita el cambio dentro de la facultad.	6	50.52	\N	2026-12-02 12:19:00+00	3	\N	1	\N	\N	\N
72	CAMBIO_CARRERA	Fabiola del Carmen Zabala Vaca	222019513	1-2027	2026-12-02	Cursa Ingeniería Electromecánica y desea cambiarse por afinidad con el desarrollo de software.	2	67.38	\N	2026-12-02 14:48:00+00	4	\N	1	\N	\N	\N
73	CAMBIO_CARRERA	Erick Saucedo Yabeta	223023652	1-2027	2026-12-03	Cursa Ingeniería Industrial y desea cambiarse por afinidad con el desarrollo de software.	2	75.27	\N	2026-12-03 13:10:00+00	4	\N	1	\N	\N	\N
74	CAMBIO_CARRERA	Cristian Andrés Flores Cuéllar	223032182	1-2027	2026-12-04	Cursa Matemáticas y desea cambiarse por afinidad con el desarrollo de software.	2	82.19	\N	2026-12-04 17:36:00+00	3	\N	1	\N	\N	\N
75	CAMBIO_CARRERA_INTERNO	Hernán Zabala Ortiz	221021430	1-2027	2026-12-07	Cursa Ingeniería Informática y solicita el cambio dentro de la facultad.	6	82.01	\N	2026-12-07 12:24:00+00	3	\N	1	\N	\N	\N
76	CAMBIO_CARRERA	Wálter David Barbery Melgar	223048548	1-2027	2026-12-07	Cursa Ingeniería Electromecánica y desea cambiarse por afinidad con el desarrollo de software.	2	86.73	\N	2026-12-07 12:34:00+00	4	\N	1	\N	\N	\N
77	CAMBIO_CARRERA	Valeria Guzmán Mamani	223029272	1-2027	2026-12-07	Cursa Administración de Empresas y desea cambiarse por afinidad con el desarrollo de software.	2	63.79	\N	2026-12-07 14:01:00+00	3	\N	1	\N	\N	\N
78	CAMBIO_CARRERA	Adrián José Salvatierra Ortiz	220066820	1-2027	2026-12-07	Cursa Ingeniería Civil y desea cambiarse por afinidad con el desarrollo de software.	2	54.48	\N	2026-12-07 15:47:00+00	3	\N	1	\N	\N	\N
79	CAMBIO_CARRERA	Marcos Limpias Encinas	222070860	1-2027	2026-12-07	Cursa Administración de Empresas y desea cambiarse por afinidad con el desarrollo de software.	2	58.19	\N	2026-12-07 18:26:00+00	4	\N	1	\N	\N	\N
80	CAMBIO_CARRERA_INTERNO	Bruno Núñez Choque	220051896	1-2027	2026-12-07	Cursa Ingeniería Informática y solicita el cambio dentro de la facultad.	6	60.03	\N	2026-12-07 18:41:00+00	4	\N	1	\N	\N	\N
81	CAMBIO_CARRERA_INTERNO	Valeria María Ribera Durán	221048077	1-2027	2026-12-08	Cursa Ingeniería Informática y solicita el cambio dentro de la facultad.	6	58.76	\N	2026-12-08 13:04:00+00	3	\N	1	\N	\N	\N
82	CAMBIO_CARRERA_INTERNO	Iván Javier Saucedo Cuéllar	225024245	1-2027	2026-12-09	Cursa Ingeniería Informática y solicita el cambio dentro de la facultad.	6	80.44	\N	2026-12-09 15:45:00+00	3	\N	1	\N	\N	\N
83	CAMBIO_CARRERA	Erick David Ibáñez Landívar	222027369	1-2027	2026-12-10	Cursa Ingeniería Electromecánica y desea cambiarse por afinidad con el desarrollo de software.	2	88.72	\N	2026-12-10 16:01:00+00	4	\N	1	\N	\N	\N
84	CAMBIO_CARRERA	Bruno Rafael Vaca Hurtado	222093020	1-2027	2026-12-10	Cursa Administración de Empresas y desea cambiarse por afinidad con el desarrollo de software.	2	55.21	\N	2026-12-10 19:38:00+00	4	\N	1	\N	\N	\N
69	CAMBIO_CARRERA	Patricia Sofía Franco Heredia	221078081	1-2027	2026-12-01	Cursa Ingeniería Industrial y desea cambiarse por afinidad con el desarrollo de software.	2	80.79	\N	2026-12-01 14:53:00+00	3	\N	2	2026-12-11 21:00:00+00	1	El estudiante presentó dos veces la misma solicitud.
\.


--
-- Data for Name: solicitud_actuacion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.solicitud_actuacion (id, solicitud_id, tipo, fecha_evento, descripcion, unidad_externa, resultado_comunicado, derivacion_id, adjunto_id, correspondencia_id, registrado_en, registrado_por_id) FROM stdin;
1	1	REGISTRO	2026-02-05	\N	\N	\N	\N	\N	\N	2026-02-05 16:13:00+00	3
2	1	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-05 16:14:00+00	3
3	2	REGISTRO	2026-02-09	\N	\N	\N	\N	\N	\N	2026-02-09 12:39:00+00	3
4	2	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	1	\N	2026-02-09 12:41:00+00	3
5	2	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-09 12:44:00+00	3
6	3	REGISTRO	2026-02-09	\N	\N	\N	\N	\N	\N	2026-02-09 14:16:00+00	4
7	3	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	2	\N	2026-02-09 14:19:00+00	4
8	3	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-02-09 14:22:00+00	4
9	4	REGISTRO	2026-02-09	\N	\N	\N	\N	\N	\N	2026-02-09 19:43:00+00	3
10	4	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	3	\N	2026-02-09 19:46:00+00	3
11	4	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-09 19:48:00+00	3
12	5	REGISTRO	2026-02-09	\N	\N	\N	\N	\N	\N	2026-02-09 21:20:00+00	3
13	5	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	4	\N	2026-02-09 21:23:00+00	3
14	5	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-02-09 21:24:00+00	3
15	6	REGISTRO	2026-02-13	\N	\N	\N	\N	\N	\N	2026-02-13 14:57:00+00	4
16	6	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-13 15:01:00+00	4
17	7	REGISTRO	2026-02-16	\N	\N	\N	\N	\N	\N	2026-02-16 20:33:00+00	4
18	7	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-16 20:34:00+00	4
19	8	REGISTRO	2026-02-17	\N	\N	\N	\N	\N	\N	2026-02-17 19:48:00+00	4
20	8	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-17 19:52:00+00	4
21	9	REGISTRO	2026-02-19	\N	\N	\N	\N	\N	\N	2026-02-19 17:08:00+00	3
22	9	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	5	\N	2026-02-19 17:10:00+00	3
23	9	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-19 17:11:00+00	3
24	1	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-02-23 12:02:00+00	2
25	2	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-02-23 12:02:00+00	2
26	3	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-02-23 12:02:00+00	2
27	4	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-02-23 12:02:00+00	2
28	5	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-02-23 12:02:00+00	2
29	6	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-02-23 12:02:00+00	2
30	7	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-02-23 12:02:00+00	2
31	8	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-02-23 12:02:00+00	2
32	9	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-02-23 12:02:00+00	2
33	10	REGISTRO	2026-02-23	\N	\N	\N	\N	\N	\N	2026-02-23 13:32:00+00	4
34	10	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	6	\N	2026-02-23 13:36:00+00	4
35	10	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-23 13:38:00+00	4
36	11	REGISTRO	2026-02-24	\N	\N	\N	\N	\N	\N	2026-02-24 15:02:00+00	4
37	11	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	7	\N	2026-02-24 15:06:00+00	4
38	11	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-24 15:10:00+00	4
39	5	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-02-24 15:31:00+00	3
40	12	REGISTRO	2026-02-24	\N	\N	\N	\N	\N	\N	2026-02-24 19:57:00+00	3
41	12	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	8	\N	2026-02-24 20:00:00+00	3
42	12	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-24 20:01:00+00	3
43	3	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-02-24 20:10:00+00	3
44	9	DERIVACION_EXTERNA	2026-02-25	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-02-25 16:01:00+00	2
45	2	DERIVACION_EXTERNA	2026-02-25	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-02-25 17:06:00+00	2
46	4	DERIVACION_EXTERNA	2026-02-25	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-02-25 17:41:00+00	2
47	7	OBSERVACION	2026-02-25	Presenta un promedio superior al referencial.	\N	\N	\N	\N	\N	2026-02-25 17:45:00+00	2
48	13	REGISTRO	2026-02-25	\N	\N	\N	\N	\N	\N	2026-02-25 18:12:00+00	4
49	13	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	9	\N	2026-02-25 18:13:00+00	4
50	13	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-25 18:16:00+00	4
51	5	DERIVACION_EXTERNA	2026-02-25	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-02-25 20:17:00+00	2
52	3	DERIVACION_EXTERNA	2026-02-25	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-02-25 20:36:00+00	2
53	14	REGISTRO	2026-02-26	\N	\N	\N	\N	\N	\N	2026-02-26 16:04:00+00	4
54	14	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	10	\N	2026-02-26 16:08:00+00	4
55	14	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-02-26 16:10:00+00	4
56	15	REGISTRO	2026-02-26	\N	\N	\N	\N	\N	\N	2026-02-26 19:31:00+00	3
57	15	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	11	\N	2026-02-26 19:33:00+00	3
58	15	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-02-26 19:35:00+00	3
59	16	REGISTRO	2026-02-27	\N	\N	\N	\N	\N	\N	2026-02-27 18:00:00+00	3
60	16	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	12	\N	2026-02-27 18:01:00+00	3
61	16	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-02-27 18:04:00+00	3
62	2	RESPUESTA_EXTERNA	2026-03-02	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	45	\N	\N	2026-03-02 12:04:00+00	3
63	17	REGISTRO	2026-03-02	\N	\N	\N	\N	\N	\N	2026-03-02 13:46:00+00	3
64	17	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	13	\N	2026-03-02 13:48:00+00	3
65	17	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-03-02 13:50:00+00	3
66	3	RESPUESTA_EXTERNA	2026-03-02	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	52	\N	\N	2026-03-02 14:04:00+00	3
67	5	RESPUESTA_EXTERNA	2026-03-02	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	51	\N	\N	2026-03-02 14:16:00+00	3
68	4	RESPUESTA_EXTERNA	2026-03-02	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	46	\N	\N	2026-03-02 18:04:00+00	3
69	18	REGISTRO	2026-03-02	\N	\N	\N	\N	\N	\N	2026-03-02 18:46:00+00	4
70	18	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	14	\N	2026-03-02 18:49:00+00	4
71	18	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-03-02 18:53:00+00	4
72	9	RESPUESTA_EXTERNA	2026-03-02	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	44	\N	\N	2026-03-02 19:36:00+00	3
73	19	REGISTRO	2026-03-02	\N	\N	\N	\N	\N	\N	2026-03-02 20:11:00+00	4
74	19	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	15	\N	2026-03-02 20:13:00+00	4
75	19	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-03-02 20:17:00+00	4
76	20	REGISTRO	2026-03-04	\N	\N	\N	\N	\N	\N	2026-03-04 17:20:00+00	3
77	20	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	16	\N	2026-03-04 17:21:00+00	3
78	20	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-03-04 17:22:00+00	3
79	5	DETERMINACION	2026-03-05	\N	\N	\N	\N	\N	\N	2026-03-05 13:39:00+00	1
80	7	DETERMINACION	2026-03-05	\N	\N	\N	\N	\N	\N	2026-03-05 17:23:00+00	1
81	3	DETERMINACION	2026-03-05	\N	\N	\N	\N	\N	\N	2026-03-05 18:24:00+00	1
82	2	DETERMINACION	2026-03-06	No alcanza el porcentaje de materias aprobadas que pide el trámite.	\N	\N	\N	\N	\N	2026-03-06 13:13:00+00	1
83	1	DETERMINACION	2026-03-06	Falta aclarar la diferencia entre el histórico y la boleta.	\N	\N	\N	\N	\N	2026-03-06 17:03:00+00	1
84	8	DETERMINACION	2026-03-06	\N	\N	\N	\N	\N	\N	2026-03-06 20:55:00+00	1
85	10	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
86	11	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
87	12	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
88	13	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
89	14	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
90	15	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
91	16	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
92	17	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
93	18	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
94	19	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
95	20	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-03-09 12:02:00+00	2
96	9	DETERMINACION	2026-03-09	\N	\N	\N	\N	\N	\N	2026-03-09 13:25:00+00	1
97	6	DETERMINACION	2026-03-09	\N	\N	\N	\N	\N	\N	2026-03-09 18:40:00+00	1
98	4	DETERMINACION	2026-03-09	\N	\N	\N	\N	\N	\N	2026-03-09 20:11:00+00	1
99	17	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-03-10 14:20:00+00	3
100	16	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-03-10 14:53:00+00	3
101	15	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-03-10 16:34:00+00	3
102	10	OBSERVACION	2026-03-11	Se revisó el histórico académico con Coordinación.	\N	\N	\N	\N	\N	2026-03-11 12:53:00+00	2
103	19	OBSERVACION	2026-03-11	Se citó al estudiante para aclarar el orden de las materias.	\N	\N	\N	\N	\N	2026-03-11 16:39:00+00	2
104	20	OBSERVACION	2026-03-11	Presenta un promedio superior al referencial.	\N	\N	\N	\N	\N	2026-03-11 18:29:00+00	2
105	14	OBSERVACION	2026-03-11	Se revisó el histórico académico con Coordinación.	\N	\N	\N	\N	\N	2026-03-11 18:41:00+00	2
106	1	DETERMINACION	2026-03-11	Presentó el histórico corregido.	\N	\N	\N	\N	\N	2026-03-11 20:35:00+00	1
107	4	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-03-17 14:45:00+00	2
108	2	FINALIZACION	\N	Se notificó el rechazo al estudiante.	\N	\N	\N	\N	\N	2026-03-17 18:30:00+00	2
109	5	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-03-17 20:24:00+00	2
110	6	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-03-18 18:27:00+00	2
111	14	DETERMINACION	2026-03-19	\N	\N	\N	\N	\N	\N	2026-03-19 12:43:00+00	1
112	10	DETERMINACION	2026-03-19	\N	\N	\N	\N	\N	\N	2026-03-19 12:45:00+00	1
113	19	DETERMINACION	2026-03-19	\N	\N	\N	\N	\N	\N	2026-03-19 14:31:00+00	1
114	9	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-03-19 17:40:00+00	2
115	20	DETERMINACION	2026-03-19	\N	\N	\N	\N	\N	\N	2026-03-19 19:12:00+00	1
116	1	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-03-20 12:01:00+00	2
117	17	DETERMINACION	2026-03-20	No alcanza el porcentaje de materias aprobadas que pide el trámite.	\N	\N	\N	\N	\N	2026-03-20 12:16:00+00	1
118	11	DETERMINACION	2026-03-20	No alcanza el porcentaje de materias aprobadas que pide el trámite.	\N	\N	\N	\N	\N	2026-03-20 13:14:00+00	1
119	13	DETERMINACION	2026-03-20	\N	\N	\N	\N	\N	\N	2026-03-20 13:56:00+00	1
120	7	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-03-20 16:45:00+00	2
121	16	DETERMINACION	2026-03-20	Falta aclarar la diferencia entre el histórico y la boleta.	\N	\N	\N	\N	\N	2026-03-20 17:13:00+00	1
122	12	DETERMINACION	2026-03-23	\N	\N	\N	\N	\N	\N	2026-03-23 14:35:00+00	1
123	15	DETERMINACION	2026-03-23	\N	\N	\N	\N	\N	\N	2026-03-23 20:14:00+00	1
124	18	DETERMINACION	2026-03-23	\N	\N	\N	\N	\N	\N	2026-03-23 20:19:00+00	1
125	16	DETERMINACION	2026-03-25	Presentó el histórico corregido.	\N	\N	\N	\N	\N	2026-03-25 19:25:00+00	1
126	10	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-03-31 12:25:00+00	2
127	11	FINALIZACION	\N	Se notificó el rechazo al estudiante.	\N	\N	\N	\N	\N	2026-03-31 15:08:00+00	2
128	12	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-03-31 15:49:00+00	2
129	18	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-04-01 13:22:00+00	2
130	19	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-04-01 13:40:00+00	2
131	17	FINALIZACION	\N	Se notificó el rechazo al estudiante.	\N	\N	\N	\N	\N	2026-04-02 12:50:00+00	2
132	15	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-04-02 20:22:00+00	2
133	16	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-04-03 15:20:00+00	2
134	20	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-04-03 16:10:00+00	2
135	21	REGISTRO	2026-06-22	\N	\N	\N	\N	\N	\N	2026-06-22 17:34:00+00	4
136	21	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	17	\N	2026-06-22 17:38:00+00	4
137	21	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-06-22 17:39:00+00	4
138	22	REGISTRO	2026-06-22	\N	\N	\N	\N	\N	\N	2026-06-22 19:48:00+00	4
139	22	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	18	\N	2026-06-22 19:50:00+00	4
140	22	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-06-22 19:54:00+00	4
141	23	REGISTRO	2026-06-29	\N	\N	\N	\N	\N	\N	2026-06-29 16:21:00+00	4
142	23	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	19	\N	2026-06-29 16:23:00+00	4
143	23	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-06-29 16:25:00+00	4
144	24	REGISTRO	2026-06-29	\N	\N	\N	\N	\N	\N	2026-06-29 17:07:00+00	3
145	24	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-06-29 17:11:00+00	3
146	25	REGISTRO	2026-07-02	\N	\N	\N	\N	\N	\N	2026-07-02 13:56:00+00	3
147	25	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-02 13:58:00+00	3
148	26	REGISTRO	2026-07-03	\N	\N	\N	\N	\N	\N	2026-07-03 15:46:00+00	3
149	26	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	20	\N	2026-07-03 15:50:00+00	3
150	26	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-03 15:52:00+00	3
151	27	REGISTRO	2026-07-03	\N	\N	\N	\N	\N	\N	2026-07-03 15:58:00+00	4
152	27	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	21	\N	2026-07-03 16:00:00+00	4
153	27	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-07-03 16:03:00+00	4
154	28	REGISTRO	2026-07-06	\N	\N	\N	\N	\N	\N	2026-07-06 16:30:00+00	3
155	28	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-06 16:33:00+00	3
156	29	REGISTRO	2026-07-06	\N	\N	\N	\N	\N	\N	2026-07-06 18:38:00+00	4
157	29	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	22	\N	2026-07-06 18:41:00+00	4
158	29	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-06 18:43:00+00	4
159	30	REGISTRO	2026-07-07	\N	\N	\N	\N	\N	\N	2026-07-07 15:14:00+00	4
160	30	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-07-07 15:18:00+00	4
161	31	REGISTRO	2026-07-08	\N	\N	\N	\N	\N	\N	2026-07-08 13:53:00+00	4
162	31	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-08 13:56:00+00	4
163	32	REGISTRO	2026-07-13	\N	\N	\N	\N	\N	\N	2026-07-13 13:28:00+00	3
164	32	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	23	\N	2026-07-13 13:30:00+00	3
165	32	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-13 13:33:00+00	3
166	33	REGISTRO	2026-07-13	\N	\N	\N	\N	\N	\N	2026-07-13 16:30:00+00	4
167	33	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-13 16:31:00+00	4
168	34	REGISTRO	2026-07-14	\N	\N	\N	\N	\N	\N	2026-07-14 17:42:00+00	3
169	34	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-07-14 17:46:00+00	3
170	35	REGISTRO	2026-07-15	\N	\N	\N	\N	\N	\N	2026-07-15 13:00:00+00	3
171	35	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	24	\N	2026-07-15 13:03:00+00	3
172	35	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-07-15 13:04:00+00	3
173	36	REGISTRO	2026-07-15	\N	\N	\N	\N	\N	\N	2026-07-15 14:13:00+00	3
174	36	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	25	\N	2026-07-15 14:17:00+00	3
175	36	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-15 14:18:00+00	3
176	37	REGISTRO	2026-07-15	\N	\N	\N	\N	\N	\N	2026-07-15 20:16:00+00	3
177	37	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-15 20:20:00+00	3
178	38	REGISTRO	2026-07-15	\N	\N	\N	\N	\N	\N	2026-07-15 20:38:00+00	4
179	38	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	26	\N	2026-07-15 20:40:00+00	4
180	38	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-15 20:42:00+00	4
181	22	CORRECCION	\N	Error de digitación en el promedio.	\N	\N	\N	\N	\N	2026-07-16 12:37:00+00	3
182	39	REGISTRO	2026-07-16	\N	\N	\N	\N	\N	\N	2026-07-16 16:14:00+00	4
183	39	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-16 16:17:00+00	4
184	40	REGISTRO	2026-07-16	\N	\N	\N	\N	\N	\N	2026-07-16 18:54:00+00	3
185	40	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	27	\N	2026-07-16 18:58:00+00	3
186	40	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-16 19:02:00+00	3
187	41	REGISTRO	2026-07-16	\N	\N	\N	\N	\N	\N	2026-07-16 19:04:00+00	3
188	41	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	28	\N	2026-07-16 19:05:00+00	3
189	41	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-16 19:06:00+00	3
190	42	REGISTRO	2026-07-17	\N	\N	\N	\N	\N	\N	2026-07-17 15:59:00+00	4
191	42	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-07-17 16:02:00+00	4
192	43	REGISTRO	2026-07-17	\N	\N	\N	\N	\N	\N	2026-07-17 16:06:00+00	3
193	43	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-07-17 16:08:00+00	3
194	44	REGISTRO	2026-07-17	\N	\N	\N	\N	\N	\N	2026-07-17 16:24:00+00	4
195	44	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-17 16:25:00+00	4
196	21	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
197	22	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
198	23	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
199	24	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
200	25	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
201	26	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
202	27	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
203	28	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
204	29	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
205	33	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
206	37	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
207	39	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
208	40	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-20 12:02:00+00	2
209	27	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-07-21 13:12:00+00	3
210	22	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-07-21 15:43:00+00	3
211	45	REGISTRO	2026-07-21	\N	\N	\N	\N	\N	\N	2026-07-21 17:41:00+00	4
212	45	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	29	\N	2026-07-21 17:44:00+00	4
213	45	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-07-21 17:48:00+00	4
214	21	DERIVACION_EXTERNA	2026-07-22	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-22 12:56:00+00	2
215	23	DERIVACION_EXTERNA	2026-07-22	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-22 13:26:00+00	2
216	24	OBSERVACION	2026-07-22	Se revisó el histórico académico con Coordinación.	\N	\N	\N	\N	\N	2026-07-22 16:46:00+00	2
217	28	OBSERVACION	2026-07-22	Se revisó el histórico académico con Coordinación.	\N	\N	\N	\N	\N	2026-07-22 18:26:00+00	2
218	27	DERIVACION_EXTERNA	2026-07-22	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-22 18:54:00+00	2
219	40	DERIVACION_EXTERNA	2026-07-22	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-22 19:02:00+00	2
220	29	DERIVACION_EXTERNA	2026-07-22	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-22 19:40:00+00	2
221	26	DERIVACION_EXTERNA	2026-07-22	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-22 19:54:00+00	2
222	22	DERIVACION_EXTERNA	2026-07-22	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-22 20:52:00+00	2
223	46	REGISTRO	2026-07-23	\N	\N	\N	\N	\N	\N	2026-07-23 15:55:00+00	3
224	46	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	30	\N	2026-07-23 15:59:00+00	3
225	46	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-23 16:00:00+00	3
226	47	REGISTRO	2026-07-24	\N	\N	\N	\N	\N	\N	2026-07-24 17:52:00+00	3
227	47	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	31	\N	2026-07-24 17:53:00+00	3
228	47	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-07-24 17:56:00+00	3
229	30	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-27 12:02:00+00	2
230	31	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-27 12:02:00+00	2
231	32	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-27 12:02:00+00	2
232	36	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-27 12:02:00+00	2
233	38	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-27 12:02:00+00	2
234	41	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-27 12:02:00+00	2
235	44	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-07-27 12:02:00+00	2
236	26	RESPUESTA_EXTERNA	2026-07-27	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	221	\N	\N	2026-07-27 12:39:00+00	3
237	23	RESPUESTA_EXTERNA	2026-07-27	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	215	\N	\N	2026-07-27 12:55:00+00	3
238	40	RESPUESTA_EXTERNA	2026-07-27	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	219	\N	\N	2026-07-27 14:53:00+00	3
239	21	RESPUESTA_EXTERNA	2026-07-27	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	214	\N	\N	2026-07-27 15:50:00+00	3
240	27	RESPUESTA_EXTERNA	2026-07-27	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	218	\N	\N	2026-07-27 16:06:00+00	3
241	29	RESPUESTA_EXTERNA	2026-07-27	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	220	\N	\N	2026-07-27 16:29:00+00	3
242	22	RESPUESTA_EXTERNA	2026-07-27	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	222	\N	\N	2026-07-27 18:29:00+00	3
243	48	REGISTRO	2026-07-28	\N	\N	\N	\N	\N	\N	2026-07-28 14:43:00+00	4
244	48	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-28 14:44:00+00	4
245	30	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-07-28 17:34:00+00	3
246	32	DERIVACION_EXTERNA	2026-07-29	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-29 12:20:00+00	2
247	41	DERIVACION_EXTERNA	2026-07-29	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-29 17:00:00+00	2
248	36	DERIVACION_EXTERNA	2026-07-29	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-29 19:27:00+00	2
249	30	OBSERVACION	2026-07-29	Se citó al estudiante para aclarar el orden de las materias.	\N	\N	\N	\N	\N	2026-07-29 20:28:00+00	2
250	38	DERIVACION_EXTERNA	2026-07-29	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-07-29 20:33:00+00	2
251	28	DETERMINACION	2026-07-30	\N	\N	\N	\N	\N	\N	2026-07-30 12:05:00+00	1
252	21	DETERMINACION	2026-07-30	\N	\N	\N	\N	\N	\N	2026-07-30 14:18:00+00	1
253	49	REGISTRO	2026-07-30	\N	\N	\N	\N	\N	\N	2026-07-30 14:33:00+00	3
254	49	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	32	\N	2026-07-30 14:35:00+00	3
255	49	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-07-30 14:36:00+00	3
256	27	DETERMINACION	2026-07-30	\N	\N	\N	\N	\N	\N	2026-07-30 15:25:00+00	1
257	29	DETERMINACION	2026-07-30	\N	\N	\N	\N	\N	\N	2026-07-30 18:08:00+00	1
258	24	DETERMINACION	2026-07-30	\N	\N	\N	\N	\N	\N	2026-07-30 19:54:00+00	1
259	37	DETERMINACION	2026-07-31	Falta aclarar la diferencia entre el histórico y la boleta.	\N	\N	\N	\N	\N	2026-07-31 13:26:00+00	1
260	40	DETERMINACION	2026-07-31	No alcanza el porcentaje de materias aprobadas que pide el trámite.	\N	\N	\N	\N	\N	2026-07-31 15:05:00+00	1
261	39	DETERMINACION	2026-07-31	\N	\N	\N	\N	\N	\N	2026-07-31 15:47:00+00	1
262	22	DETERMINACION	2026-07-31	Las materias solicitadas dejan huecos en la malla.	\N	\N	\N	\N	\N	2026-07-31 17:16:00+00	1
263	35	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-03 12:02:00+00	2
264	42	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-03 12:02:00+00	2
265	43	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-03 12:02:00+00	2
266	45	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-03 12:02:00+00	2
267	47	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-03 12:02:00+00	2
268	34	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-03 12:04:00+00	2
269	46	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-03 12:04:00+00	2
270	48	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-03 12:04:00+00	2
271	49	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-03 12:04:00+00	2
272	25	DETERMINACION	2026-08-03	\N	\N	\N	\N	\N	\N	2026-08-03 12:24:00+00	1
273	36	RESPUESTA_EXTERNA	2026-08-03	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	248	\N	\N	2026-08-03 14:41:00+00	3
274	41	RESPUESTA_EXTERNA	2026-08-03	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	247	\N	\N	2026-08-03 17:07:00+00	3
275	33	DETERMINACION	2026-08-03	\N	\N	\N	\N	\N	\N	2026-08-03 18:09:00+00	1
276	38	RESPUESTA_EXTERNA	2026-08-03	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	250	\N	\N	2026-08-03 18:43:00+00	3
277	32	RESPUESTA_EXTERNA	2026-08-03	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	246	\N	\N	2026-08-03 19:00:00+00	3
278	26	DETERMINACION	2026-08-03	\N	\N	\N	\N	\N	\N	2026-08-03 19:01:00+00	1
279	50	REGISTRO	2026-08-03	\N	\N	\N	\N	\N	\N	2026-08-03 19:54:00+00	3
280	50	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	33	\N	2026-08-03 19:56:00+00	3
281	50	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-08-03 19:58:00+00	3
282	23	DETERMINACION	2026-08-03	\N	\N	\N	\N	\N	\N	2026-08-03 20:23:00+00	1
283	47	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-04 12:24:00+00	3
284	42	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-04 14:23:00+00	3
285	45	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-04 15:30:00+00	3
286	35	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-04 17:31:00+00	3
287	43	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-04 19:51:00+00	3
288	34	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-04 20:11:00+00	3
289	46	DERIVACION_EXTERNA	2026-08-05	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-08-05 12:55:00+00	2
290	45	DERIVACION_EXTERNA	2026-08-05	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-08-05 14:19:00+00	2
291	37	DETERMINACION	2026-08-05	Presentó el histórico corregido.	\N	\N	\N	\N	\N	2026-08-05 15:53:00+00	1
292	34	OBSERVACION	2026-08-05	Presenta un promedio superior al referencial.	\N	\N	\N	\N	\N	2026-08-05 17:38:00+00	2
293	35	DERIVACION_EXTERNA	2026-08-05	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-08-05 18:15:00+00	2
294	47	DERIVACION_EXTERNA	2026-08-05	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-08-05 19:47:00+00	2
295	43	OBSERVACION	2026-08-05	Se revisó el histórico académico con Coordinación.	\N	\N	\N	\N	\N	2026-08-05 20:30:00+00	2
296	49	DERIVACION_EXTERNA	2026-08-05	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-08-05 20:33:00+00	2
297	32	DETERMINACION	2026-08-06	\N	\N	\N	\N	\N	\N	2026-08-06 13:07:00+00	1
298	30	DETERMINACION	2026-08-06	\N	\N	\N	\N	\N	\N	2026-08-06 14:35:00+00	1
299	36	DETERMINACION	2026-08-06	\N	\N	\N	\N	\N	\N	2026-08-06 19:00:00+00	1
300	38	DETERMINACION	2026-08-07	Las materias solicitadas dejan huecos en la malla.	\N	\N	\N	\N	\N	2026-08-07 16:52:00+00	1
301	31	DETERMINACION	2026-08-07	\N	\N	\N	\N	\N	\N	2026-08-07 20:43:00+00	1
302	44	DETERMINACION	2026-08-10	\N	\N	\N	\N	\N	\N	2026-08-10 13:56:00+00	1
303	45	RESPUESTA_EXTERNA	2026-08-10	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	290	\N	\N	2026-08-10 14:01:00+00	3
304	46	RESPUESTA_EXTERNA	2026-08-10	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	289	\N	\N	2026-08-10 14:31:00+00	3
305	41	DETERMINACION	2026-08-10	\N	\N	\N	\N	\N	\N	2026-08-10 14:57:00+00	1
306	49	RESPUESTA_EXTERNA	2026-08-10	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	296	\N	\N	2026-08-10 15:08:00+00	3
307	47	RESPUESTA_EXTERNA	2026-08-10	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	294	\N	\N	2026-08-10 15:15:00+00	3
308	35	RESPUESTA_EXTERNA	2026-08-10	El expediente no tiene observaciones.	Registro y Admisiones	Habilitado	293	\N	\N	2026-08-10 15:23:00+00	3
309	51	REGISTRO	2026-08-10	\N	\N	\N	\N	\N	\N	2026-08-10 19:02:00+00	4
310	51	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	34	\N	2026-08-10 19:03:00+00	4
311	51	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-08-10 19:07:00+00	4
312	52	REGISTRO	2026-08-10	\N	\N	\N	\N	\N	\N	2026-08-10 20:20:00+00	4
313	52	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	35	\N	2026-08-10 20:21:00+00	4
314	52	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-08-10 20:25:00+00	4
315	21	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-11 12:00:00+00	2
316	29	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-11 14:14:00+00	2
317	26	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-11 16:01:00+00	2
318	22	FINALIZACION	\N	Se notificó el rechazo al estudiante.	\N	\N	\N	\N	\N	2026-08-11 16:14:00+00	2
319	28	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-12 14:46:00+00	2
320	53	REGISTRO	2026-08-12	\N	\N	\N	\N	\N	\N	2026-08-12 15:24:00+00	3
321	53	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	36	\N	2026-08-12 15:25:00+00	3
322	53	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-08-12 15:29:00+00	3
323	25	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-12 20:02:00+00	2
324	49	DETERMINACION	2026-08-13	\N	\N	\N	\N	\N	\N	2026-08-13 12:18:00+00	1
325	34	DETERMINACION	2026-08-13	\N	\N	\N	\N	\N	\N	2026-08-13 12:22:00+00	1
326	54	REGISTRO	2026-08-13	\N	\N	\N	\N	\N	\N	2026-08-13 12:36:00+00	3
327	54	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	37	\N	2026-08-13 12:40:00+00	3
328	54	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-08-13 12:42:00+00	3
329	43	DETERMINACION	2026-08-13	\N	\N	\N	\N	\N	\N	2026-08-13 12:46:00+00	1
330	40	FINALIZACION	\N	Se notificó el rechazo al estudiante.	\N	\N	\N	\N	\N	2026-08-13 15:29:00+00	2
331	35	DETERMINACION	2026-08-13	\N	\N	\N	\N	\N	\N	2026-08-13 15:53:00+00	1
332	55	REGISTRO	2026-08-13	\N	\N	\N	\N	\N	\N	2026-08-13 19:08:00+00	3
333	55	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	38	\N	2026-08-13 19:11:00+00	3
334	55	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-08-13 19:13:00+00	3
335	23	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-13 20:06:00+00	2
336	24	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-14 13:45:00+00	2
337	42	DETERMINACION	2026-08-14	\N	\N	\N	\N	\N	\N	2026-08-14 14:18:00+00	1
338	47	DETERMINACION	2026-08-14	Las materias solicitadas dejan huecos en la malla.	\N	\N	\N	\N	\N	2026-08-14 15:59:00+00	1
339	37	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-14 18:10:00+00	2
340	48	DETERMINACION	2026-08-14	\N	\N	\N	\N	\N	\N	2026-08-14 18:58:00+00	1
341	45	DETERMINACION	2026-08-17	\N	\N	\N	\N	\N	\N	2026-08-17 13:33:00+00	1
342	56	REGISTRO	2026-08-17	\N	\N	\N	\N	\N	\N	2026-08-17 15:37:00+00	3
343	56	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	39	\N	2026-08-17 15:41:00+00	3
344	56	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-08-17 15:43:00+00	3
345	46	DETERMINACION	2026-08-17	\N	\N	\N	\N	\N	\N	2026-08-17 15:47:00+00	1
346	57	REGISTRO	2026-08-17	\N	\N	\N	\N	\N	\N	2026-08-17 15:50:00+00	4
347	57	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	40	\N	2026-08-17 15:54:00+00	4
348	57	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-08-17 15:55:00+00	4
349	58	REGISTRO	2026-08-17	\N	\N	\N	\N	\N	\N	2026-08-17 16:53:00+00	3
350	58	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	41	\N	2026-08-17 16:57:00+00	3
351	58	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-08-17 17:00:00+00	3
352	38	FINALIZACION	\N	Se notificó el rechazo al estudiante.	\N	\N	\N	\N	\N	2026-08-18 12:47:00+00	2
353	59	REGISTRO	2026-08-18	\N	\N	\N	\N	\N	\N	2026-08-18 16:54:00+00	3
354	59	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	42	\N	2026-08-18 16:56:00+00	3
355	59	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-08-18 17:00:00+00	3
356	60	REGISTRO	2026-08-18	\N	\N	\N	\N	\N	\N	2026-08-18 18:12:00+00	4
357	60	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	43	\N	2026-08-18 18:16:00+00	4
358	60	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-08-18 18:17:00+00	4
359	32	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-18 18:50:00+00	2
360	61	REGISTRO	2026-08-19	\N	\N	\N	\N	\N	\N	2026-08-19 14:27:00+00	3
361	61	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	44	\N	2026-08-19 14:30:00+00	3
362	61	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-08-19 14:31:00+00	3
363	44	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-19 16:07:00+00	2
364	62	REGISTRO	2026-08-19	\N	\N	\N	\N	\N	\N	2026-08-19 18:07:00+00	3
365	62	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	45	\N	2026-08-19 18:10:00+00	3
366	62	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-08-19 18:11:00+00	3
367	63	REGISTRO	2026-08-20	\N	\N	\N	\N	\N	\N	2026-08-20 14:21:00+00	3
368	63	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	46	\N	2026-08-20 14:22:00+00	3
369	63	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-08-20 14:25:00+00	3
370	41	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-20 16:40:00+00	2
371	30	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-21 20:44:00+00	2
372	50	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
373	51	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
374	52	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
375	53	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
376	54	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
377	55	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
378	56	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
379	57	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
380	58	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
381	59	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
382	60	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
383	61	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
384	62	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
385	63	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-08-24 12:02:00+00	2
386	59	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-25 13:37:00+00	3
387	58	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-25 13:41:00+00	3
388	35	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-25 13:44:00+00	2
389	52	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-25 17:48:00+00	3
390	49	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-25 18:05:00+00	2
391	60	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-25 18:11:00+00	3
392	53	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-08-25 18:49:00+00	3
393	47	FINALIZACION	\N	Se notificó el rechazo al estudiante.	\N	\N	\N	\N	\N	2026-08-25 20:41:00+00	2
394	51	OBSERVACION	2026-08-26	Se citó al estudiante para aclarar el orden de las materias.	\N	\N	\N	\N	\N	2026-08-26 14:49:00+00	2
395	59	OBSERVACION	2026-08-26	Se citó al estudiante para aclarar el orden de las materias.	\N	\N	\N	\N	\N	2026-08-26 16:44:00+00	2
396	56	OBSERVACION	2026-08-26	Se citó al estudiante para aclarar el orden de las materias.	\N	\N	\N	\N	\N	2026-08-26 17:19:00+00	2
397	50	OBSERVACION	2026-08-26	Presenta un promedio superior al referencial.	\N	\N	\N	\N	\N	2026-08-26 17:49:00+00	2
398	58	OBSERVACION	2026-08-26	Se revisó el histórico académico con Coordinación.	\N	\N	\N	\N	\N	2026-08-26 20:24:00+00	2
399	45	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-27 18:52:00+00	2
400	46	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-27 20:02:00+00	2
401	43	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-28 13:33:00+00	2
402	34	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-08-28 13:39:00+00	2
403	56	DETERMINACION	2026-09-03	\N	\N	\N	\N	\N	\N	2026-09-03 13:30:00+00	1
404	59	DETERMINACION	2026-09-03	\N	\N	\N	\N	\N	\N	2026-09-03 14:02:00+00	1
405	51	DETERMINACION	2026-09-03	\N	\N	\N	\N	\N	\N	2026-09-03 16:31:00+00	1
406	58	DETERMINACION	2026-09-03	\N	\N	\N	\N	\N	\N	2026-09-03 16:51:00+00	1
407	52	DETERMINACION	2026-09-04	Falta aclarar la diferencia entre el histórico y la boleta.	\N	\N	\N	\N	\N	2026-09-04 12:16:00+00	1
408	53	DETERMINACION	2026-09-04	\N	\N	\N	\N	\N	\N	2026-09-04 12:28:00+00	1
409	62	DETERMINACION	2026-09-04	Las materias solicitadas dejan huecos en la malla.	\N	\N	\N	\N	\N	2026-09-04 17:28:00+00	1
410	60	DETERMINACION	2026-09-07	\N	\N	\N	\N	\N	\N	2026-09-07 15:17:00+00	1
411	55	DETERMINACION	2026-09-07	\N	\N	\N	\N	\N	\N	2026-09-07 18:46:00+00	1
412	54	DETERMINACION	2026-09-07	\N	\N	\N	\N	\N	\N	2026-09-07 20:39:00+00	1
413	52	DETERMINACION	2026-09-09	Presentó el histórico corregido.	\N	\N	\N	\N	\N	2026-09-09 19:18:00+00	1
414	59	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-09-15 14:22:00+00	2
415	60	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-09-15 14:24:00+00	2
416	62	FINALIZACION	\N	Se notificó el rechazo al estudiante.	\N	\N	\N	\N	\N	2026-09-15 20:35:00+00	2
417	55	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-09-16 15:07:00+00	2
418	56	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-09-16 18:54:00+00	2
419	54	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-09-17 19:46:00+00	2
420	58	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-09-18 15:57:00+00	2
421	52	FINALIZACION	\N	Se comunicó el resultado al estudiante y se archivó el expediente.	\N	\N	\N	\N	\N	2026-09-18 16:22:00+00	2
422	64	REGISTRO	2026-11-09	\N	\N	\N	\N	\N	\N	2026-11-09 20:34:00+00	4
423	64	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-11-09 20:38:00+00	4
424	65	REGISTRO	2026-11-10	\N	\N	\N	\N	\N	\N	2026-11-10 12:28:00+00	3
425	65	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	47	\N	2026-11-10 12:30:00+00	3
426	65	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-11-10 12:32:00+00	3
427	66	REGISTRO	2026-11-12	\N	\N	\N	\N	\N	\N	2026-11-12 15:16:00+00	3
428	66	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-11-12 15:18:00+00	3
429	67	REGISTRO	2026-11-16	\N	\N	\N	\N	\N	\N	2026-11-16 18:49:00+00	4
430	67	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	48	\N	2026-11-16 18:52:00+00	4
431	67	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-11-16 18:53:00+00	4
432	68	REGISTRO	2026-11-23	\N	\N	\N	\N	\N	\N	2026-11-23 15:18:00+00	3
433	68	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	49	\N	2026-11-23 15:22:00+00	3
434	68	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-11-23 15:24:00+00	3
435	64	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-11-30 12:02:00+00	2
436	65	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-11-30 12:02:00+00	2
437	66	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-11-30 12:02:00+00	2
438	67	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-11-30 12:02:00+00	2
439	68	EN_REVISION	\N	\N	\N	\N	\N	\N	\N	2026-11-30 12:02:00+00	2
440	69	REGISTRO	2026-12-01	\N	\N	\N	\N	\N	\N	2026-12-01 14:53:00+00	3
441	70	REGISTRO	2026-12-01	\N	\N	\N	\N	\N	\N	2026-12-01 17:38:00+00	3
442	70	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	50	\N	2026-12-01 17:41:00+00	3
443	70	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-12-01 17:42:00+00	3
444	64	REQUISITOS_REVISADOS	\N	Entregó el documento pendiente.	\N	\N	\N	\N	\N	2026-12-01 19:06:00+00	3
445	71	REGISTRO	2026-12-02	\N	\N	\N	\N	\N	\N	2026-12-02 12:19:00+00	3
446	71	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	51	\N	2026-12-02 12:22:00+00	3
447	71	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-12-02 12:23:00+00	3
448	72	REGISTRO	2026-12-02	\N	\N	\N	\N	\N	\N	2026-12-02 14:48:00+00	4
449	72	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	52	\N	2026-12-02 14:49:00+00	4
450	72	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-12-02 14:51:00+00	4
451	65	DERIVACION_EXTERNA	2026-12-02	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-12-02 14:59:00+00	2
452	68	DERIVACION_EXTERNA	2026-12-02	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-12-02 17:02:00+00	2
453	66	OBSERVACION	2026-12-02	Presenta un promedio superior al referencial.	\N	\N	\N	\N	\N	2026-12-02 17:08:00+00	2
454	67	DERIVACION_EXTERNA	2026-12-02	Se remite el expediente para verificar la habilitación del estudiante.	Registro y Admisiones	\N	\N	\N	\N	2026-12-02 20:19:00+00	2
455	73	REGISTRO	2026-12-03	\N	\N	\N	\N	\N	\N	2026-12-03 13:10:00+00	4
456	73	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	53	\N	2026-12-03 13:11:00+00	4
457	74	REGISTRO	2026-12-04	\N	\N	\N	\N	\N	\N	2026-12-04 17:36:00+00	3
458	75	REGISTRO	2026-12-07	\N	\N	\N	\N	\N	\N	2026-12-07 12:24:00+00	3
459	75	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	54	\N	2026-12-07 12:27:00+00	3
460	75	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-12-07 12:28:00+00	3
461	76	REGISTRO	2026-12-07	\N	\N	\N	\N	\N	\N	2026-12-07 12:34:00+00	4
462	76	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-12-07 12:35:00+00	4
463	77	REGISTRO	2026-12-07	\N	\N	\N	\N	\N	\N	2026-12-07 14:01:00+00	3
464	77	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	55	\N	2026-12-07 14:03:00+00	3
465	77	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-12-07 14:04:00+00	3
466	78	REGISTRO	2026-12-07	\N	\N	\N	\N	\N	\N	2026-12-07 15:47:00+00	3
467	78	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-12-07 15:48:00+00	3
468	79	REGISTRO	2026-12-07	\N	\N	\N	\N	\N	\N	2026-12-07 18:26:00+00	4
469	79	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	56	\N	2026-12-07 18:27:00+00	4
470	79	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-12-07 18:31:00+00	4
471	80	REGISTRO	2026-12-07	\N	\N	\N	\N	\N	\N	2026-12-07 18:41:00+00	4
472	80	REQUISITOS_REVISADOS	\N	Se comprometió a traer el documento faltante.	\N	\N	\N	\N	\N	2026-12-07 18:44:00+00	4
473	81	REGISTRO	2026-12-08	\N	\N	\N	\N	\N	\N	2026-12-08 13:04:00+00	3
474	82	REGISTRO	2026-12-09	\N	\N	\N	\N	\N	\N	2026-12-09 15:45:00+00	3
475	82	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	57	\N	2026-12-09 15:47:00+00	3
476	67	DETERMINACION	2026-12-10	\N	\N	\N	\N	\N	\N	2026-12-10 13:59:00+00	1
477	83	REGISTRO	2026-12-10	\N	\N	\N	\N	\N	\N	2026-12-10 16:01:00+00	4
478	83	REQUISITOS_REVISADOS	\N	\N	\N	\N	\N	\N	\N	2026-12-10 16:02:00+00	4
479	84	REGISTRO	2026-12-10	\N	\N	\N	\N	\N	\N	2026-12-10 19:38:00+00	4
480	84	DOCUMENTO_AGREGADO	\N	\N	\N	\N	\N	58	\N	2026-12-10 19:39:00+00	4
481	64	DETERMINACION	2026-12-11	\N	\N	\N	\N	\N	\N	2026-12-11 16:35:00+00	1
482	69	ANULACION	\N	El estudiante presentó dos veces la misma solicitud.	\N	\N	\N	\N	\N	2026-12-11 21:00:00+00	1
\.


--
-- Data for Name: solicitud_adjunto; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.solicitud_adjunto (id, solicitud_id, nombre_original, formato, tipo_contenido, tamano_bytes, sha256, clave_almacenamiento, cargado_en, cargado_por_id) FROM stdin;
1	2	carta-224055522.pdf	PDF	application/pdf	66621	56e0403bab20b89937b01ef1b8899dbde768b2fa2f28b4f4cd41184112a4d994	ba/baac9e98-3d8b-4204-8c0e-530e81d8b185	2026-02-09 12:41:00+00	3
2	3	carta-222097922.pdf	PDF	application/pdf	66030	8c070d7f0e5d083ea006a6c43aaf796b986bd562fc21f90007ec1eb391653333	96/965dbecc-3c72-4255-b707-7142d810a031	2026-02-09 14:19:00+00	4
3	4	carta-221081451.pdf	PDF	application/pdf	66426	b5de2aae82c59ce959cee984d6e83d94fe24d5170fe5b7a5f9def3103da5f9e2	03/038a4a45-9883-4d79-b719-95ce6abef26e	2026-02-09 19:46:00+00	3
4	5	carta-221057140.pdf	PDF	application/pdf	66257	9036c2c1cbce5795a11cef073785af89533479823a6b0a7468de2d207753bf51	3c/3cb13b6d-171f-4a14-93bc-538b413c5d0d	2026-02-09 21:23:00+00	3
5	9	carta-225047801.pdf	PDF	application/pdf	67208	e3a3329ac61f01d2c8b962c9cf5d27908e7ee73baa55b84daa043c5b9f4fb49b	ba/baaf723b-f47e-4e40-bd38-27e9c5d095da	2026-02-19 17:10:00+00	3
6	10	carta-219093506.pdf	PDF	application/pdf	68647	92e7edae9ae7c103acbb9a940e7a5e999658c69ea55113e31e46a9fbca7748bd	73/7385683a-68e7-4ba5-a0a6-44dc8941e78d	2026-02-23 13:36:00+00	4
7	11	carta-219097029.pdf	PDF	application/pdf	68975	842c7be82aab2a256b93169cb6bf1cead360a229b831c0e74e5d2d44615c8c9e	58/58e2f857-0081-499f-b0b8-45b7e3410279	2026-02-24 15:06:00+00	4
8	12	carta-222082772.pdf	PDF	application/pdf	68709	64e02e9ef468ad146ba286e276fed6ba9f20543f58fb5d4f227fe1dd567c55c7	c8/c866573f-e9ce-4d7c-a7d4-ecdf203a4553	2026-02-24 20:00:00+00	3
9	13	carta-218015839.pdf	PDF	application/pdf	70727	a1a69d129a620228668e892f7df3722f1fde9b2f1ef962ea18d46c7f96b7aa58	45/450c5e4e-435a-4003-bda1-bcbfca3762d7	2026-02-25 18:13:00+00	4
10	14	carta-221013023.pdf	PDF	application/pdf	68897	3104f3a48ca72caf3c9ad2c4c0677b1741d4e58cf57a22f463912f04886ab4c6	c7/c7d30603-7d06-4fea-824d-59b03cb6b7d8	2026-02-26 16:08:00+00	4
11	15	carta-221041953.pdf	PDF	application/pdf	70185	ea22175bab558e96e275d49975a827ec0e5d85a990d32a3db230169380b6ed43	c1/c19c4643-f8bc-4279-bc24-ede549f867a3	2026-02-26 19:33:00+00	3
12	16	carta-221074698.pdf	PDF	application/pdf	69319	197e080a005751d23577002f561400186ad0c8dc5e51bfed55f07a2dd8e7cff5	07/07716b02-6661-4892-9d96-1942d0ac749c	2026-02-27 18:01:00+00	3
13	17	carta-222067057.pdf	PDF	application/pdf	69433	04c21e62b2384db0c4475f543ca6194c6fac70a1d270bb1682adc4e028c6ad10	cf/cfbbaf40-9d22-463e-9323-38431648d580	2026-03-02 13:48:00+00	3
14	18	carta-218050077.pdf	PDF	application/pdf	69093	4c5537df80c2ba944119bf12c6564ec07350419fbdb35596666d4f5a4c8c9c1d	34/34e0a665-9fda-40ca-b90f-063226446253	2026-03-02 18:49:00+00	4
15	19	carta-220016999.pdf	PDF	application/pdf	69135	e35b70f1f0ecb5987966b440e8bf93f429cbbfdaf13623c2d6cdba917997c481	03/03ab803d-1c1e-49aa-8f4c-b8d6e978a9da	2026-03-02 20:13:00+00	4
16	20	carta-217090376.pdf	PDF	application/pdf	68927	1e4de7239bd7a7fe55c61ccd7bbda25866c9278d8a1401d50e621a9bb0686da6	cb/cb9620d4-9b14-42a6-8c6f-07217f84e5c5	2026-03-04 17:21:00+00	3
17	21	carta-222088584.pdf	PDF	application/pdf	66973	44714321bc2c724bd435b6cc3babb94d0314543e78dcc209c3b837405f53c5ee	bc/bce47b44-8c9d-41c3-a971-bf4085e3e90a	2026-06-22 17:38:00+00	4
18	22	carta-220029078.pdf	PDF	application/pdf	67135	a180501fbe3eb89b1aa16987c345c696de18185db83ec16c123c23e568eb01bd	f4/f46a789e-d27a-43dd-be75-43882a539e80	2026-06-22 19:50:00+00	4
19	23	carta-220034615.pdf	PDF	application/pdf	67696	45e0eb921a24b91273f683530555b17d973f90e0cde902a30c480aa56abc7d61	01/018e1dfe-1ba9-45c8-85e8-f5e2838063af	2026-06-29 16:23:00+00	4
20	26	carta-225018868.pdf	PDF	application/pdf	67585	319d168d307336f9962ebaade23945e4fa0ddcf4717f43d7c18f9537d5a789d7	7f/7f15168a-7027-43a1-b042-f38e9918c13e	2026-07-03 15:50:00+00	3
21	27	carta-221042950.pdf	PDF	application/pdf	67947	1755279760d7ebc46b7857c04fa31818392448d4a03aa34f289c6b3b6d8db134	6c/6ca5a63b-ee7b-4d33-91cd-8cc88c5c6ecc	2026-07-03 16:00:00+00	4
22	29	carta-221034566.pdf	PDF	application/pdf	67687	5d7b294b8e0309641fc252ef89b079245bfd01d05b96c926b81fde4b848e3393	56/56458ee9-cd6a-4ea7-8598-47bc8ac8d40f	2026-07-06 18:41:00+00	4
23	32	carta-221016572.pdf	PDF	application/pdf	64927	1f61abd78e31098aa5cd99613df11bff34f980464482fa56739ee08b9f136d7b	28/2887a781-19ee-424c-8864-6ba10d019e3f	2026-07-13 13:30:00+00	3
24	35	carta-225048978.pdf	PDF	application/pdf	67632	91cf0a15da0c477462131e3bd4b0adbef8798da2ee4ac5de4b5e9f4103b02f27	2c/2c2e4111-9322-4850-a9d9-c11c2f7cfdd6	2026-07-15 13:03:00+00	3
25	36	carta-224024591.pdf	PDF	application/pdf	65343	226ea58cec0ad00d13eaa4a2e8f4e8cafd1a60ed073ac6dba180aacbd8cd42ef	5d/5d03f95d-089f-476e-acdc-dfb5dd70c9b3	2026-07-15 14:17:00+00	3
26	38	carta-222058429.pdf	PDF	application/pdf	65935	cddabe7efd01b8688d283783b80f53664d851fc8373650d866a29f226932de2e	60/600c4cbf-a2f1-4551-8c34-0a9d3deb15c2	2026-07-15 20:40:00+00	4
27	40	carta-224052035.pdf	PDF	application/pdf	66748	31cac0785c323d3c1d667aae135c0b2aff802a6aad0d5a92316fd1ee5da812ad	8c/8c0e558c-f7e1-4f78-a12f-0ae09a6a589b	2026-07-16 18:58:00+00	3
28	41	carta-220058432.pdf	PDF	application/pdf	65604	3e5c9ee842f087e0d4ee38494c11f7aaeeadcce569ba6404a2862180e6899db6	1c/1ca54845-168e-4d30-a358-25c4413cc1d5	2026-07-16 19:05:00+00	3
29	45	carta-223098730.pdf	PDF	application/pdf	67324	528000ac86b7c4a172a49784131f2fcfc6a3ad122525e23d813fc5b422ab9260	9f/9fa667bf-50ba-4ecc-b950-ede49cbef5d2	2026-07-21 17:44:00+00	4
30	46	carta-221044116.pdf	PDF	application/pdf	66227	7a4ca9b228edfff45b16603f62eb18cba13940fad4450c32128d42451810daef	39/3928c6c2-6919-4a6c-81c5-c09233a87416	2026-07-23 15:59:00+00	3
31	47	carta-220025672.pdf	PDF	application/pdf	66343	548f27781bc0adfd2908401ee13fe3f83f3b85d6d13b611950b3b83ac9bcaa9d	f7/f716c031-16e6-4be0-aaff-77224542133f	2026-07-24 17:53:00+00	3
32	49	carta-221019888.pdf	PDF	application/pdf	66709	59bfd0704f8b75fe1082c8bcd5128a51e054cdbfae649002191b58d913553f6d	62/628f8606-e19c-4ef3-8c73-aae7eae70889	2026-07-30 14:35:00+00	3
33	50	carta-221063811.pdf	PDF	application/pdf	68709	8a32640a35177c1592059bbea96f432caa11297f0a96363a36323173ab831e4e	a4/a4264575-0d6a-4703-9c19-c9b16ded165b	2026-08-03 19:56:00+00	3
34	51	carta-222027775.pdf	PDF	application/pdf	69090	3fa058f6f1d89332927c9f52918783f35020073cc561202b6d4d71ad3ab03913	ee/eebd57f2-57fa-4171-be26-7777467035b3	2026-08-10 19:03:00+00	4
35	52	carta-217087516.pdf	PDF	application/pdf	69572	84a6d1b4c01e54cc567eb38c4be9e050cc6bdf05fafa3680311af2f1296f8170	1c/1c45cdaf-b422-4305-93b5-0bbe270d2268	2026-08-10 20:21:00+00	4
36	53	carta-218064189.pdf	PDF	application/pdf	68598	a00a75705a3ee98c7a99c22a98a8719a3e8f69cf24cf1ae178194dbe093ffe8f	de/de2e79d6-fbdc-4421-b142-996dc5380e3d	2026-08-12 15:25:00+00	3
37	54	carta-217014276.pdf	PDF	application/pdf	70425	655c55785003f51b989955cc6f5ed858da64850ca2df0bce6e7a7f4b19ce31be	b7/b798b9f9-1774-475a-b932-6acd5d93b7d1	2026-08-13 12:40:00+00	3
38	55	carta-219032135.pdf	PDF	application/pdf	69352	cf7b05a0dc309e6d610d2c30d99ad058a605373697fee931a1b56104811b65ab	19/19b5fcf1-93b5-4c9b-8850-062341b02a98	2026-08-13 19:11:00+00	3
39	56	carta-218089468.pdf	PDF	application/pdf	67959	dc3ae1ac6d2049127c343a5a322a506b754aef5aadaee5e41da4dd90b557ac7d	f5/f5781281-3ce4-42ee-a594-54be14b18c30	2026-08-17 15:41:00+00	3
40	57	carta-222078720.pdf	PDF	application/pdf	68410	6375efaa39e2fb10c027f5e583f0a09a7741c76c41ca3b0de8fc465c35a7b191	8f/8f7a403a-48c1-4022-8b18-ac4ee618a683	2026-08-17 15:54:00+00	4
41	58	carta-221098552.pdf	PDF	application/pdf	68516	bd8f52026f1839d26d2d2f39e03c8acffb61d58833269d186e7facd7ddf7beb4	34/345e1a61-1d2b-434a-a05c-1d2a9268d036	2026-08-17 16:57:00+00	3
42	59	carta-219058832.pdf	PDF	application/pdf	70810	47f18adffe3e902218f39451db0ad1087b5999f33e79924667d46685e662d3d1	b7/b7ef712f-f3de-44c1-8a0d-552a324387d9	2026-08-18 16:56:00+00	3
43	60	carta-220018130.pdf	PDF	application/pdf	68754	86b7dec8f9550f99f37ed0a1f7a117d984e97f492fc2b141d171fe4530f864b2	3d/3da8b980-da66-4095-94f0-f2152302dcf1	2026-08-18 18:16:00+00	4
44	61	carta-222075700.pdf	PDF	application/pdf	68145	8cd1ad002a994b46c645b1c4455ebfd946bc8759fdcc695c79eeae7a163a40e9	96/9625c8f7-dd52-4624-8448-f4ff07a8786e	2026-08-19 14:30:00+00	3
45	62	carta-222043192.pdf	PDF	application/pdf	70404	ec10af4d3994fb7826f51e07247c4226fadc7e55ddbc27fe542e83bab8b845ee	62/62b7e7a0-5da6-4a34-8979-1d5c14e3f14c	2026-08-19 18:10:00+00	3
46	63	carta-222058446.pdf	PDF	application/pdf	68079	8d6e77e0f01245f84ac958f64231cdc5244a131ebc5c71aecbafdefc7a412523	00/00293840-1dfd-402c-a5bd-897555a757d1	2026-08-20 14:22:00+00	3
47	65	carta-225072625.pdf	PDF	application/pdf	67105	e7f71231b32edba1b508a58579abd7a4dc511691a02def3367ab7336e5e87e51	62/6259a198-f225-4bf5-b08f-aa42916fdbc4	2026-11-10 12:30:00+00	3
48	67	carta-223011585.pdf	PDF	application/pdf	67205	9a75566ff41502c42f391d3468ed3a9e77b647389ee2326ab35171b9a19b3424	2b/2b5c0a81-8552-40dd-afb4-f50dbf468a73	2026-11-16 18:52:00+00	4
49	68	carta-221038663.pdf	PDF	application/pdf	67578	264d06c60c850cebe74de9217aa4b444cf1081a6aad845b9f85588af6a106563	d8/d8b6e195-a803-4aac-8719-a8074f9705be	2026-11-23 15:22:00+00	3
50	70	carta-221028386.pdf	PDF	application/pdf	67069	2eebcdc87cd46f20407516fb226d78032bbc9ddc661bfd977b0ddbe1dab4ec53	cf/cf8e70f2-626f-47c3-868d-77286605b3b2	2026-12-01 17:41:00+00	3
51	71	carta-221058902.pdf	PDF	application/pdf	66829	f5c28f11cd65cd9380c7f6f464c46cd204a934b3ff59e3e7ef0fd1d3cc12b451	dd/ddc31ada-2f5e-4f18-8b4a-5538c5278b1f	2026-12-02 12:22:00+00	3
52	72	carta-222019513.pdf	PDF	application/pdf	67330	79dcd3d6df2f441edf7a5948ea745532c77cf75fc2499463cb742dc87bc41cca	a4/a494f6f7-c25a-4a2b-8376-761ccc556d1d	2026-12-02 14:49:00+00	4
53	73	carta-223023652.pdf	PDF	application/pdf	66553	508572366f6f310d08e43e181940a85a5227a36bf40ba72b1c81c531b311dfba	af/af74723c-2dc8-44b6-9447-550bfb629da2	2026-12-03 13:11:00+00	4
54	75	carta-221021430.pdf	PDF	application/pdf	65986	0c435f3437dad41441f00238bb39617f7b17d366b20047f9f8693ea21f1f05bc	14/1426bd3a-81ae-452e-8030-93aa5d25d4b1	2026-12-07 12:27:00+00	3
55	77	carta-223029272.pdf	PDF	application/pdf	67488	dd02c7b1b19b74f189b8822e7cf88053dfc1dca07616aa6ff6926f30b45b9361	75/7574dd09-199c-4b8c-b352-a4e52cd4b177	2026-12-07 14:03:00+00	3
56	79	carta-222070860.pdf	PDF	application/pdf	66719	9ae1dcb22204d45b32aff3db0c8e0c9035ae95d3b0fa88d99d9833dc67f11d47	a3/a3e67430-39a2-4aec-972c-09145466110c	2026-12-07 18:27:00+00	4
57	82	carta-225024245.pdf	PDF	application/pdf	65714	4abf67bce9edcce1fbfae53afe77c55c01056348bbf016ee31999163168ce6e6	5d/5d6a121f-17bd-4e60-b09a-18e90bb0002e	2026-12-09 15:47:00+00	3
58	84	carta-222093020.pdf	PDF	application/pdf	67412	23edaecadf0d8ce6ef307bcba111da69449ee9d71fc19cd6762d5ced63d8542c	4f/4f676184-f1bd-454a-9425-51c0dc12671c	2026-12-10 19:39:00+00	4
\.


--
-- Data for Name: solicitud_correccion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.solicitud_correccion (id, solicitud_id, actuacion_id, campo, valor_anterior, valor_nuevo) FROM stdin;
1	22	181	PPA	54.54	71.35
\.


--
-- Data for Name: solicitud_determinacion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.solicitud_determinacion (id, solicitud_id, actuacion_id, resultado, fecha, director, decano, vicedecano, motivo) FROM stdin;
1	5	79	APROBADA	2026-03-05	t	f	t	\N
2	7	80	APROBADA	2026-03-05	t	f	f	\N
3	3	81	APROBADA	2026-03-05	t	f	f	\N
4	2	82	RECHAZADA	2026-03-06	t	f	t	No alcanza el porcentaje de materias aprobadas que pide el trámite.
5	1	83	OBSERVADA	2026-03-06	t	f	f	Falta aclarar la diferencia entre el histórico y la boleta.
6	8	84	APROBADA	2026-03-06	t	f	f	\N
7	9	96	APROBADA	2026-03-09	t	f	f	\N
8	6	97	APROBADA	2026-03-09	t	f	f	\N
9	4	98	APROBADA	2026-03-09	t	f	t	\N
10	1	106	APROBADA	2026-03-11	t	f	f	Presentó el histórico corregido.
11	14	111	APROBADA	2026-03-19	t	f	f	\N
12	10	112	APROBADA	2026-03-19	t	f	t	\N
13	19	113	APROBADA	2026-03-19	t	f	f	\N
14	20	115	APROBADA	2026-03-19	t	f	f	\N
15	17	117	RECHAZADA	2026-03-20	t	f	f	No alcanza el porcentaje de materias aprobadas que pide el trámite.
16	11	118	RECHAZADA	2026-03-20	t	f	t	No alcanza el porcentaje de materias aprobadas que pide el trámite.
17	13	119	APROBADA	2026-03-20	t	f	f	\N
18	16	121	OBSERVADA	2026-03-20	t	f	f	Falta aclarar la diferencia entre el histórico y la boleta.
19	12	122	APROBADA	2026-03-23	t	f	t	\N
20	15	123	APROBADA	2026-03-23	t	f	f	\N
21	18	124	APROBADA	2026-03-23	t	f	f	\N
22	16	125	APROBADA	2026-03-25	t	f	f	Presentó el histórico corregido.
23	28	251	APROBADA	2026-07-30	t	f	f	\N
24	21	252	APROBADA	2026-07-30	t	f	t	\N
25	27	256	APROBADA	2026-07-30	t	f	f	\N
26	29	257	APROBADA	2026-07-30	t	f	t	\N
27	24	258	APROBADA	2026-07-30	t	f	f	\N
28	37	259	OBSERVADA	2026-07-31	t	f	f	Falta aclarar la diferencia entre el histórico y la boleta.
29	40	260	RECHAZADA	2026-07-31	t	f	f	No alcanza el porcentaje de materias aprobadas que pide el trámite.
30	39	261	APROBADA	2026-07-31	t	f	f	\N
31	22	262	RECHAZADA	2026-07-31	t	f	t	Las materias solicitadas dejan huecos en la malla.
32	25	272	APROBADA	2026-08-03	t	f	f	\N
33	33	275	APROBADA	2026-08-03	t	f	f	\N
34	26	278	APROBADA	2026-08-03	t	f	t	\N
35	23	282	APROBADA	2026-08-03	t	f	f	\N
36	37	291	APROBADA	2026-08-05	t	f	f	Presentó el histórico corregido.
37	32	297	APROBADA	2026-08-06	t	f	t	\N
38	30	298	APROBADA	2026-08-06	t	f	f	\N
39	36	299	APROBADA	2026-08-06	t	f	f	\N
40	38	300	RECHAZADA	2026-08-07	t	f	t	Las materias solicitadas dejan huecos en la malla.
41	31	301	APROBADA	2026-08-07	t	f	f	\N
42	44	302	APROBADA	2026-08-10	t	f	f	\N
43	41	305	APROBADA	2026-08-10	t	f	f	\N
44	49	324	APROBADA	2026-08-13	t	f	t	\N
45	34	325	APROBADA	2026-08-13	t	f	f	\N
46	43	329	APROBADA	2026-08-13	t	f	f	\N
47	35	331	APROBADA	2026-08-13	t	f	t	\N
48	42	337	APROBADA	2026-08-14	t	f	f	\N
49	47	338	RECHAZADA	2026-08-14	t	f	t	Las materias solicitadas dejan huecos en la malla.
50	48	340	APROBADA	2026-08-14	t	f	f	\N
51	45	341	APROBADA	2026-08-17	t	f	f	\N
52	46	345	APROBADA	2026-08-17	t	f	f	\N
53	56	403	APROBADA	2026-09-03	t	f	f	\N
54	59	404	APROBADA	2026-09-03	t	f	t	\N
55	51	405	APROBADA	2026-09-03	t	f	f	\N
56	58	406	APROBADA	2026-09-03	t	f	f	\N
57	52	407	OBSERVADA	2026-09-04	t	f	f	Falta aclarar la diferencia entre el histórico y la boleta.
58	53	408	APROBADA	2026-09-04	t	f	f	\N
59	62	409	RECHAZADA	2026-09-04	t	f	t	Las materias solicitadas dejan huecos en la malla.
60	60	410	APROBADA	2026-09-07	t	f	t	\N
61	55	411	APROBADA	2026-09-07	t	f	f	\N
62	54	412	APROBADA	2026-09-07	t	f	f	\N
63	52	413	APROBADA	2026-09-09	t	f	f	Presentó el histórico corregido.
64	67	476	APROBADA	2026-12-10	t	f	t	\N
65	64	481	APROBADA	2026-12-11	t	f	f	\N
\.


--
-- Data for Name: solicitud_materia; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.solicitud_materia (id, solicitud_id, orden, materia, grupo) FROM stdin;
1	10	1	Finanzas para la Empresa	SB
2	10	2	Redes II	SB
3	11	1	Taller de Grado I	SB
4	11	2	Investigación Operativa I	SB
5	11	3	Sistemas Operativos I	SA
6	12	1	Auditoría Informática	SA
7	12	2	Sistemas para el Soporte a la Toma de Decisiones	SA
8	12	3	Sistemas de Información II	SB
9	13	1	Finanzas para la Empresa	SA
10	13	2	Redes I	SB
11	13	3	Sistemas para el Soporte a la Toma de Decisiones	SA
12	13	4	Ingeniería de Software I	SA
13	13	5	Auditoría Informática	SB
14	14	1	Ingeniería de Software II	SA
15	14	2	Sistemas de Información Geográfica	SB
16	15	1	Redes II	SA
17	15	2	Taller de Grado I	SB
18	15	3	Preparación y Evaluación de Proyectos	SA
19	15	4	Sistemas de Información II	SA
20	15	5	Sistemas Operativos I	SB
21	15	6	Sistemas para el Soporte a la Toma de Decisiones	SB
22	15	7	Investigación Operativa I	SB
23	16	1	Investigación Operativa I	SB
24	16	2	Sistemas de Información I	SA
25	16	3	Redes II	SA
26	16	4	Ingeniería de Software II	SB
27	16	5	Arquitectura de Software	SA
28	17	1	Base de Datos II	SA
29	17	2	Arquitectura de Software	SB
30	17	3	Sistemas Operativos I	SA
31	17	4	Ingeniería de Software I	SB
32	17	5	Taller de Grado I	SA
33	18	1	Taller de Grado I	SB
34	18	2	Sistemas Operativos I	SB
35	19	1	Sistemas para el Soporte a la Toma de Decisiones	SA
36	19	2	Sistemas Operativos I	SA
37	19	3	Ingeniería de Software I	SA
38	19	4	Arquitectura de Software	SB
39	20	1	Investigación Operativa I	SB
40	20	2	Sistemas Operativos II	SA
41	20	3	Sistemas de Información I	SA
42	20	4	Investigación Operativa II	SA
43	50	1	Sistemas Operativos II	SB
44	51	1	Sistemas Operativos I	SB
45	51	2	Redes I	SB
46	51	3	Preparación y Evaluación de Proyectos	SB
47	51	4	Finanzas para la Empresa	SB
48	51	5	Auditoría Informática	SB
49	52	1	Taller de Grado I	SB
50	52	2	Auditoría Informática	SA
51	52	3	Investigación Operativa I	SB
52	52	4	Sistemas para el Soporte a la Toma de Decisiones	SB
53	52	5	Sistemas Operativos II	SA
54	53	1	Sistemas Operativos I	SB
55	53	2	Investigación Operativa I	SA
56	54	1	Finanzas para la Empresa	SB
57	54	2	Base de Datos II	SA
58	54	3	Sistemas Operativos I	SA
59	54	4	Auditoría Informática	SA
60	54	5	Arquitectura de Software	SA
61	54	6	Sistemas Operativos II	SB
62	54	7	Sistemas de Información I	SA
63	55	1	Sistemas de Información I	SA
64	55	2	Taller de Grado I	SB
65	55	3	Sistemas de Información II	SB
66	56	1	Sistemas Operativos I	SA
67	57	1	Sistemas de Información I	SB
68	57	2	Auditoría Informática	SB
69	58	1	Investigación Operativa II	SB
70	59	1	Sistemas Operativos I	SB
71	59	2	Investigación Operativa II	SA
72	59	3	Ingeniería de Software I	SA
73	60	1	Investigación Operativa II	SA
74	60	2	Sistemas para el Soporte a la Toma de Decisiones	SB
75	60	3	Sistemas de Información II	SA
76	60	4	Investigación Operativa I	SB
77	60	5	Sistemas de Información I	SA
78	61	1	Sistemas Operativos I	SB
79	62	1	Sistemas de Información Geográfica	SB
80	62	2	Finanzas para la Empresa	SA
81	62	3	Sistemas para el Soporte a la Toma de Decisiones	SA
82	62	4	Tecnología Web	SA
83	62	5	Sistemas de Información II	SB
84	63	1	Base de Datos II	SB
\.


--
-- Data for Name: solicitud_requisito; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.solicitud_requisito (id, solicitud_id, requisito_id, actuacion_id, situacion) FROM stdin;
1	1	7	2	CUMPLE
2	1	8	2	CUMPLE
3	1	9	2	CUMPLE
4	1	10	2	CUMPLE
5	1	11	2	CUMPLE
6	1	12	2	CUMPLE
7	1	13	2	CUMPLE
8	2	7	5	CUMPLE
9	2	8	5	CUMPLE
10	2	9	5	CUMPLE
11	2	10	5	CUMPLE
12	2	11	5	CUMPLE
13	2	12	5	CUMPLE
14	2	13	5	CUMPLE
15	3	7	8	CUMPLE
16	3	8	8	CUMPLE
17	3	9	8	CUMPLE
18	3	10	8	CUMPLE
19	3	11	8	CUMPLE
20	3	12	8	CUMPLE
21	3	13	8	FALTA
22	4	7	11	CUMPLE
23	4	8	11	CUMPLE
24	4	9	11	CUMPLE
25	4	10	11	CUMPLE
26	4	11	11	CUMPLE
27	4	12	11	CUMPLE
28	4	13	11	CUMPLE
29	5	7	14	CUMPLE
30	5	8	14	CUMPLE
31	5	9	14	CUMPLE
32	5	10	14	CUMPLE
33	5	11	14	CUMPLE
34	5	12	14	CUMPLE
35	5	13	14	FALTA
36	6	7	16	CUMPLE
37	6	8	16	CUMPLE
38	6	9	16	CUMPLE
39	6	10	16	CUMPLE
40	6	11	16	CUMPLE
41	6	12	16	CUMPLE
42	6	13	16	CUMPLE
43	7	7	18	CUMPLE
44	7	8	18	CUMPLE
45	7	9	18	CUMPLE
46	7	10	18	CUMPLE
47	7	11	18	CUMPLE
48	7	12	18	CUMPLE
49	7	13	18	CUMPLE
50	8	7	20	CUMPLE
51	8	8	20	CUMPLE
52	8	9	20	CUMPLE
53	8	10	20	CUMPLE
54	8	11	20	CUMPLE
55	8	12	20	CUMPLE
56	8	13	20	CUMPLE
57	9	7	23	CUMPLE
58	9	8	23	CUMPLE
59	9	9	23	CUMPLE
60	9	10	23	CUMPLE
61	9	11	23	CUMPLE
62	9	12	23	CUMPLE
63	9	13	23	CUMPLE
64	10	39	35	CUMPLE
65	10	40	35	CUMPLE
66	10	41	35	CUMPLE
67	10	42	35	CUMPLE
68	10	43	35	CUMPLE
69	10	44	35	CUMPLE
70	10	45	35	CUMPLE
71	11	39	38	CUMPLE
72	11	40	38	CUMPLE
73	11	41	38	CUMPLE
74	11	42	38	CUMPLE
75	11	43	38	CUMPLE
76	11	44	38	CUMPLE
77	11	45	38	CUMPLE
78	5	13	39	CUMPLE
79	12	39	42	CUMPLE
80	12	40	42	CUMPLE
81	12	41	42	CUMPLE
82	12	42	42	CUMPLE
83	12	43	42	CUMPLE
84	12	44	42	CUMPLE
85	12	45	42	CUMPLE
86	3	13	43	CUMPLE
87	13	39	50	CUMPLE
88	13	40	50	CUMPLE
89	13	41	50	CUMPLE
90	13	42	50	CUMPLE
91	13	43	50	CUMPLE
92	13	44	50	CUMPLE
93	13	45	50	CUMPLE
94	14	39	55	CUMPLE
95	14	40	55	CUMPLE
96	14	41	55	CUMPLE
97	14	42	55	CUMPLE
98	14	43	55	CUMPLE
99	14	44	55	CUMPLE
100	14	45	55	CUMPLE
101	15	39	58	CUMPLE
102	15	40	58	CUMPLE
103	15	41	58	CUMPLE
104	15	42	58	CUMPLE
105	15	43	58	CUMPLE
106	15	44	58	CUMPLE
107	15	45	58	FALTA
108	16	39	61	CUMPLE
109	16	40	61	CUMPLE
110	16	41	61	CUMPLE
111	16	42	61	CUMPLE
112	16	43	61	CUMPLE
113	16	44	61	CUMPLE
114	16	45	61	FALTA
115	17	39	65	CUMPLE
116	17	40	65	CUMPLE
117	17	41	65	CUMPLE
118	17	42	65	CUMPLE
119	17	43	65	CUMPLE
120	17	44	65	CUMPLE
121	17	45	65	FALTA
122	18	39	71	CUMPLE
123	18	40	71	CUMPLE
124	18	41	71	CUMPLE
125	18	42	71	CUMPLE
126	18	43	71	CUMPLE
127	18	44	71	CUMPLE
128	18	45	71	CUMPLE
129	19	39	75	CUMPLE
130	19	40	75	CUMPLE
131	19	41	75	CUMPLE
132	19	42	75	CUMPLE
133	19	43	75	CUMPLE
134	19	44	75	CUMPLE
135	19	45	75	CUMPLE
136	20	39	78	CUMPLE
137	20	40	78	CUMPLE
138	20	41	78	CUMPLE
139	20	42	78	CUMPLE
140	20	43	78	CUMPLE
141	20	44	78	CUMPLE
142	20	45	78	CUMPLE
143	17	45	99	CUMPLE
144	16	45	100	CUMPLE
145	15	45	101	CUMPLE
146	21	7	137	CUMPLE
147	21	8	137	CUMPLE
148	21	9	137	CUMPLE
149	21	10	137	CUMPLE
150	21	11	137	CUMPLE
151	21	12	137	CUMPLE
152	21	13	137	CUMPLE
153	22	7	140	CUMPLE
154	22	8	140	CUMPLE
155	22	9	140	CUMPLE
156	22	10	140	CUMPLE
157	22	11	140	CUMPLE
158	22	12	140	CUMPLE
159	22	13	140	FALTA
160	23	7	143	CUMPLE
161	23	8	143	CUMPLE
162	23	9	143	CUMPLE
163	23	10	143	CUMPLE
164	23	11	143	CUMPLE
165	23	12	143	CUMPLE
166	23	13	143	CUMPLE
167	24	7	145	CUMPLE
168	24	8	145	CUMPLE
169	24	9	145	CUMPLE
170	24	10	145	CUMPLE
171	24	11	145	CUMPLE
172	24	12	145	CUMPLE
173	24	13	145	CUMPLE
174	25	7	147	CUMPLE
175	25	8	147	CUMPLE
176	25	9	147	CUMPLE
177	25	10	147	CUMPLE
178	25	11	147	CUMPLE
179	25	12	147	CUMPLE
180	25	13	147	CUMPLE
181	26	7	150	CUMPLE
182	26	8	150	CUMPLE
183	26	9	150	CUMPLE
184	26	10	150	CUMPLE
185	26	11	150	CUMPLE
186	26	12	150	CUMPLE
187	26	13	150	CUMPLE
188	27	7	153	CUMPLE
189	27	8	153	CUMPLE
190	27	9	153	CUMPLE
191	27	10	153	CUMPLE
192	27	11	153	CUMPLE
193	27	12	153	CUMPLE
194	27	13	153	FALTA
195	28	7	155	CUMPLE
196	28	8	155	CUMPLE
197	28	9	155	CUMPLE
198	28	10	155	CUMPLE
199	28	11	155	CUMPLE
200	28	12	155	CUMPLE
201	28	13	155	CUMPLE
202	29	7	158	CUMPLE
203	29	8	158	CUMPLE
204	29	9	158	CUMPLE
205	29	10	158	CUMPLE
206	29	11	158	CUMPLE
207	29	12	158	CUMPLE
208	29	13	158	CUMPLE
209	30	14	160	CUMPLE
210	30	15	160	CUMPLE
211	30	16	160	CUMPLE
212	30	17	160	CUMPLE
213	30	18	160	CUMPLE
214	30	19	160	CUMPLE
215	30	20	160	FALTA
216	31	14	162	CUMPLE
217	31	15	162	CUMPLE
218	31	16	162	CUMPLE
219	31	17	162	CUMPLE
220	31	18	162	CUMPLE
221	31	19	162	CUMPLE
222	31	20	162	CUMPLE
223	32	14	165	CUMPLE
224	32	15	165	CUMPLE
225	32	16	165	CUMPLE
226	32	17	165	CUMPLE
227	32	18	165	CUMPLE
228	32	19	165	CUMPLE
229	32	20	165	CUMPLE
230	33	7	167	CUMPLE
231	33	8	167	CUMPLE
232	33	9	167	CUMPLE
233	33	10	167	CUMPLE
234	33	11	167	CUMPLE
235	33	12	167	CUMPLE
236	33	13	167	CUMPLE
237	34	27	169	CUMPLE
238	34	28	169	CUMPLE
239	34	29	169	CUMPLE
240	34	30	169	CUMPLE
241	34	31	169	CUMPLE
242	34	32	169	CUMPLE
243	34	33	169	FALTA
244	35	1	172	CUMPLE
245	35	2	172	CUMPLE
246	35	3	172	CUMPLE
247	35	4	172	CUMPLE
248	35	5	172	CUMPLE
249	35	6	172	FALTA
250	36	14	175	CUMPLE
251	36	15	175	CUMPLE
252	36	16	175	CUMPLE
253	36	17	175	CUMPLE
254	36	18	175	CUMPLE
255	36	19	175	CUMPLE
256	36	20	175	CUMPLE
257	37	7	177	CUMPLE
258	37	8	177	CUMPLE
259	37	9	177	CUMPLE
260	37	10	177	CUMPLE
261	37	11	177	CUMPLE
262	37	12	177	CUMPLE
263	37	13	177	CUMPLE
264	38	14	180	CUMPLE
265	38	15	180	CUMPLE
266	38	16	180	CUMPLE
267	38	17	180	CUMPLE
268	38	18	180	CUMPLE
269	38	19	180	CUMPLE
270	38	20	180	CUMPLE
271	39	7	183	CUMPLE
272	39	8	183	CUMPLE
273	39	9	183	CUMPLE
274	39	10	183	CUMPLE
275	39	11	183	CUMPLE
276	39	12	183	CUMPLE
277	39	13	183	CUMPLE
278	40	7	186	CUMPLE
279	40	8	186	CUMPLE
280	40	9	186	CUMPLE
281	40	10	186	CUMPLE
282	40	11	186	CUMPLE
283	40	12	186	CUMPLE
284	40	13	186	CUMPLE
285	41	14	189	CUMPLE
286	41	15	189	CUMPLE
287	41	16	189	CUMPLE
288	41	17	189	CUMPLE
289	41	18	189	CUMPLE
290	41	19	189	CUMPLE
291	41	20	189	CUMPLE
292	42	1	191	CUMPLE
293	42	2	191	CUMPLE
294	42	3	191	CUMPLE
295	42	4	191	CUMPLE
296	42	5	191	CUMPLE
297	42	6	191	FALTA
298	43	1	193	CUMPLE
299	43	2	193	CUMPLE
300	43	3	193	CUMPLE
301	43	4	193	CUMPLE
302	43	5	193	CUMPLE
303	43	6	193	FALTA
304	44	14	195	CUMPLE
305	44	15	195	CUMPLE
306	44	16	195	CUMPLE
307	44	17	195	CUMPLE
308	44	18	195	CUMPLE
309	44	19	195	CUMPLE
310	44	20	195	CUMPLE
311	27	13	209	CUMPLE
312	22	13	210	CUMPLE
313	45	1	213	CUMPLE
314	45	2	213	CUMPLE
315	45	3	213	CUMPLE
316	45	4	213	CUMPLE
317	45	5	213	CUMPLE
318	45	6	213	FALTA
319	46	27	225	CUMPLE
320	46	28	225	CUMPLE
321	46	29	225	CUMPLE
322	46	30	225	CUMPLE
323	46	31	225	CUMPLE
324	46	32	225	CUMPLE
325	46	33	225	CUMPLE
326	47	1	228	CUMPLE
327	47	2	228	CUMPLE
328	47	3	228	CUMPLE
329	47	4	228	CUMPLE
330	47	5	228	CUMPLE
331	47	6	228	FALTA
332	48	27	244	CUMPLE
333	48	28	244	CUMPLE
334	48	29	244	CUMPLE
335	48	30	244	CUMPLE
336	48	31	244	CUMPLE
337	48	32	244	CUMPLE
338	48	33	244	CUMPLE
339	30	20	245	CUMPLE
340	49	27	255	CUMPLE
341	49	28	255	CUMPLE
342	49	29	255	CUMPLE
343	49	30	255	CUMPLE
344	49	31	255	CUMPLE
345	49	32	255	CUMPLE
346	49	33	255	CUMPLE
347	50	39	281	CUMPLE
348	50	40	281	CUMPLE
349	50	41	281	CUMPLE
350	50	42	281	CUMPLE
351	50	43	281	CUMPLE
352	50	44	281	CUMPLE
353	50	45	281	CUMPLE
354	47	6	283	CUMPLE
355	42	6	284	CUMPLE
356	45	6	285	CUMPLE
357	35	6	286	CUMPLE
358	43	6	287	CUMPLE
359	34	33	288	CUMPLE
360	51	39	311	CUMPLE
361	51	40	311	CUMPLE
362	51	41	311	CUMPLE
363	51	42	311	CUMPLE
364	51	43	311	CUMPLE
365	51	44	311	CUMPLE
366	51	45	311	CUMPLE
367	52	39	314	CUMPLE
368	52	40	314	CUMPLE
369	52	41	314	CUMPLE
370	52	42	314	CUMPLE
371	52	43	314	CUMPLE
372	52	44	314	CUMPLE
373	52	45	314	FALTA
374	53	39	322	CUMPLE
375	53	40	322	CUMPLE
376	53	41	322	CUMPLE
377	53	42	322	CUMPLE
378	53	43	322	CUMPLE
379	53	44	322	CUMPLE
380	53	45	322	FALTA
381	54	39	328	CUMPLE
382	54	40	328	CUMPLE
383	54	41	328	CUMPLE
384	54	42	328	CUMPLE
385	54	43	328	CUMPLE
386	54	44	328	CUMPLE
387	54	45	328	CUMPLE
388	55	39	334	CUMPLE
389	55	40	334	CUMPLE
390	55	41	334	CUMPLE
391	55	42	334	CUMPLE
392	55	43	334	CUMPLE
393	55	44	334	CUMPLE
394	55	45	334	CUMPLE
395	56	39	344	CUMPLE
396	56	40	344	CUMPLE
397	56	41	344	CUMPLE
398	56	42	344	CUMPLE
399	56	43	344	CUMPLE
400	56	44	344	CUMPLE
401	56	45	344	CUMPLE
402	57	39	348	CUMPLE
403	57	40	348	CUMPLE
404	57	41	348	CUMPLE
405	57	42	348	CUMPLE
406	57	43	348	CUMPLE
407	57	44	348	CUMPLE
408	57	45	348	CUMPLE
409	58	39	351	CUMPLE
410	58	40	351	CUMPLE
411	58	41	351	CUMPLE
412	58	42	351	CUMPLE
413	58	43	351	CUMPLE
414	58	44	351	CUMPLE
415	58	45	351	FALTA
416	59	39	355	CUMPLE
417	59	40	355	CUMPLE
418	59	41	355	CUMPLE
419	59	42	355	CUMPLE
420	59	43	355	CUMPLE
421	59	44	355	CUMPLE
422	59	45	355	FALTA
423	60	39	358	CUMPLE
424	60	40	358	CUMPLE
425	60	41	358	CUMPLE
426	60	42	358	CUMPLE
427	60	43	358	CUMPLE
428	60	44	358	CUMPLE
429	60	45	358	FALTA
430	61	39	362	CUMPLE
431	61	40	362	CUMPLE
432	61	41	362	CUMPLE
433	61	42	362	CUMPLE
434	61	43	362	CUMPLE
435	61	44	362	CUMPLE
436	61	45	362	FALTA
437	62	39	366	CUMPLE
438	62	40	366	CUMPLE
439	62	41	366	CUMPLE
440	62	42	366	CUMPLE
441	62	43	366	CUMPLE
442	62	44	366	CUMPLE
443	62	45	366	CUMPLE
444	63	39	369	CUMPLE
445	63	40	369	CUMPLE
446	63	41	369	CUMPLE
447	63	42	369	CUMPLE
448	63	43	369	CUMPLE
449	63	44	369	CUMPLE
450	63	45	369	CUMPLE
451	59	45	386	CUMPLE
452	58	45	387	CUMPLE
453	52	45	389	CUMPLE
454	60	45	391	CUMPLE
455	53	45	392	CUMPLE
456	64	21	423	CUMPLE
457	64	22	423	CUMPLE
458	64	23	423	CUMPLE
459	64	24	423	CUMPLE
460	64	25	423	CUMPLE
461	64	26	423	FALTA
462	65	21	426	CUMPLE
463	65	22	426	CUMPLE
464	65	23	426	CUMPLE
465	65	24	426	CUMPLE
466	65	25	426	CUMPLE
467	65	26	426	CUMPLE
468	66	21	428	CUMPLE
469	66	22	428	CUMPLE
470	66	23	428	CUMPLE
471	66	24	428	CUMPLE
472	66	25	428	CUMPLE
473	66	26	428	FALTA
474	67	21	431	CUMPLE
475	67	22	431	CUMPLE
476	67	23	431	CUMPLE
477	67	24	431	CUMPLE
478	67	25	431	CUMPLE
479	67	26	431	CUMPLE
480	68	21	434	CUMPLE
481	68	22	434	CUMPLE
482	68	23	434	CUMPLE
483	68	24	434	CUMPLE
484	68	25	434	CUMPLE
485	68	26	434	CUMPLE
486	70	7	443	CUMPLE
487	70	8	443	CUMPLE
488	70	9	443	CUMPLE
489	70	10	443	CUMPLE
490	70	11	443	CUMPLE
491	70	12	443	CUMPLE
492	70	13	443	CUMPLE
493	64	26	444	CUMPLE
494	71	34	447	CUMPLE
495	71	35	447	CUMPLE
496	71	36	447	CUMPLE
497	71	37	447	CUMPLE
498	71	38	447	CUMPLE
499	72	7	450	CUMPLE
500	72	8	450	CUMPLE
501	72	9	450	CUMPLE
502	72	10	450	CUMPLE
503	72	11	450	CUMPLE
504	72	12	450	CUMPLE
505	72	13	450	FALTA
506	75	34	460	CUMPLE
507	75	35	460	CUMPLE
508	75	36	460	CUMPLE
509	75	37	460	CUMPLE
510	75	38	460	CUMPLE
511	76	7	462	CUMPLE
512	76	8	462	CUMPLE
513	76	9	462	CUMPLE
514	76	10	462	CUMPLE
515	76	11	462	CUMPLE
516	76	12	462	CUMPLE
517	76	13	462	FALTA
518	77	7	465	CUMPLE
519	77	8	465	CUMPLE
520	77	9	465	CUMPLE
521	77	10	465	CUMPLE
522	77	11	465	CUMPLE
523	77	12	465	CUMPLE
524	77	13	465	CUMPLE
525	78	7	467	CUMPLE
526	78	8	467	CUMPLE
527	78	9	467	CUMPLE
528	78	10	467	CUMPLE
529	78	11	467	CUMPLE
530	78	12	467	CUMPLE
531	78	13	467	CUMPLE
532	79	7	470	CUMPLE
533	79	8	470	CUMPLE
534	79	9	470	CUMPLE
535	79	10	470	CUMPLE
536	79	11	470	CUMPLE
537	79	12	470	CUMPLE
538	79	13	470	CUMPLE
539	80	34	472	CUMPLE
540	80	35	472	CUMPLE
541	80	36	472	CUMPLE
542	80	37	472	CUMPLE
543	80	38	472	FALTA
544	83	7	478	CUMPLE
545	83	8	478	CUMPLE
546	83	9	478	CUMPLE
547	83	10	478	CUMPLE
548	83	11	478	CUMPLE
549	83	12	478	CUMPLE
550	83	13	478	CUMPLE
\.


--
-- Data for Name: temporada_tramite; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.temporada_tramite (id, tipo_tramite, periodo, creado_en, creado_por_id) FROM stdin;
1	CAMBIO_CARRERA	1-2026	2026-02-02 12:06:00+00	2
2	CASO_ESPECIAL_ACADEMICO	1-2026	2026-02-19 12:05:00+00	2
3	CAMBIO_CARRERA	2-2026	2026-06-18 12:05:00+00	2
4	CARRERA_PARALELA	2-2026	2026-07-02 12:05:00+00	2
5	TRASPASO	2-2026	2026-07-09 12:05:00+00	2
6	CAMBIO_RESIDENCIA	2-2026	2026-07-09 12:09:00+00	2
7	CASO_ESPECIAL_ACADEMICO	2-2026	2026-07-30 12:07:00+00	2
8	EXENCION_CUP_PSA	1-2027	2026-11-05 12:05:00+00	2
9	CAMBIO_CARRERA	1-2027	2026-11-27 12:05:00+00	2
10	CAMBIO_CARRERA_INTERNO	1-2027	2026-11-27 12:09:00+00	2
11	CASO_ESPECIAL_ACADEMICO	1-2027	2026-12-10 12:05:00+00	2
\.


--
-- Data for Name: texto_documental_validado; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.texto_documental_validado (id, procesamiento_id, texto_id, correspondencia_id, adjunto_id, texto, documento, validado_en, validado_por_id) FROM stdin;
1	1	1	1	1	Vicedecanato FICCT\n\nSanta Cruz de la Sierra, 3 de febrero de 2026\nVD 121/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Calendario académico de la gestión 2026\nDe mi consideración:\n\nRemite el calendario académico aprobado y solicita difundirlo entre docentes y estudiantes de\n\nla carrera.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nDocumento de demostración del sistema. Personas y datos inventados.	'121/2026':14 '2026':12,34 '3':8 'academ':30,41 'agradezc':53 'antel':18 'aprob':42 'atent':71 'calendari':29,40 'carrer':22,52 'consider':54 'consideracion':37 'consult':64 'cronenbold':74 'cruz':4 'cualqui':63 'dat':85 'demostracion':80 'difund':45 'director':20 'disposicion':61 'docent':47 'document':78 'elvir':73 'estudi':49 'febrer':10 'ficct':2,77 'gestion':33 'indic':57 'ingenieri':24 'invent':86 'marcel':17 'msc':72 'particul':67 'person':83 'plaz':56 'present':27 'qued':59 'ref':28 'remit':38 'river':19 'sal':75 'salud':68 'sant':3 'senor':15 'sierr':7 'sistem':26,82 'solicit':44 'usted':70 'vd':13 'vicedecanat':1,76	2026-02-04 13:41:00+00	3
2	2	2	3	2	Dirección Administrativa y Financiera\n\nSanta Cruz de la Sierra, 7 de febrero de 2026\nADM 446/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Cronograma para la elaboración del POA reformulado 2026\n\nDe mi consideración:\n\nFija las fechas de entrega del POA reformulado y los formatos que debe usar cada unidad.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nLic. Óscar Tarradelles Peña\n\nDirección Administrativa y Financiera\n\nDocumento de demostración del sistema. Personas y datos inventados.	'2026':14,38 '446/2026':16 '7':10 'adm':15 'administr':2,82 'agradezc':58 'antel':20 'atent':76 'cad':56 'carrer':24 'consider':59 'consideracion':41 'consult':69 'cronogram':31 'cruz':6 'cualqui':68 'dat':92 'deb':54 'demostracion':87 'direccion':1,81 'director':22 'disposicion':66 'document':85 'elaboracion':34 'entreg':46 'febrer':12 'fech':44 'fij':42 'financ':4,84 'format':52 'indic':62 'ingenieri':26 'invent':93 'lic':77 'marcel':19 'oscar':78 'particul':72 'pen':80 'person':90 'plaz':61 'poa':36,48 'present':29 'qued':64 'ref':30 'reformul':37,49 'river':21 'salud':73 'sant':5 'senor':17 'sierr':9 'sistem':28,89 'tarradell':79 'unid':57 'usar':55 'usted':75	2026-02-09 15:39:00+00	3
3	3	3	4	3	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 11 de febrero de 2026\nDIR-SIS 027/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Remisión de la oferta académica 1-2026 para aprobación\n\nDe mi consideración:\n\nRemite la oferta de grupos, horarios y docentes del primer semestre para su aprobación.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	'-2026':48 '027/2026':31 '1':47 '11':23 '2026':27 'academ':46 'agradezc':68 'antel':88 'aprobacion':50,67 'atent':86 'carrer':13,92 'cienci':5 'computacion':8 'consider':69 'consideracion':53 'consult':79 'cronenbold':36 'cruz':19 'cualqui':78 'dat':104 'demostracion':99 'dir':29 'dir-sis':28 'direccion':11 'director':90 'disposicion':76 'docent':61 'document':97 'elvir':35 'facult':1 'febrer':25 'ficct':39 'grup':58 'horari':59 'indic':72 'ingenieri':3,15,94 'invent':105 'marcel':87 'msc':34 'ofert':45,56 'particul':82 'person':102 'plaz':71 'present':40 'prim':63 'qued':74 'ref':41 'remision':42 'remit':54 'river':89 'sal':37 'salud':83 'sant':18 'semestr':64 'senor':32 'sierr':22 'sis':30 'sistem':17,96,101 'telecomun':10 'usted':85 'vicedecanat':38	2026-02-11 19:44:00+00	3
4	4	5	12	4	Registro y Admisiones\nSanta Cruz de la Sierra, 2 de marzo de 2026\nRYA 168/2026\nSeñor(a):\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\nPresente\nRef.: Observaciones a expedientes de cambio de carrera\nDe mi consideración:\nDevuelve cuatro expedientes con observaciones en el certificado de no deudor.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier\nconsulta.\nSin otro particular, saludo a usted atentamente.\nLic. Noemí Barrientos Áñez\nRegistro y Admisiones\n	'168/2026':15 '2':9 '2026':13 'admision':3,76 'agradezc':51 'anez':73 'antel':19 'atent':69 'barrient':72 'cambi':34 'carrer':23,36 'certific':47 'consider':52 'consideracion':39 'consult':62 'cruz':5 'cualqui':61 'cuatr':41 'deudor':50 'devuelv':40 'director':21 'disposicion':59 'expedient':32,42 'indic':55 'ingenieri':25 'lic':70 'marcel':18 'marz':11 'noemi':71 'observ':30,44 'particul':65 'plaz':54 'present':28 'qued':57 'ref':29 'registr':1,74 'river':20 'rya':14 'salud':66 'sant':4 'senor':16 'sierr':8 'sistem':27 'usted':68	2026-03-03 16:52:00+00	3
5	5	7	16	5	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\nSanta Cruz de la Sierra, 17 de marzo de 2026\nDIR-SIS 046/2026\nSeñor(a):\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\nPresente\nRef.: Solicitud de designación de docentes interinos\nDe mi consideración:\nSolicita la designación de dos docentes interinos para cubrir grupos sin docente.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\nSin otro particular, saludo a usted atentamente.\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\nDocumento de demostración del sistema. Personas y datos inventados.\n	'046/2026':31 '17':23 '2026':27 'agradezc':63 'antel':83 'atent':81 'carrer':13,87 'cienci':5 'computacion':8 'consider':64 'consideracion':50 'consult':74 'cronenbold':36 'cruz':19 'cualqui':73 'cubr':59 'dat':99 'demostracion':94 'designacion':44,53 'dir':29 'dir-sis':28 'direccion':11 'director':85 'disposicion':71 'docent':46,56,62 'document':92 'dos':55 'elvir':35 'facult':1 'ficct':39 'grup':60 'indic':67 'ingenieri':3,15,89 'interin':47,57 'invent':100 'marcel':82 'marz':25 'msc':34 'particul':77 'person':97 'plaz':66 'present':40 'qued':69 'ref':41 'river':84 'sal':37 'salud':78 'sant':18 'senor':32 'sierr':22 'sis':30 'sistem':17,91,96 'solicit':51 'solicitud':42 'telecomun':10 'usted':80 'vicedecanat':38	2026-03-17 12:59:00+00	3
6	6	8	27	6	Dirección Universitaria de Planificación\n\nSanta Cruz de la Sierra, 5 de mayo de 2026\nPLAN 131/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Solicitud de indicadores de gestión del primer trimestre\n\nDe mi consideración:\n\nSolicita los indicadores de titulación, eventos y ejecución del POA.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nIng. Gloria Canedo Soria\n\nDirección Universitaria de Planificación\n\nDocumento de demostración del sistema. Personas y datos inventados.	'131/2026':16 '2026':14 '5':10 'agradezc':52 'antel':20 'atent':70 'caned':73 'carrer':24 'consider':53 'consideracion':41 'consult':63 'cruz':6 'cualqui':62 'dat':86 'demostracion':81 'direccion':1,75 'director':22 'disposicion':60 'document':79 'ejecucion':49 'event':47 'gestion':35 'glori':72 'indic':33,44,56 'ing':71 'ingenieri':26 'invent':87 'marcel':19 'may':12 'particul':66 'person':84 'plan':15 'planificacion':4,78 'plaz':55 'poa':51 'present':29 'prim':37 'qued':58 'ref':30 'river':21 'salud':67 'sant':5 'senor':17 'sierr':9 'sistem':28,83 'solicit':42 'solicitud':31 'sori':74 'titulacion':46 'trimestr':38 'universitari':2,76 'usted':69	2026-05-05 12:35:00+00	3
7	7	9	28	7	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 12 de mayo de 2026\nDIR-SIS 069/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Propuesta de mesas examinadoras 1-2026\n\nDe mi consideración:\n\nRemite la propuesta de fechas, aulas y docentes para las mesas examinadoras.\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	'-2026':47 '069/2026':31 '1':46 '12':23 '2026':27 'agradezc':63 'antel':83 'atent':81 'aul':56 'carrer':13,87 'cienci':5 'computacion':8 'consider':64 'consideracion':50 'consult':74 'cronenbold':36 'cruz':19 'cualqui':73 'dat':99 'demostracion':94 'dir':29 'dir-sis':28 'direccion':11 'director':85 'disposicion':71 'docent':58 'document':92 'elvir':35 'examin':45,62 'facult':1 'fech':55 'ficct':39 'indic':67 'ingenieri':3,15,89 'invent':100 'marcel':82 'may':25 'mes':44,61 'msc':34 'particul':77 'person':97 'plaz':66 'present':40 'propuest':42,53 'qued':69 'ref':41 'remit':51 'river':84 'sal':37 'salud':78 'sant':18 'senor':32 'sierr':22 'sis':30 'sistem':17,91,96 'telecomun':10 'usted':80 'vicedecanat':38	2026-05-12 18:18:00+00	3
8	8	10	38	8	Registro y Admisiones\n\nSanta Cruz de la Sierra, 16 de junio de 2026\nRYA 336/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Plazos de cambio de carrera y traspaso para 2-2026\n\nDe mi consideración:\n\nComunica los plazos de recepción y los formularios vigentes.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nLic. Noemí Barrientos Áñez\nRegistro y Admisiones\n\nDocumento de demostración del sistema. Personas y datos inventados.	'-2026':39 '16':9 '2':38 '2026':13 '336/2026':15 'admision':3,77 'agradezc':52 'anez':74 'antel':19 'atent':70 'barrient':73 'cambi':32 'carrer':23,34 'comun':43 'consider':53 'consideracion':42 'consult':63 'cruz':5 'cualqui':62 'dat':85 'demostracion':80 'director':21 'disposicion':60 'document':78 'formulari':50 'indic':56 'ingenieri':25 'invent':86 'juni':11 'lic':71 'marcel':18 'noemi':72 'particul':66 'person':83 'plaz':30,45,55 'present':28 'qued':58 'recepcion':47 'ref':29 'registr':1,75 'river':20 'rya':14 'salud':67 'sant':4 'senor':16 'sierr':8 'sistem':27,82 'traspas':36 'usted':69 'vigent':51	2026-06-17 16:31:00+00	3
9	9	11	45	9	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 15 de julio de 2026\nDIR-SIS 099/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Remisión de la oferta académica 2-2026 para aprobación\n\nDe mi consideración:\n\nRemite la oferta del segundo semestre para su revisión y aprobación.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	'-2026':48 '099/2026':31 '15':23 '2':47 '2026':27 'academ':46 'agradezc':65 'antel':85 'aprobacion':50,64 'atent':83 'carrer':13,89 'cienci':5 'computacion':8 'consider':66 'consideracion':53 'consult':76 'cronenbold':36 'cruz':19 'cualqui':75 'dat':101 'demostracion':96 'dir':29 'dir-sis':28 'direccion':11 'director':87 'disposicion':73 'document':94 'elvir':35 'facult':1 'ficct':39 'indic':69 'ingenieri':3,15,91 'invent':102 'juli':25 'marcel':84 'msc':34 'ofert':45,56 'particul':79 'person':99 'plaz':68 'present':40 'qued':71 'ref':41 'remision':42 'remit':54 'revision':62 'river':86 'sal':37 'salud':80 'sant':18 'segund':58 'semestr':59 'senor':32 'sierr':22 'sis':30 'sistem':17,93,98 'telecomun':10 'usted':82 'vicedecanat':38	2026-07-15 18:20:00+00	3
10	10	12	53	10	Dirección de Investigación\n\nSanta Cruz de la Sierra, 17 de agosto de 2026\nDICYT 347/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Resultados de la convocatoria de investigación\n\nDe mi consideración:\n\nComunica la aprobación de un perfil de investigación de la carrera.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nDra. Amparo Villagómez Ruiz\n\nDirección de Investigación\n\nDocumento de demostración del sistema. Personas y datos inventados.	'17':9 '2026':13 '347/2026':15 'agost':11 'agradezc':50 'ampar':70 'antel':19 'aprobacion':41 'atent':68 'carrer':23,49 'comun':39 'consider':51 'consideracion':38 'consult':61 'convocatori':33 'cruz':5 'cualqui':60 'dat':83 'demostracion':78 'dicyt':14 'direccion':1,73 'director':21 'disposicion':58 'document':76 'dra':69 'indic':54 'ingenieri':25 'invent':84 'investigacion':3,35,46,75 'marcel':18 'particul':64 'perfil':44 'person':81 'plaz':53 'present':28 'qued':56 'ref':29 'result':30 'river':20 'ruiz':72 'salud':65 'sant':4 'senor':16 'sierr':8 'sistem':27,80 'usted':67 'villagomez':71	2026-08-18 13:20:00+00	3
11	11	13	57	11	Dirección Universitaria de Planificación\n\nSanta Cruz de la Sierra, 8 de septiembre de 2026\nPLAN 125/2026\n\nSeñor(a):\n\nMarcelo Antelo Rivero\n\nDirector de Carrera de Ingeniería en Sistemas\nPresente\n\nRef.: Actualización del plan de estudios\n\nDe mi consideración:\n\nInvita a presentar la propuesta de actualización curricular y su cronograma.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nIng. Gloria Canedo Soria\n\nDirección Universitaria de Planificación\n\nDocumento de demostración del sistema. Personas y datos inventados.	'125/2026':16 '2026':14 '8':10 'actualizacion':31,45 'agradezc':50 'antel':20 'atent':68 'caned':71 'carrer':24 'consider':51 'consideracion':38 'consult':61 'cronogram':49 'cruz':6 'cualqui':60 'curricul':46 'dat':84 'demostracion':79 'direccion':1,73 'director':22 'disposicion':58 'document':77 'estudi':35 'glori':70 'indic':54 'ing':69 'ingenieri':26 'invent':85 'invit':39 'marcel':19 'particul':64 'person':82 'plan':15,33 'planificacion':4,76 'plaz':53 'present':29,41 'propuest':43 'qued':56 'ref':30 'river':21 'salud':65 'sant':5 'senor':17 'septiembr':12 'sierr':9 'sistem':28,81 'sori':72 'universitari':2,74 'usted':67	2026-09-09 15:03:00+00	3
12	12	14	66	12	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 14 de octubre de 2026\nDIR-SIS 131/2026\n\nSeñor(a):\n\nMSc. Elvira Cronenbold Salas\nVicedecanato FICCT\n\nPresente\n\nRef.: Propuesta de mesas examinadoras 2-2026\n\nDe mi consideración:\n\nRemite la propuesta de mesas del segundo semestre.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	'-2026':47 '131/2026':31 '14':23 '2':46 '2026':27 'agradezc':59 'antel':79 'atent':77 'carrer':13,83 'cienci':5 'computacion':8 'consider':60 'consideracion':50 'consult':70 'cronenbold':36 'cruz':19 'cualqui':69 'dat':95 'demostracion':90 'dir':29 'dir-sis':28 'direccion':11 'director':81 'disposicion':67 'document':88 'elvir':35 'examin':45 'facult':1 'ficct':39 'indic':63 'ingenieri':3,15,85 'invent':96 'marcel':78 'mes':44,55 'msc':34 'octubr':25 'particul':73 'person':93 'plaz':62 'present':40 'propuest':42,53 'qued':65 'ref':41 'remit':51 'river':80 'sal':37 'salud':74 'sant':18 'segund':57 'semestr':58 'senor':32 'sierr':22 'sis':30 'sistem':17,87,92 'telecomun':10 'usted':76 'vicedecanat':38	2026-10-14 20:01:00+00	3
13	13	15	70	13	Facultad de Ingeniería en Ciencias de la Computación y Telecomunicaciones\nDirección de Carrera de Ingeniería en Sistemas\n\nSanta Cruz de la Sierra, 4 de noviembre de 2026\nDIR-SIS 135/2026\n\nSeñor(a):\nLic. Óscar Tarradelles Peña\nDirección Administrativa y Financiera\n\nPresente\n\nRef.: Solicitud de reposición de proyectores\n\nDe mi consideración:\n\nSolicita la reposición de dos proyectores dados de baja.\n\nAgradezco considerar los plazos indicados y quedo a disposición para cualquier consulta.\n\nSin otro particular, saludo a usted atentamente.\n\nMarcelo Antelo Rivero\nDirector de Carrera de Ingeniería en Sistemas\n\nDocumento de demostración del sistema. Personas y datos inventados.	'135/2026':31 '2026':27 '4':23 'administr':39 'agradezc':61 'antel':81 'atent':79 'baj':60 'carrer':13,85 'cienci':5 'computacion':8 'consider':62 'consideracion':51 'consult':72 'cruz':19 'cualqui':71 'dad':58 'dat':97 'demostracion':92 'dir':29 'dir-sis':28 'direccion':11,38 'director':83 'disposicion':69 'document':90 'dos':56 'facult':1 'financ':41 'indic':65 'ingenieri':3,15,87 'invent':98 'lic':34 'marcel':80 'noviembr':25 'oscar':35 'particul':75 'pen':37 'person':95 'plaz':64 'present':42 'proyector':48,57 'qued':67 'ref':43 'reposicion':46,54 'river':82 'salud':76 'sant':18 'senor':32 'sierr':22 'sis':30 'sistem':17,89,94 'solicit':52 'solicitud':44 'tarradell':36 'telecomun':10 'usted':78	2026-11-04 19:26:00+00	3
\.


--
-- Data for Name: tipo_tramite; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.tipo_tramite (codigo, nombre, caso_especial, habilitado, nota, compara_ppa, pide_procedencia, unidad_sugerida) FROM stdin;
CARRERA_PARALELA	Carrera paralela	f	t	\N	t	f	Registro y Trámites (campus)
TRASPASO	Traspaso	f	t	\N	t	f	Registro y Trámites (campus)
CAMBIO_CARRERA	Cambio de carrera	f	t	Desde otra facultad. Si la carrera de origen es de la FICCT, use «Cambio de carrera dentro de la facultad».	t	f	Registro y Trámites (campus)
CAMBIO_RESIDENCIA	Cambio de residencia	f	t	\N	t	t	Registro y Trámites (campus)
CASO_ESPECIAL_ACADEMICO	Caso especial académico	t	t	Inscripción de materias que no se puede hacer por la vía normal.	f	f	CPD
EXENCION_CUP_PSA	Exención de pruebas de ingreso CUP/PSA	f	t	Para profesionales titulados en la UAGRM.	f	f	Registro y Trámites (campus)
CAMBIO_CARRERA_INTERNO	Cambio de carrera dentro de la facultad	f	t	La carrera de origen es de la FICCT.	t	f	Registro y Trámites (campus)
\.


--
-- Data for Name: titulado; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.titulado (id, estudiante_nombre, estudiante_registro, modalidad, fecha_defensa, nota_final, acta_documento_id, observacion, registrado_en, registrado_por_id) FROM stdin;
1	Adrián David Parada Núñez	218065211	Examen de grado	2025-05-15	98.00	23	Mención de honor del tribunal.	2026-02-16 12:26:00+00	3
2	Camilo Choque Flores	220083122	Tesis	2025-04-16	68.00	24	\N	2026-02-16 12:46:00+00	3
3	Daniela Melgar Durán	217093590	Excelencia académica	2025-11-07	95.00	25	Mención de honor del tribunal.	2026-02-16 12:55:00+00	3
4	Denisse Barbery Landívar	219092134	Examen de grado	2025-08-06	86.00	26	\N	2026-02-16 13:40:00+00	3
5	Óscar Salvatierra Cuéllar	218033940	Trabajo dirigido	2025-12-16	72.00	27	\N	2026-02-16 14:23:00+00	3
6	Dante Salvatierra Justiniano	220067601	Examen de grado	2025-02-18	86.00	28	\N	2026-02-16 14:27:00+00	3
7	Elena del Carmen Velarde Egüez	220045720	Trabajo dirigido	2025-11-05	87.00	29	\N	2026-02-16 14:31:00+00	3
8	Germán Rafael Salvatierra Balcázar	218080486	Excelencia académica	2025-11-14	92.00	30	\N	2026-02-16 15:04:00+00	3
9	Ivana Isabel Núñez Mamani	219043781	Trabajo dirigido	2025-07-14	73.00	31	\N	2026-02-16 15:11:00+00	3
10	Nicolás Luis Céspedes Peinado	220024468	Tesis	2025-02-17	69.00	32	\N	2026-02-16 15:33:00+00	3
11	Ramiro Rafael Flores Oliva	217024353	Excelencia académica	2025-10-15	91.00	33	\N	2026-02-16 15:57:00+00	3
12	Adrián Cuéllar Durán	219081812	Proyecto de grado	2025-04-03	81.00	34	\N	2026-02-16 16:05:00+00	3
13	Valeria Justiniano Gutiérrez	219085528	Excelencia académica	2025-05-19	88.00	35	\N	2026-02-16 17:39:00+00	3
14	Vicente Andrés Landívar Núñez	217041463	Excelencia académica	2025-11-24	90.00	36	\N	2026-02-16 18:59:00+00	3
15	Cristian David Flores Oliva	218072231	Examen de grado	2025-05-26	90.00	37	\N	2026-02-16 19:50:00+00	3
16	Karen Justiniano Landívar	213074643	Excelencia académica	2021-08-18	97.00	38	Mención de honor del tribunal.	2026-02-17 12:56:00+00	3
17	Fabricio Landívar Melgar	213032432	Trabajo dirigido	2021-11-10	78.00	39	\N	2026-02-17 13:01:00+00	3
18	Óscar Andrés Justiniano Arteaga	216068380	Tesis	2021-04-05	96.00	40	Mención de honor del tribunal.	2026-02-17 13:16:00+00	3
19	Carolina María Vaca Céspedes	214064521	Tesis	2021-02-19	83.00	41	\N	2026-02-17 15:35:00+00	3
20	Marcos Andrés Tórrez Encinas	214056284	Tesis	2021-05-14	89.00	42	\N	2026-02-17 15:55:00+00	3
21	Luciana Paola Barbery Mamani	216026318	Proyecto de grado	2021-05-03	97.00	43	Mención de honor del tribunal.	2026-02-17 17:17:00+00	3
22	Mariana Belén Egüez Saucedo	216084643	Excelencia académica	2021-08-13	98.00	44	Mención de honor del tribunal.	2026-02-17 19:57:00+00	3
23	Bruno Vaca Choque	215078264	Tesis	2022-04-14	66.00	47	\N	2026-02-18 15:04:00+00	3
24	Mauricio Gutiérrez Salvatierra	216014683	Excelencia académica	2022-12-22	95.00	48	Mención de honor del tribunal.	2026-02-18 16:37:00+00	3
25	Pablo Miguel Quiroga Vaca	217074759	Tesis	2022-07-11	90.00	49	\N	2026-02-18 16:48:00+00	3
26	Limbert José Franco Heredia	216045523	Tesis	2022-08-25	75.00	50	\N	2026-02-18 18:33:00+00	3
27	Ignacio Rafael Hurtado Urquiza	217091715	Excelencia académica	2022-11-22	88.00	51	\N	2026-02-18 18:37:00+00	3
28	Olivia Paola Oliva Barbery	215038827	Trabajo dirigido	2022-03-21	88.00	52	\N	2026-02-18 19:32:00+00	3
29	Luciana Mamani Landívar	215096071	Examen de grado	2022-03-11	69.00	53	\N	2026-02-18 19:45:00+00	3
30	Limbert Barbery Guzmán	216077327	Examen de grado	2022-05-16	77.00	54	\N	2026-02-18 20:41:00+00	3
31	Mauricio Roca Cuéllar	214094796	Trabajo dirigido	2022-05-24	63.00	55	\N	2026-02-18 21:00:00+00	3
32	Alejandra Mamani Parada	215013693	Proyecto de grado	2023-09-13	96.00	57	Mención de honor del tribunal.	2026-02-19 12:09:00+00	3
33	Álvaro Andrés Roca Melgar	218064464	Tesis	2023-12-04	86.00	58	\N	2026-02-19 12:29:00+00	3
34	Yesenia Parada Salvatierra	215085889	Proyecto de grado	2023-02-23	64.00	59	\N	2026-02-19 13:21:00+00	3
35	Jimena Parada Heredia	215047764	Tesis	2023-07-06	72.00	60	\N	2026-02-19 14:18:00+00	3
36	Adrián Zabala Mamani	217034051	Proyecto de grado	2023-11-13	96.00	61	Mención de honor del tribunal.	2026-02-19 14:23:00+00	3
37	Diego Miguel Melgar Heredia	215050231	Excelencia académica	2023-09-21	92.00	62	\N	2026-02-19 14:41:00+00	3
38	Wálter Mamani Urquiza	217088075	Trabajo dirigido	2023-10-16	68.00	63	\N	2026-02-19 15:10:00+00	3
39	Gabriela Barbery Saucedo	216039365	Tesis	2023-07-26	94.00	64	\N	2026-02-19 16:38:00+00	3
40	Mauricio Enrique Velarde Arteaga	215061069	Tesis	2023-07-10	84.00	65	\N	2026-02-19 16:44:00+00	3
41	Irene Sofía Egüez Encinas	215038179	Trabajo dirigido	2023-09-12	70.00	66	\N	2026-02-19 18:18:00+00	3
42	Erick Moreno Barbery	217094820	Proyecto de grado	2023-12-04	80.00	67	\N	2026-02-19 18:28:00+00	3
43	Álvaro Rafael Landívar Céspedes	216031731	Tesis	2023-07-10	73.00	68	\N	2026-02-19 18:57:00+00	3
44	Rocío Sofía Cuéllar Egüez	218029024	Proyecto de grado	2024-07-22	92.00	69	\N	2026-02-20 12:14:00+00	3
45	Lorena Balcázar Durán	218022151	Excelencia académica	2024-04-15	90.00	70	\N	2026-02-20 13:39:00+00	3
46	Hernán Salvatierra Saucedo	219031754	Proyecto de grado	2024-09-16	86.00	71	\N	2026-02-20 14:54:00+00	3
47	Valeria Cecilia Ortiz Saucedo	217072315	Excelencia académica	2024-12-16	97.00	72	Mención de honor del tribunal.	2026-02-20 15:02:00+00	3
48	Jhonatan Guzmán Ribera	216035469	Tesis	2024-03-04	97.00	73	Mención de honor del tribunal.	2026-02-20 16:31:00+00	3
49	Bruno Miguel Núñez Egüez	217055461	Proyecto de grado	2024-04-22	62.00	74	\N	2026-02-20 16:46:00+00	3
50	Gisela Tórrez Arteaga	216022494	Tesis	2024-12-05	96.00	75	Mención de honor del tribunal.	2026-02-20 17:29:00+00	3
51	Karen Aguilera Heredia	217076888	Examen de grado	2024-09-05	68.00	76	\N	2026-02-20 17:33:00+00	3
52	Estefanía del Carmen Peinado Salvatierra	217067548	Excelencia académica	2024-10-28	91.00	77	\N	2026-02-20 19:32:00+00	3
53	Estefanía Zabala Heredia	218073474	Tesis	2024-06-18	67.00	78	\N	2026-02-20 20:03:00+00	3
54	Cristian Arteaga Cuéllar	218086345	Tesis	2024-03-18	70.00	79	\N	2026-02-20 20:09:00+00	3
55	Camilo Roca Parada	218050910	Trabajo dirigido	2026-03-16	81.00	84	\N	2026-03-18 17:22:00+00	3
56	Fabricio Heredia Egüez	220019984	Tesis	2026-03-17	62.00	86	\N	2026-03-19 12:57:00+00	3
57	Leandro Ortiz Tórrez	219035960	Trabajo dirigido	2026-04-02	89.00	91	\N	2026-04-06 12:21:00+00	3
58	Beatriz Sofía Heredia Núñez	219066277	Excelencia académica	2026-04-20	92.00	98	\N	2026-04-22 20:22:00+00	3
59	Germán Cuéllar Egüez	220021588	Tesis	2026-05-04	80.00	100	\N	2026-05-06 15:12:00+00	3
60	Irene María Barbery Flores	221049571	Examen de grado	2026-07-03	74.00	121	\N	2026-07-06 15:01:00+00	3
61	Camila Paola Limpias Justiniano	219038814	Examen de grado	2026-07-06	75.00	123	\N	2026-07-08 20:23:00+00	3
62	Estefanía del Carmen Hurtado Durán	221047951	Excelencia académica	2026-07-13	88.00	128	\N	2026-07-15 15:12:00+00	3
63	Limbert Zabala Tórrez	218027221	Proyecto de grado	2026-09-01	97.00	139	Mención de honor del tribunal.	2026-09-03 16:41:00+00	3
64	Melany Paola Terrazas Egüez	218078665	Trabajo dirigido	2026-09-17	80.00	141	\N	2026-09-21 14:55:00+00	3
65	Ignacio Landívar Núñez	220017840	Tesis	2026-10-26	84.00	151	\N	2026-10-28 18:19:00+00	3
66	Iván Tórrez Núñez	220014014	Examen de grado	2026-11-02	74.00	156	\N	2026-11-04 19:44:00+00	3
67	Tomás Javier Saucedo Zabala	221037525	Trabajo dirigido	2026-11-10	95.00	158	Mención de honor del tribunal.	2026-11-12 13:58:00+00	3
68	Sebastián Andrés Terrazas Aguilera	219098484	Tesis	2026-11-19	86.00	163	\N	2026-11-23 16:43:00+00	3
\.


--
-- Data for Name: titulado_titulo; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.titulado_titulo (id, titulado_id, numero, registrado_en, registrado_por_id) FROM stdin;
1	16	T-2021-5798	2026-02-17 12:58:00+00	3
2	17	T-2021-3964	2026-02-17 13:02:00+00	3
3	18	T-2021-6567	2026-02-17 13:20:00+00	3
4	19	T-2021-4783	2026-02-17 15:39:00+00	3
5	20	T-2021-7736	2026-02-17 15:57:00+00	3
6	21	T-2021-3525	2026-02-17 17:20:00+00	3
7	22	T-2021-8287	2026-02-17 19:59:00+00	3
8	23	T-2022-2076	2026-02-18 15:07:00+00	3
9	24	T-2022-6495	2026-02-18 16:38:00+00	3
10	25	T-2022-9928	2026-02-18 16:49:00+00	3
11	26	T-2022-4764	2026-02-18 18:35:00+00	3
12	27	T-2022-6415	2026-02-18 18:38:00+00	3
13	28	T-2022-4588	2026-02-18 19:35:00+00	3
14	29	T-2022-2304	2026-02-18 19:48:00+00	3
15	30	T-2022-4222	2026-02-18 20:43:00+00	3
16	31	T-2022-5004	2026-02-18 21:01:00+00	3
17	32	T-2023-4585	2026-02-19 12:11:00+00	3
18	33	T-2023-9208	2026-02-19 12:32:00+00	3
19	34	T-2023-4632	2026-02-19 13:24:00+00	3
20	35	T-2023-2219	2026-02-19 14:22:00+00	3
21	36	T-2023-9797	2026-02-19 14:27:00+00	3
22	37	T-2023-1979	2026-02-19 14:43:00+00	3
23	38	T-2023-4476	2026-02-19 15:13:00+00	3
24	39	T-2023-9551	2026-02-19 16:40:00+00	3
25	40	T-2023-4027	2026-02-19 16:48:00+00	3
26	41	T-2023-1008	2026-02-19 18:21:00+00	3
27	42	T-2023-7174	2026-02-19 18:31:00+00	3
28	43	T-2023-4068	2026-02-19 19:01:00+00	3
29	44	T-2024-7388	2026-02-20 12:17:00+00	3
30	45	T-2024-3458	2026-02-20 13:41:00+00	3
31	46	T-2024-6290	2026-02-20 14:58:00+00	3
32	47	T-2024-9659	2026-02-20 15:06:00+00	3
33	48	T-2024-9539	2026-02-20 16:34:00+00	3
34	49	T-2024-3852	2026-02-20 16:49:00+00	3
35	50	T-2024-2586	2026-02-20 17:30:00+00	3
36	51	T-2024-3317	2026-02-20 17:37:00+00	3
37	52	T-2024-2800	2026-02-20 19:36:00+00	3
38	53	T-2024-2982	2026-02-20 20:05:00+00	3
39	54	T-2024-2864	2026-02-20 20:12:00+00	3
40	1	T-2025-6024	2026-06-15 14:26:00+00	3
41	3	T-2025-7578	2026-06-15 15:12:00+00	3
42	15	T-2025-3940	2026-06-15 15:59:00+00	3
43	5	T-2025-4297	2026-06-15 19:34:00+00	3
44	7	T-2025-5184	2026-06-15 19:39:00+00	3
45	13	T-2025-1551	2026-06-15 20:00:00+00	3
46	4	T-2025-6830	2026-06-15 20:15:00+00	3
47	11	T-2025-2289	2026-06-15 20:27:00+00	3
48	2	T-2025-9627	2026-06-15 20:29:00+00	3
49	9	T-2025-6986	2026-06-15 20:50:00+00	3
\.


--
-- Data for Name: trabajo_grado; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.trabajo_grado (id, titulo, tipo, estudiante_nombre, estudiante_registro, docente_tutor_id, linea_investigacion, fecha_registro, registrado_en, registrado_por_id) FROM stdin;
1	Sistema de gestión de citas para centros de salud municipales	PROYECTO_GRADO	Vicente Franco Zabala	217021553	1	Ingeniería de software	2026-02-10	2026-02-10 18:19:00+00	2
2	Monitoreo de calidad del aire con sensores de bajo costo	INVESTIGACION_DOCENTE	\N	\N	24	Internet de las cosas	2026-02-17	2026-02-17 15:14:00+00	2
3	Uso de tableros de control en la gestión académica	INVESTIGACION_DOCENTE	\N	\N	43	Analítica educativa	2026-02-24	2026-02-24 13:22:00+00	2
4	Modelo de clasificación de plagas en cultivos de soya mediante imágenes	TESIS	Tomás José Franco Yabeta	220065813	12	Inteligencia artificial	2026-03-11	2026-03-11 20:57:00+00	2
5	Comercio electrónico para asociaciones de artesanos	PROYECTO_GRADO	Camilo Enrique Hurtado Guzmán	218088251	31	Ingeniería de software	2026-03-18	2026-03-18 15:54:00+00	2
6	Aplicación móvil para el control de rutas de recolección de residuos	PROYECTO_GRADO	Adrián Javier Oliva Peinado	218096112	23	Sistemas de información	2026-04-13	2026-04-13 14:43:00+00	2
7	Predicción de demanda en farmacias de barrio	TESIS	Bruno Arteaga Flores	217081299	42	Inteligencia artificial	2026-04-20	2026-04-20 19:28:00+00	2
8	Plataforma web para el seguimiento de egresados	PROYECTO_GRADO	Sebastián Guzmán Terrazas	220051479	34	Sistemas de información	2026-05-13	2026-05-13 17:00:00+00	2
9	Sistema de inventario para laboratorios académicos	PROYECTO_GRADO	Gonzalo Roca Choque	221048275	3	Sistemas de información	2026-05-20	2026-05-20 14:47:00+00	2
10	Detección de intrusiones en redes de pequeñas empresas	TESIS	Jimena Belén Núñez Vaca	221045950	41	Redes y seguridad	2026-06-15	2026-06-15 18:26:00+00	2
11	Asistente de lectura para personas con baja visión	PROYECTO_GRADO	Valeria Isabel Landívar Saucedo	221077907	14	Accesibilidad	2026-06-22	2026-06-22 13:17:00+00	2
12	Sistema de apoyo a la planificación de horarios universitarios	TESIS	Ignacio José Balcázar Melgar	220088400	2	Optimización	2026-07-15	2026-07-15 13:44:00+00	2
13	Evaluación de arquitecturas de microservicios en trámites públicos	TESIS	Silvana Guzmán Urquiza	219065145	21	Arquitectura de software	2026-07-22	2026-07-22 19:59:00+00	2
14	Deserción estudiantil en los primeros semestres: factores asociados	INVESTIGACION_DOCENTE	\N	\N	13	Analítica educativa	2026-08-17	2026-08-17 15:56:00+00	2
15	Geolocalización de puntos de agua en comunidades rurales	PROYECTO_GRADO	Marcos David Roca Cuéllar	217091197	32	Sistemas de información geográfica	2026-08-24	2026-08-24 15:34:00+00	2
\.


--
-- Data for Name: trabajo_grado_estado; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.trabajo_grado_estado (id, trabajo_id, estado, observacion, registrado_en, registrado_por_id) FROM stdin;
1	1	EN_CURSO	\N	2026-02-10 18:19:00+00	2
2	2	EN_CURSO	\N	2026-02-17 15:14:00+00	2
3	3	EN_CURSO	\N	2026-02-24 13:22:00+00	2
4	4	EN_CURSO	\N	2026-03-11 20:57:00+00	2
5	5	EN_CURSO	\N	2026-03-18 15:54:00+00	2
6	6	EN_CURSO	\N	2026-04-13 14:43:00+00	2
7	7	EN_CURSO	\N	2026-04-20 19:28:00+00	2
8	8	EN_CURSO	\N	2026-05-13 17:00:00+00	2
9	9	EN_CURSO	\N	2026-05-20 14:47:00+00	2
10	1	CONCLUIDO	Defensa aprobada ante el tribunal.	2026-06-01 12:03:00+00	2
11	10	EN_CURSO	\N	2026-06-15 18:26:00+00	2
12	11	EN_CURSO	\N	2026-06-22 13:17:00+00	2
13	12	EN_CURSO	\N	2026-07-15 13:44:00+00	2
14	13	EN_CURSO	\N	2026-07-22 19:59:00+00	2
15	7	CONCLUIDO	Defensa aprobada ante el tribunal.	2026-08-10 12:33:00+00	2
16	14	EN_CURSO	\N	2026-08-17 15:56:00+00	2
17	15	EN_CURSO	\N	2026-08-24 15:34:00+00	2
18	8	CONCLUIDO	Defensa aprobada ante el tribunal.	2026-08-31 19:49:00+00	2
19	12	CANCELADO	El estudiante cambió de modalidad de titulación.	2026-09-14 12:06:00+00	2
20	13	CONCLUIDO	Defensa aprobada ante el tribunal.	2026-11-09 16:48:00+00	2
21	14	CONCLUIDO	Defensa aprobada ante el tribunal.	2026-12-07 13:38:00+00	2
\.


--
-- Data for Name: usuarios; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.usuarios (id, nombre_usuario, nombre_completo, perfil, hash_contrasena, activo, creado_en, creado_por_id, desactivado_en, desactivado_por_id, version) FROM stdin;
1	director	Marcelo Antelo Rivero	DIRECTOR	SIN_CONTRASENA	t	2026-02-02 12:00:00+00	\N	\N	\N	0
2	coordinacion	Lidia Roxana Suárez Mercado	COORDINACION	SIN_CONTRASENA	t	2026-02-02 12:00:00+00	1	\N	\N	0
3	secretaria	Carla Antezana Rojas	SECRETARIA	SIN_CONTRASENA	t	2026-02-02 12:01:00+00	1	\N	\N	0
4	auxiliar	Kevin Solíz Arauz	SECRETARIA	SIN_CONTRASENA	t	2026-02-02 12:02:00+00	1	\N	\N	0
5	pasante.2026	Brenda Cossío Lara	SECRETARIA	SIN_CONTRASENA	f	2026-02-02 12:03:00+00	1	2026-07-31 17:43:00+00	1	1
\.


--
-- Data for Name: ventana_recepcion; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.ventana_recepcion (id, periodo, tipo_tramite, clase, desde, hasta, documento, autoridad, observacion, correspondencia_id, registrado_en, registrado_por_id, documento_id) FROM stdin;
1	1-2026	CAMBIO_CARRERA	APERTURA	2026-02-05	2026-02-20	\N	\N	\N	\N	2026-02-02 12:06:00+00	2	1
2	1-2026	CASO_ESPECIAL_ACADEMICO	APERTURA	2026-02-23	2026-03-06	\N	\N	\N	\N	2026-02-19 12:05:00+00	2	56
3	2-2026	CAMBIO_CARRERA	APERTURA	2026-06-22	2026-07-10	\N	\N	\N	\N	2026-06-18 12:05:00+00	2	117
4	2-2026	CARRERA_PARALELA	APERTURA	2026-07-06	2026-07-24	\N	\N	\N	\N	2026-07-02 12:05:00+00	2	120
5	2-2026	TRASPASO	APERTURA	2026-07-13	2026-07-31	\N	\N	\N	\N	2026-07-09 12:05:00+00	2	124
6	2-2026	CAMBIO_RESIDENCIA	APERTURA	2026-07-13	2026-07-31	\N	\N	\N	\N	2026-07-09 12:09:00+00	2	125
7	2-2026	CAMBIO_CARRERA	AMPLIACION	2026-06-22	2026-07-17	\N	\N	\N	\N	2026-07-09 12:44:00+00	2	126
8	2-2026	CASO_ESPECIAL_ACADEMICO	APERTURA	2026-08-03	2026-08-21	\N	\N	\N	\N	2026-07-30 12:07:00+00	2	132
9	1-2027	EXENCION_CUP_PSA	APERTURA	2026-11-09	2026-11-27	\N	\N	\N	\N	2026-11-05 12:05:00+00	2	157
10	1-2027	CAMBIO_CARRERA	APERTURA	2026-12-01	2026-12-23	\N	\N	\N	\N	2026-11-27 12:05:00+00	2	169
11	1-2027	CAMBIO_CARRERA_INTERNO	APERTURA	2026-12-01	2026-12-23	\N	\N	\N	\N	2026-11-27 12:09:00+00	2	170
12	1-2027	CASO_ESPECIAL_ACADEMICO	APERTURA	2027-02-15	2027-02-26	\N	\N	\N	\N	2026-12-10 12:05:00+00	2	177
\.


--
-- Name: alerta_atencion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.alerta_atencion_id_seq', 2, true);


--
-- Name: bitacora_auditoria_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.bitacora_auditoria_id_seq', 2341, true);


--
-- Name: cobertura_docente_estado_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.cobertura_docente_estado_id_seq', 11, true);


--
-- Name: cobertura_docente_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.cobertura_docente_id_seq', 6, true);


--
-- Name: convocatoria_docente_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.convocatoria_docente_id_seq', 5, true);


--
-- Name: convocatoria_estado_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.convocatoria_estado_id_seq', 14, true);


--
-- Name: correspondencia_actuacion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.correspondencia_actuacion_id_seq', 224, true);


--
-- Name: correspondencia_adjunto_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.correspondencia_adjunto_id_seq', 16, true);


--
-- Name: correspondencia_correccion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.correspondencia_correccion_id_seq', 2, true);


--
-- Name: correspondencia_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.correspondencia_id_seq', 85, true);


--
-- Name: correspondencia_relacion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.correspondencia_relacion_id_seq', 29, true);


--
-- Name: cupo_referencia_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.cupo_referencia_id_seq', 1, false);


--
-- Name: cupo_tramite_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.cupo_tramite_id_seq', 1, false);


--
-- Name: docente_datos_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.docente_datos_id_seq', 58, true);


--
-- Name: docente_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.docente_id_seq', 56, true);


--
-- Name: docente_origen_postulacion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.docente_origen_postulacion_id_seq', 4, true);


--
-- Name: docente_vigencia_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.docente_vigencia_id_seq', 58, true);


--
-- Name: evento_documento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.evento_documento_id_seq', 39, true);


--
-- Name: evento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.evento_id_seq', 24, true);


--
-- Name: evento_participante_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.evento_participante_id_seq', 339, true);


--
-- Name: malla_borrador_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.malla_borrador_id_seq', 1, true);


--
-- Name: malla_documento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.malla_documento_id_seq', 2, true);


--
-- Name: malla_equivalencia_anulacion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.malla_equivalencia_anulacion_id_seq', 1, false);


--
-- Name: malla_equivalencia_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.malla_equivalencia_id_seq', 6, true);


--
-- Name: malla_materia_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.malla_materia_id_seq', 109, true);


--
-- Name: malla_relacion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.malla_relacion_id_seq', 128, true);


--
-- Name: malla_version_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.malla_version_id_seq', 2, true);


--
-- Name: malla_vigencia_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.malla_vigencia_id_seq', 2, true);


--
-- Name: mesa_curso_docente_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.mesa_curso_docente_id_seq', 98, true);


--
-- Name: mesa_curso_documento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.mesa_curso_documento_id_seq', 1, true);


--
-- Name: mesa_curso_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.mesa_curso_id_seq', 4, true);


--
-- Name: mesa_curso_oficio_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.mesa_curso_oficio_id_seq', 2, true);


--
-- Name: mesa_curso_sesion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.mesa_curso_sesion_id_seq', 54, true);


--
-- Name: mesa_curso_version_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.mesa_curso_version_id_seq', 5, true);


--
-- Name: mesa_extraordinaria_carta_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.mesa_extraordinaria_carta_id_seq', 14, true);


--
-- Name: ocr_procesamiento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.ocr_procesamiento_id_seq', 16, true);


--
-- Name: ocr_segmento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.ocr_segmento_id_seq', 248, true);


--
-- Name: ocr_texto_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.ocr_texto_id_seq', 18, true);


--
-- Name: oferta_documento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.oferta_documento_id_seq', 2, true);


--
-- Name: oferta_grupo_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.oferta_grupo_id_seq', 492, true);


--
-- Name: oferta_sesion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.oferta_sesion_id_seq', 1302, true);


--
-- Name: oferta_version_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.oferta_version_id_seq', 4, true);


--
-- Name: parametro_historial_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.parametro_historial_id_seq', 1, true);


--
-- Name: pasantia_estado_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.pasantia_estado_id_seq', 45, true);


--
-- Name: pasantia_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.pasantia_id_seq', 14, true);


--
-- Name: planificacion_documento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.planificacion_documento_id_seq', 177, true);


--
-- Name: planificacion_estado_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.planificacion_estado_id_seq', 18, true);


--
-- Name: poa_actividad_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.poa_actividad_id_seq', 35, true);


--
-- Name: poa_avance_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.poa_avance_id_seq', 82, true);


--
-- Name: poa_documento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.poa_documento_id_seq', 8, true);


--
-- Name: poa_gestion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.poa_gestion_id_seq', 5, true);


--
-- Name: poa_partida_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.poa_partida_id_seq', 15, true);


--
-- Name: postulacion_cv_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.postulacion_cv_id_seq', 31, true);


--
-- Name: postulacion_docente_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.postulacion_docente_id_seq', 31, true);


--
-- Name: postulacion_estado_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.postulacion_estado_id_seq', 69, true);


--
-- Name: requisito_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.requisito_id_seq', 45, true);


--
-- Name: requisitos_version_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.requisitos_version_id_seq', 7, true);


--
-- Name: solicitud_actuacion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.solicitud_actuacion_id_seq', 482, true);


--
-- Name: solicitud_adjunto_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.solicitud_adjunto_id_seq', 58, true);


--
-- Name: solicitud_correccion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.solicitud_correccion_id_seq', 1, true);


--
-- Name: solicitud_determinacion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.solicitud_determinacion_id_seq', 65, true);


--
-- Name: solicitud_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.solicitud_id_seq', 84, true);


--
-- Name: solicitud_materia_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.solicitud_materia_id_seq', 84, true);


--
-- Name: solicitud_requisito_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.solicitud_requisito_id_seq', 550, true);


--
-- Name: temporada_tramite_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.temporada_tramite_id_seq', 11, true);


--
-- Name: texto_documental_validado_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.texto_documental_validado_id_seq', 13, true);


--
-- Name: titulado_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.titulado_id_seq', 68, true);


--
-- Name: titulado_titulo_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.titulado_titulo_id_seq', 49, true);


--
-- Name: trabajo_grado_estado_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.trabajo_grado_estado_id_seq', 21, true);


--
-- Name: trabajo_grado_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.trabajo_grado_id_seq', 15, true);


--
-- Name: usuarios_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.usuarios_id_seq', 5, true);


--
-- Name: ventana_recepcion_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.ventana_recepcion_id_seq', 12, true);


--
-- Name: alerta_atencion alerta_atencion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.alerta_atencion
    ADD CONSTRAINT alerta_atencion_pkey PRIMARY KEY (id);


--
-- Name: bitacora_auditoria bitacora_auditoria_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bitacora_auditoria
    ADD CONSTRAINT bitacora_auditoria_pkey PRIMARY KEY (id);


--
-- Name: cobertura_docente_estado cobertura_docente_estado_documento_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente_estado
    ADD CONSTRAINT cobertura_docente_estado_documento_id_key UNIQUE (documento_id);


--
-- Name: cobertura_docente_estado cobertura_docente_estado_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente_estado
    ADD CONSTRAINT cobertura_docente_estado_pkey PRIMARY KEY (id);


--
-- Name: cobertura_docente cobertura_docente_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente
    ADD CONSTRAINT cobertura_docente_pkey PRIMARY KEY (id);


--
-- Name: convocatoria_docente convocatoria_docente_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.convocatoria_docente
    ADD CONSTRAINT convocatoria_docente_pkey PRIMARY KEY (id);


--
-- Name: convocatoria_estado convocatoria_estado_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.convocatoria_estado
    ADD CONSTRAINT convocatoria_estado_pkey PRIMARY KEY (id);


--
-- Name: correspondencia_actuacion correspondencia_actuacion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_actuacion
    ADD CONSTRAINT correspondencia_actuacion_pkey PRIMARY KEY (id);


--
-- Name: correspondencia_adjunto correspondencia_adjunto_clave_almacenamiento_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_adjunto
    ADD CONSTRAINT correspondencia_adjunto_clave_almacenamiento_key UNIQUE (clave_almacenamiento);


--
-- Name: correspondencia_adjunto correspondencia_adjunto_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_adjunto
    ADD CONSTRAINT correspondencia_adjunto_pkey PRIMARY KEY (id);


--
-- Name: correspondencia_correccion correspondencia_correccion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_correccion
    ADD CONSTRAINT correspondencia_correccion_pkey PRIMARY KEY (id);


--
-- Name: correspondencia correspondencia_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia
    ADD CONSTRAINT correspondencia_pkey PRIMARY KEY (id);


--
-- Name: correspondencia_relacion correspondencia_relacion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_relacion
    ADD CONSTRAINT correspondencia_relacion_pkey PRIMARY KEY (id);


--
-- Name: cupo_referencia cupo_referencia_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cupo_referencia
    ADD CONSTRAINT cupo_referencia_pkey PRIMARY KEY (id);


--
-- Name: cupo_tramite cupo_tramite_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cupo_tramite
    ADD CONSTRAINT cupo_tramite_pkey PRIMARY KEY (id);


--
-- Name: docente_datos docente_datos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_datos
    ADD CONSTRAINT docente_datos_pkey PRIMARY KEY (id);


--
-- Name: docente_origen_postulacion docente_origen_postulacion_docente_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_origen_postulacion
    ADD CONSTRAINT docente_origen_postulacion_docente_id_key UNIQUE (docente_id);


--
-- Name: docente_origen_postulacion docente_origen_postulacion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_origen_postulacion
    ADD CONSTRAINT docente_origen_postulacion_pkey PRIMARY KEY (id);


--
-- Name: docente docente_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente
    ADD CONSTRAINT docente_pkey PRIMARY KEY (id);


--
-- Name: docente_vigencia docente_vigencia_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_vigencia
    ADD CONSTRAINT docente_vigencia_pkey PRIMARY KEY (id);


--
-- Name: evento_documento evento_documento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_documento
    ADD CONSTRAINT evento_documento_pkey PRIMARY KEY (id);


--
-- Name: evento_participante evento_participante_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_participante
    ADD CONSTRAINT evento_participante_pkey PRIMARY KEY (id);


--
-- Name: evento evento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento
    ADD CONSTRAINT evento_pkey PRIMARY KEY (id);


--
-- Name: flyway_schema_history flyway_schema_history_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.flyway_schema_history
    ADD CONSTRAINT flyway_schema_history_pk PRIMARY KEY (installed_rank);


--
-- Name: malla_borrador malla_borrador_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_borrador
    ADD CONSTRAINT malla_borrador_pkey PRIMARY KEY (id);


--
-- Name: malla_borrador malla_borrador_registrada_como_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_borrador
    ADD CONSTRAINT malla_borrador_registrada_como_id_key UNIQUE (registrada_como_id);


--
-- Name: malla_documento malla_documento_clave_almacenamiento_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_documento
    ADD CONSTRAINT malla_documento_clave_almacenamiento_key UNIQUE (clave_almacenamiento);


--
-- Name: malla_documento malla_documento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_documento
    ADD CONSTRAINT malla_documento_pkey PRIMARY KEY (id);


--
-- Name: malla_documento malla_documento_version_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_documento
    ADD CONSTRAINT malla_documento_version_id_key UNIQUE (version_id);


--
-- Name: malla_equivalencia_anulacion malla_equivalencia_anulacion_equivalencia_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_equivalencia_anulacion
    ADD CONSTRAINT malla_equivalencia_anulacion_equivalencia_id_key UNIQUE (equivalencia_id);


--
-- Name: malla_equivalencia_anulacion malla_equivalencia_anulacion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_equivalencia_anulacion
    ADD CONSTRAINT malla_equivalencia_anulacion_pkey PRIMARY KEY (id);


--
-- Name: malla_equivalencia malla_equivalencia_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_equivalencia
    ADD CONSTRAINT malla_equivalencia_pkey PRIMARY KEY (id);


--
-- Name: malla_materia malla_materia_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_materia
    ADD CONSTRAINT malla_materia_pkey PRIMARY KEY (id);


--
-- Name: malla_relacion malla_relacion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_relacion
    ADD CONSTRAINT malla_relacion_pkey PRIMARY KEY (id);


--
-- Name: malla_version malla_version_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_version
    ADD CONSTRAINT malla_version_pkey PRIMARY KEY (id);


--
-- Name: malla_vigencia malla_vigencia_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_vigencia
    ADD CONSTRAINT malla_vigencia_pkey PRIMARY KEY (id);


--
-- Name: mesa_curso_docente mesa_curso_docente_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_docente
    ADD CONSTRAINT mesa_curso_docente_pkey PRIMARY KEY (id);


--
-- Name: mesa_curso_documento mesa_curso_documento_clave_almacenamiento_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_documento
    ADD CONSTRAINT mesa_curso_documento_clave_almacenamiento_key UNIQUE (clave_almacenamiento);


--
-- Name: mesa_curso_documento mesa_curso_documento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_documento
    ADD CONSTRAINT mesa_curso_documento_pkey PRIMARY KEY (id);


--
-- Name: mesa_curso_oficio mesa_curso_oficio_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_oficio
    ADD CONSTRAINT mesa_curso_oficio_pkey PRIMARY KEY (id);


--
-- Name: mesa_curso mesa_curso_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso
    ADD CONSTRAINT mesa_curso_pkey PRIMARY KEY (id);


--
-- Name: mesa_curso_sesion mesa_curso_sesion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_sesion
    ADD CONSTRAINT mesa_curso_sesion_pkey PRIMARY KEY (id);


--
-- Name: mesa_curso_version mesa_curso_version_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_version
    ADD CONSTRAINT mesa_curso_version_pkey PRIMARY KEY (id);


--
-- Name: mesa_extraordinaria_carta mesa_extraordinaria_carta_documento_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_extraordinaria_carta
    ADD CONSTRAINT mesa_extraordinaria_carta_documento_id_key UNIQUE (documento_id);


--
-- Name: mesa_extraordinaria_carta mesa_extraordinaria_carta_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_extraordinaria_carta
    ADD CONSTRAINT mesa_extraordinaria_carta_pkey PRIMARY KEY (id);


--
-- Name: modalidad modalidad_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.modalidad
    ADD CONSTRAINT modalidad_pkey PRIMARY KEY (codigo);


--
-- Name: ocr_procesamiento ocr_procesamiento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_procesamiento
    ADD CONSTRAINT ocr_procesamiento_pkey PRIMARY KEY (id);


--
-- Name: ocr_segmento ocr_segmento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_segmento
    ADD CONSTRAINT ocr_segmento_pkey PRIMARY KEY (id);


--
-- Name: ocr_texto ocr_texto_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_texto
    ADD CONSTRAINT ocr_texto_pkey PRIMARY KEY (id);


--
-- Name: oferta_documento oferta_documento_documento_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_documento
    ADD CONSTRAINT oferta_documento_documento_id_key UNIQUE (documento_id);


--
-- Name: oferta_documento oferta_documento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_documento
    ADD CONSTRAINT oferta_documento_pkey PRIMARY KEY (id);


--
-- Name: oferta_grupo_compartido oferta_grupo_compartido_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_grupo_compartido
    ADD CONSTRAINT oferta_grupo_compartido_pkey PRIMARY KEY (grupo_id);


--
-- Name: oferta_grupo oferta_grupo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_grupo
    ADD CONSTRAINT oferta_grupo_pkey PRIMARY KEY (id);


--
-- Name: oferta_sesion oferta_sesion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_sesion
    ADD CONSTRAINT oferta_sesion_pkey PRIMARY KEY (id);


--
-- Name: oferta_version oferta_version_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_version
    ADD CONSTRAINT oferta_version_pkey PRIMARY KEY (id);


--
-- Name: parametro_historial parametro_historial_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.parametro_historial
    ADD CONSTRAINT parametro_historial_pkey PRIMARY KEY (id);


--
-- Name: pasantia_estado pasantia_estado_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pasantia_estado
    ADD CONSTRAINT pasantia_estado_pkey PRIMARY KEY (id);


--
-- Name: pasantia pasantia_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pasantia
    ADD CONSTRAINT pasantia_pkey PRIMARY KEY (id);


--
-- Name: planificacion_documento planificacion_documento_clave_almacenamiento_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_documento
    ADD CONSTRAINT planificacion_documento_clave_almacenamiento_key UNIQUE (clave_almacenamiento);


--
-- Name: planificacion_documento planificacion_documento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_documento
    ADD CONSTRAINT planificacion_documento_pkey PRIMARY KEY (id);


--
-- Name: planificacion_estado planificacion_estado_documento_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_estado
    ADD CONSTRAINT planificacion_estado_documento_id_key UNIQUE (documento_id);


--
-- Name: planificacion_estado planificacion_estado_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_estado
    ADD CONSTRAINT planificacion_estado_pkey PRIMARY KEY (id);


--
-- Name: poa_actividad poa_actividad_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_actividad
    ADD CONSTRAINT poa_actividad_pkey PRIMARY KEY (id);


--
-- Name: poa_avance poa_avance_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_avance
    ADD CONSTRAINT poa_avance_pkey PRIMARY KEY (id);


--
-- Name: poa_documento poa_documento_documento_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_documento
    ADD CONSTRAINT poa_documento_documento_id_key UNIQUE (documento_id);


--
-- Name: poa_documento poa_documento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_documento
    ADD CONSTRAINT poa_documento_pkey PRIMARY KEY (id);


--
-- Name: poa_gestion poa_gestion_anio_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_gestion
    ADD CONSTRAINT poa_gestion_anio_key UNIQUE (anio);


--
-- Name: poa_gestion poa_gestion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_gestion
    ADD CONSTRAINT poa_gestion_pkey PRIMARY KEY (id);


--
-- Name: poa_partida poa_partida_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_partida
    ADD CONSTRAINT poa_partida_pkey PRIMARY KEY (id);


--
-- Name: postulacion_cv postulacion_cv_clave_almacenamiento_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_cv
    ADD CONSTRAINT postulacion_cv_clave_almacenamiento_key UNIQUE (clave_almacenamiento);


--
-- Name: postulacion_cv postulacion_cv_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_cv
    ADD CONSTRAINT postulacion_cv_pkey PRIMARY KEY (id);


--
-- Name: postulacion_docente postulacion_docente_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_docente
    ADD CONSTRAINT postulacion_docente_pkey PRIMARY KEY (id);


--
-- Name: postulacion_estado postulacion_estado_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_estado
    ADD CONSTRAINT postulacion_estado_pkey PRIMARY KEY (id);


--
-- Name: requisito requisito_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requisito
    ADD CONSTRAINT requisito_pkey PRIMARY KEY (id);


--
-- Name: requisitos_version requisitos_version_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requisitos_version
    ADD CONSTRAINT requisitos_version_pkey PRIMARY KEY (id);


--
-- Name: solicitud_actuacion solicitud_actuacion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_actuacion
    ADD CONSTRAINT solicitud_actuacion_pkey PRIMARY KEY (id);


--
-- Name: solicitud_adjunto solicitud_adjunto_clave_almacenamiento_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_adjunto
    ADD CONSTRAINT solicitud_adjunto_clave_almacenamiento_key UNIQUE (clave_almacenamiento);


--
-- Name: solicitud_adjunto solicitud_adjunto_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_adjunto
    ADD CONSTRAINT solicitud_adjunto_pkey PRIMARY KEY (id);


--
-- Name: solicitud_correccion solicitud_correccion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_correccion
    ADD CONSTRAINT solicitud_correccion_pkey PRIMARY KEY (id);


--
-- Name: solicitud_determinacion solicitud_determinacion_actuacion_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_determinacion
    ADD CONSTRAINT solicitud_determinacion_actuacion_id_key UNIQUE (actuacion_id);


--
-- Name: solicitud_determinacion solicitud_determinacion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_determinacion
    ADD CONSTRAINT solicitud_determinacion_pkey PRIMARY KEY (id);


--
-- Name: solicitud_materia solicitud_materia_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_materia
    ADD CONSTRAINT solicitud_materia_pkey PRIMARY KEY (id);


--
-- Name: solicitud solicitud_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud
    ADD CONSTRAINT solicitud_pkey PRIMARY KEY (id);


--
-- Name: solicitud_requisito solicitud_requisito_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_requisito
    ADD CONSTRAINT solicitud_requisito_pkey PRIMARY KEY (id);


--
-- Name: temporada_tramite temporada_tramite_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.temporada_tramite
    ADD CONSTRAINT temporada_tramite_pkey PRIMARY KEY (id);


--
-- Name: texto_documental_validado texto_documental_validado_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.texto_documental_validado
    ADD CONSTRAINT texto_documental_validado_pkey PRIMARY KEY (id);


--
-- Name: texto_documental_validado texto_documental_validado_procesamiento_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.texto_documental_validado
    ADD CONSTRAINT texto_documental_validado_procesamiento_id_key UNIQUE (procesamiento_id);


--
-- Name: texto_documental_validado texto_documental_validado_texto_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.texto_documental_validado
    ADD CONSTRAINT texto_documental_validado_texto_id_key UNIQUE (texto_id);


--
-- Name: tipo_tramite tipo_tramite_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tipo_tramite
    ADD CONSTRAINT tipo_tramite_pkey PRIMARY KEY (codigo);


--
-- Name: titulado titulado_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.titulado
    ADD CONSTRAINT titulado_pkey PRIMARY KEY (id);


--
-- Name: titulado_titulo titulado_titulo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.titulado_titulo
    ADD CONSTRAINT titulado_titulo_pkey PRIMARY KEY (id);


--
-- Name: titulado_titulo titulado_titulo_titulado_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.titulado_titulo
    ADD CONSTRAINT titulado_titulo_titulado_id_key UNIQUE (titulado_id);


--
-- Name: trabajo_grado_estado trabajo_grado_estado_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trabajo_grado_estado
    ADD CONSTRAINT trabajo_grado_estado_pkey PRIMARY KEY (id);


--
-- Name: trabajo_grado trabajo_grado_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trabajo_grado
    ADD CONSTRAINT trabajo_grado_pkey PRIMARY KEY (id);


--
-- Name: cobertura_docente_estado uq_cobertura_estado; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente_estado
    ADD CONSTRAINT uq_cobertura_estado UNIQUE (cobertura_id, secuencia);


--
-- Name: malla_materia uq_malla_materia_orden; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_materia
    ADD CONSTRAINT uq_malla_materia_orden UNIQUE (version_id, orden);


--
-- Name: malla_materia uq_malla_materia_sigla; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_materia
    ADD CONSTRAINT uq_malla_materia_sigla UNIQUE (version_id, sigla);


--
-- Name: malla_materia uq_malla_materia_version_id; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_materia
    ADD CONSTRAINT uq_malla_materia_version_id UNIQUE (version_id, id);


--
-- Name: malla_relacion uq_malla_relacion; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_relacion
    ADD CONSTRAINT uq_malla_relacion UNIQUE (version_id, tipo, materia_origen_id, materia_destino_id);


--
-- Name: malla_version uq_malla_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_version
    ADD CONSTRAINT uq_malla_version UNIQUE (carrera_codigo, numero);


--
-- Name: mesa_curso_docente uq_mesa_curso_docente_orden; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_docente
    ADD CONSTRAINT uq_mesa_curso_docente_orden UNIQUE (sesion_id, orden);


--
-- Name: mesa_curso_docente uq_mesa_curso_docente_unico; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_docente
    ADD CONSTRAINT uq_mesa_curso_docente_unico UNIQUE (sesion_id, docente_id);


--
-- Name: mesa_curso_documento uq_mesa_curso_documento; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_documento
    ADD CONSTRAINT uq_mesa_curso_documento UNIQUE (mesa_curso_id, id);


--
-- Name: mesa_curso uq_mesa_curso_malla; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso
    ADD CONSTRAINT uq_mesa_curso_malla UNIQUE (id, malla_version_id);


--
-- Name: mesa_curso_sesion uq_mesa_curso_sesion_orden; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_sesion
    ADD CONSTRAINT uq_mesa_curso_sesion_orden UNIQUE (version_id, orden);


--
-- Name: mesa_curso_sesion uq_mesa_curso_sesion_version_id; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_sesion
    ADD CONSTRAINT uq_mesa_curso_sesion_version_id UNIQUE (version_id, id);


--
-- Name: mesa_curso_version uq_mesa_curso_version_malla; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_version
    ADD CONSTRAINT uq_mesa_curso_version_malla UNIQUE (id, malla_version_id);


--
-- Name: mesa_curso_version uq_mesa_curso_version_numero; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_version
    ADD CONSTRAINT uq_mesa_curso_version_numero UNIQUE (mesa_curso_id, numero);


--
-- Name: ocr_texto uq_ocr_texto_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_texto
    ADD CONSTRAINT uq_ocr_texto_version UNIQUE (procesamiento_id, numero);


--
-- Name: oferta_grupo uq_oferta_grupo_oferta_id; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_grupo
    ADD CONSTRAINT uq_oferta_grupo_oferta_id UNIQUE (oferta_id, id);


--
-- Name: oferta_grupo uq_oferta_grupo_orden; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_grupo
    ADD CONSTRAINT uq_oferta_grupo_orden UNIQUE (oferta_id, orden);


--
-- Name: oferta_version uq_oferta_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_version
    ADD CONSTRAINT uq_oferta_version UNIQUE (carrera_codigo, periodo, numero);


--
-- Name: oferta_version uq_oferta_version_malla; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_version
    ADD CONSTRAINT uq_oferta_version_malla UNIQUE (id, malla_version_id);


--
-- Name: planificacion_estado uq_planificacion_estado_mesa; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_estado
    ADD CONSTRAINT uq_planificacion_estado_mesa UNIQUE (mesa_version_id, secuencia);


--
-- Name: planificacion_estado uq_planificacion_estado_oferta; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_estado
    ADD CONSTRAINT uq_planificacion_estado_oferta UNIQUE (oferta_id, secuencia);


--
-- Name: poa_actividad uq_poa_actividad_orden; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_actividad
    ADD CONSTRAINT uq_poa_actividad_orden UNIQUE (gestion_id, orden);


--
-- Name: poa_partida uq_poa_partida_orden; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_partida
    ADD CONSTRAINT uq_poa_partida_orden UNIQUE (gestion_id, orden);


--
-- Name: correspondencia_relacion uq_relacion; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_relacion
    ADD CONSTRAINT uq_relacion UNIQUE (origen_id, destino_id, tipo);


--
-- Name: requisito uq_requisito_orden; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requisito
    ADD CONSTRAINT uq_requisito_orden UNIQUE (version_id, orden);


--
-- Name: requisitos_version uq_requisitos_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requisitos_version
    ADD CONSTRAINT uq_requisitos_version UNIQUE (tipo_tramite, numero);


--
-- Name: solicitud_materia uq_solicitud_materia_orden; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_materia
    ADD CONSTRAINT uq_solicitud_materia_orden UNIQUE (solicitud_id, orden);


--
-- Name: temporada_tramite uq_temporada_tramite; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.temporada_tramite
    ADD CONSTRAINT uq_temporada_tramite UNIQUE (tipo_tramite, periodo);


--
-- Name: usuarios uq_usuarios_nombre_usuario; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT uq_usuarios_nombre_usuario UNIQUE (nombre_usuario);


--
-- Name: usuarios usuarios_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_pkey PRIMARY KEY (id);


--
-- Name: ventana_recepcion ventana_recepcion_documento_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ventana_recepcion
    ADD CONSTRAINT ventana_recepcion_documento_id_key UNIQUE (documento_id);


--
-- Name: ventana_recepcion ventana_recepcion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ventana_recepcion
    ADD CONSTRAINT ventana_recepcion_pkey PRIMARY KEY (id);


--
-- Name: flyway_schema_history_s_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX flyway_schema_history_s_idx ON public.flyway_schema_history USING btree (success);


--
-- Name: idx_actuacion_correspondencia; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_actuacion_correspondencia ON public.correspondencia_actuacion USING btree (correspondencia_id, id);


--
-- Name: idx_adjunto_correspondencia; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_adjunto_correspondencia ON public.correspondencia_adjunto USING btree (correspondencia_id);


--
-- Name: idx_bitacora_accion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bitacora_accion ON public.bitacora_auditoria USING btree (accion);


--
-- Name: idx_bitacora_actor; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bitacora_actor ON public.bitacora_auditoria USING btree (actor_id);


--
-- Name: idx_bitacora_fecha; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bitacora_fecha ON public.bitacora_auditoria USING btree (fecha_hora DESC);


--
-- Name: idx_correccion_correspondencia; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_correccion_correspondencia ON public.correspondencia_correccion USING btree (correspondencia_id, id);


--
-- Name: idx_correspondencia_creado_en; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_correspondencia_creado_en ON public.correspondencia USING btree (creado_en DESC);


--
-- Name: idx_correspondencia_responsable; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_correspondencia_responsable ON public.correspondencia USING btree (responsable_id) WHERE (responsable_id IS NOT NULL);


--
-- Name: idx_correspondencia_seguimiento_pendiente; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_correspondencia_seguimiento_pendiente ON public.correspondencia USING btree (fecha_seguimiento) WHERE (respuesta_registrada_en IS NULL);


--
-- Name: idx_correspondencia_tipo; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_correspondencia_tipo ON public.correspondencia USING btree (tipo);


--
-- Name: idx_cupo_referencia_periodo; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_cupo_referencia_periodo ON public.cupo_referencia USING btree (periodo, upper((materia)::text), id DESC);


--
-- Name: idx_cupo_tramite; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_cupo_tramite ON public.cupo_tramite USING btree (tipo_tramite, periodo, id DESC);


--
-- Name: idx_malla_borrador_abierto; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_malla_borrador_abierto ON public.malla_borrador USING btree (actualizado_en DESC) WHERE ((registrada_como_id IS NULL) AND (descartado_en IS NULL));


--
-- Name: idx_ocr_procesamiento_adjunto; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ocr_procesamiento_adjunto ON public.ocr_procesamiento USING btree (adjunto_id);


--
-- Name: idx_ocr_procesamiento_estado; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ocr_procesamiento_estado ON public.ocr_procesamiento USING btree (estado, solicitado_en DESC);


--
-- Name: idx_ocr_segmento_procesamiento; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ocr_segmento_procesamiento ON public.ocr_segmento USING btree (procesamiento_id, confianza);


--
-- Name: idx_parametro_clave_vigencia; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_parametro_clave_vigencia ON public.parametro_historial USING btree (clave, vigente_desde DESC, id DESC);


--
-- Name: idx_relacion_destino; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_relacion_destino ON public.correspondencia_relacion USING btree (destino_id);


--
-- Name: idx_solicitud_actuacion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_solicitud_actuacion ON public.solicitud_actuacion USING btree (solicitud_id, id);


--
-- Name: idx_solicitud_adjunto; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_solicitud_adjunto ON public.solicitud_adjunto USING btree (solicitud_id);


--
-- Name: idx_solicitud_correccion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_solicitud_correccion ON public.solicitud_correccion USING btree (solicitud_id, id);


--
-- Name: idx_solicitud_creado_en; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_solicitud_creado_en ON public.solicitud USING btree (creado_en DESC);


--
-- Name: idx_solicitud_determinacion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_solicitud_determinacion ON public.solicitud_determinacion USING btree (solicitud_id, id DESC);


--
-- Name: idx_solicitud_materia; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_solicitud_materia ON public.solicitud_materia USING btree (solicitud_id);


--
-- Name: idx_solicitud_requisito; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_solicitud_requisito ON public.solicitud_requisito USING btree (solicitud_id, requisito_id, id DESC);


--
-- Name: idx_solicitud_tipo_periodo; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_solicitud_tipo_periodo ON public.solicitud USING btree (tipo_tramite, periodo);


--
-- Name: idx_texto_validado_documento; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_texto_validado_documento ON public.texto_documental_validado USING gin (documento);


--
-- Name: idx_ventana_recepcion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ventana_recepcion ON public.ventana_recepcion USING btree (periodo, tipo_tramite, id DESC);


--
-- Name: ix_alerta_atencion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_alerta_atencion ON public.alerta_atencion USING btree (regla, entidad_id, condicion, id);


--
-- Name: ix_convocatoria_docente_fechas; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_convocatoria_docente_fechas ON public.convocatoria_docente USING btree (fecha_inicio DESC, id DESC);


--
-- Name: ix_convocatoria_estado; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_convocatoria_estado ON public.convocatoria_estado USING btree (convocatoria_id, id);


--
-- Name: ix_docente_datos_docente; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_docente_datos_docente ON public.docente_datos USING btree (docente_id, id DESC);


--
-- Name: ix_docente_vigencia_docente; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_docente_vigencia_docente ON public.docente_vigencia USING btree (docente_id, id DESC);


--
-- Name: ix_evento_documento; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_evento_documento ON public.evento_documento USING btree (evento_id, id);


--
-- Name: ix_evento_fecha; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_evento_fecha ON public.evento USING btree (fecha_inicio DESC, id DESC);


--
-- Name: ix_evento_participante; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_evento_participante ON public.evento_participante USING btree (evento_id, id);


--
-- Name: ix_malla_equivalencia_destino; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_malla_equivalencia_destino ON public.malla_equivalencia USING btree (materia_destino_id);


--
-- Name: ix_malla_equivalencia_origen; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_malla_equivalencia_origen ON public.malla_equivalencia USING btree (materia_origen_id);


--
-- Name: ix_malla_materia_version; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_malla_materia_version ON public.malla_materia USING btree (version_id);


--
-- Name: ix_malla_relacion_version; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_malla_relacion_version ON public.malla_relacion USING btree (version_id);


--
-- Name: ix_malla_version_carrera; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_malla_version_carrera ON public.malla_version USING btree (carrera_codigo, numero DESC);


--
-- Name: ix_malla_vigencia_plan; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_malla_vigencia_plan ON public.malla_vigencia USING btree (carrera_codigo, plan_codigo, id DESC);


--
-- Name: ix_mesa_curso_docente_docente; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_mesa_curso_docente_docente ON public.mesa_curso_docente USING btree (docente_id);


--
-- Name: ix_mesa_curso_docente_version; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_mesa_curso_docente_version ON public.mesa_curso_docente USING btree (version_id);


--
-- Name: ix_mesa_curso_oficio_version; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_mesa_curso_oficio_version ON public.mesa_curso_oficio USING btree (version_id, id);


--
-- Name: ix_mesa_curso_periodo; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_mesa_curso_periodo ON public.mesa_curso USING btree (tipo, carrera_codigo, periodo);


--
-- Name: ix_mesa_curso_sesion_version; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_mesa_curso_sesion_version ON public.mesa_curso_sesion USING btree (version_id);


--
-- Name: ix_mesa_curso_version_registro; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_mesa_curso_version_registro ON public.mesa_curso_version USING btree (mesa_curso_id, numero DESC);


--
-- Name: ix_mesa_extraordinaria_carta_fecha; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_mesa_extraordinaria_carta_fecha ON public.mesa_extraordinaria_carta USING btree (fecha DESC, id DESC);


--
-- Name: ix_oferta_documento_oferta; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_oferta_documento_oferta ON public.oferta_documento USING btree (oferta_id);


--
-- Name: ix_oferta_grupo_docente; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_oferta_grupo_docente ON public.oferta_grupo USING btree (docente_id);


--
-- Name: ix_oferta_grupo_oferta; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_oferta_grupo_oferta ON public.oferta_grupo USING btree (oferta_id);


--
-- Name: ix_oferta_sesion_oferta; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_oferta_sesion_oferta ON public.oferta_sesion USING btree (oferta_id);


--
-- Name: ix_oferta_version_periodo; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_oferta_version_periodo ON public.oferta_version USING btree (carrera_codigo, periodo, numero DESC);


--
-- Name: ix_pasantia_estado; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_pasantia_estado ON public.pasantia_estado USING btree (pasantia_id, id);


--
-- Name: ix_poa_actividad_gestion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_poa_actividad_gestion ON public.poa_actividad USING btree (gestion_id, orden);


--
-- Name: ix_poa_avance_actividad; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_poa_avance_actividad ON public.poa_avance USING btree (actividad_id, id);


--
-- Name: ix_poa_documento_gestion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_poa_documento_gestion ON public.poa_documento USING btree (gestion_id, id);


--
-- Name: ix_postulacion_cv_postulacion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_postulacion_cv_postulacion ON public.postulacion_cv USING btree (postulacion_id, id);


--
-- Name: ix_postulacion_docente_convocatoria; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_postulacion_docente_convocatoria ON public.postulacion_docente USING btree (convocatoria_id, id);


--
-- Name: ix_postulacion_estado; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_postulacion_estado ON public.postulacion_estado USING btree (postulacion_id, id);


--
-- Name: ix_titulado_defensa; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_titulado_defensa ON public.titulado USING btree (fecha_defensa DESC, id DESC);


--
-- Name: ix_trabajo_grado_estado; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_trabajo_grado_estado ON public.trabajo_grado_estado USING btree (trabajo_id, id);


--
-- Name: uq_docente_identificador; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_docente_identificador ON public.docente USING btree (upper((identificador)::text)) WHERE (identificador IS NOT NULL);


--
-- Name: uq_evento_participante_correo; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_evento_participante_correo ON public.evento_participante USING btree (evento_id, lower((correo)::text));


--
-- Name: uq_ocr_procesamiento_vigente; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_ocr_procesamiento_vigente ON public.ocr_procesamiento USING btree (adjunto_id) WHERE ((estado)::text <> 'FALLIDO'::text);


--
-- Name: uq_oferta_grupo_codigo; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_oferta_grupo_codigo ON public.oferta_grupo USING btree (oferta_id, materia_id, upper((codigo)::text));


--
-- Name: uq_titulado_registro; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_titulado_registro ON public.titulado USING btree (upper((estudiante_registro)::text));


--
-- Name: correspondencia_actuacion trg_actuacion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_actuacion_inmutable BEFORE DELETE OR UPDATE ON public.correspondencia_actuacion FOR EACH ROW EXECUTE FUNCTION public.rechazar_modificacion_historial();


--
-- Name: correspondencia_actuacion trg_actuacion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_actuacion_sin_truncate BEFORE TRUNCATE ON public.correspondencia_actuacion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_modificacion_historial();


--
-- Name: correspondencia_adjunto trg_adjunto_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_adjunto_inmutable BEFORE DELETE OR UPDATE ON public.correspondencia_adjunto FOR EACH ROW EXECUTE FUNCTION public.rechazar_modificacion_historial();


--
-- Name: correspondencia_adjunto trg_adjunto_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_adjunto_sin_truncate BEFORE TRUNCATE ON public.correspondencia_adjunto FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_modificacion_historial();


--
-- Name: alerta_atencion trg_alerta_atencion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_alerta_atencion_inmutable BEFORE DELETE OR UPDATE ON public.alerta_atencion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: alerta_atencion trg_alerta_atencion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_alerta_atencion_sin_truncate BEFORE TRUNCATE ON public.alerta_atencion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: bitacora_auditoria trg_bitacora_sin_modificacion; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_bitacora_sin_modificacion BEFORE DELETE OR UPDATE ON public.bitacora_auditoria FOR EACH ROW EXECUTE FUNCTION public.bitacora_auditoria_inmutable();


--
-- Name: bitacora_auditoria trg_bitacora_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_bitacora_sin_truncate BEFORE TRUNCATE ON public.bitacora_auditoria FOR EACH STATEMENT EXECUTE FUNCTION public.bitacora_auditoria_inmutable();


--
-- Name: cobertura_docente_estado trg_cobertura_docente_estado_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_cobertura_docente_estado_inmutable BEFORE DELETE OR UPDATE ON public.cobertura_docente_estado FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: cobertura_docente_estado trg_cobertura_docente_estado_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_cobertura_docente_estado_sin_truncate BEFORE TRUNCATE ON public.cobertura_docente_estado FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: cobertura_docente trg_cobertura_docente_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_cobertura_docente_inmutable BEFORE DELETE OR UPDATE ON public.cobertura_docente FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: cobertura_docente trg_cobertura_docente_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_cobertura_docente_sin_truncate BEFORE TRUNCATE ON public.cobertura_docente FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: convocatoria_docente trg_convocatoria_docente_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_convocatoria_docente_inmutable BEFORE DELETE OR UPDATE ON public.convocatoria_docente FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: convocatoria_docente trg_convocatoria_docente_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_convocatoria_docente_sin_truncate BEFORE TRUNCATE ON public.convocatoria_docente FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: convocatoria_estado trg_convocatoria_estado_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_convocatoria_estado_inmutable BEFORE DELETE OR UPDATE ON public.convocatoria_estado FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: convocatoria_estado trg_convocatoria_estado_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_convocatoria_estado_sin_truncate BEFORE TRUNCATE ON public.convocatoria_estado FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: correspondencia_correccion trg_correccion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_correccion_inmutable BEFORE DELETE OR UPDATE ON public.correspondencia_correccion FOR EACH ROW EXECUTE FUNCTION public.rechazar_modificacion_historial();


--
-- Name: correspondencia_correccion trg_correccion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_correccion_sin_truncate BEFORE TRUNCATE ON public.correspondencia_correccion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_modificacion_historial();


--
-- Name: correspondencia trg_correspondencia_proteger; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_correspondencia_proteger BEFORE DELETE OR UPDATE ON public.correspondencia FOR EACH ROW EXECUTE FUNCTION public.correspondencia_proteger();


--
-- Name: correspondencia trg_correspondencia_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_correspondencia_sin_truncate BEFORE TRUNCATE ON public.correspondencia FOR EACH STATEMENT EXECUTE FUNCTION public.correspondencia_proteger();


--
-- Name: cupo_referencia trg_cupo_referencia_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_cupo_referencia_inmutable BEFORE DELETE OR UPDATE ON public.cupo_referencia FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: cupo_referencia trg_cupo_referencia_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_cupo_referencia_sin_truncate BEFORE TRUNCATE ON public.cupo_referencia FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: cupo_tramite trg_cupo_tramite_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_cupo_tramite_inmutable BEFORE DELETE OR UPDATE ON public.cupo_tramite FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: cupo_tramite trg_cupo_tramite_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_cupo_tramite_sin_truncate BEFORE TRUNCATE ON public.cupo_tramite FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: docente_datos trg_docente_datos_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_docente_datos_inmutable BEFORE DELETE OR UPDATE ON public.docente_datos FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: docente_datos trg_docente_datos_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_docente_datos_sin_truncate BEFORE TRUNCATE ON public.docente_datos FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: docente trg_docente_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_docente_inmutable BEFORE DELETE OR UPDATE ON public.docente FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: docente_origen_postulacion trg_docente_origen_postulacion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_docente_origen_postulacion_inmutable BEFORE DELETE OR UPDATE ON public.docente_origen_postulacion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: docente_origen_postulacion trg_docente_origen_postulacion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_docente_origen_postulacion_sin_truncate BEFORE TRUNCATE ON public.docente_origen_postulacion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: docente trg_docente_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_docente_sin_truncate BEFORE TRUNCATE ON public.docente FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: docente_vigencia trg_docente_vigencia_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_docente_vigencia_inmutable BEFORE DELETE OR UPDATE ON public.docente_vigencia FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: docente_vigencia trg_docente_vigencia_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_docente_vigencia_sin_truncate BEFORE TRUNCATE ON public.docente_vigencia FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: evento_documento trg_evento_documento_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_evento_documento_inmutable BEFORE DELETE OR UPDATE ON public.evento_documento FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: evento_documento trg_evento_documento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_evento_documento_sin_truncate BEFORE TRUNCATE ON public.evento_documento FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: evento trg_evento_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_evento_inmutable BEFORE DELETE OR UPDATE ON public.evento FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: evento_participante trg_evento_participante_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_evento_participante_inmutable BEFORE DELETE OR UPDATE ON public.evento_participante FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: evento_participante trg_evento_participante_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_evento_participante_sin_truncate BEFORE TRUNCATE ON public.evento_participante FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: evento trg_evento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_evento_sin_truncate BEFORE TRUNCATE ON public.evento FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: malla_borrador trg_malla_borrador_protegido; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_borrador_protegido BEFORE DELETE OR UPDATE ON public.malla_borrador FOR EACH ROW EXECUTE FUNCTION public.proteger_malla_borrador();


--
-- Name: malla_borrador trg_malla_borrador_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_borrador_sin_truncate BEFORE TRUNCATE ON public.malla_borrador FOR EACH STATEMENT EXECUTE FUNCTION public.proteger_malla_borrador();


--
-- Name: malla_documento trg_malla_documento_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_documento_inmutable BEFORE DELETE OR UPDATE ON public.malla_documento FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_documento trg_malla_documento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_documento_sin_truncate BEFORE TRUNCATE ON public.malla_documento FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_equivalencia_anulacion trg_malla_equivalencia_anulacion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_equivalencia_anulacion_inmutable BEFORE DELETE OR UPDATE ON public.malla_equivalencia_anulacion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_equivalencia_anulacion trg_malla_equivalencia_anulacion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_equivalencia_anulacion_sin_truncate BEFORE TRUNCATE ON public.malla_equivalencia_anulacion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_equivalencia trg_malla_equivalencia_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_equivalencia_inmutable BEFORE DELETE OR UPDATE ON public.malla_equivalencia FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_equivalencia trg_malla_equivalencia_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_equivalencia_sin_truncate BEFORE TRUNCATE ON public.malla_equivalencia FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_materia trg_malla_materia_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_materia_inmutable BEFORE DELETE OR UPDATE ON public.malla_materia FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_materia trg_malla_materia_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_materia_sin_truncate BEFORE TRUNCATE ON public.malla_materia FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_relacion trg_malla_relacion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_relacion_inmutable BEFORE DELETE OR UPDATE ON public.malla_relacion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_relacion trg_malla_relacion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_relacion_sin_truncate BEFORE TRUNCATE ON public.malla_relacion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_version trg_malla_version_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_version_inmutable BEFORE DELETE OR UPDATE ON public.malla_version FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_version trg_malla_version_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_version_sin_truncate BEFORE TRUNCATE ON public.malla_version FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_vigencia trg_malla_vigencia_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_vigencia_inmutable BEFORE DELETE OR UPDATE ON public.malla_vigencia FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: malla_vigencia trg_malla_vigencia_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_malla_vigencia_sin_truncate BEFORE TRUNCATE ON public.malla_vigencia FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_malla();


--
-- Name: mesa_curso_docente trg_mesa_curso_docente_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_docente_inmutable BEFORE DELETE OR UPDATE ON public.mesa_curso_docente FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso_docente trg_mesa_curso_docente_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_docente_sin_truncate BEFORE TRUNCATE ON public.mesa_curso_docente FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso_documento trg_mesa_curso_documento_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_documento_inmutable BEFORE DELETE OR UPDATE ON public.mesa_curso_documento FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso_documento trg_mesa_curso_documento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_documento_sin_truncate BEFORE TRUNCATE ON public.mesa_curso_documento FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso trg_mesa_curso_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_inmutable BEFORE DELETE OR UPDATE ON public.mesa_curso FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso_oficio trg_mesa_curso_oficio_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_oficio_inmutable BEFORE DELETE OR UPDATE ON public.mesa_curso_oficio FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso_oficio trg_mesa_curso_oficio_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_oficio_sin_truncate BEFORE TRUNCATE ON public.mesa_curso_oficio FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso_sesion trg_mesa_curso_sesion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_sesion_inmutable BEFORE DELETE OR UPDATE ON public.mesa_curso_sesion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso_sesion trg_mesa_curso_sesion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_sesion_sin_truncate BEFORE TRUNCATE ON public.mesa_curso_sesion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso trg_mesa_curso_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_sin_truncate BEFORE TRUNCATE ON public.mesa_curso FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso_version trg_mesa_curso_version_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_version_inmutable BEFORE DELETE OR UPDATE ON public.mesa_curso_version FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_curso_version trg_mesa_curso_version_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_curso_version_sin_truncate BEFORE TRUNCATE ON public.mesa_curso_version FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_extraordinaria_carta trg_mesa_extraordinaria_carta_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_extraordinaria_carta_inmutable BEFORE DELETE OR UPDATE ON public.mesa_extraordinaria_carta FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: mesa_extraordinaria_carta trg_mesa_extraordinaria_carta_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_mesa_extraordinaria_carta_sin_truncate BEFORE TRUNCATE ON public.mesa_extraordinaria_carta FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: ocr_procesamiento trg_ocr_procesamiento_proteger; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_ocr_procesamiento_proteger BEFORE DELETE OR UPDATE ON public.ocr_procesamiento FOR EACH ROW EXECUTE FUNCTION public.ocr_procesamiento_proteger();


--
-- Name: ocr_procesamiento trg_ocr_procesamiento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_ocr_procesamiento_sin_truncate BEFORE TRUNCATE ON public.ocr_procesamiento FOR EACH STATEMENT EXECUTE FUNCTION public.ocr_procesamiento_proteger();


--
-- Name: ocr_segmento trg_ocr_segmento_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_ocr_segmento_inmutable BEFORE DELETE OR UPDATE ON public.ocr_segmento FOR EACH ROW EXECUTE FUNCTION public.ocr_rechazar_modificacion();


--
-- Name: ocr_segmento trg_ocr_segmento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_ocr_segmento_sin_truncate BEFORE TRUNCATE ON public.ocr_segmento FOR EACH STATEMENT EXECUTE FUNCTION public.ocr_rechazar_modificacion();


--
-- Name: ocr_texto trg_ocr_texto_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_ocr_texto_inmutable BEFORE DELETE OR UPDATE ON public.ocr_texto FOR EACH ROW EXECUTE FUNCTION public.ocr_rechazar_modificacion();


--
-- Name: ocr_texto trg_ocr_texto_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_ocr_texto_sin_truncate BEFORE TRUNCATE ON public.ocr_texto FOR EACH STATEMENT EXECUTE FUNCTION public.ocr_rechazar_modificacion();


--
-- Name: oferta_documento trg_oferta_documento_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_documento_inmutable BEFORE DELETE OR UPDATE ON public.oferta_documento FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: oferta_documento trg_oferta_documento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_documento_sin_truncate BEFORE TRUNCATE ON public.oferta_documento FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: oferta_grupo_compartido trg_oferta_grupo_compartido_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_grupo_compartido_inmutable BEFORE DELETE OR UPDATE ON public.oferta_grupo_compartido FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: oferta_grupo_compartido trg_oferta_grupo_compartido_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_grupo_compartido_sin_truncate BEFORE TRUNCATE ON public.oferta_grupo_compartido FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: oferta_grupo trg_oferta_grupo_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_grupo_inmutable BEFORE DELETE OR UPDATE ON public.oferta_grupo FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: oferta_grupo trg_oferta_grupo_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_grupo_sin_truncate BEFORE TRUNCATE ON public.oferta_grupo FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: oferta_sesion trg_oferta_sesion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_sesion_inmutable BEFORE DELETE OR UPDATE ON public.oferta_sesion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: oferta_sesion trg_oferta_sesion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_sesion_sin_truncate BEFORE TRUNCATE ON public.oferta_sesion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: oferta_version trg_oferta_version_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_version_inmutable BEFORE DELETE OR UPDATE ON public.oferta_version FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: oferta_version trg_oferta_version_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_oferta_version_sin_truncate BEFORE TRUNCATE ON public.oferta_version FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: parametro_historial trg_parametro_historial_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_parametro_historial_inmutable BEFORE DELETE OR UPDATE ON public.parametro_historial FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: parametro_historial trg_parametro_historial_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_parametro_historial_sin_truncate BEFORE TRUNCATE ON public.parametro_historial FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: pasantia_estado trg_pasantia_estado_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_pasantia_estado_inmutable BEFORE DELETE OR UPDATE ON public.pasantia_estado FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: pasantia_estado trg_pasantia_estado_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_pasantia_estado_sin_truncate BEFORE TRUNCATE ON public.pasantia_estado FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: pasantia trg_pasantia_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_pasantia_inmutable BEFORE DELETE OR UPDATE ON public.pasantia FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: pasantia trg_pasantia_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_pasantia_sin_truncate BEFORE TRUNCATE ON public.pasantia FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: planificacion_documento trg_planificacion_documento_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_planificacion_documento_inmutable BEFORE DELETE OR UPDATE ON public.planificacion_documento FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: planificacion_documento trg_planificacion_documento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_planificacion_documento_sin_truncate BEFORE TRUNCATE ON public.planificacion_documento FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: planificacion_estado trg_planificacion_estado_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_planificacion_estado_inmutable BEFORE DELETE OR UPDATE ON public.planificacion_estado FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: planificacion_estado trg_planificacion_estado_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_planificacion_estado_sin_truncate BEFORE TRUNCATE ON public.planificacion_estado FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_planificacion();


--
-- Name: poa_actividad trg_poa_actividad_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_actividad_inmutable BEFORE DELETE OR UPDATE ON public.poa_actividad FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: poa_actividad trg_poa_actividad_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_actividad_sin_truncate BEFORE TRUNCATE ON public.poa_actividad FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: poa_avance trg_poa_avance_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_avance_inmutable BEFORE DELETE OR UPDATE ON public.poa_avance FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: poa_avance trg_poa_avance_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_avance_sin_truncate BEFORE TRUNCATE ON public.poa_avance FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: poa_documento trg_poa_documento_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_documento_inmutable BEFORE DELETE OR UPDATE ON public.poa_documento FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: poa_documento trg_poa_documento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_documento_sin_truncate BEFORE TRUNCATE ON public.poa_documento FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: poa_gestion trg_poa_gestion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_gestion_inmutable BEFORE DELETE OR UPDATE ON public.poa_gestion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: poa_gestion trg_poa_gestion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_gestion_sin_truncate BEFORE TRUNCATE ON public.poa_gestion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: poa_partida trg_poa_partida_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_partida_inmutable BEFORE DELETE OR UPDATE ON public.poa_partida FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: poa_partida trg_poa_partida_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_poa_partida_sin_truncate BEFORE TRUNCATE ON public.poa_partida FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: postulacion_cv trg_postulacion_cv_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_postulacion_cv_inmutable BEFORE DELETE OR UPDATE ON public.postulacion_cv FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: postulacion_cv trg_postulacion_cv_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_postulacion_cv_sin_truncate BEFORE TRUNCATE ON public.postulacion_cv FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: postulacion_docente trg_postulacion_docente_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_postulacion_docente_inmutable BEFORE DELETE OR UPDATE ON public.postulacion_docente FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: postulacion_docente trg_postulacion_docente_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_postulacion_docente_sin_truncate BEFORE TRUNCATE ON public.postulacion_docente FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: postulacion_estado trg_postulacion_estado_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_postulacion_estado_inmutable BEFORE DELETE OR UPDATE ON public.postulacion_estado FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: postulacion_estado trg_postulacion_estado_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_postulacion_estado_sin_truncate BEFORE TRUNCATE ON public.postulacion_estado FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_postulantes();


--
-- Name: correspondencia_relacion trg_relacion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_relacion_inmutable BEFORE DELETE OR UPDATE ON public.correspondencia_relacion FOR EACH ROW EXECUTE FUNCTION public.rechazar_modificacion_historial();


--
-- Name: correspondencia_relacion trg_relacion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_relacion_sin_truncate BEFORE TRUNCATE ON public.correspondencia_relacion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_modificacion_historial();


--
-- Name: requisito trg_requisito_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_requisito_inmutable BEFORE DELETE OR UPDATE ON public.requisito FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: requisito trg_requisito_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_requisito_sin_truncate BEFORE TRUNCATE ON public.requisito FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: requisitos_version trg_requisitos_version_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_requisitos_version_inmutable BEFORE DELETE OR UPDATE ON public.requisitos_version FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: requisitos_version trg_requisitos_version_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_requisitos_version_sin_truncate BEFORE TRUNCATE ON public.requisitos_version FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_actuacion trg_solicitud_actuacion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_actuacion_inmutable BEFORE DELETE OR UPDATE ON public.solicitud_actuacion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_actuacion trg_solicitud_actuacion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_actuacion_sin_truncate BEFORE TRUNCATE ON public.solicitud_actuacion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_adjunto trg_solicitud_adjunto_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_adjunto_inmutable BEFORE DELETE OR UPDATE ON public.solicitud_adjunto FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_adjunto trg_solicitud_adjunto_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_adjunto_sin_truncate BEFORE TRUNCATE ON public.solicitud_adjunto FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_correccion trg_solicitud_correccion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_correccion_inmutable BEFORE DELETE OR UPDATE ON public.solicitud_correccion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_correccion trg_solicitud_correccion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_correccion_sin_truncate BEFORE TRUNCATE ON public.solicitud_correccion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_determinacion trg_solicitud_determinacion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_determinacion_inmutable BEFORE DELETE OR UPDATE ON public.solicitud_determinacion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_determinacion trg_solicitud_determinacion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_determinacion_sin_truncate BEFORE TRUNCATE ON public.solicitud_determinacion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_materia trg_solicitud_materia_protegida; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_materia_protegida BEFORE DELETE OR UPDATE ON public.solicitud_materia FOR EACH ROW EXECUTE FUNCTION public.proteger_solicitud_materia();


--
-- Name: solicitud_materia trg_solicitud_materia_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_materia_sin_truncate BEFORE TRUNCATE ON public.solicitud_materia FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud trg_solicitud_protegida; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_protegida BEFORE DELETE OR UPDATE ON public.solicitud FOR EACH ROW EXECUTE FUNCTION public.proteger_solicitud();


--
-- Name: solicitud_requisito trg_solicitud_requisito_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_requisito_inmutable BEFORE DELETE OR UPDATE ON public.solicitud_requisito FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud_requisito trg_solicitud_requisito_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_requisito_sin_truncate BEFORE TRUNCATE ON public.solicitud_requisito FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: solicitud trg_solicitud_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_solicitud_sin_truncate BEFORE TRUNCATE ON public.solicitud FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: temporada_tramite trg_temporada_tramite_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_temporada_tramite_inmutable BEFORE DELETE OR UPDATE ON public.temporada_tramite FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: temporada_tramite trg_temporada_tramite_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_temporada_tramite_sin_truncate BEFORE TRUNCATE ON public.temporada_tramite FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: texto_documental_validado trg_texto_validado_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_texto_validado_inmutable BEFORE DELETE OR UPDATE ON public.texto_documental_validado FOR EACH ROW EXECUTE FUNCTION public.ocr_rechazar_modificacion();


--
-- Name: texto_documental_validado trg_texto_validado_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_texto_validado_sin_truncate BEFORE TRUNCATE ON public.texto_documental_validado FOR EACH STATEMENT EXECUTE FUNCTION public.ocr_rechazar_modificacion();


--
-- Name: tipo_tramite trg_tipo_tramite_sin_borrado; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_tipo_tramite_sin_borrado BEFORE DELETE ON public.tipo_tramite FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: tipo_tramite trg_tipo_tramite_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_tipo_tramite_sin_truncate BEFORE TRUNCATE ON public.tipo_tramite FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: titulado trg_titulado_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_titulado_inmutable BEFORE DELETE OR UPDATE ON public.titulado FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: titulado trg_titulado_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_titulado_sin_truncate BEFORE TRUNCATE ON public.titulado FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: titulado_titulo trg_titulado_titulo_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_titulado_titulo_inmutable BEFORE DELETE OR UPDATE ON public.titulado_titulo FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: titulado_titulo trg_titulado_titulo_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_titulado_titulo_sin_truncate BEFORE TRUNCATE ON public.titulado_titulo FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: trabajo_grado_estado trg_trabajo_grado_estado_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_trabajo_grado_estado_inmutable BEFORE DELETE OR UPDATE ON public.trabajo_grado_estado FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: trabajo_grado_estado trg_trabajo_grado_estado_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_trabajo_grado_estado_sin_truncate BEFORE TRUNCATE ON public.trabajo_grado_estado FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: trabajo_grado trg_trabajo_grado_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_trabajo_grado_inmutable BEFORE DELETE OR UPDATE ON public.trabajo_grado FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: trabajo_grado trg_trabajo_grado_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_trabajo_grado_sin_truncate BEFORE TRUNCATE ON public.trabajo_grado FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_institucional();


--
-- Name: usuarios trg_usuarios_sin_borrado; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_usuarios_sin_borrado BEFORE DELETE ON public.usuarios FOR EACH ROW EXECUTE FUNCTION public.usuarios_sin_borrado();


--
-- Name: usuarios trg_usuarios_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_usuarios_sin_truncate BEFORE TRUNCATE ON public.usuarios FOR EACH STATEMENT EXECUTE FUNCTION public.usuarios_sin_borrado();


--
-- Name: ventana_recepcion trg_ventana_recepcion_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_ventana_recepcion_inmutable BEFORE DELETE OR UPDATE ON public.ventana_recepcion FOR EACH ROW EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: ventana_recepcion trg_ventana_recepcion_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_ventana_recepcion_sin_truncate BEFORE TRUNCATE ON public.ventana_recepcion FOR EACH STATEMENT EXECUTE FUNCTION public.rechazar_cambio_solicitudes();


--
-- Name: alerta_atencion alerta_atencion_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.alerta_atencion
    ADD CONSTRAINT alerta_atencion_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: bitacora_auditoria bitacora_auditoria_actor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bitacora_auditoria
    ADD CONSTRAINT bitacora_auditoria_actor_id_fkey FOREIGN KEY (actor_id) REFERENCES public.usuarios(id);


--
-- Name: cobertura_docente cobertura_docente_docente_ausente_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente
    ADD CONSTRAINT cobertura_docente_docente_ausente_id_fkey FOREIGN KEY (docente_ausente_id) REFERENCES public.docente(id);


--
-- Name: cobertura_docente_estado cobertura_docente_estado_cobertura_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente_estado
    ADD CONSTRAINT cobertura_docente_estado_cobertura_id_fkey FOREIGN KEY (cobertura_id) REFERENCES public.cobertura_docente(id);


--
-- Name: cobertura_docente_estado cobertura_docente_estado_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente_estado
    ADD CONSTRAINT cobertura_docente_estado_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: cobertura_docente_estado cobertura_docente_estado_reemplazo_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente_estado
    ADD CONSTRAINT cobertura_docente_estado_reemplazo_id_fkey FOREIGN KEY (reemplazo_id) REFERENCES public.docente(id);


--
-- Name: cobertura_docente_estado cobertura_docente_estado_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente_estado
    ADD CONSTRAINT cobertura_docente_estado_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: cobertura_docente cobertura_docente_grupo_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente
    ADD CONSTRAINT cobertura_docente_grupo_id_fkey FOREIGN KEY (grupo_id) REFERENCES public.oferta_grupo(id);


--
-- Name: cobertura_docente cobertura_docente_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cobertura_docente
    ADD CONSTRAINT cobertura_docente_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: convocatoria_docente convocatoria_docente_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.convocatoria_docente
    ADD CONSTRAINT convocatoria_docente_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: convocatoria_estado convocatoria_estado_convocatoria_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.convocatoria_estado
    ADD CONSTRAINT convocatoria_estado_convocatoria_id_fkey FOREIGN KEY (convocatoria_id) REFERENCES public.convocatoria_docente(id);


--
-- Name: convocatoria_estado convocatoria_estado_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.convocatoria_estado
    ADD CONSTRAINT convocatoria_estado_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: correspondencia_actuacion correspondencia_actuacion_adjunto_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_actuacion
    ADD CONSTRAINT correspondencia_actuacion_adjunto_id_fkey FOREIGN KEY (adjunto_id) REFERENCES public.correspondencia_adjunto(id);


--
-- Name: correspondencia_actuacion correspondencia_actuacion_correspondencia_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_actuacion
    ADD CONSTRAINT correspondencia_actuacion_correspondencia_id_fkey FOREIGN KEY (correspondencia_id) REFERENCES public.correspondencia(id);


--
-- Name: correspondencia_actuacion correspondencia_actuacion_correspondencia_relacionada_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_actuacion
    ADD CONSTRAINT correspondencia_actuacion_correspondencia_relacionada_id_fkey FOREIGN KEY (correspondencia_relacionada_id) REFERENCES public.correspondencia(id);


--
-- Name: correspondencia_actuacion correspondencia_actuacion_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_actuacion
    ADD CONSTRAINT correspondencia_actuacion_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: correspondencia_adjunto correspondencia_adjunto_cargado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_adjunto
    ADD CONSTRAINT correspondencia_adjunto_cargado_por_id_fkey FOREIGN KEY (cargado_por_id) REFERENCES public.usuarios(id);


--
-- Name: correspondencia_adjunto correspondencia_adjunto_correspondencia_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_adjunto
    ADD CONSTRAINT correspondencia_adjunto_correspondencia_id_fkey FOREIGN KEY (correspondencia_id) REFERENCES public.correspondencia(id);


--
-- Name: correspondencia correspondencia_anulada_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia
    ADD CONSTRAINT correspondencia_anulada_por_id_fkey FOREIGN KEY (anulada_por_id) REFERENCES public.usuarios(id);


--
-- Name: correspondencia_correccion correspondencia_correccion_actuacion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_correccion
    ADD CONSTRAINT correspondencia_correccion_actuacion_id_fkey FOREIGN KEY (actuacion_id) REFERENCES public.correspondencia_actuacion(id);


--
-- Name: correspondencia_correccion correspondencia_correccion_corregido_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_correccion
    ADD CONSTRAINT correspondencia_correccion_corregido_por_id_fkey FOREIGN KEY (corregido_por_id) REFERENCES public.usuarios(id);


--
-- Name: correspondencia_correccion correspondencia_correccion_correspondencia_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_correccion
    ADD CONSTRAINT correspondencia_correccion_correspondencia_id_fkey FOREIGN KEY (correspondencia_id) REFERENCES public.correspondencia(id);


--
-- Name: correspondencia correspondencia_creado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia
    ADD CONSTRAINT correspondencia_creado_por_id_fkey FOREIGN KEY (creado_por_id) REFERENCES public.usuarios(id);


--
-- Name: correspondencia_relacion correspondencia_relacion_destino_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_relacion
    ADD CONSTRAINT correspondencia_relacion_destino_id_fkey FOREIGN KEY (destino_id) REFERENCES public.correspondencia(id);


--
-- Name: correspondencia_relacion correspondencia_relacion_origen_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_relacion
    ADD CONSTRAINT correspondencia_relacion_origen_id_fkey FOREIGN KEY (origen_id) REFERENCES public.correspondencia(id);


--
-- Name: correspondencia_relacion correspondencia_relacion_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia_relacion
    ADD CONSTRAINT correspondencia_relacion_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: correspondencia correspondencia_responsable_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correspondencia
    ADD CONSTRAINT correspondencia_responsable_id_fkey FOREIGN KEY (responsable_id) REFERENCES public.usuarios(id);


--
-- Name: cupo_referencia cupo_referencia_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cupo_referencia
    ADD CONSTRAINT cupo_referencia_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: cupo_tramite cupo_tramite_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cupo_tramite
    ADD CONSTRAINT cupo_tramite_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: cupo_tramite cupo_tramite_tipo_tramite_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cupo_tramite
    ADD CONSTRAINT cupo_tramite_tipo_tramite_fkey FOREIGN KEY (tipo_tramite) REFERENCES public.tipo_tramite(codigo);


--
-- Name: docente_datos docente_datos_docente_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_datos
    ADD CONSTRAINT docente_datos_docente_id_fkey FOREIGN KEY (docente_id) REFERENCES public.docente(id);


--
-- Name: docente_datos docente_datos_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_datos
    ADD CONSTRAINT docente_datos_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: docente_origen_postulacion docente_origen_postulacion_docente_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_origen_postulacion
    ADD CONSTRAINT docente_origen_postulacion_docente_id_fkey FOREIGN KEY (docente_id) REFERENCES public.docente(id);


--
-- Name: docente_origen_postulacion docente_origen_postulacion_postulacion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_origen_postulacion
    ADD CONSTRAINT docente_origen_postulacion_postulacion_id_fkey FOREIGN KEY (postulacion_id) REFERENCES public.postulacion_docente(id);


--
-- Name: docente_origen_postulacion docente_origen_postulacion_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_origen_postulacion
    ADD CONSTRAINT docente_origen_postulacion_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: docente docente_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente
    ADD CONSTRAINT docente_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: docente_vigencia docente_vigencia_docente_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_vigencia
    ADD CONSTRAINT docente_vigencia_docente_id_fkey FOREIGN KEY (docente_id) REFERENCES public.docente(id);


--
-- Name: docente_vigencia docente_vigencia_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.docente_vigencia
    ADD CONSTRAINT docente_vigencia_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: evento_documento evento_documento_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_documento
    ADD CONSTRAINT evento_documento_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: evento_documento evento_documento_evento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_documento
    ADD CONSTRAINT evento_documento_evento_id_fkey FOREIGN KEY (evento_id) REFERENCES public.evento(id);


--
-- Name: evento_documento evento_documento_participante_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_documento
    ADD CONSTRAINT evento_documento_participante_id_fkey FOREIGN KEY (participante_id) REFERENCES public.evento_participante(id);


--
-- Name: evento_documento evento_documento_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_documento
    ADD CONSTRAINT evento_documento_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: evento_participante evento_participante_evento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_participante
    ADD CONSTRAINT evento_participante_evento_id_fkey FOREIGN KEY (evento_id) REFERENCES public.evento(id);


--
-- Name: evento_participante evento_participante_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_participante
    ADD CONSTRAINT evento_participante_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: evento evento_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento
    ADD CONSTRAINT evento_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: malla_relacion fk_malla_relacion_destino; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_relacion
    ADD CONSTRAINT fk_malla_relacion_destino FOREIGN KEY (version_id, materia_destino_id) REFERENCES public.malla_materia(version_id, id);


--
-- Name: malla_relacion fk_malla_relacion_origen; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_relacion
    ADD CONSTRAINT fk_malla_relacion_origen FOREIGN KEY (version_id, materia_origen_id) REFERENCES public.malla_materia(version_id, id);


--
-- Name: mesa_curso_docente fk_mesa_curso_docente_sesion; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_docente
    ADD CONSTRAINT fk_mesa_curso_docente_sesion FOREIGN KEY (version_id, sesion_id) REFERENCES public.mesa_curso_sesion(version_id, id);


--
-- Name: mesa_curso_sesion fk_mesa_curso_sesion_materia; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_sesion
    ADD CONSTRAINT fk_mesa_curso_sesion_materia FOREIGN KEY (malla_version_id, materia_id) REFERENCES public.malla_materia(version_id, id);


--
-- Name: mesa_curso_sesion fk_mesa_curso_sesion_version; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_sesion
    ADD CONSTRAINT fk_mesa_curso_sesion_version FOREIGN KEY (version_id, malla_version_id) REFERENCES public.mesa_curso_version(id, malla_version_id);


--
-- Name: mesa_curso_version fk_mesa_curso_version_documento; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_version
    ADD CONSTRAINT fk_mesa_curso_version_documento FOREIGN KEY (mesa_curso_id, documento_id) REFERENCES public.mesa_curso_documento(mesa_curso_id, id);


--
-- Name: mesa_curso_version fk_mesa_curso_version_registro; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_version
    ADD CONSTRAINT fk_mesa_curso_version_registro FOREIGN KEY (mesa_curso_id, malla_version_id) REFERENCES public.mesa_curso(id, malla_version_id);


--
-- Name: oferta_grupo fk_oferta_grupo_materia; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_grupo
    ADD CONSTRAINT fk_oferta_grupo_materia FOREIGN KEY (malla_version_id, materia_id) REFERENCES public.malla_materia(version_id, id);


--
-- Name: oferta_grupo fk_oferta_grupo_oferta; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_grupo
    ADD CONSTRAINT fk_oferta_grupo_oferta FOREIGN KEY (oferta_id, malla_version_id) REFERENCES public.oferta_version(id, malla_version_id);


--
-- Name: oferta_sesion fk_oferta_sesion_grupo; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_sesion
    ADD CONSTRAINT fk_oferta_sesion_grupo FOREIGN KEY (oferta_id, grupo_id) REFERENCES public.oferta_grupo(oferta_id, id);


--
-- Name: solicitud fk_solicitud_limite_materias; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud
    ADD CONSTRAINT fk_solicitud_limite_materias FOREIGN KEY (limite_materias_id) REFERENCES public.parametro_historial(id);


--
-- Name: malla_borrador malla_borrador_actualizado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_borrador
    ADD CONSTRAINT malla_borrador_actualizado_por_id_fkey FOREIGN KEY (actualizado_por_id) REFERENCES public.usuarios(id);


--
-- Name: malla_borrador malla_borrador_basada_en_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_borrador
    ADD CONSTRAINT malla_borrador_basada_en_id_fkey FOREIGN KEY (basada_en_id) REFERENCES public.malla_version(id);


--
-- Name: malla_borrador malla_borrador_creado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_borrador
    ADD CONSTRAINT malla_borrador_creado_por_id_fkey FOREIGN KEY (creado_por_id) REFERENCES public.usuarios(id);


--
-- Name: malla_borrador malla_borrador_registrada_como_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_borrador
    ADD CONSTRAINT malla_borrador_registrada_como_id_fkey FOREIGN KEY (registrada_como_id) REFERENCES public.malla_version(id);


--
-- Name: malla_documento malla_documento_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_documento
    ADD CONSTRAINT malla_documento_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: malla_documento malla_documento_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_documento
    ADD CONSTRAINT malla_documento_version_id_fkey FOREIGN KEY (version_id) REFERENCES public.malla_version(id);


--
-- Name: malla_equivalencia_anulacion malla_equivalencia_anulacion_equivalencia_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_equivalencia_anulacion
    ADD CONSTRAINT malla_equivalencia_anulacion_equivalencia_id_fkey FOREIGN KEY (equivalencia_id) REFERENCES public.malla_equivalencia(id);


--
-- Name: malla_equivalencia_anulacion malla_equivalencia_anulacion_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_equivalencia_anulacion
    ADD CONSTRAINT malla_equivalencia_anulacion_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: malla_equivalencia malla_equivalencia_materia_destino_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_equivalencia
    ADD CONSTRAINT malla_equivalencia_materia_destino_id_fkey FOREIGN KEY (materia_destino_id) REFERENCES public.malla_materia(id);


--
-- Name: malla_equivalencia malla_equivalencia_materia_origen_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_equivalencia
    ADD CONSTRAINT malla_equivalencia_materia_origen_id_fkey FOREIGN KEY (materia_origen_id) REFERENCES public.malla_materia(id);


--
-- Name: malla_equivalencia malla_equivalencia_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_equivalencia
    ADD CONSTRAINT malla_equivalencia_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: malla_materia malla_materia_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_materia
    ADD CONSTRAINT malla_materia_version_id_fkey FOREIGN KEY (version_id) REFERENCES public.malla_version(id);


--
-- Name: malla_relacion malla_relacion_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_relacion
    ADD CONSTRAINT malla_relacion_version_id_fkey FOREIGN KEY (version_id) REFERENCES public.malla_version(id);


--
-- Name: malla_version malla_version_basada_en_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_version
    ADD CONSTRAINT malla_version_basada_en_id_fkey FOREIGN KEY (basada_en_id) REFERENCES public.malla_version(id);


--
-- Name: malla_version malla_version_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_version
    ADD CONSTRAINT malla_version_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: malla_vigencia malla_vigencia_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_vigencia
    ADD CONSTRAINT malla_vigencia_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: malla_vigencia malla_vigencia_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.malla_vigencia
    ADD CONSTRAINT malla_vigencia_version_id_fkey FOREIGN KEY (version_id) REFERENCES public.malla_version(id);


--
-- Name: mesa_curso_docente mesa_curso_docente_docente_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_docente
    ADD CONSTRAINT mesa_curso_docente_docente_id_fkey FOREIGN KEY (docente_id) REFERENCES public.docente(id);


--
-- Name: mesa_curso_documento mesa_curso_documento_mesa_curso_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_documento
    ADD CONSTRAINT mesa_curso_documento_mesa_curso_id_fkey FOREIGN KEY (mesa_curso_id) REFERENCES public.mesa_curso(id);


--
-- Name: mesa_curso_documento mesa_curso_documento_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_documento
    ADD CONSTRAINT mesa_curso_documento_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: mesa_curso mesa_curso_malla_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso
    ADD CONSTRAINT mesa_curso_malla_version_id_fkey FOREIGN KEY (malla_version_id) REFERENCES public.malla_version(id);


--
-- Name: mesa_curso_oficio mesa_curso_oficio_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_oficio
    ADD CONSTRAINT mesa_curso_oficio_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: mesa_curso_oficio mesa_curso_oficio_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_oficio
    ADD CONSTRAINT mesa_curso_oficio_version_id_fkey FOREIGN KEY (version_id) REFERENCES public.mesa_curso_version(id);


--
-- Name: mesa_curso mesa_curso_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso
    ADD CONSTRAINT mesa_curso_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: mesa_curso_version mesa_curso_version_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_curso_version
    ADD CONSTRAINT mesa_curso_version_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: mesa_extraordinaria_carta mesa_extraordinaria_carta_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_extraordinaria_carta
    ADD CONSTRAINT mesa_extraordinaria_carta_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: mesa_extraordinaria_carta mesa_extraordinaria_carta_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mesa_extraordinaria_carta
    ADD CONSTRAINT mesa_extraordinaria_carta_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: ocr_procesamiento ocr_procesamiento_adjunto_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_procesamiento
    ADD CONSTRAINT ocr_procesamiento_adjunto_id_fkey FOREIGN KEY (adjunto_id) REFERENCES public.correspondencia_adjunto(id);


--
-- Name: ocr_procesamiento ocr_procesamiento_correspondencia_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_procesamiento
    ADD CONSTRAINT ocr_procesamiento_correspondencia_id_fkey FOREIGN KEY (correspondencia_id) REFERENCES public.correspondencia(id);


--
-- Name: ocr_procesamiento ocr_procesamiento_solicitado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_procesamiento
    ADD CONSTRAINT ocr_procesamiento_solicitado_por_id_fkey FOREIGN KEY (solicitado_por_id) REFERENCES public.usuarios(id);


--
-- Name: ocr_procesamiento ocr_procesamiento_validado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_procesamiento
    ADD CONSTRAINT ocr_procesamiento_validado_por_id_fkey FOREIGN KEY (validado_por_id) REFERENCES public.usuarios(id);


--
-- Name: ocr_segmento ocr_segmento_procesamiento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_segmento
    ADD CONSTRAINT ocr_segmento_procesamiento_id_fkey FOREIGN KEY (procesamiento_id) REFERENCES public.ocr_procesamiento(id);


--
-- Name: ocr_texto ocr_texto_procesamiento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_texto
    ADD CONSTRAINT ocr_texto_procesamiento_id_fkey FOREIGN KEY (procesamiento_id) REFERENCES public.ocr_procesamiento(id);


--
-- Name: ocr_texto ocr_texto_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ocr_texto
    ADD CONSTRAINT ocr_texto_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: oferta_documento oferta_documento_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_documento
    ADD CONSTRAINT oferta_documento_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: oferta_documento oferta_documento_oferta_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_documento
    ADD CONSTRAINT oferta_documento_oferta_id_fkey FOREIGN KEY (oferta_id) REFERENCES public.oferta_version(id);


--
-- Name: oferta_grupo_compartido oferta_grupo_compartido_grupo_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_grupo_compartido
    ADD CONSTRAINT oferta_grupo_compartido_grupo_id_fkey FOREIGN KEY (grupo_id) REFERENCES public.oferta_grupo(id);


--
-- Name: oferta_grupo oferta_grupo_docente_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_grupo
    ADD CONSTRAINT oferta_grupo_docente_id_fkey FOREIGN KEY (docente_id) REFERENCES public.docente(id);


--
-- Name: oferta_grupo oferta_grupo_modalidad_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_grupo
    ADD CONSTRAINT oferta_grupo_modalidad_fkey FOREIGN KEY (modalidad) REFERENCES public.modalidad(codigo);


--
-- Name: oferta_version oferta_version_basada_en_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_version
    ADD CONSTRAINT oferta_version_basada_en_id_fkey FOREIGN KEY (basada_en_id) REFERENCES public.oferta_version(id);


--
-- Name: oferta_version oferta_version_malla_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_version
    ADD CONSTRAINT oferta_version_malla_version_id_fkey FOREIGN KEY (malla_version_id) REFERENCES public.malla_version(id);


--
-- Name: oferta_version oferta_version_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oferta_version
    ADD CONSTRAINT oferta_version_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: parametro_historial parametro_historial_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.parametro_historial
    ADD CONSTRAINT parametro_historial_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: pasantia pasantia_carta_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pasantia
    ADD CONSTRAINT pasantia_carta_documento_id_fkey FOREIGN KEY (carta_documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: pasantia_estado pasantia_estado_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pasantia_estado
    ADD CONSTRAINT pasantia_estado_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: pasantia_estado pasantia_estado_pasantia_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pasantia_estado
    ADD CONSTRAINT pasantia_estado_pasantia_id_fkey FOREIGN KEY (pasantia_id) REFERENCES public.pasantia(id);


--
-- Name: pasantia_estado pasantia_estado_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pasantia_estado
    ADD CONSTRAINT pasantia_estado_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: pasantia pasantia_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pasantia
    ADD CONSTRAINT pasantia_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: planificacion_documento planificacion_documento_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_documento
    ADD CONSTRAINT planificacion_documento_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: planificacion_estado planificacion_estado_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_estado
    ADD CONSTRAINT planificacion_estado_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: planificacion_estado planificacion_estado_mesa_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_estado
    ADD CONSTRAINT planificacion_estado_mesa_version_id_fkey FOREIGN KEY (mesa_version_id) REFERENCES public.mesa_curso_version(id);


--
-- Name: planificacion_estado planificacion_estado_oferta_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_estado
    ADD CONSTRAINT planificacion_estado_oferta_id_fkey FOREIGN KEY (oferta_id) REFERENCES public.oferta_version(id);


--
-- Name: planificacion_estado planificacion_estado_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planificacion_estado
    ADD CONSTRAINT planificacion_estado_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: poa_actividad poa_actividad_gestion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_actividad
    ADD CONSTRAINT poa_actividad_gestion_id_fkey FOREIGN KEY (gestion_id) REFERENCES public.poa_gestion(id);


--
-- Name: poa_avance poa_avance_actividad_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_avance
    ADD CONSTRAINT poa_avance_actividad_id_fkey FOREIGN KEY (actividad_id) REFERENCES public.poa_actividad(id);


--
-- Name: poa_avance poa_avance_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_avance
    ADD CONSTRAINT poa_avance_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: poa_avance poa_avance_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_avance
    ADD CONSTRAINT poa_avance_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: poa_documento poa_documento_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_documento
    ADD CONSTRAINT poa_documento_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: poa_documento poa_documento_gestion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_documento
    ADD CONSTRAINT poa_documento_gestion_id_fkey FOREIGN KEY (gestion_id) REFERENCES public.poa_gestion(id);


--
-- Name: poa_documento poa_documento_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_documento
    ADD CONSTRAINT poa_documento_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: poa_gestion poa_gestion_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_gestion
    ADD CONSTRAINT poa_gestion_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: poa_gestion poa_gestion_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_gestion
    ADD CONSTRAINT poa_gestion_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: poa_partida poa_partida_gestion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.poa_partida
    ADD CONSTRAINT poa_partida_gestion_id_fkey FOREIGN KEY (gestion_id) REFERENCES public.poa_gestion(id);


--
-- Name: postulacion_cv postulacion_cv_postulacion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_cv
    ADD CONSTRAINT postulacion_cv_postulacion_id_fkey FOREIGN KEY (postulacion_id) REFERENCES public.postulacion_docente(id);


--
-- Name: postulacion_cv postulacion_cv_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_cv
    ADD CONSTRAINT postulacion_cv_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: postulacion_docente postulacion_docente_convocatoria_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_docente
    ADD CONSTRAINT postulacion_docente_convocatoria_id_fkey FOREIGN KEY (convocatoria_id) REFERENCES public.convocatoria_docente(id);


--
-- Name: postulacion_docente postulacion_docente_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_docente
    ADD CONSTRAINT postulacion_docente_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: postulacion_estado postulacion_estado_postulacion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_estado
    ADD CONSTRAINT postulacion_estado_postulacion_id_fkey FOREIGN KEY (postulacion_id) REFERENCES public.postulacion_docente(id);


--
-- Name: postulacion_estado postulacion_estado_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.postulacion_estado
    ADD CONSTRAINT postulacion_estado_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: requisito requisito_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requisito
    ADD CONSTRAINT requisito_version_id_fkey FOREIGN KEY (version_id) REFERENCES public.requisitos_version(id);


--
-- Name: requisitos_version requisitos_version_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requisitos_version
    ADD CONSTRAINT requisitos_version_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: requisitos_version requisitos_version_tipo_tramite_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.requisitos_version
    ADD CONSTRAINT requisitos_version_tipo_tramite_fkey FOREIGN KEY (tipo_tramite) REFERENCES public.tipo_tramite(codigo);


--
-- Name: solicitud_actuacion solicitud_actuacion_adjunto_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_actuacion
    ADD CONSTRAINT solicitud_actuacion_adjunto_id_fkey FOREIGN KEY (adjunto_id) REFERENCES public.solicitud_adjunto(id);


--
-- Name: solicitud_actuacion solicitud_actuacion_correspondencia_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_actuacion
    ADD CONSTRAINT solicitud_actuacion_correspondencia_id_fkey FOREIGN KEY (correspondencia_id) REFERENCES public.correspondencia(id);


--
-- Name: solicitud_actuacion solicitud_actuacion_derivacion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_actuacion
    ADD CONSTRAINT solicitud_actuacion_derivacion_id_fkey FOREIGN KEY (derivacion_id) REFERENCES public.solicitud_actuacion(id);


--
-- Name: solicitud_actuacion solicitud_actuacion_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_actuacion
    ADD CONSTRAINT solicitud_actuacion_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: solicitud_actuacion solicitud_actuacion_solicitud_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_actuacion
    ADD CONSTRAINT solicitud_actuacion_solicitud_id_fkey FOREIGN KEY (solicitud_id) REFERENCES public.solicitud(id);


--
-- Name: solicitud_adjunto solicitud_adjunto_cargado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_adjunto
    ADD CONSTRAINT solicitud_adjunto_cargado_por_id_fkey FOREIGN KEY (cargado_por_id) REFERENCES public.usuarios(id);


--
-- Name: solicitud_adjunto solicitud_adjunto_solicitud_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_adjunto
    ADD CONSTRAINT solicitud_adjunto_solicitud_id_fkey FOREIGN KEY (solicitud_id) REFERENCES public.solicitud(id);


--
-- Name: solicitud solicitud_anulada_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud
    ADD CONSTRAINT solicitud_anulada_por_id_fkey FOREIGN KEY (anulada_por_id) REFERENCES public.usuarios(id);


--
-- Name: solicitud_correccion solicitud_correccion_actuacion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_correccion
    ADD CONSTRAINT solicitud_correccion_actuacion_id_fkey FOREIGN KEY (actuacion_id) REFERENCES public.solicitud_actuacion(id);


--
-- Name: solicitud_correccion solicitud_correccion_solicitud_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_correccion
    ADD CONSTRAINT solicitud_correccion_solicitud_id_fkey FOREIGN KEY (solicitud_id) REFERENCES public.solicitud(id);


--
-- Name: solicitud solicitud_creado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud
    ADD CONSTRAINT solicitud_creado_por_id_fkey FOREIGN KEY (creado_por_id) REFERENCES public.usuarios(id);


--
-- Name: solicitud_determinacion solicitud_determinacion_actuacion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_determinacion
    ADD CONSTRAINT solicitud_determinacion_actuacion_id_fkey FOREIGN KEY (actuacion_id) REFERENCES public.solicitud_actuacion(id);


--
-- Name: solicitud_determinacion solicitud_determinacion_solicitud_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_determinacion
    ADD CONSTRAINT solicitud_determinacion_solicitud_id_fkey FOREIGN KEY (solicitud_id) REFERENCES public.solicitud(id);


--
-- Name: solicitud_materia solicitud_materia_solicitud_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_materia
    ADD CONSTRAINT solicitud_materia_solicitud_id_fkey FOREIGN KEY (solicitud_id) REFERENCES public.solicitud(id);


--
-- Name: solicitud_requisito solicitud_requisito_actuacion_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_requisito
    ADD CONSTRAINT solicitud_requisito_actuacion_id_fkey FOREIGN KEY (actuacion_id) REFERENCES public.solicitud_actuacion(id);


--
-- Name: solicitud_requisito solicitud_requisito_requisito_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_requisito
    ADD CONSTRAINT solicitud_requisito_requisito_id_fkey FOREIGN KEY (requisito_id) REFERENCES public.requisito(id);


--
-- Name: solicitud_requisito solicitud_requisito_solicitud_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud_requisito
    ADD CONSTRAINT solicitud_requisito_solicitud_id_fkey FOREIGN KEY (solicitud_id) REFERENCES public.solicitud(id);


--
-- Name: solicitud solicitud_requisitos_version_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud
    ADD CONSTRAINT solicitud_requisitos_version_id_fkey FOREIGN KEY (requisitos_version_id) REFERENCES public.requisitos_version(id);


--
-- Name: solicitud solicitud_tipo_tramite_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitud
    ADD CONSTRAINT solicitud_tipo_tramite_fkey FOREIGN KEY (tipo_tramite) REFERENCES public.tipo_tramite(codigo);


--
-- Name: temporada_tramite temporada_tramite_creado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.temporada_tramite
    ADD CONSTRAINT temporada_tramite_creado_por_id_fkey FOREIGN KEY (creado_por_id) REFERENCES public.usuarios(id);


--
-- Name: temporada_tramite temporada_tramite_tipo_tramite_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.temporada_tramite
    ADD CONSTRAINT temporada_tramite_tipo_tramite_fkey FOREIGN KEY (tipo_tramite) REFERENCES public.tipo_tramite(codigo);


--
-- Name: texto_documental_validado texto_documental_validado_adjunto_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.texto_documental_validado
    ADD CONSTRAINT texto_documental_validado_adjunto_id_fkey FOREIGN KEY (adjunto_id) REFERENCES public.correspondencia_adjunto(id);


--
-- Name: texto_documental_validado texto_documental_validado_correspondencia_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.texto_documental_validado
    ADD CONSTRAINT texto_documental_validado_correspondencia_id_fkey FOREIGN KEY (correspondencia_id) REFERENCES public.correspondencia(id);


--
-- Name: texto_documental_validado texto_documental_validado_procesamiento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.texto_documental_validado
    ADD CONSTRAINT texto_documental_validado_procesamiento_id_fkey FOREIGN KEY (procesamiento_id) REFERENCES public.ocr_procesamiento(id);


--
-- Name: texto_documental_validado texto_documental_validado_texto_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.texto_documental_validado
    ADD CONSTRAINT texto_documental_validado_texto_id_fkey FOREIGN KEY (texto_id) REFERENCES public.ocr_texto(id);


--
-- Name: texto_documental_validado texto_documental_validado_validado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.texto_documental_validado
    ADD CONSTRAINT texto_documental_validado_validado_por_id_fkey FOREIGN KEY (validado_por_id) REFERENCES public.usuarios(id);


--
-- Name: titulado titulado_acta_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.titulado
    ADD CONSTRAINT titulado_acta_documento_id_fkey FOREIGN KEY (acta_documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: titulado titulado_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.titulado
    ADD CONSTRAINT titulado_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: titulado_titulo titulado_titulo_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.titulado_titulo
    ADD CONSTRAINT titulado_titulo_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: titulado_titulo titulado_titulo_titulado_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.titulado_titulo
    ADD CONSTRAINT titulado_titulo_titulado_id_fkey FOREIGN KEY (titulado_id) REFERENCES public.titulado(id);


--
-- Name: trabajo_grado trabajo_grado_docente_tutor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trabajo_grado
    ADD CONSTRAINT trabajo_grado_docente_tutor_id_fkey FOREIGN KEY (docente_tutor_id) REFERENCES public.docente(id);


--
-- Name: trabajo_grado_estado trabajo_grado_estado_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trabajo_grado_estado
    ADD CONSTRAINT trabajo_grado_estado_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: trabajo_grado_estado trabajo_grado_estado_trabajo_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trabajo_grado_estado
    ADD CONSTRAINT trabajo_grado_estado_trabajo_id_fkey FOREIGN KEY (trabajo_id) REFERENCES public.trabajo_grado(id);


--
-- Name: trabajo_grado trabajo_grado_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trabajo_grado
    ADD CONSTRAINT trabajo_grado_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: usuarios usuarios_creado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_creado_por_id_fkey FOREIGN KEY (creado_por_id) REFERENCES public.usuarios(id);


--
-- Name: usuarios usuarios_desactivado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_desactivado_por_id_fkey FOREIGN KEY (desactivado_por_id) REFERENCES public.usuarios(id);


--
-- Name: ventana_recepcion ventana_recepcion_correspondencia_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ventana_recepcion
    ADD CONSTRAINT ventana_recepcion_correspondencia_id_fkey FOREIGN KEY (correspondencia_id) REFERENCES public.correspondencia(id);


--
-- Name: ventana_recepcion ventana_recepcion_documento_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ventana_recepcion
    ADD CONSTRAINT ventana_recepcion_documento_id_fkey FOREIGN KEY (documento_id) REFERENCES public.planificacion_documento(id);


--
-- Name: ventana_recepcion ventana_recepcion_registrado_por_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ventana_recepcion
    ADD CONSTRAINT ventana_recepcion_registrado_por_id_fkey FOREIGN KEY (registrado_por_id) REFERENCES public.usuarios(id);


--
-- Name: ventana_recepcion ventana_recepcion_tipo_tramite_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ventana_recepcion
    ADD CONSTRAINT ventana_recepcion_tipo_tramite_fkey FOREIGN KEY (tipo_tramite) REFERENCES public.tipo_tramite(codigo);


--
-- PostgreSQL database dump complete
--

\unrestrict byclfrB7NdjaEVhPIgdHyuIPQAoYQjgqofxjhCcTaafXberIUDpAKGEXJnRWo1d

