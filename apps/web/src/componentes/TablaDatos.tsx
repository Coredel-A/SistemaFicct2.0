import type { Key, ReactNode } from 'react';

export interface Columna<T> {
  titulo: ReactNode;
  celda: (fila: T) => ReactNode;
  /** Clase de la celda: `tabla__numero`, `tabla__acciones`… */
  clase?: string;
}

interface Props<T> {
  /** Título visible de la tabla (`caption`). */
  titulo: string;
  /** Cantidad total a mostrar junto al título. */
  total?: number;
  columnas: Columna<T>[];
  /** `undefined` mientras carga. */
  filas: T[] | undefined;
  clave: (fila: T) => Key;
  /** Hubo un error: el mensaje se muestra fuera de la tabla. */
  error?: boolean;
  /** Contenido cuando no hay filas: qué falta y cómo seguir. */
  vacio: ReactNode;
  /** Debajo de la tabla, p. ej. la paginación. */
  pie?: ReactNode;
}

/** Tabla de datos con sus estados: cargando, vacía y con error (estándares §4.4 y §4.6). */
export default function TablaDatos<T>({
  titulo,
  total,
  columnas,
  filas,
  clave,
  error = false,
  vacio,
  pie,
}: Readonly<Props<T>>) {
  const cargando = filas === undefined && !error;
  return (
    <div className="tarjeta tarjeta--tabla">
      <div className="tabla-desplazable" tabIndex={0} role="region" aria-label={titulo}>
        <table aria-busy={cargando}>
          <caption>
            {titulo}
            {total !== undefined && <span className="tabla__total"> ({total})</span>}
          </caption>
          <thead>
            <tr>
              {columnas.map((c, i) => (
                <th key={i} scope="col" className={c.clase}>
                  {c.titulo}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {cargando && (
              <tr>
                <td colSpan={columnas.length} className="tabla__vacia">
                  <span className="indicador-carga" aria-hidden="true" /> Cargando…
                </td>
              </tr>
            )}
            {filas?.length === 0 && (
              <tr>
                <td colSpan={columnas.length} className="tabla__vacia">
                  {vacio}
                </td>
              </tr>
            )}
            {filas?.map((f) => (
              <tr key={clave(f)}>
                {columnas.map((c, i) => (
                  <td
                    key={i}
                    className={c.clase}
                    // En pantallas angostas cada celda muestra el título de su columna.
                    data-etiqueta={typeof c.titulo === 'string' ? c.titulo : undefined}
                  >
                    {c.celda(f)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {pie}
    </div>
  );
}
