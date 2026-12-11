/** Página de un listado del API: solo los elementos pedidos y el total que cumple el filtro. */
export interface Pagina<T> {
  elementos: T[];
  pagina: number;
  tamano: number;
  total: number;
}

/** Tamaño de página de los listados en pantalla. */
export const TAMANO_PAGINA = 20;
/** Máximo que admite el API por página. */
export const TAMANO_MAXIMO = 100;

/** Añade la página pedida a los parámetros de una consulta. */
export function conPagina(
  parametros: URLSearchParams,
  pagina = 0,
  tamano = TAMANO_PAGINA,
): URLSearchParams {
  parametros.set('pagina', String(pagina));
  parametros.set('tamano', String(tamano));
  return parametros;
}

export function totalPaginas(pagina: Pagina<unknown>): number {
  return Math.max(1, Math.ceil(pagina.total / pagina.tamano));
}

/**
 * Recorre todas las páginas de un listado. Solo para opciones de selección (por ejemplo, los
 * docentes activos de un buscador), nunca para mostrar un listado completo en pantalla.
 */
export async function todasLasPaginas<T>(
  cargar: (pagina: number, tamano: number) => Promise<Pagina<T>>,
): Promise<T[]> {
  const elementos: T[] = [];
  for (let pagina = 0; ; pagina++) {
    const resultado = await cargar(pagina, TAMANO_MAXIMO);
    elementos.push(...resultado.elementos);
    if (resultado.elementos.length === 0 || elementos.length >= resultado.total) {
      return elementos;
    }
  }
}
