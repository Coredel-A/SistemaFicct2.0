import { useId, useRef, type KeyboardEvent, type ReactNode } from 'react';
import Icono, { type NombreIcono } from './Icono.tsx';

export interface Pestana {
  id: string;
  titulo: string;
  icono: NombreIcono;
  /** Cantidad junto al título. */
  cantidad?: number;
  alerta?: boolean;
}

interface Props {
  etiqueta: string;
  pestanas: Pestana[];
  activa: string;
  onCambiar: (id: string) => void;
  /** Contenido de la pestaña activa. */
  children: ReactNode;
}

/** Pestañas accesibles: flechas, Inicio y Fin cambian de pestaña. */
export default function Pestanas({
  etiqueta,
  pestanas,
  activa,
  onCambiar,
  children,
}: Readonly<Props>) {
  const id = useId();
  const lista = useRef<HTMLDivElement>(null);

  function teclas(e: KeyboardEvent) {
    const i = pestanas.findIndex((p) => p.id === activa);
    const destino = {
      ArrowRight: (i + 1) % pestanas.length,
      ArrowLeft: (i - 1 + pestanas.length) % pestanas.length,
      Home: 0,
      End: pestanas.length - 1,
    }[e.key];
    const pestana = destino === undefined ? undefined : pestanas[destino];
    if (!pestana || destino === undefined) return;
    e.preventDefault();
    onCambiar(pestana.id);
    (lista.current?.children[destino] as HTMLElement | undefined)?.focus();
  }

  return (
    <div className="solapas">
      <div
        ref={lista}
        role="tablist"
        aria-label={etiqueta}
        className="solapas__lista"
        onKeyDown={teclas}
      >
        {pestanas.map((p) => (
          <button
            key={p.id}
            type="button"
            role="tab"
            id={`${id}-${p.id}`}
            className="solapas__pestana"
            aria-selected={p.id === activa}
            aria-controls={`${id}-panel`}
            tabIndex={p.id === activa ? 0 : -1}
            onClick={() => onCambiar(p.id)}
          >
            <Icono nombre={p.icono} />
            {p.titulo}
            {p.cantidad !== undefined && (
              <>
                {' '}
                <span
                  className={`solapas__cantidad${p.alerta ? ' solapas__cantidad--alerta' : ''}`}
                >
                  {p.cantidad}
                </span>
              </>
            )}
          </button>
        ))}
      </div>
      <div
        key={activa}
        role="tabpanel"
        id={`${id}-panel`}
        aria-labelledby={`${id}-${activa}`}
        className="solapas__panel"
      >
        {children}
      </div>
    </div>
  );
}
