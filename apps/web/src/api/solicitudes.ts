import { solicitar } from './cliente.ts';
import { sinVacios } from './correspondencia.ts';

/** Contratos de /api/solicitudes, /api/tramites y /api/casos-especiales (Incremento 3). */

export interface Persona {
  id: number;
  nombreCompleto: string;
}

export interface TipoTramite {
  codigo: string;
  nombre: string;
  casoEspecial: boolean;
  habilitado: boolean;
  nota: string | null;
}

export type OrigenRequisito = 'BASE' | 'LOCAL';

export interface VersionRequisitos {
  id: number;
  tipoTramite: string;
  numero: number;
  fuente: string;
  vigenteDesde: string;
  observacion: string | null;
  registradoEn: string;
  registradoPor: Persona;
  requisitos: { orden: number; descripcion: string; origen: OrigenRequisito }[];
}

export interface MateriaSolicitada {
  materia: string;
  grupo: string | null;
}

export interface LimiteAplicado {
  parametroId: number;
  valor: number;
  vigenteDesde: string;
  materiasSolicitadas: number;
  supera: boolean;
}

/** Hechos derivados del historial: no son estados ni decisiones. */
export interface Indicadores {
  derivaciones: number;
  derivacionesSinRespuesta: number;
  respuestasExternas: number;
}

export interface AdjuntoSolicitud {
  id: number;
  nombreOriginal: string;
  formato: string;
  tamanoBytes: number;
  cargadoEn: string;
  cargadoPor: Persona;
}

export interface ActuacionSolicitud {
  id: number;
  tipo:
    | 'REGISTRO'
    | 'OBSERVACION'
    | 'ACTUACION'
    | 'DOCUMENTO_AGREGADO'
    | 'DERIVACION_EXTERNA'
    | 'RESPUESTA_EXTERNA';
  tipoEtiqueta: string;
  ambito: 'INTERNO' | 'EXTERNO';
  fechaEvento: string | null;
  descripcion: string | null;
  unidadExterna: string | null;
  resultadoComunicado: string | null;
  derivacionId: number | null;
  adjuntoId: number | null;
  correspondenciaId: number | null;
  registradoEn: string;
  registradoPor: Persona;
}

export interface DetalleSolicitud {
  id: number;
  tipoTramite: TipoTramite;
  estudianteNombre: string;
  estudianteRegistro: string | null;
  periodo: string;
  fechaRecepcion: string;
  descripcion: string | null;
  ppa: number | null;
  materias: MateriaSolicitada[];
  limiteMaterias: LimiteAplicado | null;
  requisitos: VersionRequisitos | null;
  creadoEn: string;
  creadoPor: Persona;
  indicadores: Indicadores;
  adjuntos: AdjuntoSolicitud[];
  historial: ActuacionSolicitud[];
}

export interface ResumenSolicitud {
  id: number;
  tipoTramite: string;
  tipoTramiteNombre: string;
  estudianteNombre: string;
  estudianteRegistro: string | null;
  periodo: string;
  fechaRecepcion: string;
  creadoEn: string;
  adjuntos: number;
  indicadores: Indicadores;
}

export interface Pagina<T> {
  elementos: T[];
  pagina: number;
  tamano: number;
  total: number;
}

export interface NuevaSolicitud {
  tipoTramite: string;
  estudianteNombre: string;
  estudianteRegistro: string;
  periodo: string;
  fechaRecepcion: string;
  descripcion: string;
  ppa?: number;
  materias?: { materia: string; grupo?: string }[];
}

export interface ValorLimite {
  id: number;
  valor: number;
  vigenteDesde: string;
  motivo: string;
  fuente: string | null;
  registradoEn: string;
  registradoPor: Persona | null;
}

export interface LimiteMaterias {
  vigente: ValorLimite | null;
  historial: ValorLimite[];
}

export interface CupoReferencia {
  id: number;
  periodo: string;
  materia: string;
  grupo: string | null;
  cuposDisponibles: number;
  origen: string;
  observacion: string | null;
  registradoEn: string;
  registradoPor: Persona;
}

export interface CuposPeriodo {
  periodo: string;
  vigentes: CupoReferencia[];
  historial: CupoReferencia[];
}

export type OrdenComparacion = 'PPA_DESCENDENTE' | 'PPA_ASCENDENTE' | 'FECHA_RECEPCION';

export interface FilaComparacion {
  posicion: number;
  solicitudId: number;
  estudianteNombre: string;
  estudianteRegistro: string | null;
  ppa: number | null;
  empatePpa: boolean;
  fechaRecepcion: string;
  materias: MateriaSolicitada[];
  limiteMaterias: LimiteAplicado | null;
  indicadores: Indicadores;
}

export interface MateriaComparacion {
  materia: string;
  grupo: string | null;
  solicitudes: number;
  cuposDisponibles: number | null;
  origenCupos: string | null;
  cuposRegistradosEn: string | null;
}

export interface Comparacion {
  periodo: string;
  orden: OrdenComparacion;
  aviso: string;
  limiteVigente: ValorLimite | null;
  totalSolicitudes: number;
  solicitudesSinPpa: number;
  solicitudes: FilaComparacion[];
  materias: MateriaComparacion[];
}

function consulta(parametros: Record<string, string | number | undefined>): string {
  const p = new URLSearchParams();
  Object.entries(parametros).forEach(([k, v]) => {
    if (v !== undefined && v !== '') p.set(k, String(v));
  });
  const texto = p.toString();
  return texto ? `?${texto}` : '';
}

export function tiposTramite(): Promise<TipoTramite[]> {
  return solicitar<TipoTramite[]>('/api/tramites');
}

export function versionesRequisitos(tipo: string): Promise<VersionRequisitos[]> {
  return solicitar<VersionRequisitos[]>(`/api/tramites/${encodeURIComponent(tipo)}/requisitos`);
}

export function buscarSolicitudes(filtro: {
  tipoTramite?: string;
  periodo?: string;
  texto?: string;
  pagina?: number;
}): Promise<Pagina<ResumenSolicitud>> {
  return solicitar<Pagina<ResumenSolicitud>>(`/api/solicitudes${consulta(filtro)}`);
}

export function detalleSolicitud(id: number): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}`);
}

export function registrarSolicitud(datos: NuevaSolicitud): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>('/api/solicitudes', {
    metodo: 'POST',
    cuerpo: sinVacios(datos),
  });
}

export function registrarNota(
  id: number,
  tipo: 'OBSERVACION' | 'ACTUACION',
  descripcion: string,
  fechaEvento: string,
): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/actuaciones`, {
    metodo: 'POST',
    cuerpo: sinVacios({ tipo, descripcion, fechaEvento }),
  });
}

export function registrarDerivacion(
  id: number,
  datos: { unidadDestino: string; fechaDerivacion: string; descripcion: string },
): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/derivaciones`, {
    metodo: 'POST',
    cuerpo: sinVacios(datos),
  });
}

export function registrarRespuestaExterna(
  id: number,
  datos: {
    unidadOrigen: string;
    fechaRespuesta: string;
    resultadoComunicado: string;
    descripcion: string;
    derivacionId?: number;
  },
): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/respuestas-externas`, {
    metodo: 'POST',
    cuerpo: sinVacios(datos),
  });
}

export function cargarAdjuntoSolicitud(id: number, archivo: File): Promise<AdjuntoSolicitud> {
  const formulario = new FormData();
  formulario.append('archivo', archivo);
  return solicitar<AdjuntoSolicitud>(`/api/solicitudes/${id}/adjuntos`, {
    metodo: 'POST',
    cuerpo: formulario,
  });
}

export function urlAdjuntoSolicitud(id: number, adjuntoId: number): string {
  return `/api/solicitudes/${id}/adjuntos/${adjuntoId}/contenido`;
}

export function limiteMaterias(): Promise<LimiteMaterias> {
  return solicitar<LimiteMaterias>('/api/casos-especiales/limite-materias');
}

export function cambiarLimiteMaterias(datos: {
  valor: number;
  vigenteDesde: string;
  motivo: string;
  fuente: string;
}): Promise<LimiteMaterias> {
  return solicitar<LimiteMaterias>('/api/casos-especiales/limite-materias', {
    metodo: 'POST',
    cuerpo: sinVacios(datos),
  });
}

export function cuposPeriodo(periodo: string): Promise<CuposPeriodo> {
  return solicitar<CuposPeriodo>(`/api/casos-especiales/cupos${consulta({ periodo })}`);
}

export function registrarCupo(datos: {
  periodo: string;
  materia: string;
  grupo: string;
  cuposDisponibles: number;
  origen: string;
  observacion: string;
}): Promise<CuposPeriodo> {
  return solicitar<CuposPeriodo>('/api/casos-especiales/cupos', {
    metodo: 'POST',
    cuerpo: sinVacios(datos),
  });
}

export function compararCasos(periodo: string, orden: OrdenComparacion): Promise<Comparacion> {
  return solicitar<Comparacion>(`/api/casos-especiales/comparacion${consulta({ periodo, orden })}`);
}
