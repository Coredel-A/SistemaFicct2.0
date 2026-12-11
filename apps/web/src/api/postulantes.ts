import { solicitar } from './cliente.ts';
import { conPagina, type Pagina } from './paginacion.ts';

/**
 * Contratos de /api/convocatorias-docentes y /api/postulaciones-docentes (Incremento 5, MOD-10).
 * Solo Dirección; separado del directorio de docentes activos (MOD-09).
 */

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
  postulaciones: number;
  registradoEn: string;
  registradoPor: Persona;
}

export interface DetalleConvocatoria {
  convocatoria: ResumenConvocatoria;
  criterios: string;
  aviso: string;
}

export interface NuevaPostulacion {
  nombrePostulante: string;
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

export interface DetallePostulacion {
  postulacion: ResumenPostulacion;
  convocatoriaTitulo: string;
  observacion: string | null;
  curriculums: Curriculum[];
  aviso: string;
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
  const cuerpo = new FormData();
  cuerpo.append('datos', new Blob([JSON.stringify(datos)], { type: 'application/json' }));
  cuerpo.append('curriculum', curriculum);
  return solicitar<DetallePostulacion>(
    `/api/convocatorias-docentes/${convocatoriaId}/postulaciones`,
    { metodo: 'POST', cuerpo },
  );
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
