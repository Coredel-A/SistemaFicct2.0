import { DIAS } from '../oferta/horario.ts';

/**
 * Día de la semana ISO (1 = lunes … 7 = domingo) de una fecha "AAAA-MM-DD", calculado en UTC para
 * que la zona horaria no lo desplace. Devuelve `null` si la fecha no es válida. El día no se
 * ingresa: se deriva siempre de la fecha para que no se contradigan.
 */
export function diaSemanaDe(fecha: string): number | null {
  const partes = /^(\d{4})-(\d{2})-(\d{2})$/.exec(fecha);
  if (!partes) return null;
  const [anio, mes, dia] = [Number(partes[1]), Number(partes[2]), Number(partes[3])];
  const valor = new Date(Date.UTC(anio, mes - 1, dia));
  if (
    valor.getUTCFullYear() !== anio ||
    valor.getUTCMonth() !== mes - 1 ||
    valor.getUTCDate() !== dia
  ) {
    return null;
  }
  return ((valor.getUTCDay() + 6) % 7) + 1;
}

/** Nombre del día derivado de la fecha, o cadena vacía si la fecha no es válida. */
export function nombreDiaDe(fecha: string): string {
  const dia = diaSemanaDe(fecha);
  return dia === null ? '' : (DIAS[dia - 1] ?? '');
}
