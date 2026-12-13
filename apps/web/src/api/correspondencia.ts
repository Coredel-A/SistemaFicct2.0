import { solicitar } from './cliente.ts';

/** Contratos de /api/correspondencia (Incremento 2, FEAT-CORR-001). */

export type TipoCorrespondencia = 'RECIBIDA' | 'EMITIDA';

export interface Persona {
  id: number;
  nombreCompleto: string;
}

export interface ResumenCorrespondencia {
  id: number;
  tipo: TipoCorrespondencia;
  referenciaExterna: string | null;
  asunto: string | null;
  remitente: string | null;
  destinatario: string | null;
  fechaDocumento: string | null;
  fechaSeguimiento: string | null;
  respuestaRegistrada: boolean;
  alertaSeguimiento: boolean;
  creadoEn: string;
  adjuntos: number;
  anulada: boolean;
  responsable: Persona | null;
  /** Campos mínimos provisionales sin valor (registros anteriores a la base del 2026-12-08). */
  camposMinimosFaltantes: string[];
  /** Documento donde aparece lo buscado (solo texto validado); nulo si coincidió por sus datos. */
  coincidencia?: Coincidencia | null;
}

export interface Coincidencia {
  procesamientoId: number;
  documento: string;
  /** Fragmento con las coincidencias entre ⟦ y ⟧. */
  fragmento: string;
}

export const INICIO_COINCIDENCIA = '⟦';
export const FIN_COINCIDENCIA = '⟧';

export interface Adjunto {
  id: number;
  nombreOriginal: string;
  formato: string;
  tipoContenido: string;
  tamanoBytes: number;
  sha256: string;
  cargadoEn: string;
  cargadoPor: Persona;
}

export interface Actuacion {
  id: number;
  tipo: string;
  tipoEtiqueta: string;
  fechaActuacion: string | null;
  descripcion: string | null;
  origenExterno: string | null;
  adjuntoId: number | null;
  correspondenciaRelacionadaId: number | null;
  valorAnterior: string | null;
  valorNuevo: string | null;
  registradoEn: string;
  registradoPor: Persona;
  /** En una corrección: cada campo con su valor anterior y nuevo. */
  cambios: CambioCampo[];
}

export interface CambioCampo {
  campo: string;
  etiqueta: string;
  valorAnterior: string | null;
  valorNuevo: string | null;
}

export interface Anulacion {
  anuladaEn: string;
  anuladaPor: Persona;
  motivo: string;
}

export interface Relacion {
  id: number;
  tipo: 'REITERATIVA_DE' | 'RELACIONADA_CON';
  sentido: 'SALIENTE' | 'ENTRANTE';
  correspondenciaId: number;
  correspondenciaTipo: TipoCorrespondencia;
  correspondenciaAsunto: string | null;
  correspondenciaReferencia: string | null;
  registradoEn: string;
}

export interface DetalleCorrespondencia {
  id: number;
  tipo: TipoCorrespondencia;
  referenciaExterna: string | null;
  asunto: string | null;
  resumen: string | null;
  remitente: string | null;
  destinatario: string | null;
  unidadRelacionada: string | null;
  fechaDocumento: string | null;
  fechaRecepcion: string | null;
  fechaEmision: string | null;
  fechaSeguimiento: string | null;
  respuestaRegistradaEn: string | null;
  alertaSeguimiento: boolean;
  creadoEn: string;
  creadoPor: Persona;
  adjuntos: Adjunto[];
  historial: Actuacion[];
  relaciones: Relacion[];
  version: number;
  responsable: Persona | null;
  anulacion: Anulacion | null;
  camposMinimosFaltantes: string[];
}

/** Campos que admite una corrección (el tipo, la fecha de registro y el autor no se corrigen). */
export type CampoCorregible =
  | 'referenciaExterna'
  | 'asunto'
  | 'resumen'
  | 'remitente'
  | 'destinatario'
  | 'unidadRelacionada'
  | 'fechaDocumento'
  | 'fechaRecepcion'
  | 'fechaEmision';

export const ETIQUETA_CAMPO: Record<CampoCorregible, string> = {
  referenciaExterna: 'Referencia o número',
  asunto: 'Asunto',
  resumen: 'Resumen',
  remitente: 'Origen o remitente',
  destinatario: 'Destino o destinatario',
  unidadRelacionada: 'Unidad relacionada',
  fechaDocumento: 'Fecha del documento',
  fechaRecepcion: 'Fecha de recepción',
  fechaEmision: 'Fecha de emisión',
};

/**
 * Campos mínimos provisionales por dirección del oficio (DEC-F-015, sujetos a validación). La API
 * los exige al registrar; aquí solo se usan para marcar el formulario.
 */
export const CAMPOS_MINIMOS: Record<TipoCorrespondencia, CampoCorregible[]> = {
  RECIBIDA: ['asunto', 'fechaRecepcion', 'remitente'],
  EMITIDA: ['asunto', 'fechaEmision', 'destinatario'],
};

export interface Pagina<T> {
  elementos: T[];
  pagina: number;
  tamano: number;
  total: number;
}

export interface ConfiguracionAdjuntos {
  cargaHabilitada: boolean;
  extensiones: string[];
  tamanoMaximoBytes: number;
  totalMaximoPorRegistroBytes: number;
}

export interface FiltroCorrespondencia {
  tipo?: TipoCorrespondencia | '';
  texto?: string;
  registradoDesde?: string;
  registradoHasta?: string;
  soloAlertas?: boolean;
  soloSinRespuesta?: boolean;
  pagina?: number;
  tamano?: number;
}

export interface NuevaCorrespondencia {
  tipo: TipoCorrespondencia;
  referenciaExterna?: string;
  asunto?: string;
  resumen?: string;
  remitente?: string;
  destinatario?: string;
  unidadRelacionada?: string;
  fechaDocumento?: string;
  fechaRecepcion?: string;
  fechaEmision?: string;
  fechaSeguimiento?: string;
}

export type NuevaReiterativa = Omit<NuevaCorrespondencia, 'tipo' | 'remitente' | 'fechaRecepcion'>;

export interface NuevaRespuesta {
  origenExterno: string;
  descripcion?: string;
  fechaRespuesta?: string;
  adjuntoEvidenciaId?: number;
  correspondenciaRespuestaId?: number;
}

const BASE = '/api/correspondencia';

/** Quita los campos vacíos: la API recibe solo lo que se completó. */
export function sinVacios<T extends object>(datos: T): Partial<T> {
  return Object.fromEntries(
    Object.entries(datos).filter(([, v]) => v !== undefined && v !== null && v !== ''),
  ) as Partial<T>;
}

export function buscarCorrespondencia(
  filtro: FiltroCorrespondencia,
): Promise<Pagina<ResumenCorrespondencia>> {
  const parametros = new URLSearchParams();
  for (const [clave, valor] of Object.entries(filtro)) {
    if (valor !== undefined && valor !== '' && valor !== false) {
      parametros.set(clave, String(valor));
    }
  }
  const consulta = parametros.toString();
  return solicitar(consulta ? `${BASE}?${consulta}` : BASE);
}

/** Bandeja compartida de avisos; con `asignadosAMi`, solo los del responsable en sesión. */
export function alertasCorrespondencia(asignadosAMi = false): Promise<ResumenCorrespondencia[]> {
  return solicitar(asignadosAMi ? `${BASE}/alertas?asignadosAMi=true` : `${BASE}/alertas`);
}

export function configuracionAdjuntos(): Promise<ConfiguracionAdjuntos> {
  return solicitar(`${BASE}/configuracion`);
}

export function detalleCorrespondencia(id: number): Promise<DetalleCorrespondencia> {
  return solicitar(`${BASE}/${id}`);
}

export function registrarCorrespondencia(
  datos: NuevaCorrespondencia,
): Promise<DetalleCorrespondencia> {
  return solicitar(BASE, { metodo: 'POST', cuerpo: sinVacios(datos) });
}

export function registrarActuacion(
  id: number,
  descripcion: string,
  fechaActuacion?: string,
): Promise<DetalleCorrespondencia> {
  return solicitar(`${BASE}/${id}/actuaciones`, {
    metodo: 'POST',
    cuerpo: sinVacios({ descripcion, fechaActuacion }),
  });
}

export function registrarRespuesta(
  id: number,
  datos: NuevaRespuesta,
): Promise<DetalleCorrespondencia> {
  return solicitar(`${BASE}/${id}/respuestas`, { metodo: 'POST', cuerpo: sinVacios(datos) });
}

export function registrarReiterativa(
  id: number,
  datos: NuevaReiterativa,
): Promise<DetalleCorrespondencia> {
  return solicitar(`${BASE}/${id}/reiterativas`, { metodo: 'POST', cuerpo: sinVacios(datos) });
}

export function actualizarSeguimiento(
  id: number,
  fechaSeguimiento: string | null,
): Promise<DetalleCorrespondencia> {
  return solicitar(`${BASE}/${id}/seguimiento`, {
    metodo: 'PUT',
    cuerpo: { fechaSeguimiento },
  });
}

export function relacionarCorrespondencia(
  id: number,
  correspondenciaId: number,
): Promise<DetalleCorrespondencia> {
  return solicitar(`${BASE}/${id}/relaciones`, {
    metodo: 'POST',
    cuerpo: { correspondenciaId },
  });
}

/** Corrige metadatos; `null` o vacío deja el campo vacío. Requiere la versión consultada. */
export function corregirCorrespondencia(
  id: number,
  version: number,
  motivo: string,
  cambios: Partial<Record<CampoCorregible, string | null>>,
): Promise<DetalleCorrespondencia> {
  return solicitar(`${BASE}/${id}/correcciones`, {
    metodo: 'POST',
    cuerpo: { version, motivo, cambios },
  });
}

export function anularCorrespondencia(
  id: number,
  version: number,
  motivo: string,
): Promise<DetalleCorrespondencia> {
  return solicitar(`${BASE}/${id}/anulacion`, { metodo: 'POST', cuerpo: { version, motivo } });
}

export function cargarAdjunto(id: number, archivo: File): Promise<Adjunto> {
  const formulario = new FormData();
  formulario.append('archivo', archivo);
  return solicitar(`${BASE}/${id}/adjuntos`, { metodo: 'POST', cuerpo: formulario });
}

/** URL de descarga del original (la sesión viaja en la cookie; la API audita la descarga). */
export function urlContenidoAdjunto(id: number, adjuntoId: number): string {
  return `${BASE}/${id}/adjuntos/${adjuntoId}/contenido`;
}
