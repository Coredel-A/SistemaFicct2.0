import type {
  AlcanceMalla,
  ContenidoBorrador,
  DetalleMalla,
  MateriaBorrador,
  MateriaMalla,
} from '../../api/malla.ts';

/**
 * Lo que dibujan las vistas de la malla, sea una versión registrada o un borrador. Las materias se
 * identifican por `clave`: en un borrador pueden no tener sigla todavía.
 */
export interface Nodo extends Pick<
  MateriaMalla,
  'sigla' | 'nombre' | 'semestre' | 'electiva' | 'grupoElectivo' | 'area' | 'mencion'
> {
  clave: string;
  porComprobar?: boolean;
}

/** Prerrequisito: de la materia requerida (origen) a la que la requiere (destino). */
export interface Enlace {
  origen: string;
  destino: string;
}

export interface Malla {
  materias: Nodo[];
  relaciones: Enlace[];
  /** Cantidad declarada: los semestres sin materias se muestran vacíos. */
  semestres: number | null;
}

export function mallaDeVersion(
  detalle: Pick<DetalleMalla, 'materias' | 'relaciones'> & {
    version: Pick<DetalleMalla['version'], 'cantidadSemestres'>;
  },
): Malla {
  return {
    materias: detalle.materias.map((m) => ({ ...m, clave: m.sigla })),
    relaciones: detalle.relaciones,
    semestres: detalle.version.cantidadSemestres,
  };
}

export function mallaDeBorrador(contenido: ContenidoBorrador): Malla {
  return {
    materias: contenido.materias,
    relaciones: contenido.materias.flatMap((m) =>
      m.prerrequisitos.map((p) => ({ origen: p.clave, destino: m.clave })),
    ),
    semestres: contenido.cantidadSemestres,
  };
}

/** Copia una versión como contenido de un borrador; las notas de sus prerrequisitos se conservan. */
export function contenidoDesdeVersion({
  version: v,
  materias,
  relaciones,
}: DetalleMalla): ContenidoBorrador {
  const claves = new Map(materias.map((m, i) => [m.sigla, `v${i + 1}`]));
  const previos = new Map<string, MateriaBorrador['prerrequisitos']>();
  for (const r of relaciones) {
    const lista = previos.get(r.destino) ?? [];
    const clave = claves.get(r.origen);
    if (clave && !lista.some((p) => p.clave === clave)) lista.push({ clave, nota: r.nota });
    previos.set(r.destino, lista);
  }
  return {
    carreraCodigo: v.carreraCodigo,
    carreraNombre: v.carreraNombre,
    planCodigo: v.planCodigo,
    vigenteDesde: null,
    duracionAnios: v.duracionAnios,
    cantidadSemestres:
      v.cantidadSemestres ?? (Math.max(0, ...materias.map((m) => m.semestre ?? 0)) || null),
    materias: materias.map((m) => ({
      clave: claves.get(m.sigla) as string,
      sigla: m.sigla,
      nombre: m.nombre,
      semestre: m.semestre,
      electiva: m.electiva,
      grupoElectivo: m.grupoElectivo,
      area: m.area ?? null,
      mencion: m.mencion ?? null,
      porComprobar: false,
      prerrequisitos: previos.get(m.sigla) ?? [],
    })),
  };
}

/** Lo que falta para registrar el borrador. La API lo vuelve a comprobar con todas las reglas. */
export function faltantes(c: ContenidoBorrador, alcance?: AlcanceMalla): string[] {
  const cuenta = (texto: string, falta: (m: MateriaBorrador) => boolean) => {
    const n = c.materias.filter(falta).length;
    return n > 0 && `${n} ${n === 1 ? 'materia' : 'materias'} ${texto}`;
  };
  return [
    !(c.carreraCodigo && c.carreraNombre) && 'Carrera',
    alcance?.restringido &&
      !alcance.planes.includes(c.planCodigo ?? '') &&
      `Un código de plan habilitado (${alcance.planes.join(', ')})`,
    !c.duracionAnios && 'Duración en años',
    !c.cantidadSemestres && 'Cantidad de semestres',
    c.materias.length === 0 && 'Al menos una materia',
    cuenta('por comprobar', (m) => m.porComprobar),
    cuenta('sin sigla', (m) => !m.sigla.trim()),
    cuenta('sin nombre', (m) => !m.nombre.trim()),
    cuenta('obligatorias sin semestre', (m) => !m.electiva && m.semestre === null),
    cuenta(
      'en un semestre mayor que los declarados',
      (m) => (m.semestre ?? 0) > (c.cantidadSemestres ?? Infinity),
    ),
  ].filter((f): f is string => Boolean(f));
}

export const siglaDe = (m: Pick<Nodo, 'sigla'>) => m.sigla.trim() || 'Sin sigla';
export const nombreDe = (m: Pick<Nodo, 'nombre'>) => m.nombre.trim() || 'Sin nombre';

/** Valores distintos de un texto opcional (área o mención), en el orden de la malla. */
export function valoresDe(materias: Nodo[], campo: 'area' | 'mencion'): string[] {
  return [...new Set(materias.map((m) => m[campo]?.trim()).filter((v): v is string => Boolean(v)))];
}

/** Clase de color de un área: acompaña siempre a su nombre, nunca lo reemplaza. */
export function claseArea(areas: string[], area: string | null | undefined): string {
  const i = areas.indexOf(area?.trim() ?? '');
  return i < 0 ? '' : ` malla-area malla-area--${(i % 6) + 1}`;
}

/** «Plan 187-4 · 5 años · 9 semestres · 52 materias»: solo lo declarado, sin deducir nada. */
export function resumenPlan(
  p: Pick<ContenidoBorrador, 'planCodigo' | 'duracionAnios' | 'cantidadSemestres'>,
  materias: number,
): string {
  const plural = (n: number, uno: string, varios: string) => `${n} ${n === 1 ? uno : varios}`;
  return [
    p.planCodigo ? `Plan ${p.planCodigo}` : 'Sin código de plan',
    p.duracionAnios ? plural(p.duracionAnios, 'año', 'años') : 'Duración sin definir',
    p.cantidadSemestres
      ? plural(p.cantidadSemestres, 'semestre', 'semestres')
      : 'Semestres sin definir',
    plural(materias, 'materia', 'materias'),
  ].join(' · ');
}
