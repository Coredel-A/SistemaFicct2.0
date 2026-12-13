import { solicitar } from './cliente.ts';
import { conPagina, TAMANO_PAGINA, todasLasPaginas, type Pagina } from './paginacion.ts';

/** Contratos de /api/mallas (Incremento 4, MOD-08: malla curricular versionada). */

export interface Persona {
  id: number;
  nombreCompleto: string;
}

export interface ResumenMalla {
  id: number;
  carreraCodigo: string;
  carreraNombre: string;
  planCodigo: string | null;
  numero: number;
  fuente: string;
  /** Vigencia declarada por la fuente, si se conoce. No indica que la versión esté vigente. */
  vigenteDesde: string | null;
  observacion: string | null;
  basadaEnId: number | null;
  basadaEnNumero: number | null;
  /** Declarados al registrar la versión; nulos en versiones registradas antes de existir. */
  duracionAnios: number | null;
  cantidadSemestres: number | null;
  /** Documento fuente cargado; nulo en versiones que solo tienen la fuente como texto. */
  documento: DocumentoMalla | null;
  materias: number;
  electivas: number;
  relaciones: number;
  registradoEn: string;
  registradoPor: Persona;
  /** Versión vigente de su plan, marcada por el Director. Distinto de `vigenteDesde`. */
  vigente: boolean;
}

/** Cambio del historial de vigencia de un plan; sin versión, el plan quedó sin versión vigente. */
export interface CambioVigencia {
  id: number;
  versionId: number | null;
  versionNumero: number | null;
  motivo: string;
  registradoEn: string;
  registradoPor: Persona;
}

export interface MateriaDePlan {
  id: number;
  versionId: number;
  planCodigo: string;
  versionNumero: number;
  sigla: string;
  nombre: string;
  semestre: number | null;
}

/** Equivalencia directa entre materias de dos planes, con su resolución (RF-20, CU-20). */
export interface Equivalencia {
  id: number;
  origen: MateriaDePlan;
  destino: MateriaDePlan;
  resolucion: string;
  observacion: string | null;
  registradoEn: string;
  registradoPor: Persona;
  anulacion: { motivo: string; registradoEn: string; registradoPor: Persona } | null;
}

export interface NuevaEquivalencia {
  materiaOrigenId: number;
  materiaDestinoId: number;
  resolucion: string;
  observacion: string | null;
}

export interface DocumentoMalla {
  nombre: string;
  formato: string;
  tamanoBytes: number;
  sha256: string;
}

/**
 * Carrera y planes admitidos al registrar una versión (definición del 2026-12-11: Ingeniería en
 * Sistemas, planes 187-3 y 187-4; configurable). Sin restricción, cualquier carrera y plan.
 */
export interface AlcanceMalla {
  restringido: boolean;
  carreraCodigo: string | null;
  carreraNombre: string | null;
  planes: string[];
}

/** Condiciones vigentes para cargar el documento fuente (DEC-T-002, valores provisionales). */
export interface ConfiguracionDocumentoMalla {
  cargaHabilitada: boolean;
  extensiones: string[];
  tamanoMaximoBytes: number;
}

export interface MateriaMalla {
  id: number;
  sigla: string;
  nombre: string;
  /** Ubicación en el plan (no el periodo en que se abre). Nulo solo en electivas sin semestre. */
  semestre: number | null;
  electiva: boolean;
  grupoElectivo: string | null;
  /** Área y mención como las nombra la fuente; el sistema no las interpreta. */
  area?: string | null;
  mencion?: string | null;
}

/** Prerrequisito según la fuente: de la materia requerida (origen) a la que la requiere. */
export interface RelacionMalla {
  id: number;
  tipo: 'PRERREQUISITO';
  origen: string;
  destino: string;
  nota: string | null;
}

export interface DetalleMalla {
  version: ResumenMalla;
  materias: MateriaMalla[];
  relaciones: RelacionMalla[];
  /** Historial de vigencia del plan de esta versión, del más reciente al primero. */
  vigencias: CambioVigencia[];
  aviso: string;
}

/** Materia de un borrador: sigla, nombre y semestre pueden faltar mientras se planifica. */
export interface MateriaBorrador {
  /** Identifica a la materia dentro del borrador aunque cambie su sigla. */
  clave: string;
  sigla: string;
  nombre: string;
  semestre: number | null;
  electiva: boolean;
  grupoElectivo: string | null;
  area: string | null;
  mencion: string | null;
  /** La leyó el sistema de un archivo y nadie la confirmó todavía. */
  porComprobar: boolean;
  prerrequisitos: { clave: string; nota: string | null }[];
}

export interface ContenidoBorrador {
  carreraCodigo: string | null;
  carreraNombre: string | null;
  planCodigo: string | null;
  vigenteDesde: string | null;
  duracionAnios: number | null;
  cantidadSemestres: number | null;
  materias: MateriaBorrador[];
}

export interface ResumenBorrador {
  id: number;
  version: number;
  carreraNombre: string | null;
  planCodigo: string | null;
  materias: number;
  basadaEnId: number | null;
  basadaEnNumero: number | null;
  actualizadoEn: string;
  actualizadoPor: Persona;
}

export interface Borrador {
  resumen: ResumenBorrador;
  contenido: ContenidoBorrador;
}

/** Lo reconocido en un archivo; no queda guardado. */
export interface LecturaMalla {
  cantidadSemestres: number | null;
  materias: MateriaBorrador[];
  avisos: string[];
}

export function listarMallas(
  carrera?: string,
  pagina = 0,
  tamano = TAMANO_PAGINA,
): Promise<Pagina<ResumenMalla>> {
  const p = conPagina(new URLSearchParams(), pagina, tamano);
  if (carrera) p.set('carrera', carrera);
  return solicitar<Pagina<ResumenMalla>>(`/api/mallas?${p.toString()}`);
}

/** Todas las versiones de malla, para elegir una en un formulario (no para listados en pantalla). */
export function todasLasMallas(): Promise<ResumenMalla[]> {
  return todasLasPaginas((pagina, tamano) => listarMallas(undefined, pagina, tamano));
}

export function obtenerMalla(id: number): Promise<DetalleMalla> {
  return solicitar<DetalleMalla>(`/api/mallas/${id}`);
}

export function obtenerAlcanceMalla(): Promise<AlcanceMalla> {
  return solicitar<AlcanceMalla>('/api/mallas/alcance');
}

export function obtenerConfiguracionDocumento(): Promise<ConfiguracionDocumentoMalla> {
  return solicitar<ConfiguracionDocumentoMalla>('/api/mallas/configuracion-documento');
}

const BORRADORES = '/api/mallas/borradores';

/** Lee una malla de una hoja de cálculo, un PDF o una imagen. No guarda nada. */
export function leerMalla(archivo: File): Promise<LecturaMalla> {
  const cuerpo = new FormData();
  cuerpo.append('archivo', archivo);
  return solicitar<LecturaMalla>('/api/mallas/lectura', { metodo: 'POST', cuerpo });
}

export function listarBorradores(): Promise<ResumenBorrador[]> {
  return solicitar<ResumenBorrador[]>(BORRADORES);
}

export function crearBorrador(
  contenido: ContenidoBorrador,
  basadaEnId: number | null = null,
): Promise<Borrador> {
  return solicitar<Borrador>(BORRADORES, { metodo: 'POST', cuerpo: { basadaEnId, contenido } });
}

export function obtenerBorrador(id: number): Promise<Borrador> {
  return solicitar<Borrador>(`${BORRADORES}/${id}`);
}

/** `version` es la que se estaba viendo: la API rechaza el cambio si otra ventana guardó antes. */
export function guardarBorrador(
  id: number,
  version: number,
  contenido: ContenidoBorrador,
): Promise<Borrador> {
  return solicitar<Borrador>(`${BORRADORES}/${id}`, {
    metodo: 'PUT',
    cuerpo: { version, contenido },
  });
}

export function descartarBorrador(id: number): Promise<void> {
  return solicitar<void>(`${BORRADORES}/${id}/descarte`, { metodo: 'POST' });
}

/** Registra el borrador como versión, con el documento aprobado. */
export function registrarBorrador(
  id: number,
  version: number,
  documento: File,
): Promise<DetalleMalla> {
  const cuerpo = new FormData();
  cuerpo.append('version', String(version));
  cuerpo.append('documento', documento);
  return solicitar<DetalleMalla>(`${BORRADORES}/${id}/registro`, { metodo: 'POST', cuerpo });
}

/** Ruta de descarga del documento fuente (la API exige sesión y audita la descarga). */
export function rutaDocumentoMalla(id: number): string {
  return `/api/mallas/${id}/documento`;
}

/** Marca la versión como vigente de su plan (solo Director). */
export function marcarVigente(id: number, motivo: string): Promise<DetalleMalla> {
  return solicitar<DetalleMalla>(`/api/mallas/${id}/vigencia`, {
    metodo: 'POST',
    cuerpo: { motivo },
  });
}

/** Deja el plan de la versión sin versión vigente (solo Director). */
export function retirarVigencia(id: number, motivo: string): Promise<DetalleMalla> {
  return solicitar<DetalleMalla>(`/api/mallas/${id}/vigencia/retiro`, {
    metodo: 'POST',
    cuerpo: { motivo },
  });
}

export function listarEquivalencias(versionId: number): Promise<Equivalencia[]> {
  return solicitar<Equivalencia[]>(`/api/mallas/${versionId}/equivalencias`);
}

export function registrarEquivalencia(datos: NuevaEquivalencia): Promise<Equivalencia> {
  return solicitar<Equivalencia>('/api/mallas/equivalencias', { metodo: 'POST', cuerpo: datos });
}

export function anularEquivalencia(id: number, motivo: string): Promise<Equivalencia> {
  return solicitar<Equivalencia>(`/api/mallas/equivalencias/${id}/anulacion`, {
    metodo: 'POST',
    cuerpo: { motivo },
  });
}
