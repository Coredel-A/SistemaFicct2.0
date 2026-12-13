import { solicitar } from './cliente.ts';
import { multipart, type DocumentoPdf, type Persona } from './planificacion.ts';

/**
 * Contratos de /api/poa (Incremento 5, MOD-11; RF-22, CU-22). La Dirección recibe el POA y guarda el
 * documento firmado, el digital o ambos. Los montos y los documentos solo llegan al Director.
 */

export type EstadoActividad = 'PENDIENTE' | 'EN_CURSO' | 'CUMPLIDA';

export const ETIQUETA_ACTIVIDAD: Record<EstadoActividad, string> = {
  PENDIENTE: 'Pendiente',
  EN_CURSO: 'En curso',
  CUMPLIDA: 'Cumplida',
};

export type TipoDocumento = 'FIRMADO' | 'DIGITAL';

export const ETIQUETA_DOCUMENTO: Record<TipoDocumento, string> = {
  FIRMADO: 'POA firmado',
  DIGITAL: 'POA digital',
};

export interface NuevaActividad {
  codigo: string | null;
  descripcion: string;
  indicador: string | null;
  meta: string | null;
  responsable: string | null;
  presupuestoAsignado: number;
}

/** Presupuesto de una partida de gasto, con el código y el texto del documento. */
export interface Partida {
  codigo: string | null;
  descripcion: string;
  monto: number;
}

export interface NuevaGestion {
  anio: number;
  presupuestoTotal: number;
  observacion: string | null;
  actividades: NuevaActividad[];
  partidas: Partida[];
}

export interface ActividadLeida {
  codigo: string | null;
  descripcion: string;
  indicador: string | null;
  meta: string | null;
  responsable: string | null;
  presupuesto: number | null;
}

export interface PartidaLeida {
  codigo: string | null;
  descripcion: string;
  monto: number | null;
}

/** Lo reconocido en un documento, por comprobar; nulo lo que no se pudo leer. */
export interface LecturaPoa {
  anio: number | null;
  presupuestoTotal: number | null;
  /** El PDF tenía texto digital: no hizo falta el OCR. */
  digital: boolean;
  actividades: ActividadLeida[];
  partidas: PartidaLeida[];
  avisos: string[];
}

export interface NuevoAvance {
  fechaCorte: string;
  porcentajeAvance: number;
  /** Acumulado a la fecha de corte. */
  montoEjecutado: number;
  estado: EstadoActividad;
  observacion: string | null;
}

/** Fila de la comparación entre gestiones. */
export interface ResumenGestion {
  id: number;
  anio: number;
  actividades: number;
  cumplidas: number;
  enCurso: number;
  pendientes: number;
  /** Actividades con algún avance registrado; sin ninguno no hay ejecución que mostrar. */
  conAvance: number;
  avancePromedio: number;
  presupuestoTotal: number | null;
  presupuestoAsignado: number | null;
  montoEjecutado: number | null;
  porcentajeEjecucion: number | null;
  firmado: boolean;
  digital: boolean;
  registradoEn: string;
  registradoPor: Persona;
}

export interface Avance {
  id: number;
  fechaCorte: string;
  porcentajeAvance: number;
  montoEjecutado: number | null;
  estado: EstadoActividad;
  observacion: string | null;
  documento: DocumentoPdf | null;
  registradoEn: string;
  registradoPor: Persona;
}

export interface Actividad {
  id: number;
  orden: number;
  codigo: string | null;
  descripcion: string;
  indicador: string | null;
  meta: string | null;
  responsable: string | null;
  presupuestoAsignado: number | null;
  /** Avance vigente (el último), o nulo si aún no hay. */
  avance: Avance | null;
  /** Del más reciente al más antiguo. */
  historial: Avance[];
}

export interface DetalleGestion {
  gestion: ResumenGestion;
  observacion: string | null;
  /** Del más reciente al más antiguo; de cada tipo, el primero es el vigente. */
  documentos: DocumentoPoa[];
  /** La respuesta incluye montos y documentos (solo Director). */
  conMontos: boolean;
  actividades: Actividad[];
  partidas: Partida[];
  aviso: string;
}

export interface DocumentoPoa extends DocumentoPdf {
  tipo: TipoDocumento;
  registradoEn: string;
  registradoPor: Persona;
}

export interface ActividadHistorica {
  descripcion: string;
  gestiones: {
    anio: number;
    meta: string | null;
    presupuesto: number | null;
    ejecutado: number | null;
    avance: number | null;
    estado: EstadoActividad | null;
  }[];
}

export interface PartidaHistorica {
  codigo: string | null;
  descripcion: string;
  gestiones: { anio: number; monto: number }[];
}

/** Datos de todas las gestiones, de la más antigua a la más reciente. */
export interface ReportePoa {
  conMontos: boolean;
  gestiones: ResumenGestion[];
  actividades: ActividadHistorica[];
  partidas: PartidaHistorica[];
}

export function obtenerReporte(): Promise<ReportePoa> {
  return solicitar<ReportePoa>('/api/poa/reporte');
}

/** Lee el PDF y devuelve lo reconocido. No guarda nada. */
export function leerPoa(documento: File): Promise<LecturaPoa> {
  const cuerpo = new FormData();
  cuerpo.append('documento', documento);
  return solicitar<LecturaPoa>('/api/poa/lectura', { metodo: 'POST', cuerpo });
}

export function obtenerGestion(id: number): Promise<DetalleGestion> {
  return solicitar<DetalleGestion>(`/api/poa/${id}`);
}

export function registrarGestion(
  datos: NuevaGestion,
  documentos: { firmado?: File; digital?: File },
): Promise<DetalleGestion> {
  const cuerpo = multipart(datos);
  if (documentos.firmado) cuerpo.append('firmado', documentos.firmado);
  if (documentos.digital) cuerpo.append('digital', documentos.digital);
  return solicitar<DetalleGestion>('/api/poa', { metodo: 'POST', cuerpo });
}

export function agregarDocumento(
  gestionId: number,
  tipo: TipoDocumento,
  documento: File,
): Promise<DetalleGestion> {
  const cuerpo = new FormData();
  cuerpo.append('documento', documento);
  return solicitar<DetalleGestion>(`/api/poa/${gestionId}/documentos?tipo=${tipo}`, {
    metodo: 'POST',
    cuerpo,
  });
}

export function registrarAvance(
  actividadId: number,
  datos: NuevoAvance,
  documento?: File,
): Promise<DetalleGestion> {
  return solicitar<DetalleGestion>(`/api/poa/actividades/${actividadId}/avances`, {
    metodo: 'POST',
    cuerpo: multipart(datos, documento),
  });
}

export function rutaDocumentoPoa(gestionId: number, documentoId: number): string {
  return `/api/poa/${gestionId}/documentos/${documentoId}`;
}
