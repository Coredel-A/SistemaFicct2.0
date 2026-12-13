import { useCallback, useEffect, useState } from 'react';
import { ErrorApi, solicitar } from '../api/cliente.ts';

interface Estado<T> {
  clave: string;
  valor?: T;
  error?: string;
}

/**
 * Lee una dirección de la API y expone sus estados: cargando, con datos o con error, y cómo
 * reintentar. Al cambiar `ruta` vuelve a cargar; una respuesta tardía de otra ruta se descarta.
 */
export function useConsulta<T>(ruta: string, onSesionTerminada: (error: ErrorApi) => void) {
  const [intento, setIntento] = useState(0);
  const [estado, setEstado] = useState<Estado<T>>();
  const clave = `${intento} ${ruta}`;

  useEffect(() => {
    let vigente = true;
    solicitar<T>(ruta)
      .then((valor) => vigente && setEstado({ clave, valor }))
      .catch((e: unknown) => {
        if (!vigente) return;
        if (e instanceof ErrorApi && e.esSesionTerminada) onSesionTerminada(e);
        else {
          setEstado({
            clave,
            error: e instanceof ErrorApi ? e.message : 'Ocurrió un error inesperado.',
          });
        }
      });
    return () => {
      vigente = false;
    };
  }, [clave, ruta, onSesionTerminada]);

  const actual = estado?.clave === clave ? estado : undefined;
  const reintentar = useCallback(() => setIntento((n) => n + 1), []);
  return { datos: actual?.valor, error: actual?.error, cargando: !actual, reintentar };
}
