import { hora, minutos, sesionesValidas } from './horario.ts';
import type { GrupoVista } from './modelo.ts';

export interface Franja {
  dia: number;
  horaInicio: string;
  horaFin: string;
  grupos: GrupoVista[];
}

/** Sesiones por día, hora de inicio y de fin: las que coinciden forman un solo bloque. */
export function franjasDe(grupos: GrupoVista[]): Franja[] {
  const mapa = new Map<string, Franja>();
  for (const g of grupos) {
    for (const s of sesionesValidas(g.sesiones)) {
      const inicio = hora(s.horaInicio);
      const fin = hora(s.horaFin);
      const clave = `${s.dia} ${inicio} ${fin}`;
      const franja = mapa.get(clave);
      if (!franja) mapa.set(clave, { dia: s.dia, horaInicio: inicio, horaFin: fin, grupos: [g] });
      else if (!franja.grupos.includes(g)) franja.grupos.push(g);
    }
  }
  return [...mapa.values()].sort(
    (a, b) =>
      a.dia - b.dia ||
      minutos(a.horaInicio) - minutos(b.horaInicio) ||
      minutos(a.horaFin) - minutos(b.horaFin),
  );
}
