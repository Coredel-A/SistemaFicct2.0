import { useState } from 'react';
import type { Pagina } from '../../api/paginacion.ts';

/** Pagina una lista ya cargada. Al cambiar `clave` (los filtros) vuelve a la primera página. */
export function usePaginaLocal<T>(lista: T[], tamano: number, clave: string) {
  const [estado, setEstado] = useState({ clave, pagina: 0 });
  const ultima = Math.max(0, Math.ceil(lista.length / tamano) - 1);
  const pagina = estado.clave === clave ? Math.min(estado.pagina, ultima) : 0;
  const resultado: Pagina<T> = {
    elementos: lista.slice(pagina * tamano, (pagina + 1) * tamano),
    total: lista.length,
    pagina,
    tamano,
  };
  return { resultado, irA: (n: number) => setEstado({ clave, pagina: n }) };
}
