import type { ReactNode } from 'react';
import { Link } from 'react-router';

export interface Miga {
  etiqueta: string;
  ruta: string;
}

interface Props {
  titulo: ReactNode;
  /** Camino desde la sección hasta la pantalla anterior; la pantalla actual es el título. */
  migas?: Miga[];
  /** Línea sobre el título: número, tipo o estado. */
  sobretitulo?: ReactNode;
  descripcion?: ReactNode;
  /** Botones; el primario va primero (estándares §4.2). */
  acciones?: ReactNode;
}

/** Encabezado común de toda pantalla: ruta, único `h1`, contexto y acciones (estándares §4.1). */
export default function EncabezadoPagina({
  titulo,
  migas,
  sobretitulo,
  descripcion,
  acciones,
}: Readonly<Props>) {
  return (
    <header className="encabezado">
      {migas && migas.length > 0 && (
        <nav aria-label="Ruta" className="migas">
          <ol>
            {migas.map((m) => (
              <li key={m.ruta}>
                <Link to={m.ruta}>{m.etiqueta}</Link>
              </li>
            ))}
          </ol>
        </nav>
      )}
      <div className="encabezado__fila">
        <div className="encabezado__textos">
          {sobretitulo && <div className="encabezado__sobretitulo">{sobretitulo}</div>}
          <h1 tabIndex={-1}>{titulo}</h1>
          {descripcion && <p className="encabezado__descripcion">{descripcion}</p>}
        </div>
        {acciones && <div className="encabezado__acciones">{acciones}</div>}
      </div>
    </header>
  );
}
