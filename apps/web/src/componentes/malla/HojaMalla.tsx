import { useEffect, useId } from 'react';
import { createPortal } from 'react-dom';
import { fechaHora } from '../../formato.ts';
import { agruparColumnas, disenarMalla, MEDIDAS, trazo } from './disenoMalla.ts';
import { claseArea, nombreDe, siglaDe, valoresDe, type Malla, type Nodo } from './modeloMalla.ts';

/** Columnas más juntas que en pantalla, para que el texto se lea en una hoja. */
const MEDIDAS_HOJA = {
  ...MEDIDAS,
  anchoTarjeta: 158,
  altoTarjeta: 84,
  separacionColumnas: 44,
  separacionFilas: 24,
  margen: 8,
};

interface Props {
  malla: Malla;
  titulo: string;
  resumen: string;
  /** «Borrador sin aprobar» o «Versión 2». */
  marca: string;
  onFin: () => void;
}

/**
 * Hoja de la malla para imprimir o guardar como PDF desde el navegador: el diagrama completo y la
 * lista de materias con sus prerrequisitos. Al montarse abre el diálogo de impresión.
 */
export default function HojaMalla({ malla, titulo, resumen, marca, onFin }: Readonly<Props>) {
  const prefijo = useId().replace(/[^a-zA-Z0-9]/g, '');
  const { materias, relaciones, semestres } = malla;
  const diseno = disenarMalla(materias, relaciones, semestres, MEDIDAS_HOJA);
  const areas = valoresDe(materias, 'area');
  const porClave = new Map(materias.map((m) => [m.clave, m]));
  const previos = (m: Nodo) =>
    [...new Set(relaciones.filter((r) => r.destino === m.clave).map((r) => r.origen))]
      .map((c) => porClave.get(c))
      .filter((p): p is Nodo => p !== undefined)
      .map((p) => p.sigla.trim() || nombreDe(p))
      .join(', ');

  useEffect(() => {
    // El navegador propone el título de la página como nombre del PDF.
    const previo = document.title;
    document.title = `${titulo} - ${marca}`;
    window.addEventListener('afterprint', onFin);
    const espera = window.setTimeout(() => window.print());
    return () => {
      window.clearTimeout(espera);
      window.removeEventListener('afterprint', onFin);
      document.title = previo;
    };
  }, [titulo, marca, onFin]);

  return createPortal(
    <article className="malla-hoja" aria-label="Malla para imprimir">
      <header className="malla-hoja__encabezado">
        <div>
          <h1>{titulo}</h1>
          <p>{resumen}</p>
        </div>
        <p className="malla-hoja__marca">
          <strong>{marca}</strong>
          <br />
          Generado el {fechaHora(new Date().toISOString())}
        </p>
      </header>

      <svg
        className="malla-hoja__diagrama"
        viewBox={`0 0 ${diseno.ancho} ${diseno.alto}`}
        aria-hidden="true"
      >
        <defs>
          <marker
            id={`${prefijo}-punta`}
            className="malla-punta--normal"
            viewBox="0 0 10 10"
            refX="9"
            refY="5"
            markerWidth="6"
            markerHeight="6"
            orient="auto"
          >
            <path d="M 0 0 L 10 5 L 0 10 z" />
          </marker>
        </defs>
        {diseno.conexiones.map((c) => (
          <path
            key={c.clave}
            d={trazo(c.puntos)}
            className="malla-linea malla-linea--normal"
            markerEnd={`url(#${prefijo}-punta)`}
          />
        ))}
        {diseno.columnas.map((c) => (
          <text
            key={c.clave}
            className="malla-hoja__semestre"
            x={c.x}
            y={MEDIDAS_HOJA.margen + MEDIDAS_HOJA.altoTitulo - 8}
          >
            {c.titulo}
          </text>
        ))}
        {[...diseno.tarjetas].map(([clave, t]) => (
          <foreignObject key={clave} x={t.x} y={t.y} width={t.ancho} height={t.alto}>
            <div
              className={`malla-tarjeta${claseArea(areas, t.materia.area)}${t.materia.electiva ? ' malla-tarjeta--electiva' : ''}`}
            >
              <span className="malla-tarjeta__sigla">
                {siglaDe(t.materia)}
                {t.materia.electiva && ' · Electiva'}
              </span>
              <span className="malla-tarjeta__nombre">{nombreDe(t.materia)}</span>
            </div>
          </foreignObject>
        ))}
      </svg>
      {areas.length > 0 && (
        <ul className="malla-leyenda">
          {areas.map((a) => (
            <li key={a}>
              <span
                className={`malla-leyenda__caja malla-leyenda__caja--area${claseArea(areas, a)}`}
              />{' '}
              {a}
            </li>
          ))}
        </ul>
      )}

      <table className="malla-hoja__tabla">
        <caption>Materias por semestre</caption>
        <thead>
          <tr>
            <th scope="col">Sigla</th>
            <th scope="col">Materia</th>
            <th scope="col">Tipo</th>
            <th scope="col">Área y mención</th>
            <th scope="col">Prerrequisitos</th>
          </tr>
        </thead>
        {agruparColumnas(materias, semestres).map((g) => (
          <tbody key={g.clave}>
            <tr>
              <th colSpan={5} scope="rowgroup">
                {g.titulo}
              </th>
            </tr>
            {g.items.map((m) => (
              <tr key={m.clave}>
                <td>{siglaDe(m)}</td>
                <td>
                  {nombreDe(m)}
                  {m.porComprobar && ' (por comprobar)'}
                </td>
                <td>
                  {[m.electiva ? 'Electiva' : 'Obligatoria', m.grupoElectivo]
                    .filter(Boolean)
                    .join(' · ')}
                </td>
                <td>{[m.area, m.mencion].filter(Boolean).join(' · ') || '—'}</td>
                <td>{previos(m) || '—'}</td>
              </tr>
            ))}
          </tbody>
        ))}
      </table>
    </article>,
    document.body,
  );
}
