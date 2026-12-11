/**
 * Utilidades de horario de la oferta (MOD-06). Las advertencias replican las de la API para la vista
 * previa del formulario; la API vuelve a calcularlas al consultar. Son consultivas: no corrigen.
 */
import type { TipoAdvertencia } from '../../api/oferta.ts';

/** Días ISO: 1 = lunes … 7 = domingo. */
export const DIAS = ['lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado', 'domingo'];

export const DIAS_CORTOS = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom'];

export function nombreDia(dia: number): string {
  return DIAS[dia - 1] ?? `día ${dia}`;
}

/** "07:00:00" o "07:00" → "07:00". */
export function hora(valor: string): string {
  return valor.slice(0, 5);
}

/** "07:30" → 450. Devuelve NaN si el valor no es una hora. */
export function minutos(valor: string): number {
  const [h, m] = valor.split(':');
  if (h === undefined || m === undefined) return Number.NaN;
  return Number(h) * 60 + Number(m);
}

export interface SesionHorario {
  dia: number;
  horaInicio: string;
  horaFin: string;
}

export function seCruzan(a: SesionHorario, b: SesionHorario): boolean {
  return (
    a.dia === b.dia &&
    minutos(a.horaInicio) < minutos(b.horaFin) &&
    minutos(b.horaInicio) < minutos(a.horaFin)
  );
}

function franja(a: SesionHorario, b: SesionHorario): string {
  const inicio = minutos(a.horaInicio) > minutos(b.horaInicio) ? a.horaInicio : b.horaInicio;
  const fin = minutos(a.horaFin) < minutos(b.horaFin) ? a.horaFin : b.horaFin;
  return `${nombreDia(a.dia)} de ${hora(inicio)} a ${hora(fin)}`;
}

export interface GrupoHorario {
  clave: string;
  materiaSigla: string;
  codigo: string;
  docente: { id: number; nombreCompleto: string } | null;
  sesiones: SesionHorario[];
}

export interface AvisoHorario {
  tipo: TipoAdvertencia;
  mensaje: string;
  grupos: string[];
}

const nombre = (g: GrupoHorario) => `${g.materiaSigla} grupo ${g.codigo}`;

/** Sesiones con horas válidas (fin posterior al inicio); las demás no se dibujan ni comparan. */
export function sesionesValidas(sesiones: SesionHorario[]): SesionHorario[] {
  return sesiones.filter(
    (s) =>
      s.dia >= 1 &&
      s.dia <= 7 &&
      !Number.isNaN(minutos(s.horaInicio)) &&
      minutos(s.horaFin) > minutos(s.horaInicio),
  );
}

export function advertencias(grupos: GrupoHorario[]): AvisoHorario[] {
  const resultado: AvisoHorario[] = [];
  const porDocente = new Map<number, GrupoHorario[]>();
  for (const g of grupos) {
    const sesiones = sesionesValidas(g.sesiones);
    if (g.docente === null) {
      resultado.push({
        tipo: 'GRUPO_SIN_DOCENTE',
        mensaje: `${nombre(g)}: sin docente asignado.`,
        grupos: [g.clave],
      });
    } else {
      porDocente.set(g.docente.id, [...(porDocente.get(g.docente.id) ?? []), g]);
    }
    if (sesiones.length === 0) {
      resultado.push({
        tipo: 'GRUPO_SIN_HORARIO',
        mensaje: `${nombre(g)}: sin sesiones de horario.`,
        grupos: [g.clave],
      });
    }
    sesiones.forEach((a, i) => {
      sesiones.slice(i + 1).forEach((b) => {
        if (seCruzan(a, b)) {
          resultado.push({
            tipo: 'SESIONES_SOLAPADAS',
            mensaje: `${nombre(g)}: dos sesiones se cruzan el ${franja(a, b)}.`,
            grupos: [g.clave],
          });
        }
      });
    });
  }
  for (const delDocente of porDocente.values()) {
    delDocente.forEach((a, i) => {
      delDocente.slice(i + 1).forEach((b) => {
        const cruce = sesionesValidas(a.sesiones)
          .flatMap((x) => sesionesValidas(b.sesiones).map((y) => [x, y] as const))
          .find(([x, y]) => seCruzan(x, y));
        if (cruce) {
          resultado.push({
            tipo: 'DOCENTE_SOLAPADO',
            mensaje: `${a.docente?.nombreCompleto ?? ''} tiene ${nombre(a)} y ${nombre(b)} a la vez el ${franja(cruce[0], cruce[1])}.`,
            grupos: [a.clave, b.clave],
          });
        }
      });
    });
  }
  return resultado;
}

export const ETIQUETA_ADVERTENCIA: Record<AvisoHorario['tipo'], string> = {
  DOCENTE_SOLAPADO: 'Docente con cruce de horario',
  SESIONES_SOLAPADAS: 'Sesiones superpuestas en un grupo',
  GRUPO_SIN_DOCENTE: 'Grupo sin docente',
  GRUPO_SIN_HORARIO: 'Grupo sin horario',
  CAPACIDAD_SOBRE_FRENO: 'Capacidad sobre el freno',
};
