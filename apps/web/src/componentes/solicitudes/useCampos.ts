import { useState } from 'react';

type Evento = { target: { value: string } };

/**
 * Datos de texto de un formulario: `campo('motivo')` da el `id`, el valor y el manejador del control
 * (`<prefijo>-motivo`), y `sucio` indica si algo cambió.
 */
export function useCampos<T extends Record<string, string>>(prefijo: string, inicial: T) {
  const [original] = useState(inicial);
  const [datos, setDatos] = useState(inicial);
  const cambiar = (cambio: Partial<T>) => setDatos((previos) => ({ ...previos, ...cambio }));
  const campo = (clave: keyof T & string) => ({
    id: `${prefijo}-${clave}`,
    value: datos[clave] as string,
    onChange: (e: Evento) => {
      const { value } = e.target;
      setDatos((previos) => ({ ...previos, [clave]: value }));
    },
  });
  return { datos, cambiar, campo, sucio: JSON.stringify(datos) !== JSON.stringify(original) };
}
