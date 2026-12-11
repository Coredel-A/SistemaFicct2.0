import { useCallback, useContext, useEffect, useRef } from 'react';
import { useBeforeUnload, useBlocker, useLocation, useNavigate, type Location } from 'react-router';
import AvisoSalida from './AvisoSalida.tsx';
import { BaseModulo } from './contextoModulo.ts';

/** Navegación dentro del módulo: `ir('/5')` lleva a `<base>/5`. */
export function useNavegacionModulo() {
  const base = useContext(BaseModulo);
  const navegar = useNavigate();
  const ir = useCallback(
    (destino = '', opciones?: { reemplazar?: boolean }) =>
      navegar(`${base}${destino}` || '/', { replace: opciones?.reemplazar }),
    [base, navegar],
  );
  /** Dirección completa, para enlaces (`href`). */
  const ruta = useCallback((destino = '') => `${base}${destino}` || '/', [base]);
  return { base, ir, ruta };
}

const clave = (lista: string) => `ficct:lista:${lista}`;

/**
 * Filtros y página de un listado en la dirección web (`?texto=…&pagina=2`). Se recuerdan para que
 * «volver» desde un registro devuelva la lista como estaba (estándares §4.4).
 */
export function useFiltrosUrl<T extends Record<string, string>>(lista: string, inicial: T) {
  const { search, pathname } = useLocation();
  const navegar = useNavigate();
  const parametros = new URLSearchParams(search);
  const valores = Object.fromEntries(
    Object.entries(inicial).map(([k, v]) => [k, parametros.get(k) ?? v]),
  ) as T;

  useEffect(() => {
    sessionStorage.setItem(clave(lista), search);
  }, [lista, search]);

  const actualizar = useCallback(
    (cambios: Partial<T>) => {
      const nuevos = new URLSearchParams(search);
      for (const [k, v] of Object.entries(cambios)) {
        if (v === undefined || v === '' || v === inicial[k]) nuevos.delete(k);
        else nuevos.set(k, v);
      }
      const texto = nuevos.toString();
      navegar({ pathname, search: texto ? `?${texto}` : '' }, { replace: true });
    },
    [inicial, navegar, pathname, search],
  );
  return [valores, actualizar] as const;
}

/** Última búsqueda de un listado (`?…`), para volver a él tal como estaba. */
export function busquedaGuardada(lista: string): string {
  return sessionStorage.getItem(clave(lista)) ?? '';
}

/**
 * Pide confirmación antes de salir de la pantalla con cambios sin registrar (estándares §4.3, V7):
 * al cambiar de sección o de registro y al cerrar o recargar la pestaña. Tras registrar, llamar a
 * `liberar()` antes de navegar.
 */
export function useAvisoCambios(sucio: boolean) {
  // Se lee solo al navegar o al cerrar la pestaña, nunca al dibujar.
  const libre = useRef(false);
  const debeBloquear = useCallback(
    ({ currentLocation, nextLocation }: { currentLocation: Location; nextLocation: Location }) =>
      sucio && !libre.current && currentLocation.pathname !== nextLocation.pathname,
    [sucio],
  );
  const bloqueo = useBlocker(debeBloquear);
  useBeforeUnload(
    useCallback(
      (e: BeforeUnloadEvent) => {
        if (sucio && !libre.current) e.preventDefault();
      },
      [sucio],
    ),
  );
  const liberar = useCallback(() => {
    libre.current = true;
  }, []);
  const aviso =
    bloqueo.state === 'blocked' ? (
      <AvisoSalida onSalir={() => bloqueo.proceed()} onQuedarse={() => bloqueo.reset()} />
    ) : null;
  return { aviso, liberar };
}
