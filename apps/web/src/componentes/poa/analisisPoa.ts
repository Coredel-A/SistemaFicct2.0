import type { ActividadHistorica, ReportePoa, ResumenGestion } from '../../api/poa.ts';
import { monto, porcentaje } from '../../formato.ts';

/**
 * Lectura de los datos del POA en frases. Solo describe lo registrado: compara, ordena y cuenta. No
 * pronostica (la analítica predictiva tiene criterios pendientes) ni valora una decisión.
 */

/** Cambio porcentual de `antes` a `ahora`; nulo si no se puede calcular. */
export function variacion(
  antes: number | null | undefined,
  ahora: number | null | undefined,
): number | null {
  if (antes === null || antes === undefined || ahora === null || ahora === undefined) return null;
  return antes === 0 ? null : ((ahora - antes) / antes) * 100;
}

const redondo = (v: number) => Math.round(v * 10) / 10;

/** «6,5 %», con signo. */
export function conSigno(valor: number): string {
  const v = redondo(valor);
  return `${v > 0 ? '+' : v < 0 ? '−' : ''}${porcentaje(Math.abs(v))}`;
}

const enGestion = (a: ActividadHistorica, anio: number) => a.gestiones.find((g) => g.anio === anio);

const lista = (nombres: string[]) => {
  const visibles = nombres.slice(0, 3).map((n) => `«${n}»`);
  const resto = nombres.length - visibles.length;
  if (resto > 0) return `${visibles.join(', ')} y ${resto} más`;
  return visibles.length < 2
    ? visibles.join('')
    : `${visibles.slice(0, -1).join(', ')} y ${visibles.at(-1)}`;
};

export interface Hallazgo {
  clave: string;
  titulo: string;
  detalle: string;
}

/** Hechos destacados de la última gestión frente a la anterior y a todo el periodo. */
export function hallazgos(reporte: ReportePoa, gestiones: ResumenGestion[]): Hallazgo[] {
  const salida: Hallazgo[] = [];
  const ultima = gestiones.at(-1);
  const previa = gestiones.at(-2);
  const primera = gestiones[0];
  if (!ultima || !primera) return salida;
  const agregar = (clave: string, titulo: string, detalle: string) =>
    salida.push({ clave, titulo, detalle });

  const cambio = variacion(previa?.presupuestoTotal, ultima.presupuestoTotal);
  if (previa && cambio !== null) {
    const diferencia = Math.abs((ultima.presupuestoTotal ?? 0) - (previa.presupuestoTotal ?? 0));
    const sube = redondo(cambio) > 0;
    const texto =
      redondo(cambio) === 0
        ? `El presupuesto de ${ultima.anio} es prácticamente igual al de ${previa.anio}`
        : `El presupuesto de ${ultima.anio} ${sube ? 'subió' : 'bajó'} ${porcentaje(Math.abs(redondo(cambio)))} respecto de ${previa.anio}`;
    const total = variacion(primera.presupuestoTotal, ultima.presupuestoTotal);
    agregar(
      'total',
      texto,
      gestiones.length > 2 && total !== null
        ? `${sube ? 'Son' : 'Hay'} ${monto(diferencia)} ${sube ? 'más' : 'menos'}. Desde ${primera.anio} el cambio es de ${conSigno(total)}.`
        : `La diferencia es de ${monto(diferencia)}.`,
    );
  }

  const actuales = reporte.actividades.flatMap((a) => {
    const g = enGestion(a, ultima.anio);
    return g ? [{ nombre: a.descripcion, actividad: a, ...g }] : [];
  });
  const mayor = [...actuales].sort((a, b) => (b.presupuesto ?? 0) - (a.presupuesto ?? 0))[0];
  if (mayor?.presupuesto && ultima.presupuestoAsignado) {
    agregar(
      'mayor',
      `«${mayor.nombre}» concentra ${porcentaje(redondo((mayor.presupuesto / ultima.presupuestoAsignado) * 100))} de lo asignado`,
      `Tiene ${monto(mayor.presupuesto)} en ${ultima.anio}, el monto más alto entre ${actuales.length} actividades.`,
    );
  }

  if (previa) {
    const saltos = actuales
      .flatMap((a) => {
        const antes = enGestion(a.actividad, previa.anio)?.presupuesto;
        return typeof antes === 'number' && typeof a.presupuesto === 'number'
          ? [{ nombre: a.nombre, diferencia: a.presupuesto - antes, antes, ahora: a.presupuesto }]
          : [];
      })
      .filter((s) => s.diferencia !== 0)
      .sort((a, b) => Math.abs(b.diferencia) - Math.abs(a.diferencia));
    const salto = saltos[0];
    if (salto) {
      agregar(
        'salto',
        `«${salto.nombre}» tuvo el mayor cambio: ${salto.diferencia > 0 ? 'subió' : 'bajó'} ${monto(Math.abs(salto.diferencia))}`,
        `Pasó de ${monto(salto.antes)} en ${previa.anio} a ${monto(salto.ahora)} en ${ultima.anio}.`,
      );
    }
    const nuevas = actuales.filter((a) => !enGestion(a.actividad, previa.anio));
    const dejadas = reporte.actividades.filter(
      (a) => enGestion(a, previa.anio) && !enGestion(a, ultima.anio),
    );
    if (nuevas.length > 0 || dejadas.length > 0) {
      const partes = [
        nuevas.length > 0 && `No estaban en ${previa.anio}: ${lista(nuevas.map((a) => a.nombre))}.`,
        dejadas.length > 0 &&
          `Estaban en ${previa.anio} y ya no: ${lista(dejadas.map((a) => a.descripcion))}.`,
      ].filter(Boolean);
      agregar(
        'cambios',
        `Entre ${previa.anio} y ${ultima.anio} cambió la lista de actividades`,
        partes.join(' '),
      );
    }
  }

  // Gestiones ya pasadas con seguimiento: la última puede seguir en ejecución.
  const anteriores = new Set(gestiones.slice(0, -1).map((g) => g.anio));
  const atrasada = reporte.actividades
    .map((a) => {
      const conAvance = a.gestiones.filter((g) => anteriores.has(g.anio) && g.estado !== null);
      return {
        nombre: a.descripcion,
        total: conAvance.length,
        sin: conAvance.filter((g) => g.estado !== 'CUMPLIDA').map((g) => g.anio),
      };
    })
    .filter((a) => a.sin.length >= 2)
    .sort((a, b) => b.sin.length - a.sin.length)[0];
  if (atrasada) {
    agregar(
      'atrasada',
      `«${atrasada.nombre}» no llegó a cumplirse en ${atrasada.sin.length} de ${atrasada.total} gestiones anteriores`,
      `Según el último avance registrado de ${atrasada.sin.join(', ')}.`,
    );
  }
  return salida;
}

/** Máximo redondo del eje y sus marcas. */
export function escala(maximo: number): number[] {
  if (maximo <= 0) return [0, 1];
  const base = 10 ** Math.floor(Math.log10(maximo / 4));
  const paso = [1, 2, 2.5, 5, 10].map((m) => m * base).find((p) => p * 4 >= maximo) ?? base * 10;
  const marcas = [0];
  while ((marcas.at(-1) ?? 0) < maximo) marcas.push(marcas.length * paso);
  return marcas;
}
