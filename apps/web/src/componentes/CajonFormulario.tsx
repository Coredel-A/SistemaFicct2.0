import { useState, type FormEvent, type ReactNode } from 'react';
import Cajon from './Cajon.tsx';
import MensajeError from './MensajeError.tsx';
import AvisoSalida from './AvisoSalida.tsx';
import { useAvisoCambios } from './navegacion.tsx';
import type { ErrorMostrado } from './useManejoErrores.ts';

interface Props {
  titulo: string;
  subtitulo?: ReactNode;
  /** Nombre accesible del formulario. */
  etiqueta?: string;
  /** Hay datos escritos sin registrar: cerrar o salir pide confirmación. */
  sucio: boolean;
  ocupado: boolean;
  textoEnviar: string;
  /** Se puede enviar (además de la validación del navegador). */
  habilitado?: boolean;
  peligro?: boolean;
  error?: ErrorMostrado;
  onEnviar: () => void;
  onCerrar: () => void;
  children: ReactNode;
}

/**
 * Acción de un registro en un panel lateral (estándares §4.3 y §4.5): un formulario a la vez,
 * con la acción principal al pie y confirmación antes de descartar lo escrito.
 */
export default function CajonFormulario({
  titulo,
  subtitulo,
  etiqueta = titulo,
  sucio,
  ocupado,
  textoEnviar,
  habilitado = true,
  peligro = false,
  error,
  onEnviar,
  onCerrar,
  children,
}: Readonly<Props>) {
  const [preguntando, setPreguntando] = useState(false);
  const { aviso } = useAvisoCambios(sucio);
  const cerrar = () => (sucio ? setPreguntando(true) : onCerrar());

  return (
    <Cajon titulo={titulo} subtitulo={subtitulo} onCerrar={cerrar}>
      <form
        className="cajon__formulario"
        aria-label={etiqueta}
        onSubmit={(e: FormEvent) => {
          e.preventDefault();
          onEnviar();
        }}
      >
        <div className="cajon__cuerpo">
          {children}
          <MensajeError error={error} />
        </div>
        <footer className="cajon__pie">
          <button
            type="submit"
            className={`boton ${peligro ? 'boton--peligro' : 'boton--primario'}`}
            disabled={ocupado || !habilitado}
          >
            {ocupado && <span className="indicador-carga" aria-hidden="true" />}
            {textoEnviar}
          </button>
          <button type="button" className="boton boton--secundario" onClick={cerrar}>
            Cancelar
          </button>
        </footer>
      </form>
      {preguntando && <AvisoSalida onSalir={onCerrar} onQuedarse={() => setPreguntando(false)} />}
      {aviso}
    </Cajon>
  );
}
