import { solicitar } from './cliente.ts';
import { multipart, type DocumentoPdf, type Persona } from './planificacion.ts';

/**
 * Contratos de /api/poa (Incremento 5, MOD-11; validación del 2026-12-11). El POA firmado se carga a
 * mano con su PDF; los montos y el PDF solo llegan al Director (llegan nulos a los demás perfiles).
 */

export type EstadoActividad = 'PENDIENTE' | 'EN_CURSO' | 'CUMPLIDA';

export const ETIQUETA_ACTIVIDAD: Record<EstadoActividad, string> = {
  PENDIENTE: 'Pendiente',
  EN_CURSO: 'En curso',
  CUMPLIDA: 'Cumplida',
};

export interface NuevaActividad {
  descripcion: string;
  meta: string;
  presupuestoAsignado: number;
}

export interface NuevaGestion {
  anio: number;
  presupuestoTotal: number;
  observacion: string | null;
  actividades: NuevaActividad[];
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
  avancePromedio: number;
  presupuestoTotal: number | null;
  presupuestoAsignado: number | null;
  montoEjecutado: number | null;
  porcentajeEjecucion: number | null;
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
  descripcion: string;
  meta: string;
  presupuestoAsignado: number | null;
  /** Avance vigente (el último), o nulo si aún no hay. */
  avance: Avance | null;
  /** Del más reciente al más antiguo. */
  historial: Avance[];
}

export interface DetalleGestion {
  gestion: ResumenGestion;
  observacion: string | null;
  documento: DocumentoPdf | null;
  /** La respuesta incluye montos y PDF (solo Director). */
  conMontos: boolean;
  actividades: Actividad[];
  aviso: string;
}

export function listarGestiones(): Promise<ResumenGestion[]> {
  return solicitar<ResumenGestion[]>('/api/poa');
}

export function obtenerGestion(id: number): Promise<DetalleGestion> {
  return solicitar<DetalleGestion>(`/api/poa/${id}`);
}

export function registrarGestion(datos: NuevaGestion, documento: File): Promise<DetalleGestion> {
  return solicitar<DetalleGestion>('/api/poa', {
    metodo: 'POST',
    cuerpo: multipart(datos, documento),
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
