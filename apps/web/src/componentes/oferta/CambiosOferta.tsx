import type { ReactNode } from 'react';
import type { Edicion, GrupoVista } from './modelo.ts';

interface Props {
  referencia: string;
  grupos: GrupoVista[];
  edicion: Edicion;
  onAbrirGrupo: (clave: string) => void;
}

/** Diferencias con la oferta de referencia, que no se modifica. */
export default function CambiosOferta({
  referencia,
  grupos,
  edicion,
  onAbrirGrupo,
}: Readonly<Props>) {
  const cambiados = grupos.filter((g) => g.cambio);
  const { quitados } = edicion;
  const nuevos = cambiados.filter((g) => g.cambio === 'Nuevo').length;
  return (
    <section className="tarjeta avisos" aria-label="Cambios respecto de la referencia">
      <p>
        <strong>Cambios respecto de {referencia}:</strong>{' '}
        {cambiados.length + quitados.length === 0
          ? 'ninguno todavía.'
          : `${nuevos} nuevos, ${cambiados.length - nuevos} modificados y ${quitados.length} quitados.`}
      </p>
      <ul className="avisos__lista">
        {cambiados.map((g) => (
          <Fila key={g.clave} grupo={g} etiqueta={g.cambio} clase="etiqueta--recibida">
            <button
              type="button"
              className="boton boton--secundario boton--pequeno"
              onClick={() => onAbrirGrupo(g.clave)}
            >
              Editar{' '}
              <span className="solo-lector">
                {g.materiaSigla} grupo {g.codigo}
              </span>
            </button>
          </Fila>
        ))}
        {quitados.map((g) => (
          <Fila key={`q${g.id}`} grupo={g} etiqueta="Quitado" clase="etiqueta--anulada">
            <button
              type="button"
              className="boton boton--secundario boton--pequeno"
              onClick={() => edicion.restaurar(g)}
            >
              Restaurar{' '}
              <span className="solo-lector">
                {g.materiaSigla} grupo {g.codigo}
              </span>
            </button>
          </Fila>
        ))}
      </ul>
    </section>
  );
}

function Fila({
  grupo,
  etiqueta,
  clase,
  children,
}: Readonly<{
  grupo: { materiaSigla: string; materiaNombre: string; codigo: string };
  etiqueta: ReactNode;
  clase: string;
  children: ReactNode;
}>) {
  return (
    <li className="avisos__item avisos__item--neutro">
      <span className={`etiqueta ${clase}`}>{etiqueta}</span>
      <div>
        <strong>
          {grupo.materiaSigla} · {grupo.codigo}
        </strong>{' '}
        {grupo.materiaNombre}
      </div>
      <div className="avisos__acciones">{children}</div>
    </li>
  );
}
