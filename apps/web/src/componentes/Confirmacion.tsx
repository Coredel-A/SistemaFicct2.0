import { useEffect, useId, useRef, type ReactNode } from 'react';

interface Props {
  titulo: string;
  children: ReactNode;
  confirmar: string;
  cancelar?: string;
  /** La acción no puede deshacerse: el botón de confirmar es rojo. */
  peligro?: boolean;
  onConfirmar: () => void;
  onCancelar: () => void;
}

/**
 * Confirmación breve en un diálogo modal centrado (estándares §4.5). Reemplaza a
 * `window.confirm`: el foco empieza en «cancelar», que es la opción segura.
 */
export default function Confirmacion({
  titulo,
  children,
  confirmar,
  cancelar = 'Cancelar',
  peligro = false,
  onConfirmar,
  onCancelar,
}: Readonly<Props>) {
  const dialogo = useRef<HTMLDialogElement>(null);
  const seguro = useRef<HTMLButtonElement>(null);
  const id = useId();

  useEffect(() => {
    const d = dialogo.current;
    const origen = document.activeElement as HTMLElement | null;
    d?.showModal();
    seguro.current?.focus();
    return () => {
      d?.close();
      origen?.focus?.();
    };
  }, []);

  return (
    <dialog
      ref={dialogo}
      className="confirmacion"
      role="alertdialog"
      aria-labelledby={`${id}-t`}
      aria-describedby={`${id}-d`}
      onCancel={(e) => {
        e.preventDefault();
        onCancelar();
      }}
    >
      <h2 id={`${id}-t`}>{titulo}</h2>
      <div id={`${id}-d`} className="confirmacion__texto">
        {children}
      </div>
      <div className="confirmacion__acciones">
        <button
          type="button"
          className={`boton ${peligro ? 'boton--peligro' : 'boton--primario'}`}
          onClick={onConfirmar}
        >
          {confirmar}
        </button>
        <button ref={seguro} type="button" className="boton boton--secundario" onClick={onCancelar}>
          {cancelar}
        </button>
      </div>
    </dialog>
  );
}
