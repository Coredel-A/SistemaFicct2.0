import { solicitar } from './cliente.ts';
import { conPagina, type Pagina } from './paginacion.ts';

/**
 * Contratos de /api/convocatorias-docentes y /api/postulaciones-docentes (Incremento 5, MOD-10;
 * validación del 2026-12-11). Dirección registra y evalúa; Secretaría solo registra recepciones
 * físicas. Separado del directorio de docentes activos (MOD-09).
 */

export type EstadoConvocatoria = 'BORRADOR' | 'ABIERTA' | 'CERRADA' | 'FINALIZADA';

export const ETIQUETA_CONVOCATORIA: Record<EstadoConvocatoria, string> = {
  BORRADOR: 'Borrador',
  ABIERTA: 'Abierta',
  CERRADA: 'Cerrada',
  FINALIZADA: 'Finalizada',
};

/** Paso siguiente de una convocatoria, con el texto de su acción. */
export const SIGUIENTE_CONVOCATORIA: Partial<
  Record<EstadoConvocatoria, { estado: EstadoConvocatoria; accion: string }>
> = {
  BORRADOR: { estado: 'ABIERTA', accion: 'Abrir convocatoria' },
  ABIERTA: { estado: 'CERRADA', accion: 'Cerrar convocatoria' },
  CERRADA: { estado: 'FINALIZADA', accion: 'Finalizar convocatoria' },
};

/** Solo ABIERTA y CERRADA reciben postulaciones (las tardías quedan fuera de plazo). */
export function recibe(estado: EstadoConvocatoria): boolean {
  return estado === 'ABIERTA' || estado === 'CERRADA';
}

export type EstadoPostulacion =
  'RECIBIDA' | 'FUERA_DE_PLAZO' | 'EN_EVALUACION' | 'SELECCIONADA' | 'NO_SELECCIONADA';

export const ETIQUETA_POSTULACION: Record<EstadoPostulacion, string> = {
  RECIBIDA: 'Recibida',
  FUERA_DE_PLAZO: 'Fuera de plazo',
  EN_EVALUACION: 'En evaluación',
  SELECCIONADA: 'Seleccionada',
  NO_SELECCIONADA: 'No seleccionada',
};

/** Estados a los que puede pasar una postulación (solo con la convocatoria cerrada). */
export const SIGUIENTES_POSTULACION: Record<EstadoPostulacion, EstadoPostulacion[]> = {
  RECIBIDA: ['EN_EVALUACION'],
  EN_EVALUACION: ['SELECCIONADA', 'NO_SELECCIONADA'],
  FUERA_DE_PLAZO: [],
  SELECCIONADA: [],
  NO_SELECCIONADA: [],
};

export interface Persona {
  id: number;
  nombreCompleto: string;
}

export interface NuevaConvocatoria {
  titulo: string;
  fechaInicio: string;
  fechaCierre: string;
  /** Texto de los criterios tal como se publicaron para esta convocatoria. */
  criterios: string;
}

export interface ResumenConvocatoria {
  id: number;
  titulo: string;
  fechaInicio: string;
  fechaCierre: string;
  estado: EstadoConvocatoria;
  postulaciones: number;
  registradoEn: string;
  registradoPor: Persona;
}

export interface CambioEstadoConvocatoria {
  estado: EstadoConvocatoria;
  registradoEn: string;
  registradoPor: Persona;
}

export interface DetalleConvocatoria {
  convocatoria: ResumenConvocatoria;
  criterios: string;
  /** Del cambio más reciente al más antiguo. */
  historial: CambioEstadoConvocatoria[];
  aviso: string;
}

/** Datos mínimos de la postulación (validación del 2026-12-11). */
export interface NuevaPostulacion {
  nombrePostulante: string;
  ci: string;
  correo: string;
  telefono: string;
  tieneDiplomado: boolean;
  tieneMaestria: boolean;
  areaInteres: string;
  fechaRecepcion: string;
  observacion: string | null;
}

export interface ResumenPostulacion {
  id: number;
  convocatoriaId: number;
  nombrePostulante: string;
  fechaRecepcion: string;
  /** Dato informativo: la fecha de recepción no está entre las fechas de la convocatoria. */
  recibidaFueraDeFechas: boolean;
  estado: EstadoPostulacion;
  curriculums: number;
  registradoEn: string;
  registradoPor: Persona;
}

export interface Curriculum {
  id: number;
  nombre: string;
  formato: string;
  tamanoBytes: number;
  sha256: string;
  registradoEn: string;
  registradoPor: Persona;
}

/** Nulos en las postulaciones registradas antes del 2026-12-11. */
export interface DatosPostulante {
  ci: string | null;
  correo: string | null;
  telefono: string | null;
  tieneDiplomado: boolean | null;
  tieneMaestria: boolean | null;
  areaInteres: string | null;
}

export interface CambioEstadoPostulacion {
  estado: EstadoPostulacion;
  resultado: string | null;
  registradoEn: string;
  registradoPor: Persona;
}

export interface DetallePostulacion {
  postulacion: ResumenPostulacion;
  convocatoriaTitulo: string;
  convocatoriaEstado: EstadoConvocatoria;
  datos: DatosPostulante;
  observacion: string | null;
  /** El último es el vigente; los anteriores quedan como historial. */
  curriculums: Curriculum[];
  historial: CambioEstadoPostulacion[];
  aviso: string;
}

/** Constancia de una recepción física: sin datos personales ni CV. */
export interface Recepcion {
  id: number;
  convocatoriaId: number;
  convocatoriaTitulo: string;
  fechaRecepcion: string;
  estado: EstadoPostulacion;
  registradoEn: string;
}

export interface ConfiguracionCurriculum {
  cargaHabilitada: boolean;
  extensiones: string[];
  tamanoMaximoBytes: number;
}

export function listarConvocatorias(pagina = 0): Promise<Pagina<ResumenConvocatoria>> {
  const p = conPagina(new URLSearchParams(), pagina);
  return solicitar<Pagina<ResumenConvocatoria>>(`/api/convocatorias-docentes?${p.toString()}`);
}

export function obtenerConvocatoria(id: number): Promise<DetalleConvocatoria> {
  return solicitar<DetalleConvocatoria>(`/api/convocatorias-docentes/${id}`);
}

export function registrarConvocatoria(datos: NuevaConvocatoria): Promise<DetalleConvocatoria> {
  return solicitar<DetalleConvocatoria>('/api/convocatorias-docentes', {
    metodo: 'POST',
    cuerpo: datos,
  });
}

export function cambiarEstadoConvocatoria(
  id: number,
  estado: EstadoConvocatoria,
): Promise<DetalleConvocatoria> {
  return solicitar<DetalleConvocatoria>(`/api/convocatorias-docentes/${id}/estado`, {
    metodo: 'POST',
    cuerpo: { estado },
  });
}

export function listarPostulaciones(
  convocatoriaId: number,
  pagina = 0,
): Promise<Pagina<ResumenPostulacion>> {
  const p = conPagina(new URLSearchParams(), pagina);
  return solicitar<Pagina<ResumenPostulacion>>(
    `/api/convocatorias-docentes/${convocatoriaId}/postulaciones?${p.toString()}`,
  );
}

/** Registra la postulación junto con su CV en PDF (la API exige ambos en la misma petición). */
export function registrarPostulacion(
  convocatoriaId: number,
  datos: NuevaPostulacion,
  curriculum: File,
): Promise<DetallePostulacion> {
  return solicitar<DetallePostulacion>(
    `/api/convocatorias-docentes/${convocatoriaId}/postulaciones`,
    { metodo: 'POST', cuerpo: conCurriculum(datos, curriculum) },
  );
}

function conCurriculum(datos: NuevaPostulacion, curriculum: File): FormData {
  const cuerpo = new FormData();
  cuerpo.append('datos', new Blob([JSON.stringify(datos)], { type: 'application/json' }));
  cuerpo.append('curriculum', curriculum);
  return cuerpo;
}

/** Recepción física registrada por Secretaría: devuelve solo la constancia. */
export function registrarRecepcion(
  convocatoriaId: number,
  datos: NuevaPostulacion,
  curriculum: File,
): Promise<Recepcion> {
  return solicitar<Recepcion>(`/api/convocatorias-docentes/${convocatoriaId}/recepciones`, {
    metodo: 'POST',
    cuerpo: conCurriculum(datos, curriculum),
  });
}

export function cambiarEstadoPostulacion(
  id: number,
  estado: EstadoPostulacion,
  resultado: string | null,
): Promise<DetallePostulacion> {
  return solicitar<DetallePostulacion>(`/api/postulaciones-docentes/${id}/estado`, {
    metodo: 'POST',
    cuerpo: { estado, resultado },
  });
}

/** Reemplaza el CV vigente (solo con la convocatoria abierta); el anterior se conserva. */
export function reemplazarCurriculum(id: number, curriculum: File): Promise<DetallePostulacion> {
  const cuerpo = new FormData();
  cuerpo.append('curriculum', curriculum);
  return solicitar<DetallePostulacion>(`/api/postulaciones-docentes/${id}/curriculums`, {
    metodo: 'POST',
    cuerpo,
  });
}

export function obtenerPostulacion(id: number): Promise<DetallePostulacion> {
  return solicitar<DetallePostulacion>(`/api/postulaciones-docentes/${id}`);
}

export function obtenerConfiguracionCurriculum(): Promise<ConfiguracionCurriculum> {
  return solicitar<ConfiguracionCurriculum>('/api/postulaciones-docentes/configuracion-cv');
}

/** Ruta de descarga del CV completo (la API exige el permiso de Dirección y audita la descarga). */
export function rutaCurriculum(postulacionId: number, curriculumId: number): string {
  return `/api/postulaciones-docentes/${postulacionId}/curriculums/${curriculumId}`;
}
