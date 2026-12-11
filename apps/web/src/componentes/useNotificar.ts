import { createContext, useContext } from 'react';

export type Notificar = (texto: string) => void;

/** Lo provee `Notificaciones`; sin proveedor, avisar no hace nada. */
export const Contexto = createContext<Notificar>(() => {});

/** Aviso breve del resultado de una operación (estándares §4.7). */
export function useNotificar(): Notificar {
  return useContext(Contexto);
}
