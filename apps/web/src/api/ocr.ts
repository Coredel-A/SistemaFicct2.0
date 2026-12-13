import { solicitar } from './cliente.ts';
import { conPagina, type Pagina } from './paginacion.ts';

/**
 * Contratos de /api/ocr (Incremento 6, FEAT-DOC-001). El texto extraído es un resultado derivado: no
 * es información confirmada hasta que una persona lo valida, y solo el texto validado aparece en la
 * búsqueda de Correspondencia.
 */

export type EstadoOcr = 'PENDIENTE' | 'EN_PROCESO' | 'EXTRAIDO' | 'VALIDADO' | 'FALLIDO';

export const ETIQUETA_ESTADO_OCR: Record<EstadoOcr, string> = {
  PENDIENTE: 'En cola',
  EN_PROCESO: 'Procesando',
  EXTRAIDO: 'Pendiente de revisión',
  VALIDADO: 'Validado',
  FALLIDO: 'Falló',
};

export const TONO_ESTADO_OCR = {
  PENDIENTE: 'neutra',
  EN_PROCESO: 'info',
  EXTRAIDO: 'aviso',
  VALIDADO: 'exito',
  FALLIDO: 'error',
} as const satisfies Record<EstadoOcr, string>;

export function enProceso(estado: EstadoOcr): boolean {
  return estado === 'PENDIENTE' || estado === 'EN_PROCESO';
}

export interface Persona {
  id: number;
  nombreCompleto: string;
}

export interface ConfiguracionOcr {
  habilitado: boolean;
  formatos: string[];
}

export interface ResumenOcr {
  id: number;
  estado: EstadoOcr;
  correspondenciaId: number;
  correspondenciaAsunto: string | null;
  correspondenciaReferencia: string | null;
  adjuntoId: number;
  documento: string;
  formato: string;
  solicitadoEn: string;
  solicitadoPor: Persona;
  codigoError: string | null;
}

export interface VersionTexto {
  numero: number;
  origen: 'MOTOR' | 'CORRECCION';
  registradoEn: string;
  /** Nulo en la versión del motor (proceso automático). */
  registradoPor: Persona | null;
}

export interface SegmentoOcr {
  pagina: number;
  orden: number;
  texto: string;
  /** Confianza tal como la informa el motor (0–100); nula si no la informa. */
  confianza: number | null;
}

export interface DetalleOcr {
  resumen: ResumenOcr;
  mensajeError: string | null;
  motor: string | null;
  paginas: number | null;
  iniciadoEn: string | null;
  finalizadoEn: string | null;
  validadoEn: string | null;
  validadoPor: Persona | null;
  versionActual: number | null;
  texto: string | null;
  versiones: VersionTexto[];
  segmentosMenorConfianza: SegmentoOcr[];
  totalSegmentos: number;
  puedeReprocesar: boolean;
}

export interface AdjuntoProcesable {
  adjuntoId: number;
  nombre: string;
  formato: string;
  tamanoBytes: number;
  admitido: boolean;
  procesamientoId: number | null;
  estado: EstadoOcr | null;
}

export function configuracionOcr(): Promise<ConfiguracionOcr> {
  return solicitar('/api/ocr/configuracion');
}

export function listarProcesamientos(
  filtro: { estado?: EstadoOcr },
  pagina = 0,
): Promise<Pagina<ResumenOcr>> {
  const parametros = new URLSearchParams();
  if (filtro.estado) parametros.set('estado', filtro.estado);
  return solicitar(`/api/ocr/procesamientos?${conPagina(parametros, pagina).toString()}`);
}

export function adjuntosProcesables(correspondenciaId: number): Promise<AdjuntoProcesable[]> {
  return solicitar(`/api/ocr/correspondencia/${correspondenciaId}/adjuntos`);
}

export function solicitarOcr(correspondenciaId: number, adjuntoId: number): Promise<ResumenOcr> {
  return solicitar('/api/ocr/procesamientos', {
    metodo: 'POST',
    cuerpo: { correspondenciaId, adjuntoId },
  });
}

export function detalleOcr(id: number): Promise<DetalleOcr> {
  return solicitar(`/api/ocr/procesamientos/${id}`);
}

export function corregirTexto(id: number, versionBase: number, texto: string): Promise<DetalleOcr> {
  return solicitar(`/api/ocr/procesamientos/${id}/correcciones`, {
    metodo: 'POST',
    cuerpo: { versionBase, texto },
  });
}

export function validarTexto(id: number, version: number): Promise<DetalleOcr> {
  return solicitar(`/api/ocr/procesamientos/${id}/validacion`, {
    metodo: 'POST',
    cuerpo: { version },
  });
}
