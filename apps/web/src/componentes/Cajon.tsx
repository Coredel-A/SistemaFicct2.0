import { useEffect, useId, useRef, type ReactNode } from 'react';
import Icono from './Icono.tsx';

interface Props {
  titulo: string;
  subtitulo?: ReactNode;
  /** Cierre con el botón, Escape o un clic fuera; quien lo usa decide si cierra. */
  onCerrar: () => void;
  onVolver?: () => void;
  children: ReactNode;
}

/** Panel lateral modal (`<dialog>` nativo): retiene el foco y lo devuelve al cerrarse. */
export default function Cajon({
  titulo,
  subtitulo,
  onCerrar,
  onVolver,
  children,
}: Readonly<Props>) {
  const dialogo = useRef<HTMLDialogElement>(null);
  const encabezado = useRef<HTMLHeadingElement>(null);
  const id = useId();

  useEffect(() => {
    const d = dialogo.current;
    const raiz = document.documentElement;
    // Al cerrar, el foco vuelve a lo que abrió el panel. El navegador no lo hace solo porque el
    // diálogo ya se quitó de la página cuando se ejecuta esta limpieza.
    const previo = document.activeElement;
    d?.showModal();
    // La página de fondo no se desplaza mientras el panel está abierto.
    raiz.style.overflow = 'hidden';
    return () => {
      raiz.style.overflow = '';
      d?.close();
      if (previo instanceof HTMLElement && previo.isConnected) previo.focus();
    };
  }, []);

  // Al cambiar de contenido, el foco y la lectura empiezan por su título.
  useEffect(() => {
    encabezado.current?.focus();
  }, [titulo]);

  return (
    <dialog
      ref={dialogo}
      className="cajon"
      aria-labelledby={id}
      onCancel={(e) => {
        // Los selectores de archivo también emiten "cancel".
        if (e.target !== e.currentTarget) return;
        e.preventDefault();
        onCerrar();
      }}
      onClose={(e) => {
        if (e.target === e.currentTarget && !e.currentTarget.open) onCerrar();
      }}
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onCerrar();
      }}
    >
      <div className="cajon__marco">
        <header className="cajon__encabezado">
          {onVolver && (
            <button type="button" className="boton-icono" onClick={onVolver} aria-label="Volver">
              <Icono nombre="volver" />
            </button>
          )}
          <div className="cajon__titulos">
            <h2 id={id} ref={encabezado} tabIndex={-1}>
              {titulo}
            </h2>
            {subtitulo && <p className="nota">{subtitulo}</p>}
          </div>
          <button
            type="button"
            className="boton-icono"
            onClick={onCerrar}
            aria-label="Cerrar panel"
          >
            <Icono nombre="cerrar" />
          </button>
        </header>
        {children}
      </div>
    </dialog>
  );
}
