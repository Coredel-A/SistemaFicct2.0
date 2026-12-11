import { solicitar } from './cliente.ts';
import { conPagina, type Pagina } from './paginacion.ts';
import { multipart, type DocumentoPdf, type Persona } from './planificacion.ts';

/**
 * Contratos de la memoria institucional (Incremento 5, MOD-12; validación del 2026-12-11):
 * titulados, trabajos de grado, pasantías y eventos. El estudiante se registra como nombre y
 * registro (sin registro central de estudiantes).
 */

export interface CambioEstado {
  estado: string;
  observacion: string | null;
  documento: DocumentoPdf | null;
  registradoEn: string;
  registradoPor: Persona;
}

function consulta(filtro: Record<string, string | number | undefined>, pagina: number): string {
  const p = new URLSearchParams();
  for (const [clave, valor] of Object.entries(filtro)) {
    if (valor !== undefined && valor !== '') p.set(clave, String(valor));
  }
  return conPagina(p, pagina).toString();
}

// ---------- titulados ----------

export interface NuevoTitulado {
  estudianteNombre: string;
  estudianteRegistro: string;
  modalidad: string;
  fechaDefensa: string;
  notaFinal: number;
  observacion: string | null;
}

export interface Titulado {
  id: number;
  estudianteNombre: string;
  estudianteRegistro: string;
  modalidad: string;
  fechaDefensa: string;
  notaFinal: number;
  numeroTitulo: string | null;
  observacion: string | null;
  acta: DocumentoPdf;
  registradoEn: string;
  registradoPor: Persona;
}

export interface ResumenTitulados {
  desde: number;
  hasta: number;
  filas: { anio: number; modalidad: string; cantidad: number }[];
}

export function listarTitulados(
  filtro: { texto?: string; anio?: number },
  pagina = 0,
): Promise<Pagina<Titulado>> {
  return solicitar<Pagina<Titulado>>(`/api/titulados?${consulta(filtro, pagina)}`);
}

export function resumenTitulados(): Promise<ResumenTitulados> {
  return solicitar<ResumenTitulados>('/api/titulados/resumen');
}

export function listarModalidades(): Promise<string[]> {
  return solicitar<string[]>('/api/titulados/modalidades');
}

export function registrarTitulado(datos: NuevoTitulado, acta: File): Promise<Titulado> {
  return solicitar<Titulado>('/api/titulados', { metodo: 'POST', cuerpo: multipart(datos, acta) });
}

export function registrarNumeroTitulo(id: number, numero: string): Promise<Titulado> {
  return solicitar<Titulado>(`/api/titulados/${id}/titulo`, {
    metodo: 'POST',
    cuerpo: { numero },
  });
}

export function rutaActa(id: number): string {
  return `/api/titulados/${id}/acta`;
}

// ---------- trabajos de grado e investigaciones ----------

export type TipoTrabajo = 'TESIS' | 'PROYECTO_GRADO' | 'INVESTIGACION_DOCENTE';
export type EstadoTrabajo = 'EN_CURSO' | 'CONCLUIDO' | 'CANCELADO';

export const ETIQUETA_TIPO_TRABAJO: Record<TipoTrabajo, string> = {
  TESIS: 'Tesis',
  PROYECTO_GRADO: 'Proyecto de grado',
  INVESTIGACION_DOCENTE: 'Investigación docente',
};

export const ETIQUETA_ESTADO_TRABAJO: Record<EstadoTrabajo, string> = {
  EN_CURSO: 'En curso',
  CONCLUIDO: 'Concluido',
  CANCELADO: 'Cancelado',
};

export interface NuevoTrabajo {
  titulo: string;
  tipo: TipoTrabajo;
  estudianteNombre: string | null;
  estudianteRegistro: string | null;
  docenteTutorId: number;
  lineaInvestigacion: string;
  fechaRegistro: string;
}

export interface Trabajo {
  id: number;
  titulo: string;
  tipo: TipoTrabajo;
  estudianteNombre: string | null;
  estudianteRegistro: string | null;
  tutor: Persona;
  lineaInvestigacion: string;
  fechaRegistro: string;
  estado: EstadoTrabajo;
  registradoEn: string;
  registradoPor: Persona;
}

export interface DetalleTrabajo {
  trabajo: Trabajo;
  historial: CambioEstado[];
}

export function listarTrabajos(
  filtro: { texto?: string; tipo?: TipoTrabajo },
  pagina = 0,
): Promise<Pagina<Trabajo>> {
  return solicitar<Pagina<Trabajo>>(`/api/trabajos-grado?${consulta(filtro, pagina)}`);
}

export function obtenerTrabajo(id: number): Promise<DetalleTrabajo> {
  return solicitar<DetalleTrabajo>(`/api/trabajos-grado/${id}`);
}

export function registrarTrabajo(datos: NuevoTrabajo): Promise<DetalleTrabajo> {
  return solicitar<DetalleTrabajo>('/api/trabajos-grado', { metodo: 'POST', cuerpo: datos });
}

export function cambiarEstadoTrabajo(
  id: number,
  estado: EstadoTrabajo,
  observacion: string | null,
): Promise<DetalleTrabajo> {
  return solicitar<DetalleTrabajo>(`/api/trabajos-grado/${id}/estado`, {
    metodo: 'POST',
    cuerpo: { estado, observacion },
  });
}

// ---------- pasantías y trabajo dirigido ----------

export type TipoPasantia = 'PASANTIA' | 'TRABAJO_DIRIGIDO';
export type EstadoPasantia =
  | 'SOLICITADA'
  | 'CARTA_ENVIADA'
  | 'ACEPTADA_POR_EMPRESA'
  | 'RECHAZADA_POR_EMPRESA'
  | 'CON_VISTO_BUENO';

export const ETIQUETA_TIPO_PASANTIA: Record<TipoPasantia, string> = {
  PASANTIA: 'Pasantía',
  TRABAJO_DIRIGIDO: 'Trabajo dirigido',
};

export const ETIQUETA_ESTADO_PASANTIA: Record<EstadoPasantia, string> = {
  SOLICITADA: 'Solicitada',
  CARTA_ENVIADA: 'Carta enviada',
  ACEPTADA_POR_EMPRESA: 'Aceptada por la empresa',
  RECHAZADA_POR_EMPRESA: 'Rechazada por la empresa',
  CON_VISTO_BUENO: 'Con visto bueno',
};

/** Pasos siguientes; CON_VISTO_BUENO solo lo registra el Director. */
export const SIGUIENTES_PASANTIA: Record<EstadoPasantia, EstadoPasantia[]> = {
  SOLICITADA: ['CARTA_ENVIADA'],
  CARTA_ENVIADA: ['ACEPTADA_POR_EMPRESA', 'RECHAZADA_POR_EMPRESA'],
  ACEPTADA_POR_EMPRESA: ['CON_VISTO_BUENO'],
  RECHAZADA_POR_EMPRESA: [],
  CON_VISTO_BUENO: [],
};

export interface NuevaPasantia {
  tipo: TipoPasantia;
  estudianteNombre: string;
  estudianteRegistro: string;
  empresaDestino: string;
  fechaSolicitud: string;
}

export interface Pasantia {
  id: number;
  tipo: TipoPasantia;
  estudianteNombre: string;
  estudianteRegistro: string;
  empresaDestino: string;
  fechaSolicitud: string;
  estado: EstadoPasantia;
  registradoEn: string;
  registradoPor: Persona;
}

export interface DetallePasantia {
  pasantia: Pasantia;
  /** Carta de solicitud del estudiante. */
  carta: DocumentoPdf;
  historial: CambioEstado[];
}

export function listarPasantias(filtro: { texto?: string }, pagina = 0): Promise<Pagina<Pasantia>> {
  return solicitar<Pagina<Pasantia>>(`/api/pasantias?${consulta(filtro, pagina)}`);
}

export function obtenerPasantia(id: number): Promise<DetallePasantia> {
  return solicitar<DetallePasantia>(`/api/pasantias/${id}`);
}

export function registrarPasantia(datos: NuevaPasantia, carta: File): Promise<DetallePasantia> {
  return solicitar<DetallePasantia>('/api/pasantias', {
    metodo: 'POST',
    cuerpo: multipart(datos, carta),
  });
}

export function cambiarEstadoPasantia(
  id: number,
  estado: EstadoPasantia,
  observacion: string | null,
  documento?: File,
): Promise<DetallePasantia> {
  return solicitar<DetallePasantia>(`/api/pasantias/${id}/estado`, {
    metodo: 'POST',
    cuerpo: multipart({ estado, observacion }, documento),
  });
}

export function rutaDocumentoPasantia(id: number, documentoId: number): string {
  return `/api/pasantias/${id}/documentos/${documentoId}`;
}

// ---------- eventos ----------

export type TipoDocumentoEvento = 'LISTA_ASISTENCIA' | 'CERTIFICADO';

export const ETIQUETA_DOCUMENTO_EVENTO: Record<TipoDocumentoEvento, string> = {
  LISTA_ASISTENCIA: 'Lista de asistencia',
  CERTIFICADO: 'Certificado',
};

export interface NuevoEvento {
  nombre: string;
  tipo: string;
  fechaInicio: string;
  fechaFin: string;
  lugarOEnlace: string;
  expositor: string;
  participantesEstimados: number | null;
}

export interface Evento {
  id: number;
  nombre: string;
  tipo: string;
  fechaInicio: string;
  fechaFin: string;
  lugarOEnlace: string;
  expositor: string;
  participantesEstimados: number | null;
  asistentes: number;
  registradoEn: string;
  registradoPor: Persona;
}

export interface NuevoParticipante {
  nombreCompleto: string;
  registroUniversitario: string | null;
  correo: string;
  celular: string | null;
}

export interface Participante {
  id: number;
  nombreCompleto: string;
  registroUniversitario: string | null;
  correo: string;
  celular: string | null;
  certificados: number;
  registradoEn: string;
}

export interface DocumentoEvento {
  id: number;
  tipo: TipoDocumentoEvento;
  participanteId: number | null;
  participanteNombre: string | null;
  documento: DocumentoPdf;
  registradoEn: string;
  registradoPor: Persona;
}

export interface DetalleEvento {
  evento: Evento;
  documentos: DocumentoEvento[];
  aviso: string;
}

export interface MetaEventos {
  anio: number;
  meta: number;
  meses: { mes: number; eventos: number }[];
}

export function listarEventos(
  filtro: { texto?: string; anio?: number },
  pagina = 0,
): Promise<Pagina<Evento>> {
  return solicitar<Pagina<Evento>>(`/api/eventos?${consulta(filtro, pagina)}`);
}

export function metaEventos(anio: number): Promise<MetaEventos> {
  return solicitar<MetaEventos>(`/api/eventos/meta?anio=${anio}`);
}

export function listarTiposEvento(): Promise<string[]> {
  return solicitar<string[]>('/api/eventos/tipos');
}

export function obtenerEvento(id: number): Promise<DetalleEvento> {
  return solicitar<DetalleEvento>(`/api/eventos/${id}`);
}

export function registrarEvento(datos: NuevoEvento): Promise<DetalleEvento> {
  return solicitar<DetalleEvento>('/api/eventos', { metodo: 'POST', cuerpo: datos });
}

export function listarParticipantes(
  eventoId: number,
  filtro: { texto?: string },
  pagina = 0,
): Promise<Pagina<Participante>> {
  return solicitar<Pagina<Participante>>(
    `/api/eventos/${eventoId}/participantes?${consulta(filtro, pagina)}`,
  );
}

export function registrarParticipante(
  eventoId: number,
  datos: NuevoParticipante,
): Promise<Participante> {
  return solicitar<Participante>(`/api/eventos/${eventoId}/participantes`, {
    metodo: 'POST',
    cuerpo: datos,
  });
}

export function agregarDocumentoEvento(
  eventoId: number,
  tipo: TipoDocumentoEvento,
  participanteId: number | null,
  documento: File,
): Promise<DetalleEvento> {
  return solicitar<DetalleEvento>(`/api/eventos/${eventoId}/documentos`, {
    metodo: 'POST',
    cuerpo: multipart({ tipo, participanteId }, documento),
  });
}

export function rutaDocumentoEvento(eventoId: number, documentoId: number): string {
  return `/api/eventos/${eventoId}/documentos/${documentoId}`;
}
