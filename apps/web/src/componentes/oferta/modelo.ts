import type { Compartido, DetalleOferta, GrupoOferta, QuienDicta } from '../../api/oferta.ts';
import type { OpcionDocente } from '../BuscadorDocentes.tsx';
import { hora, minutos, type AvisoHorario, type SesionHorario } from './horario.ts';

/**
 * Modelo de pantalla de la oferta (MOD-06), común al registro y a la consulta. No agrega reglas:
 * las validaciones son las que exige la API y las advertencias siguen siendo consultivas.
 */

/** Grupo tal como se muestra en el explorador, el horario y las advertencias. */
export interface GrupoVista {
  clave: string;
  materiaSigla: string;
  materiaNombre: string;
  semestre: number | null;
  codigo: string;
  modalidad: string;
  capacidad: string;
  capacidadOrigen: string;
  docente: OpcionDocente | null;
  compartido: Compartido | null;
  sesiones: SesionHorario[];
  /** Diferencia con la oferta de referencia; null si no hay referencia o no cambió. */
  cambio: Cambio | null;
}

export type Cambio = 'Nuevo' | 'Modificado';

export interface MateriaVista {
  sigla: string;
  nombre: string;
  semestre: number | null;
  electiva: boolean;
  /** Falso si tiene grupos, pero no pertenece a la versión de malla elegida. */
  enMalla: boolean;
}

export interface SesionEditable {
  clave: string;
  dia: string;
  horaInicio: string;
  horaFin: string;
}

export interface GrupoEditable {
  clave: string;
  /** Grupo de la oferta de referencia del que se copió; null si se agregó aquí. */
  origenId: number | null;
  materiaSigla: string;
  codigo: string;
  modalidad: string;
  capacidad: string;
  capacidadOrigen: string;
  docente: OpcionDocente | null;
  compartido: boolean;
  unidad: string;
  dicta: QuienDicta;
  sesiones: SesionEditable[];
}

/** Operaciones del registro; la consulta no las tiene. */
export interface Edicion {
  borrador: (clave: string) => GrupoEditable | undefined;
  nuevo: (sigla: string) => GrupoEditable;
  aplicar: (grupo: GrupoEditable) => void;
  quitar: (clave: string) => void;
  /** Grupos de la referencia que se quitaron. */
  quitados: GrupoOferta[];
  restaurar: (grupo: GrupoOferta) => void;
  problemasDe: (grupo: GrupoEditable) => string[];
  avisosDe: (grupo: GrupoEditable) => AvisoHorario[];
}

let siguienteClave = 0;
export const nuevaClave = () => `n${++siguienteClave}`;

export const nuevaSesion = (): SesionEditable => ({
  clave: nuevaClave(),
  dia: '1',
  horaInicio: '',
  horaFin: '',
});

/** Copia editable de un grupo; con `activos`, se quita el docente que ya no lo está. */
export function copiaDe(g: GrupoOferta, activos?: ReadonlySet<number>): GrupoEditable {
  return {
    clave: nuevaClave(),
    origenId: g.id,
    materiaSigla: g.materiaSigla,
    codigo: g.codigo,
    modalidad: g.modalidad,
    capacidad: g.capacidad === null ? '' : String(g.capacidad),
    capacidadOrigen: g.capacidadOrigen ?? '',
    docente:
      g.docente && (!activos || activos.has(g.docente.id))
        ? { id: g.docente.id, nombreCompleto: g.docente.nombreCompleto }
        : null,
    compartido: Boolean(g.compartido),
    unidad: g.compartido?.unidad ?? '',
    dicta: g.compartido?.dicta ?? 'ESTA_CARRERA',
    sesiones: g.sesiones.map((s) => ({
      clave: nuevaClave(),
      dia: String(s.dia),
      horaInicio: hora(s.horaInicio),
      horaFin: hora(s.horaFin),
    })),
  };
}

/** Contenido de un grupo en forma comparable, para saber si cambió. */
export function huella(g: GrupoEditable): string {
  return JSON.stringify([
    g.codigo.trim(),
    g.modalidad,
    g.capacidad.trim(),
    g.capacidad.trim() && g.capacidadOrigen.trim(),
    g.docente?.id ?? null,
    g.compartido ? [g.unidad.trim(), g.dicta] : null,
    g.sesiones.map((s) => `${s.dia} ${s.horaInicio} ${s.horaFin}`).sort(),
  ]);
}

export const sesionesDe = (g: GrupoEditable): SesionHorario[] =>
  g.sesiones.map((s) => ({ dia: Number(s.dia), horaInicio: s.horaInicio, horaFin: s.horaFin }));

/** Lo que impide registrar un grupo, entre los demás de la oferta. */
export function problemasDeGrupo(g: GrupoEditable, todos: GrupoEditable[]): string[] {
  const lista: string[] = [];
  const codigo = g.codigo.trim().toUpperCase();
  const nombre = `${g.materiaSigla} grupo ${g.codigo || '(sin código)'}`;
  if (!codigo) lista.push(`${g.materiaSigla}: indique el código del grupo.`);
  const repetido = todos.some(
    (x) =>
      x.clave !== g.clave &&
      mismaSigla(x.materiaSigla, g.materiaSigla) &&
      x.codigo.trim().toUpperCase() === codigo,
  );
  if (codigo && repetido) lista.push(`${nombre}: está repetido.`);
  if (g.capacidad.trim() && !g.capacidadOrigen.trim()) {
    lista.push(`${nombre}: indique el origen de la capacidad.`);
  }
  if (g.compartido && !g.unidad.trim()) {
    lista.push(`${nombre}: indique con qué carrera o facultad se comparte.`);
  }
  const malas = g.sesiones.some(
    (s) => !s.horaInicio || !s.horaFin || minutos(s.horaFin) <= minutos(s.horaInicio),
  );
  if (malas) lista.push(`${nombre}: cada sesión necesita inicio y un fin posterior.`);
  return lista;
}

export const mismaSigla = (a: string, b: string) => a.toUpperCase() === b.toUpperCase();

/** Clave del filtro por semestre; 'E' reúne las materias sin semestre en la malla. */
export const claveSemestre = (semestre: number | null | undefined) => String(semestre ?? 'E');

export const enSemestre = (x: { semestre: number | null }, filtro: string) =>
  filtro === '' || claveSemestre(x.semestre) === filtro;

export function ordenarSemestres(claves: string[]): string[] {
  return [...new Set(claves)].sort((a, b) =>
    a === 'E' ? 1 : b === 'E' ? -1 : Number(a) - Number(b),
  );
}

export type EstadoMateria =
  'FUERA_DE_MALLA' | 'CON_CRUCES' | 'INCOMPLETA' | 'SIN_GRUPOS' | 'COMPLETA';

export const ETIQUETA_ESTADO_MATERIA: Record<EstadoMateria, string> = {
  FUERA_DE_MALLA: 'Fuera de la malla',
  CON_CRUCES: 'Con cruces',
  INCOMPLETA: 'Incompleta',
  SIN_GRUPOS: 'Sin grupos',
  COMPLETA: 'Completa',
};

export const CLASE_ESTADO_MATERIA: Record<EstadoMateria, string> = {
  FUERA_DE_MALLA: 'etiqueta--critica',
  CON_CRUCES: 'etiqueta--critica',
  INCOMPLETA: 'etiqueta--alerta',
  SIN_GRUPOS: 'etiqueta--neutra',
  COMPLETA: 'etiqueta--activa',
};

export const esCruce = (a: Pick<AvisoHorario, 'tipo'>) =>
  a.tipo === 'DOCENTE_SOLAPADO' || a.tipo === 'SESIONES_SOLAPADAS';

/** Resume las advertencias existentes de una materia; no es una regla nueva. */
export function estadoDeMateria(
  materia: MateriaVista,
  grupos: GrupoVista[],
  avisos: AvisoHorario[],
): EstadoMateria {
  if (!materia.enMalla) return 'FUERA_DE_MALLA';
  if (grupos.length === 0) return 'SIN_GRUPOS';
  const claves = new Set(grupos.map((g) => g.clave));
  const suyos = avisos.filter((a) => a.grupos.some((c) => claves.has(c)));
  if (suyos.some(esCruce)) return 'CON_CRUCES';
  return suyos.length > 0 ? 'INCOMPLETA' : 'COMPLETA';
}

/** Una oferta registrada, en la forma que muestra la pantalla. */
export function deConsulta(d: DetalleOferta): {
  materias: MateriaVista[];
  grupos: GrupoVista[];
  avisos: AvisoHorario[];
} {
  const materias = new Map<string, MateriaVista>();
  for (const g of d.grupos) {
    materias.set(g.materiaSigla.toUpperCase(), {
      sigla: g.materiaSigla,
      nombre: g.materiaNombre,
      semestre: g.semestre,
      electiva: g.electiva,
      enMalla: true,
    });
  }
  const orden = (m: MateriaVista) => m.semestre ?? Number.MAX_SAFE_INTEGER;
  return {
    materias: [...materias.values()].sort(
      (a, b) => orden(a) - orden(b) || a.sigla.localeCompare(b.sigla),
    ),
    grupos: d.grupos.map((g) => ({
      clave: String(g.id),
      materiaSigla: g.materiaSigla,
      materiaNombre: g.materiaNombre,
      semestre: g.semestre,
      codigo: g.codigo,
      modalidad: g.modalidad,
      capacidad: g.capacidad === null ? '' : String(g.capacidad),
      capacidadOrigen: g.capacidadOrigen ?? '',
      docente: g.docente,
      compartido: g.compartido,
      sesiones: g.sesiones,
      cambio: null,
    })),
    avisos: d.advertencias.map((a) => ({ ...a, grupos: a.grupos.map(String) })),
  };
}
