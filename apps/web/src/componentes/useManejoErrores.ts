import { useCallback, useState } from 'react';
import { ErrorApi } from '../api/cliente.ts';

export interface ErrorMostrado {
  mensaje: string;
  detalles: string[];
}

/**
 * Estado de error de una vista. Si la sesión terminó, delega en `onSesionTerminada` (vuelve al
 * inicio); en otro caso muestra el mensaje real de la API, sin suavizarlo.
 */
export function useManejoErrores(onSesionTerminada: (error: ErrorApi) => void) {
  const [error, setError] = useState<ErrorMostrado>();

  const manejar = useCallback(
    (e: unknown) => {
      if (e instanceof ErrorApi && e.esSesionTerminada) {
        onSesionTerminada(e);
        return;
      }
      if (e instanceof ErrorApi) {
        setError({ mensaje: e.message, detalles: e.detalles });
      } else {
        setError({ mensaje: 'Ocurrió un error inesperado.', detalles: [] });
      }
    },
    [onSesionTerminada],
  );

  return { error, setError, manejar };
}
