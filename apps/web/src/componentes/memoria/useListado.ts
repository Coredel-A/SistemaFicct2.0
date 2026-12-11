import { useCallback, useEffect, useState } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import type { Pagina } from '../../api/paginacion.ts';

export interface PropsArea {
  /** Los tres perfiles registran en la memoria (validación del 2026-12-11). */
  puedeRegistrar: boolean;
  /** Solo el Director da el visto bueno a una pasantía. */
  puedeDarVistoBueno: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Listado paginado de un área. `listar` debe ser una función estable (del módulo de la API) y
 * `filtro` un objeto serializable: el listado se vuelve a pedir cuando cambia su contenido.
 */
export function useListado<F, T>(
  listar: (filtro: F, pagina: number) => Promise<Pagina<T>>,
  filtro: F,
  manejar: (e: unknown) => void,
) {
  const [pagina, setPagina] = useState(0);
  const [recarga, setRecarga] = useState(0);
  const [cargado, setCargado] = useState<{ clave: string; valor: Pagina<T> }>();
  const consulta = JSON.stringify(filtro);
  const clave = `${consulta}|${pagina}|${recarga}`;

  useEffect(() => {
    let vigente = true;
    listar(JSON.parse(consulta) as F, pagina)
      .then((v) => vigente && setCargado({ clave, valor: v }))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [listar, consulta, pagina, clave, manejar]);

  const recargar = useCallback(() => {
    setPagina(0);
    setRecarga((n) => n + 1);
  }, []);

  return {
    resultado: cargado?.clave === clave ? cargado.valor : undefined,
    setPagina,
    recargar,
  };
}
