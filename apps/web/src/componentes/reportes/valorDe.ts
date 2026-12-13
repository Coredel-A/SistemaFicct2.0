import type { Unidad } from '../../api/reportes.ts';
import { monto, porcentaje } from '../../formato.ts';

const CANTIDAD = new Intl.NumberFormat('es-BO');

/** Valor con su unidad; un dato ausente se dice, no se muestra como cero. */
export function valorDe(valor: number | null, unidad: Unidad): string {
  if (valor === null) return 'Sin datos';
  if (unidad === 'PORCENTAJE') return porcentaje(valor);
  return unidad === 'BOLIVIANOS' ? monto(valor) : CANTIDAD.format(valor);
}
