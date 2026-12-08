/** Utilidades de presentación (sin dependencias externas). */

const FECHA_HORA = new Intl.DateTimeFormat('es-BO', {
  dateStyle: 'short',
  timeStyle: 'short',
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
  return Number.isNaN(valor.getTime()) ? iso : FECHA_HORA.format(valor);
}

export function tamano(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KiB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MiB`;
}

export const ETIQUETA_TIPO = { RECIBIDA: 'Recibida', EMITIDA: 'Emitida' } as const;
