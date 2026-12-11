import { solicitar } from './cliente.ts';
import { conPagina, todasLasPaginas, type Pagina } from './paginacion.ts';
import { multipart, type DocumentoPdf, type Persona } from './planificacion.ts';

/** Contratos de /api/cartas-mesa: cartas de estudiantes que piden mesa extraordinaria (MOD-07). */

export interface CartaMesa {
  id: number;
  estudianteNombre: string;
  estudianteRegistro: string;
  fecha: string;
  documento: DocumentoPdf;
  registradoEn: string;
  registradoPor: Persona;
}

export interface NuevaCarta {
  estudianteNombre: string;
  estudianteRegistro: string;
  fecha: string;
}

export interface FiltroCartas {
  texto: string;
  desde: string;
  hasta: string;
}

export function listarCartas(
  filtro: FiltroCartas,
  pagina = 0,
  tamano?: number,
): Promise<Pagina<CartaMesa>> {
  const p = conPagina(new URLSearchParams(), pagina, tamano);
  if (filtro.texto) p.set('texto', filtro.texto);
  if (filtro.desde) p.set('desde', filtro.desde);
  if (filtro.hasta) p.set('hasta', filtro.hasta);
  return solicitar<Pagina<CartaMesa>>(`/api/cartas-mesa?${p.toString()}`);
}

/** Todas las cartas del filtro, para la lista imprimible que se envía a CPD. */
export function cartasParaImprimir(filtro: FiltroCartas): Promise<CartaMesa[]> {
  return todasLasPaginas((pagina, tamano) => listarCartas(filtro, pagina, tamano));
}

export function registrarCarta(datos: NuevaCarta, documento?: File): Promise<CartaMesa> {
  return solicitar<CartaMesa>('/api/cartas-mesa', {
    metodo: 'POST',
    cuerpo: multipart(datos, documento),
  });
}

export function rutaCarta(id: number): string {
  return `/api/cartas-mesa/${id}/documento`;
}
