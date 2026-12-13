import type { AplicaA, DetalleMesaCurso } from '../../api/mesas.ts';
import type { OpcionDocente } from '../BuscadorDocentes.tsx';
import type { Tono } from '../comunes.tsx';
import { hora, minutos } from '../oferta/horario.ts';
import { diaSemanaDe } from './fechas.ts';

/** Sesión en edición: los campos vacíos son cadenas vacías hasta que se envían. */
export interface SesionEditable {
  clave: string;
  materiaSigla: string;
  fecha: string;
  horaInicio: string;
  horaFin: string;
  aula: string;
  aplicaA: AplicaA;
  docentes: OpcionDocente[];
}

let siguienteClave = 0;
const nuevaClave = () => `m${++siguienteClave}`;

export const nuevaSesion = (): SesionEditable => ({
  clave: nuevaClave(),
  materiaSigla: '',
  fecha: '',
  horaInicio: '',
  horaFin: '',
  aula: '',
  aplicaA: 'TODOS',
  docentes: [],
});

/** Copia las sesiones de la versión mostrada; se registrarán como una versión nueva. */
export function sesionesDesde(base: DetalleMesaCurso | undefined): SesionEditable[] {
  return (base?.seleccionada.sesiones ?? []).map((s) => ({
    clave: nuevaClave(),
    materiaSigla: s.materiaSigla,
    fecha: s.fecha ?? '',
    horaInicio: s.horaInicio ? hora(s.horaInicio) : '',
    horaFin: s.horaFin ? hora(s.horaFin) : '',
    aula: s.aula ?? '',
    aplicaA: s.aplicaA,
    docentes: s.docentes.map((d) => ({ id: d.id, nombreCompleto: d.nombreCompleto })),
  }));
}

export function tieneDatos(s: SesionEditable): boolean {
  return (
    [s.materiaSigla, s.fecha, s.horaInicio, s.horaFin, s.aula].some((v) => v.trim() !== '') ||
    s.docentes.length > 0
  );
}

export type CampoSesion = 'materia' | 'fecha' | 'inicio' | 'fin';

export interface Problema {
  campo: CampoSesion;
  texto: string;
  /** Falta un dato, a diferencia de uno escrito que no es válido. */
  falta: boolean;
}

/**
 * Lo que impide registrar la sesión: las mismas reglas que comprueba la API. `siglas` es la malla
 * elegida; sin ella no se comprueba la pertenencia.
 */
export function problemasDe(
  s: SesionEditable,
  exigeHorario: boolean,
  siglas?: ReadonlySet<string>,
): Problema[] {
  const lista: Problema[] = [];
  if (!s.materiaSigla) lista.push({ campo: 'materia', texto: 'elija la materia.', falta: true });
  else if (siglas && !siglas.has(s.materiaSigla.toUpperCase())) {
    lista.push({ campo: 'materia', texto: 'la materia no pertenece a la malla.', falta: false });
  }
  if ((exigeHorario || s.fecha) && diaSemanaDe(s.fecha) === null) {
    lista.push({ campo: 'fecha', texto: 'indique una fecha válida.', falta: !s.fecha });
  }
  if (!s.horaInicio && (exigeHorario || s.horaFin)) {
    lista.push({ campo: 'inicio', texto: 'indique la hora de inicio.', falta: true });
  }
  if (s.horaInicio && s.horaFin && minutos(s.horaFin) <= minutos(s.horaInicio)) {
    lista.push({
      campo: 'fin',
      texto: 'la hora de fin debe ser posterior a la de inicio.',
      falta: false,
    });
  }
  return lista;
}

/** Sin hora de fin solo se sabe cuándo empieza: choca si ese momento cae dentro de la otra. */
function mismoHorario(a: SesionEditable, b: SesionEditable): boolean {
  if (!a.fecha || a.fecha !== b.fecha || !a.horaInicio || !b.horaInicio) return false;
  const [inicioA, inicioB] = [minutos(a.horaInicio), minutos(b.horaInicio)];
  if (inicioA === inicioB) return true;
  const [primera, segundo] = inicioA < inicioB ? [a, inicioB] : [b, inicioA];
  return primera.horaFin !== '' && segundo < minutos(primera.horaFin);
}

const normal = (aula: string) => aula.trim().replace(/\s+/g, ' ').toLowerCase();

/** Docentes o aulas repetidos en el mismo horario, dentro de este registro. Solo avisan. */
export function choquesDe(sesiones: SesionEditable[]): Map<string, string[]> {
  const choques = new Map<string, string[]>();
  const anotar = (clave: string, texto: string) =>
    choques.set(clave, [...(choques.get(clave) ?? []), texto]);
  sesiones.forEach((a, i) => {
    for (let j = i + 1; j < sesiones.length; j++) {
      const b = sesiones[j]!;
      if (!mismoHorario(a, b)) continue;
      const repetidos = a.docentes
        .filter((d) => b.docentes.some((x) => x.id === d.id))
        .map((d) => d.nombreCompleto);
      if (normal(a.aula) && normal(a.aula) === normal(b.aula)) {
        repetidos.push(`aula «${a.aula.trim()}»`);
      }
      if (repetidos.length === 0) continue;
      const que = repetidos.join(', ');
      anotar(a.clave, `Choca con el horario de la sesión ${j + 1}: ${que}.`);
      anotar(b.clave, `Choca con el horario de la sesión ${i + 1}: ${que}.`);
    }
  });
  return choques;
}

export type EstadoSesion = 'PENDIENTE' | 'COMPLETA' | 'ADVERTENCIA' | 'ERROR';

export const ESTADOS: Record<EstadoSesion, { etiqueta: string; tono: Tono }> = {
  COMPLETA: { etiqueta: 'Completa', tono: 'exito' },
  ADVERTENCIA: { etiqueta: 'Advertencia', tono: 'aviso' },
  PENDIENTE: { etiqueta: 'Pendiente', tono: 'neutra' },
  ERROR: { etiqueta: 'Error', tono: 'error' },
};

export interface Revision {
  estado: EstadoSesion;
  problemas: Problema[];
  /** No impiden registrar. */
  avisos: string[];
}

/**
 * Situación de cada sesión para orientar a quien registra; no se guarda ni se envía. `intento`
 * indica que ya se quiso registrar: desde entonces un dato faltante es un error.
 */
export function revisar(
  sesiones: SesionEditable[],
  opciones: { exigeHorario: boolean; siglas?: ReadonlySet<string>; intento: boolean },
): Map<string, Revision> {
  const choques = choquesDe(sesiones);
  return new Map(
    sesiones.map((s) => {
      const problemas = problemasDe(s, opciones.exigeHorario, opciones.siglas);
      const avisos = [...(choques.get(s.clave) ?? [])];
      // En el curso de verano los docentes y el aula pueden quedar por definir.
      if (opciones.exigeHorario && problemas.length === 0) {
        const faltan = [s.docentes.length === 0 && 'docentes', !s.aula.trim() && 'aula'];
        const texto = faltan.filter(Boolean).join(' ni ');
        if (texto) avisos.push(`Sin ${texto}.`);
      }
      let estado: EstadoSesion = avisos.length > 0 ? 'ADVERTENCIA' : 'COMPLETA';
      if (problemas.length > 0) {
        estado = opciones.intento || problemas.some((p) => !p.falta) ? 'ERROR' : 'PENDIENTE';
      }
      return [s.clave, { estado, problemas, avisos }];
    }),
  );
}

const PLURAL: [EstadoSesion, string, string][] = [
  ['ERROR', 'con error', 'con errores'],
  ['PENDIENTE', 'pendiente', 'pendientes'],
  ['ADVERTENCIA', 'con advertencia', 'con advertencias'],
  ['COMPLETA', 'completa', 'completas'],
];

/** «1 pendiente · 2 completas»: primero lo que requiere atención. */
export function resumenEstados(revisiones: Iterable<Revision>): string {
  const cuenta = new Map<EstadoSesion, number>();
  for (const r of revisiones) cuenta.set(r.estado, (cuenta.get(r.estado) ?? 0) + 1);
  return PLURAL.flatMap(([estado, uno, varios]) => {
    const n = cuenta.get(estado);
    return n ? [`${n} ${n === 1 ? uno : varios}`] : [];
  }).join(' · ');
}

/** Ordena por fecha, hora y materia; lo que no tiene fecha queda al principio. */
export function ordenar(sesiones: SesionEditable[]): SesionEditable[] {
  return [...sesiones].sort(
    (a, b) =>
      a.fecha.localeCompare(b.fecha) ||
      a.horaInicio.localeCompare(b.horaInicio) ||
      a.materiaSigla.localeCompare(b.materiaSigla),
  );
}
