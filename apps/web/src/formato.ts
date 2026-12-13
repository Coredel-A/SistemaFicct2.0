/** Utilidades de presentación (sin dependencias externas). */

// dd/mm/aaaa hh:mm (estándares §3.6): año con cuatro cifras y hora de 24 horas.
const FECHA_HORA = new Intl.DateTimeFormat('es-BO', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
});

/** "2026-12-07" → "07/12/2026", sin desplazar por zona horaria. */
export function fecha(iso: string | null | undefined): string {
  if (!iso) return '—';
  const [a, m, d] = iso.split('-');
  return a && m && d ? `${d}/${m}/${a}` : iso;
}

export function fechaHora(iso: string | null | undefined): string {
  if (!iso) return '—';
  const valor = new Date(iso);
  return Number.isNaN(valor.getTime()) ? iso : FECHA_HORA.format(valor).replace(',', '');
}

export function tamano(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KiB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MiB`;
}

export const ETIQUETA_TIPO = { RECIBIDA: 'Recibida', EMITIDA: 'Emitida' } as const;

const MONTO = new Intl.NumberFormat('es-BO', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});
const DECIMAL = new Intl.NumberFormat('es-BO', { maximumFractionDigits: 2 });

/** Monto en bolivianos con dos decimales; `—` si no hay dato o no se puede ver. */
export function monto(valor: number | null | undefined): string {
  return valor === null || valor === undefined ? '—' : `Bs ${MONTO.format(valor)}`;
}

/** Monto abreviado para ejes y barras: «456 mil», «1,2 M». */
export function montoCorto(valor: number): string {
  if (valor >= 1_000_000) return `${DECIMAL.format(Math.round(valor / 100_000) / 10)} M`;
  if (valor >= 10_000) return `${DECIMAL.format(Math.round(valor / 1000))} mil`;
  return DECIMAL.format(valor);
}

/** Porcentaje con hasta dos decimales. */
export function porcentaje(valor: number | null | undefined): string {
  return valor === null || valor === undefined ? '—' : `${DECIMAL.format(valor)}\u00a0%`;
}
