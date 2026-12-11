import type { Pagina } from './api/paginacion.ts';

/** Respuesta paginada simulada para las pruebas: una sola página con todos los elementos. */
export function paginaDe<T>(elementos: T[], tamano = 20): Pagina<T> {
  return { elementos, pagina: 0, tamano, total: elementos.length };
}

const sinTildes = (texto: string) =>
  texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase();

/**
 * Simula `GET /api/docentes?…` como el servidor: filtra por `ids` y por las palabras de `texto`
 * (sin distinguir tildes ni mayúsculas) y devuelve como máximo `tamano` elementos.
 */
export function buscarDocentesSimulado<T extends { id: number; nombreCompleto: string }>(
  url: string,
  docentes: T[],
): Pagina<T> {
  const p = new URL(url, 'http://localhost').searchParams;
  const tamano = Number(p.get('tamano') ?? 20);
  const ids = p.getAll('ids').map(Number);
  const palabras = sinTildes(p.get('texto') ?? '')
    .split(/\s+/)
    .filter(Boolean);
  const coinciden = docentes.filter(
    (d) =>
      (ids.length === 0 || ids.includes(d.id)) &&
      palabras.every((w) => sinTildes(d.nombreCompleto).includes(w)),
  );
  return { elementos: coinciden.slice(0, tamano), pagina: 0, tamano, total: coinciden.length };
}
