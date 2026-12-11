import { totalPaginas, type Pagina } from '../api/paginacion.ts';

interface Props {
  resultado: Pagina<unknown> | undefined;
  cargando?: boolean;
  onCambiar: (pagina: number) => void;
}

/** Controles «Anterior / Siguiente» de un listado paginado, con el total de resultados. */
export function Paginacion({ resultado, cargando = false, onCambiar }: Props) {
  if (!resultado || resultado.total === 0) return null;
  const total = totalPaginas(resultado);
  const actual = resultado.pagina;
  const desde = actual * resultado.tamano + 1;
  const hasta = Math.min(resultado.total, desde + resultado.elementos.length - 1);
  return (
    <nav className="paginacion" aria-label="Paginación">
      <button
        type="button"
        className="boton boton--secundario boton--pequeno"
        disabled={actual === 0 || cargando}
        onClick={() => onCambiar(actual - 1)}
      >
        Anterior
      </button>
      <span aria-live="polite">
        {resultado.elementos.length > 0
          ? `${desde}–${hasta} de ${resultado.total}`
          : `${resultado.total} en total`}{' '}
        · Página {actual + 1} de {total}
      </span>
      <button
        type="button"
        className="boton boton--secundario boton--pequeno"
        disabled={actual + 1 >= total || cargando}
        onClick={() => onCambiar(actual + 1)}
      >
        Siguiente
      </button>
    </nav>
  );
}
