import { solicitar } from './cliente.ts';
import { conPagina, type Pagina } from './paginacion.ts';
import {
  multipart,
  type CambioEstadoPlan,
  type EstadoPlan,
  type NuevoEstadoPlan,
} from './planificacion.ts';

/**
 * Contratos de /api/mesas-cursos (Incremento 4, MOD-07): mesa examinadora, mesa extraordinaria y
 * curso de verano como flujos distintos con el mismo formato de sesiones. La mesa extraordinaria
 * exige el documento que la autoriza; el curso de verano se propone sin él y sin horario.
 */

export type TipoMesaCurso = 'MESA_EXAMINADORA' | 'MESA_EXTRAORDINARIA' | 'CURSO_VERANO';

/** A quién se dirige la sesión, tal como se indica; el sistema no lo verifica. */
export type AplicaA = 'TODOS' | 'REPITENTES';

export const TIPOS: {
  tipo: TipoMesaCurso;
  nombre: string;
  exigeDocumento: boolean;
  exigeHorario: boolean;
}[] = [
  {
    tipo: 'MESA_EXAMINADORA',
    nombre: 'Mesa examinadora',
    exigeDocumento: false,
    exigeHorario: true,
  },
  {
    tipo: 'MESA_EXTRAORDINARIA',
    nombre: 'Mesa extraordinaria',
    exigeDocumento: true,
    exigeHorario: true,
  },
  { tipo: 'CURSO_VERANO', nombre: 'Curso de verano', exigeDocumento: false, exigeHorario: false },
];

export function datosTipo(tipo: TipoMesaCurso) {
  return TIPOS.find((t) => t.tipo === tipo) ?? TIPOS[0]!;
}

export const ETIQUETA_APLICA_A: Record<AplicaA, string> = {
  TODOS: 'Todos',
  REPITENTES: 'Solo repitentes',
};

export interface Persona {
  id: number;
  nombreCompleto: string;
}

export interface ConfiguracionDocumentoMesas {
  cargaHabilitada: boolean;
  extensiones: string[];
  tamanoMaximoBytes: number;
}

export interface DocumentoAutorizacion {
  id: number;
  nombre: string;
  formato: string;
  tamanoBytes: number;
  sha256: string;
}

export interface ResumenMesaCurso {
  id: number;
  tipo: TipoMesaCurso;
  carreraCodigo: string;
  carreraNombre: string;
  periodo: string;
  mallaVersionId: number;
  mallaNumero: number;
  /** La última que la persona puede ver: para Secretaría, la última aceptada. */
  ultimaVersion: number;
  estado: EstadoPlan;
  ultimaActualizacion: string;
  registradoEn: string;
  registradoPor: Persona;
}

/** Oficio con que se remitió al CPD una versión aceptada. El código es el de la comunicación. */
export interface OficioCpd {
  id: number;
  codigo: string;
  fecha: string;
  observacion: string | null;
  registradoEn: string;
  registradoPor: Persona;
}

export interface NuevoOficioCpd {
  codigo: string;
  fecha: string;
  observacion: string | null;
}

export interface ResumenVersionMesa {
  id: number;
  numero: number;
  motivoCambio: string | null;
  sesiones: number;
  documento: DocumentoAutorizacion | null;
  estado: EstadoPlan;
  cambios: CambioEstadoPlan[];
  /** Oficios de remisión al CPD de una versión aceptada, del primero al más reciente. */
  oficios: OficioCpd[];
  registradoEn: string;
  registradoPor: Persona;
}

/** `diaSemana` lo deriva la API de la fecha (ISO: 1 = lunes … 7 = domingo). */
export interface SesionMesa {
  id: number;
  orden: number;
  materiaSigla: string;
  materiaNombre: string;
  fecha: string | null;
  diaSemana: number | null;
  horaInicio: string | null;
  horaFin: string | null;
  aula: string | null;
  aplicaA: AplicaA;
  docentes: Persona[];
}

export interface DetalleMesaCurso {
  registro: ResumenMesaCurso;
  historial: ResumenVersionMesa[];
  seleccionada: { version: ResumenVersionMesa; sesiones: SesionMesa[] };
  aviso: string;
}

export interface NuevaSesionMesa {
  materiaSigla: string;
  fecha: string | null;
  horaInicio: string | null;
  horaFin: string | null;
  aula: string | null;
  aplicaA: AplicaA;
  docenteIds: number[];
}

export interface NuevoRegistroMesa {
  tipo: TipoMesaCurso;
  periodo: string;
  mallaVersionId: number;
  sesiones: NuevaSesionMesa[];
}

export interface NuevaVersionMesa {
  basadaEnNumero: number;
  motivoCambio: string;
  sesiones: NuevaSesionMesa[];
}

export function listarMesas(filtro: {
  tipo: TipoMesaCurso;
  periodo?: string;
  pagina?: number;
}): Promise<Pagina<ResumenMesaCurso>> {
  const p = conPagina(new URLSearchParams({ tipo: filtro.tipo }), filtro.pagina);
  if (filtro.periodo) p.set('periodo', filtro.periodo);
  return solicitar<Pagina<ResumenMesaCurso>>(`/api/mesas-cursos?${p.toString()}`);
}

export function obtenerMesa(id: number, version?: number): Promise<DetalleMesaCurso> {
  const consulta = version === undefined ? '' : `?version=${version}`;
  return solicitar<DetalleMesaCurso>(`/api/mesas-cursos/${id}${consulta}`);
}

export function obtenerConfiguracionDocumentoMesas(): Promise<ConfiguracionDocumentoMesas> {
  return solicitar<ConfiguracionDocumentoMesas>('/api/mesas-cursos/configuracion-documento');
}

export function registrarMesa(
  datos: NuevoRegistroMesa,
  documento?: File,
): Promise<DetalleMesaCurso> {
  return solicitar<DetalleMesaCurso>('/api/mesas-cursos', {
    metodo: 'POST',
    cuerpo: multipart(datos, documento),
  });
}

export function registrarVersionMesa(
  id: number,
  datos: NuevaVersionMesa,
  documento?: File,
): Promise<DetalleMesaCurso> {
  return solicitar<DetalleMesaCurso>(`/api/mesas-cursos/${id}/versiones`, {
    metodo: 'POST',
    cuerpo: multipart(datos, documento),
  });
}

/** Envía una versión a aprobación o registra la respuesta de las autoridades. */
export function cambiarEstadoMesa(
  id: number,
  version: number,
  datos: NuevoEstadoPlan,
  documento?: File,
): Promise<DetalleMesaCurso> {
  return solicitar<DetalleMesaCurso>(`/api/mesas-cursos/${id}/versiones/${version}/estado`, {
    metodo: 'POST',
    cuerpo: multipart(datos, documento),
  });
}

export function rutaRespuestaMesa(id: number, documentoId: number): string {
  return `/api/mesas-cursos/${id}/respuestas/${documentoId}`;
}

/** Ruta de descarga del documento de autorización (la API exige sesión y audita la descarga). */
export function rutaDocumentoMesa(id: number, documentoId: number): string {
  return `/api/mesas-cursos/${id}/documentos/${documentoId}`;
}

export function registrarOficioMesa(
  id: number,
  version: number,
  datos: NuevoOficioCpd,
): Promise<DetalleMesaCurso> {
  return solicitar<DetalleMesaCurso>(`/api/mesas-cursos/${id}/versiones/${version}/oficios`, {
    metodo: 'POST',
    cuerpo: datos,
  });
}
