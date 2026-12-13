import { useId, type ReactNode } from 'react';
import { escala } from './analisisPoa.ts';

/**
 * Gráficos del POA, sin dependencias. Cada uno responde una pregunta de su título, muestra el valor
 * exacto al pasar el cursor o enfocar, y acompaña a una tabla con los mismos datos (estándares §4.8).
 */

export interface Serie {
  nombre: string;
  /** Paleta comprobada para daltonismo: azul y verde; gris para el año de referencia. */
  color: 'uno' | 'dos' | 'previa';
}

interface TarjetaProps {
  titulo: string;
  descripcion: string;
  series: Serie[];
  children: ReactNode;
}

/** Título, qué se mira y, con más de una serie, su leyenda. */
export function TarjetaGrafico({ titulo, descripcion, series, children }: Readonly<TarjetaProps>) {
  const id = useId();
  return (
    <section className="tarjeta grafico" aria-labelledby={id}>
      <h2 id={id}>{titulo}</h2>
      <p className="nota">{descripcion}</p>
      {series.length > 1 && (
        <ul className="grafico__leyenda" aria-label="Leyenda">
          {series.map((s) => (
            <li key={s.nombre}>
              <span className={`grafico__muestra grafico__color--${s.color}`} aria-hidden="true" />
              {s.nombre}
            </li>
          ))}
        </ul>
      )}
      {children}
    </section>
  );
}

export interface GrupoColumnas {
  clave: number;
  etiqueta: string;
  /** Un valor por serie; nulo si no hay dato (no se dibuja ni se toma como cero). */
  valores: (number | null)[];
}

/** Columnas por gestión, con un solo eje. */
export function GraficoColumnas({
  etiqueta,
  grupos,
  series,
  formato,
  formatoEje,
  tope,
}: Readonly<{
  etiqueta: string;
  grupos: GrupoColumnas[];
  series: Serie[];
  formato: (v: number) => string;
  formatoEje: (v: number) => string;
  /** Máximo fijo del eje (100 para porcentajes). */
  tope?: number;
}>) {
  const maximo = tope ?? Math.max(0, ...grupos.flatMap((g) => g.valores.map((v) => v ?? 0)));
  const marcas = escala(maximo);
  const alto = marcas.at(-1) ?? 1;
  const conCifra = grupos.length <= 6;
  return (
    <div className="columnas" role="group" aria-label={etiqueta}>
      <div className="columnas__eje" aria-hidden="true">
        {marcas.map((m) => (
          <span key={m} style={{ bottom: `${(m / alto) * 100}%` }}>
            {formatoEje(m)}
          </span>
        ))}
      </div>
      <ul className="columnas__zona">
        {marcas.map((m) => (
          <li
            key={`linea-${m}`}
            role="presentation"
            className="columnas__linea"
            style={{ bottom: `${(m / alto) * 100}%` }}
          />
        ))}
        {grupos.map((g) => {
          const detalle = series.map((s, i) => {
            const v = g.valores[i];
            return `${s.nombre}: ${v === null || v === undefined ? 'sin datos' : formato(v)}`;
          });
          return (
            <li
              key={g.clave}
              className="columnas__grupo"
              tabIndex={0}
              aria-label={`${g.etiqueta}. ${detalle.join('. ')}.`}
            >
              <div className="columnas__barras">
                {series.map((s, i) => {
                  const v = g.valores[i];
                  return v === null || v === undefined ? null : (
                    <span
                      key={s.nombre}
                      className={`columnas__barra grafico__color--${s.color}`}
                      style={{ height: `${(v / alto) * 100}%` }}
                    >
                      {conCifra && i === 0 && (
                        <span className="columnas__cifra">{formatoEje(v)}</span>
                      )}
                    </span>
                  );
                })}
              </div>
              <span className="columnas__etiqueta">{g.etiqueta}</span>
              <span className="grafico__aviso" aria-hidden="true">
                <strong>{g.etiqueta}</strong>
                {detalle.map((d) => (
                  <span key={d}>{d}</span>
                ))}
              </span>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

export interface FilaBarras {
  clave: string;
  nombre: string;
  valores: (number | null)[];
  /** Texto a la derecha: el valor principal o su cambio. */
  nota?: ReactNode;
}

/** Barras horizontales para comparar montos entre nombres largos. */
export function GraficoBarras({
  etiqueta,
  filas,
  series,
  formato,
}: Readonly<{
  etiqueta: string;
  filas: FilaBarras[];
  series: Serie[];
  formato: (v: number) => string;
}>) {
  const maximo = Math.max(1, ...filas.flatMap((f) => f.valores.map((v) => v ?? 0)));
  return (
    <ul className="barras" aria-label={etiqueta}>
      {filas.map((f) => (
        <li key={f.clave} className="barras__fila">
          <span className="barras__nombre">{f.nombre}</span>
          <span className="barras__nota">{f.nota}</span>
          <span className="barras__pistas">
            {series.map((s, i) => {
              const v = f.valores[i];
              return v === null || v === undefined ? null : (
                <span key={s.nombre} className="barras__pista" title={`${s.nombre}: ${formato(v)}`}>
                  <span
                    className={`barras__barra grafico__color--${s.color}`}
                    style={{ width: `${(v / maximo) * 100}%` }}
                  />
                  <span className="solo-lector">
                    {s.nombre}: {formato(v)}.
                  </span>
                </span>
              );
            })}
          </span>
        </li>
      ))}
    </ul>
  );
}
