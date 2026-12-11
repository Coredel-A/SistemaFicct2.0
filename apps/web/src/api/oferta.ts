import { solicitar } from './cliente.ts';
import { conPagina, type Pagina } from './paginacion.ts';
import {
  multipart,
  type CambioEstadoPlan,
  type DocumentoPdf,
  type EstadoPlan,
  type NuevoEstadoPlan,
} from './planificacion.ts';

/** Contratos de /api/ofertas (Incremento 4, MOD-06: oferta académica por periodo). */

export interface Persona {
  id: number;
  nombreCompleto: string;
}

export interface Modalidad {
  codigo: string;
  nombre: string;
  habilitada: boolean;
}

export interface ResumenOferta {
  id: number;
  carreraCodigo: string;
  carreraNombre: string;
  periodo: string;
  numero: number;
  mallaVersionId: number;
  mallaNumero: number;
  basadaEnId: number | null;
  basadaEnNumero: number | null;
  basadaEnPeriodo: string | null;
  fuente: string;
  grupos: number;
  sesiones: number;
  estado: EstadoPlan;
  /** Oficio al CPD que autorizó esta corrección de una oferta en curso. */
  oficioCorreccion: string | null;
  registradoEn: string;
  registradoPor: Persona;
}

/** Día ISO: 1 = lunes … 7 = domingo. Las horas llegan como "HH:mm" o "HH:mm:ss". */
export interface SesionOferta {
  id: number;
  dia: number;
  horaInicio: string;
  horaFin: string;
}

/** Grupo compartido con otra carrera o facultad, y quién lo dicta. */
export type QuienDicta = 'ESTA_CARRERA' | 'OTRA_UNIDAD';

export interface Compartido {
  unidad: string;
  dicta: QuienDicta;
}

export const ETIQUETA_DICTA: Record<QuienDicta, string> = {
  ESTA_CARRERA: 'lo dicta esta carrera',
  OTRA_UNIDAD: 'lo dicta la otra unidad',
};

export type TipoDocumentoOferta = 'CRONOGRAMA' | 'AUTORIZACION' | 'APROBACION_VICEDECANO';

export const ETIQUETA_DOCUMENTO_OFERTA: Record<TipoDocumentoOferta, string> = {
  CRONOGRAMA: 'Cronograma',
  AUTORIZACION: 'Autorización',
  APROBACION_VICEDECANO: 'Aprobación del Vicedecano',
};

export interface DocumentoOferta {
  tipo: TipoDocumentoOferta;
  documento: DocumentoPdf;
  registradoEn: string;
  registradoPor: Persona;
}

export interface GrupoOferta {
  id: number;
  materiaSigla: string;
  materiaNombre: string;
  semestre: number | null;
  electiva: boolean;
  codigo: string;
  modalidad: string;
  capacidad: number | null;
  capacidadOrigen: string | null;
  docente: Persona | null;
  compartido: Compartido | null;
  sesiones: SesionOferta[];
}

export type TipoAdvertencia =
  | 'DOCENTE_SOLAPADO'
  | 'SESIONES_SOLAPADAS'
  | 'GRUPO_SIN_DOCENTE'
  | 'GRUPO_SIN_HORARIO'
  | 'CAPACIDAD_SOBRE_FRENO';

export interface Advertencia {
  tipo: TipoAdvertencia;
  mensaje: string;
  grupos: number[];
}

export interface DetalleOferta {
  oferta: ResumenOferta;
  grupos: GrupoOferta[];
  advertencias: Advertencia[];
  cambios: CambioEstadoPlan[];
  documentos: DocumentoOferta[];
  aviso: string;
}

export interface NuevaSesion {
  dia: number;
  horaInicio: string;
  horaFin: string;
}

export interface NuevoGrupo {
  materiaSigla: string;
  codigo: string;
  modalidad: string;
  capacidad: number | null;
  capacidadOrigen: string | null;
  docenteId: number | null;
  compartido: Compartido | null;
  sesiones: NuevaSesion[];
}

export interface NuevaOferta {
  periodo: string;
  mallaVersionId: number;
  basadaEnId: number | null;
  fuente: string;
  grupos: NuevoGrupo[];
  /** Solo al corregir una oferta cuyo periodo está en curso (Director). */
  oficioCorreccion: string | null;
}

export function listarOfertas(filtro: {
  periodo?: string;
  pagina?: number;
}): Promise<Pagina<ResumenOferta>> {
  const p = conPagina(new URLSearchParams(), filtro.pagina);
  if (filtro.periodo) p.set('periodo', filtro.periodo);
  return solicitar<Pagina<ResumenOferta>>(`/api/ofertas?${p.toString()}`);
}

export function obtenerOferta(id: number): Promise<DetalleOferta> {
  return solicitar<DetalleOferta>(`/api/ofertas/${id}`);
}

export function listarModalidades(): Promise<Modalidad[]> {
  return solicitar<Modalidad[]>('/api/ofertas/modalidades');
}

export function cambiarEstadoOferta(
  id: number,
  datos: NuevoEstadoPlan,
  documento?: File,
): Promise<DetalleOferta> {
  return solicitar<DetalleOferta>(`/api/ofertas/${id}/estado`, {
    metodo: 'POST',
    cuerpo: multipart(datos, documento),
  });
}

export function agregarDocumentoOferta(
  id: number,
  tipo: TipoDocumentoOferta,
  documento: File,
): Promise<DetalleOferta> {
  return solicitar<DetalleOferta>(`/api/ofertas/${id}/documentos`, {
    metodo: 'POST',
    cuerpo: multipart({ tipo }, documento),
  });
}

export function rutaDocumentoOferta(id: number, documentoId: number): string {
  return `/api/ofertas/${id}/documentos/${documentoId}`;
}

export function registrarOferta(datos: NuevaOferta): Promise<DetalleOferta> {
  return solicitar<DetalleOferta>('/api/ofertas', { metodo: 'POST', cuerpo: datos });
}
