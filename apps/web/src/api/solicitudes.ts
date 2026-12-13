import { solicitar } from './cliente.ts';
import { sinVacios } from './correspondencia.ts';
import type { Pagina } from './paginacion.ts';
import { multipart, type DocumentoPdf } from './planificacion.ts';

/** Contratos de /api/temporadas, /api/solicitudes y /api/tramites (Incremento 3). */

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
  /** Se registra el lugar de procedencia. */
  pideProcedencia: boolean;
  /** Unidad a la que suele derivarse. */
  unidadSugerida: string | null;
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
  /** Nulo en las listas iniciales. */
  registradoPor: Persona | null;
  requisitos: Requisito[];
}

export interface Requisito {
  id: number;
  orden: number;
  descripcion: string;
  origen: OrigenRequisito;
}

export type SituacionRequisito = 'CUMPLE' | 'FALTA' | 'NO_APLICA';

export interface VerificacionRequisito {
  requisitoId: number;
  situacion: SituacionRequisito;
}

/** Se deduce del último hecho registrado; no se edita. */
export type SituacionSolicitud =
  'RECIBIDA' | 'EN_REVISION' | 'OBSERVADA' | 'APROBADA' | 'RECHAZADA' | 'FINALIZADA' | 'ANULADA';

export type ResultadoDeterminacion = 'APROBADA' | 'RECHAZADA' | 'OBSERVADA';
export type Autoridad = 'DIRECTOR' | 'DECANO' | 'VICEDECANO';

export interface Determinacion {
  id: number;
  /** Entrada del historial que la registró. */
  actuacionId: number;
  resultado: ResultadoDeterminacion;
  fecha: string;
  autoridades: Autoridad[];
  motivo: string | null;
  registradoEn: string;
  registradoPor: Persona;
}

export interface RecepcionAplicable {
  desde: string;
  hasta: string;
  fueraDeFecha: boolean;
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
    | 'RESPUESTA_EXTERNA'
    | 'REQUISITOS_REVISADOS'
    | 'EN_REVISION'
    | 'DETERMINACION'
    | 'FINALIZACION'
    | 'CORRECCION'
    | 'ANULACION';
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
  cambios: { etiqueta: string; valorAnterior: string | null; valorNuevo: string | null }[];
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
  procedencia: string | null;
  materias: MateriaSolicitada[];
  limiteMaterias: LimiteAplicado | null;
  requisitos: VersionRequisitos | null;
  verificaciones: VerificacionRequisito[];
  creadoEn: string;
  creadoPor: Persona;
  version: number;
  situacion: SituacionSolicitud;
  /** De la más reciente a la más antigua; vale la primera. */
  determinaciones: Determinacion[];
  recepcion: RecepcionAplicable | null;
  /** Temporada en que se recibió; nulo en registros anteriores a las temporadas. */
  temporadaId: number | null;
  anulacion: { anuladaEn: string; anuladaPor: Persona; motivo: string } | null;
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
  situacion: SituacionSolicitud;
  requisitosFaltantes: number;
  indicadores: Indicadores;
}

export interface NuevaSolicitud {
  tipoTramite: string;
  estudianteNombre: string;
  estudianteRegistro: string;
  periodo: string;
  fechaRecepcion: string;
  descripcion: string;
  ppa?: number;
  procedencia?: string;
  materias?: { materia: string; grupo?: string }[];
}

export type CorreccionSolicitud = Omit<NuevaSolicitud, 'tipoTramite'> & {
  version: number;
  motivo: string;
};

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

export type EstadoTemporada = 'ABIERTA' | 'PROXIMA' | 'CERRADA';
export type ClaseFechas = 'APERTURA' | 'AMPLIACION' | 'CORRECCION';

/** Periodo en que se reciben los documentos de un trámite. */
export interface Temporada {
  id: number;
  tipoTramite: TipoTramite;
  periodo: string;
  /** Se deduce de las fechas vigentes y del día de hoy. */
  estado: EstadoTemporada;
  desde: string;
  hasta: string;
  /** Sin contar las anuladas. */
  solicitudes: {
    total: number;
    recibidas: number;
    enRevision: number;
    observadas: number;
    aprobadas: number;
    rechazadas: number;
    finalizadas: number;
  };
}

export interface FechasTemporada {
  id: number;
  clase: ClaseFechas;
  desde: string;
  hasta: string;
  /** Documento que autoriza las fechas, si se adjuntó. */
  archivo: DocumentoPdf | null;
  /** Los tres siguientes solo figuran en registros anteriores: ya no se piden. */
  documento: string | null;
  autoridad: string | null;
  observacion: string | null;
  registradoEn: string;
  registradoPor: Persona;
}

export interface DetalleTemporada {
  temporada: Temporada;
  /** De la más reciente a la más antigua; vale la primera. */
  fechas: FechasTemporada[];
}

export interface FilaTemporada {
  solicitudId: number;
  estudianteNombre: string;
  estudianteRegistro: string | null;
  ppa: number | null;
  fechaRecepcion: string;
  materias: MateriaSolicitada[];
  /** Pide más materias que el límite provisional; solo es un aviso. */
  superaLimite: boolean;
  documentos: number;
  requisitosFaltantes: number;
  requisitosSinVerificar: number;
  situacion: SituacionSolicitud;
}

export type DocumentoReconocido = 'CARTA' | 'BOLETA' | 'MALLA' | 'HISTORICO' | 'CARNET' | 'OTRO';

/** Lo que el OCR pudo leer: sugerencias para el formulario, sin guardar nada. */
export interface LecturaDocumento {
  documento: DocumentoReconocido;
  estudianteNombre: string | null;
  estudianteRegistro: string | null;
  ppa: number | null;
  descripcion: string | null;
  materias: MateriaSolicitada[];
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
  situacion?: string;
  pagina?: number;
}): Promise<Pagina<ResumenSolicitud>> {
  return solicitar<Pagina<ResumenSolicitud>>(`/api/solicitudes${consulta(filtro)}`);
}

/** Periodos ya usados en el módulo, del más reciente al más antiguo. */
export function periodosUsados(): Promise<string[]> {
  return solicitar<string[]>('/api/solicitudes/periodos');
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
  datos: {
    unidadDestino: string;
    fechaDerivacion: string;
    descripcion: string;
    adjuntoEvidenciaId?: number;
  },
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
    adjuntoEvidenciaId?: number;
  },
): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/respuestas-externas`, {
    metodo: 'POST',
    cuerpo: sinVacios(datos),
  });
}

export function verificarRequisitos(
  id: number,
  requisitos: VerificacionRequisito[],
  observacion: string,
): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/requisitos`, {
    metodo: 'POST',
    cuerpo: sinVacios({ requisitos, observacion }),
  });
}

export function registrarDeterminacion(
  id: number,
  datos: {
    resultado: ResultadoDeterminacion;
    fecha: string;
    autoridades: Autoridad[];
    motivo: string;
    adjuntoEvidenciaId?: number;
  },
): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/determinaciones`, {
    metodo: 'POST',
    cuerpo: sinVacios(datos),
  });
}

export function corregirSolicitud(
  id: number,
  datos: CorreccionSolicitud,
): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/correcciones`, {
    metodo: 'POST',
    cuerpo: sinVacios(datos),
  });
}

export function anularSolicitud(
  id: number,
  version: number,
  motivo: string,
): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/anulacion`, {
    metodo: 'POST',
    cuerpo: { version, motivo },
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

export function registrarVersionRequisitos(
  tipo: string,
  datos: {
    fuente: string;
    vigenteDesde: string;
    observacion: string;
    requisitos: { descripcion: string; origen: OrigenRequisito }[];
  },
): Promise<VersionRequisitos> {
  return solicitar<VersionRequisitos>(`/api/tramites/${encodeURIComponent(tipo)}/requisitos`, {
    metodo: 'POST',
    cuerpo: sinVacios(datos),
  });
}

export function listarTemporadas(filtro: {
  tipoTramite?: string;
  estado?: string;
  pagina?: number;
}): Promise<Pagina<Temporada>> {
  return solicitar<Pagina<Temporada>>(`/api/temporadas${consulta(filtro)}`);
}

export function detalleTemporada(id: number): Promise<DetalleTemporada> {
  return solicitar<DetalleTemporada>(`/api/temporadas/${id}`);
}

export interface DatosTemporada {
  tipoTramite: string;
  periodo: string;
  desde: string;
  hasta: string;
}

/** `documento`: PDF que autoriza las fechas, opcional. */
export function crearTemporada(datos: DatosTemporada, documento?: File): Promise<DetalleTemporada> {
  return solicitar<DetalleTemporada>('/api/temporadas', {
    metodo: 'POST',
    cuerpo: multipart(sinVacios(datos), documento),
  });
}

export interface DatosFechas {
  clase: ClaseFechas;
  desde: string;
  hasta: string;
}

/** Ruta de descarga del documento que autoriza unas fechas (la API audita la descarga). */
export const rutaDocumentoTemporada = (temporadaId: number, documentoId: number) =>
  `/api/temporadas/${temporadaId}/documentos/${documentoId}`;

export function cambiarFechas(
  id: number,
  datos: DatosFechas,
  documento?: File,
): Promise<DetalleTemporada> {
  return solicitar<DetalleTemporada>(`/api/temporadas/${id}/fechas`, {
    metodo: 'POST',
    cuerpo: multipart(sinVacios(datos), documento),
  });
}

export function solicitudesDeTemporada(
  id: number,
  filtro: {
    texto?: string;
    situacion?: string;
    requisitos?: string;
    orden?: string;
    pagina?: number;
  },
): Promise<Pagina<FilaTemporada>> {
  return solicitar<Pagina<FilaTemporada>>(`/api/temporadas/${id}/solicitudes${consulta(filtro)}`);
}

/** Pasa a revisión todas las solicitudes recibidas de la temporada. */
export function revisarTemporada(id: number): Promise<DetalleTemporada> {
  return solicitar<DetalleTemporada>(`/api/temporadas/${id}/revision`, {
    metodo: 'POST',
    cuerpo: {},
  });
}

export function iniciarRevision(id: number): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/revision`, {
    metodo: 'POST',
    cuerpo: {},
  });
}

export function finalizarSolicitud(id: number, descripcion: string): Promise<DetalleSolicitud> {
  return solicitar<DetalleSolicitud>(`/api/solicitudes/${id}/finalizacion`, {
    metodo: 'POST',
    cuerpo: sinVacios({ descripcion }),
  });
}

/** Lee un documento todavía no guardado. */
export function leerDocumento(archivo: File): Promise<LecturaDocumento> {
  const formulario = new FormData();
  formulario.append('archivo', archivo);
  return solicitar<LecturaDocumento>('/api/solicitudes/lectura', {
    metodo: 'POST',
    cuerpo: formulario,
  });
}
