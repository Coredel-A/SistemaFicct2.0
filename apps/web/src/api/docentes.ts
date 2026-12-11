import { solicitar } from './cliente.ts';
import { conPagina, TAMANO_MAXIMO, type Pagina } from './paginacion.ts';

/** Contratos de /api/docentes (Incremento 4, MOD-09: directorio mínimo de docentes activos). */

export interface Persona {
  id: number;
  nombreCompleto: string;
}

/** Estado en el directorio según la fuente registrada. No es una condición laboral. */
export type EstadoDocente = 'ACTIVO' | 'INACTIVO';

/** Categoría según el plantel oficial de la carrera (DEC-F-024, validado el 2026-12-11). */
export type CategoriaDocente = 'TITULAR' | 'INTERINO' | 'INVITADO';

export const CATEGORIAS: { valor: CategoriaDocente; texto: string }[] = [
  { valor: 'TITULAR', texto: 'Titular' },
  { valor: 'INTERINO', texto: 'Interino' },
  { valor: 'INVITADO', texto: 'Invitado' },
];

export function textoCategoria(categoria: CategoriaDocente | null): string {
  return CATEGORIAS.find((c) => c.valor === categoria)?.texto ?? 'Sin registrar';
}

export interface ResumenDocente {
  id: number;
  nombreCompleto: string;
  /** Código de docente. */
  identificador: string | null;
  /** Nulos en docentes registrados antes de existir estos datos. */
  correoInstitucional: string | null;
  categoria: CategoriaDocente | null;
  estado: EstadoDocente;
  estadoDesde: string;
  registradoEn: string;
  registradoPor: Persona;
}

export interface VigenciaDocente {
  id: number;
  estado: EstadoDocente;
  desde: string;
  fuente: string;
  registradoEn: string;
  registradoPor: Persona;
}

/** Grupo de una oferta registrada en el que figura el docente (dato histórico). */
export interface AsignacionDocente {
  ofertaId: number;
  carreraCodigo: string;
  periodo: string;
  ofertaNumero: number;
  materiaSigla: string;
  materiaNombre: string;
  grupoCodigo: string;
}

export interface DetalleDocente {
  docente: ResumenDocente;
  historial: VigenciaDocente[];
  historialDatos: DatosDocente[];
  asignaciones: AsignacionDocente[];
  /** Postulación de la que proviene; solo la recibe quien consulta postulantes (Director). */
  origen: OrigenPostulacion | null;
  aviso: string;
}

export interface OrigenPostulacion {
  postulacionId: number;
  convocatoriaId: number;
}

export interface DatosDocente {
  id: number;
  correoInstitucional: string;
  categoria: CategoriaDocente;
  fuente: string;
  registradoEn: string;
  registradoPor: Persona;
}

export interface NuevoDocente {
  nombreCompleto: string;
  identificador: string;
  correoInstitucional: string;
  categoria: CategoriaDocente;
  activoDesde: string;
  fuente: string;
  /** Solo el Director: postulación de la que proviene el docente (no copia el CV). */
  postulacionOrigenId: number | null;
}

export interface NuevosDatosDocente {
  correoInstitucional: string;
  categoria: CategoriaDocente;
  fuente: string;
}

export interface NuevaVigencia {
  estado: EstadoDocente;
  desde: string;
  fuente: string;
}

export function listarDocentes(filtro: {
  estado?: EstadoDocente;
  texto?: string;
  ids?: number[];
  pagina?: number;
  tamano?: number;
}): Promise<Pagina<ResumenDocente>> {
  const p = conPagina(new URLSearchParams(), filtro.pagina, filtro.tamano);
  if (filtro.estado) p.set('estado', filtro.estado);
  if (filtro.texto) p.set('texto', filtro.texto);
  for (const id of filtro.ids ?? []) p.append('ids', String(id));
  return solicitar<Pagina<ResumenDocente>>(`/api/docentes?${p.toString()}`);
}

/** Sugerencias del buscador: los primeros docentes activos cuyo nombre coincide con el texto. */
export async function buscarDocentesActivos(texto: string, limite = 8): Promise<ResumenDocente[]> {
  const pagina = await listarDocentes({ estado: 'ACTIVO', texto, tamano: limite });
  return pagina.elementos;
}

/** De los docentes indicados, los que siguen activos (para copiar una versión anterior). */
export async function docentesActivosPorId(ids: number[]): Promise<ResumenDocente[]> {
  const unicos = [...new Set(ids)];
  const activos: ResumenDocente[] = [];
  for (let i = 0; i < unicos.length; i += TAMANO_MAXIMO) {
    const lote = unicos.slice(i, i + TAMANO_MAXIMO);
    const pagina = await listarDocentes({ estado: 'ACTIVO', ids: lote, tamano: TAMANO_MAXIMO });
    activos.push(...pagina.elementos);
  }
  return activos;
}

export function obtenerDocente(id: number): Promise<DetalleDocente> {
  return solicitar<DetalleDocente>(`/api/docentes/${id}`);
}

export function registrarDocente(datos: NuevoDocente): Promise<DetalleDocente> {
  return solicitar<DetalleDocente>('/api/docentes', { metodo: 'POST', cuerpo: datos });
}

export function registrarVigencia(id: number, datos: NuevaVigencia): Promise<DetalleDocente> {
  return solicitar<DetalleDocente>(`/api/docentes/${id}/vigencias`, {
    metodo: 'POST',
    cuerpo: datos,
  });
}

export function registrarDatosDocente(
  id: number,
  datos: NuevosDatosDocente,
): Promise<DetalleDocente> {
  return solicitar<DetalleDocente>(`/api/docentes/${id}/datos`, { metodo: 'POST', cuerpo: datos });
}
