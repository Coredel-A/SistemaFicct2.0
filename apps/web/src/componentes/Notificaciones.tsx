import { useCallback, useRef, useState, type ReactNode } from 'react';
import { Contexto, type Notificar } from './useNotificar.ts';

const DURACION_MS = 6000;

/**
 * Avisos breves del resultado de una operación (estándares §4.7): aparecen en una esquina, se
 * anuncian a los lectores de pantalla y desaparecen solos. Los errores no van aquí: quedan junto
 * a lo que los causó.
 */
export function Notificaciones({ children }: Readonly<{ children: ReactNode }>) {
  const [avisos, setAvisos] = useState<{ id: number; texto: string }[]>([]);
  const siguiente = useRef(0);

  const notificar = useCallback<Notificar>((texto) => {
    const id = ++siguiente.current;
    setAvisos((a) => [...a, { id, texto }]);
    window.setTimeout(() => setAvisos((a) => a.filter((x) => x.id !== id)), DURACION_MS);
  }, []);

  return (
    <Contexto.Provider value={notificar}>
      {children}
      <div className="notificaciones">
        {avisos.map((a) => (
          <p key={a.id} role="status" className="notificacion">
            {a.texto}
          </p>
        ))}
      </div>
    </Contexto.Provider>
  );
}
