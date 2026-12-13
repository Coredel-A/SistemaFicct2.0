import { useCallback, useEffect, useState } from 'react';
import {
  adjuntosProcesables,
  configuracionOcr,
  enProceso,
  type AdjuntoProcesable,
  type ConfiguracionOcr,
} from '../../api/ocr.ts';

/** Cada cuánto se actualiza mientras hay documentos en proceso, sin bloquear (RNF-15). */
const INTERVALO_MS = 3000;

/**
 * Estado del texto de cada documento de un oficio. Un fallo aquí no impide usar el oficio
 * (RNF-10): se informa con `fallo`.
 */
export function useTextosDocumentos(correspondenciaId: number, activo: boolean) {
  const [configuracion, setConfiguracion] = useState<ConfiguracionOcr>();
  const [adjuntos, setAdjuntos] = useState<AdjuntoProcesable[]>([]);
  const [fallo, setFallo] = useState(false);
  const [recarga, setRecarga] = useState(0);

  useEffect(() => {
    if (!activo) return;
    let vigente = true;
    Promise.all([configuracionOcr(), adjuntosProcesables(correspondenciaId)])
      .then(([c, a]) => {
        if (!vigente) return;
        setConfiguracion(c);
        setAdjuntos(a);
        setFallo(false);
      })
      .catch(() => vigente && setFallo(true));
    return () => {
      vigente = false;
    };
  }, [activo, correspondenciaId, recarga]);

  const recargar = useCallback(() => setRecarga((n) => n + 1), []);

  const procesando = adjuntos.some((a) => a.estado !== null && enProceso(a.estado));
  useEffect(() => {
    if (!procesando) return;
    const temporizador = window.setTimeout(recargar, INTERVALO_MS);
    return () => window.clearTimeout(temporizador);
  }, [procesando, adjuntos, recargar]);

  return { configuracion, adjuntos, fallo, recargar };
}
