import { ErrorApi, solicitar } from './cliente.ts';

/**
 * Contratos de /api/reportes (Incremento 7, MOD-16; RF-30, RF-33; CU-29, CU-30). Solo cifras
 * agregadas. Un valor nulo significa «sin datos», nunca cero.
 */

export type Area = 'CORRESPONDENCIA' | 'TRAMITES' | 'OFERTA' | 'POA' | 'EVENTOS' | 'ALERTAS';
export type Unidad = 'CANTIDAD' | 'PORCENTAJE' | 'BOLIVIANOS';

export interface Cifra {
  clave: string;
  nombre: string;
  valor: number | null;
  unidad: Unidad;
  detalle: string | null;
}

export interface Tabla {
  clave: string;
  titulo: string;
  encabezado: string;
  columnas: { nombre: string; unidad: Unidad }[];
  filas: { nombre: string; valores: (number | null)[] }[];
}

export interface Reporte {
  area: Area;
  titulo: string;
  fuente: string;
  periodo: string;
  /** Último registro considerado; nulo si no hay ninguno. */
  actualizadoEn: string | null;
  calculadoEn: string;
  /** No hay ningún registro en el periodo. */
  sinRegistros: boolean;
  cifras: Cifra[];
  tablas: Tabla[];
  /** Datos incompletos que cambian la lectura de las cifras. */
  avisos: string[];
  limitaciones: string[];
}

export interface Opciones {
  areas: { area: Area; titulo: string }[];
  desde: string;
  hasta: string;
  periodosTramites: string[];
  periodosOferta: string[];
  gestionesPoa: number[];
}

export interface Estimaciones {
  disponible: boolean;
  calculadoEn: string;
  motivo: string;
  datos: { nombre: string; registrado: string; falta: string }[];
}

/** Filtros del tablero y de los reportes, tal como van en la dirección web. */
export const FILTROS_INICIALES = { desde: '', hasta: '', tramites: '', oferta: '', gestion: '' };
export type Filtros = typeof FILTROS_INICIALES;

/** Cada área usa solo sus filtros. */
function consulta(area: Area, f: Filtros): string {
  const p = new URLSearchParams();
  const agregar = (clave: string, valor: string) => valor && p.set(clave, valor);
  if (area === 'CORRESPONDENCIA' || area === 'EVENTOS') {
    agregar('desde', f.desde);
    agregar('hasta', f.hasta);
  }
  if (area === 'TRAMITES') agregar('periodo', f.tramites);
  if (area === 'OFERTA') agregar('periodo', f.oferta);
  if (area === 'POA') agregar('gestion', f.gestion);
  return p.size > 0 ? `?${p}` : '';
}

export const rutaReporte = (area: Area, f: Filtros) =>
  `/api/reportes/${area.toLowerCase()}${consulta(area, f)}`;

export const rutaCsv = (area: Area, f: Filtros) =>
  `/api/reportes/${area.toLowerCase()}/csv${consulta(area, f)}`;

export const obtenerOpciones = () => solicitar<Opciones>('/api/reportes/opciones');
export const obtenerEstimaciones = () => solicitar<Estimaciones>('/api/reportes/estimaciones');

/** Descarga el CSV. Con `fetch`, y no con un enlace, para poder mostrar el error si falla. */
export async function descargarCsv(area: Area, f: Filtros): Promise<void> {
  let respuesta: Response;
  try {
    respuesta = await fetch(rutaCsv(area, f), { credentials: 'same-origin' });
  } catch {
    throw new ErrorApi(0, 'SIN_CONEXION', 'No se pudo conectar con el servidor.');
  }
  if (!respuesta.ok) {
    const datos = (await respuesta.json().catch(() => null)) as {
      codigo?: string;
      mensaje?: string;
    } | null;
    throw new ErrorApi(
      respuesta.status,
      datos?.codigo ?? 'ERROR',
      datos?.mensaje ?? `No se pudo exportar el reporte (HTTP ${respuesta.status}).`,
    );
  }
  const direccion = URL.createObjectURL(await respuesta.blob());
  const enlace = document.createElement('a');
  enlace.href = direccion;
  enlace.download = `reporte-${area.toLowerCase()}.csv`;
  enlace.click();
  URL.revokeObjectURL(direccion);
}
