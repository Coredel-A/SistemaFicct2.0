import { useId } from 'react';
import { Link } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  rutaReporte,
  type Area,
  type Cifra,
  type Filtros,
  type Reporte,
} from '../../api/reportes.ts';
import { EstadoVacio } from '../comunes.tsx';
import { GraficoBarras, GraficoColumnas, type Serie } from '../poa/graficos.tsx';
import { useConsulta } from '../useConsulta.ts';
import { Avisos, EnlaceReporte, ErrorConReintento, Origen } from './comun.tsx';
import { valorDe } from './valorDe.ts';

/** Cifras que van en el tablero; el resto está en el reporte. */
const EN_TABLERO: Record<Area, string[]> = {
  CORRESPONDENCIA: ['registrados', 'sinRespuesta', 'seguimientoVencido'],
  TRAMITES: ['solicitudes', 'sinResultado', 'derivaciones'],
  OFERTA: ['grupos', 'materias', 'capacidad'],
  POA: ['avance', 'conAvance', 'actividades', 'total', 'ejecutado'],
  EVENTOS: ['eventos', 'asistentes'],
  ALERTAS: ['pendientes', 'atendidas'],
};

const MESES = 'ene feb mar abr may jun jul ago sep oct nov dic'.split(' ');
/** Con más columnas, las etiquetas no se leen: queda la tabla del reporte. */
const MAXIMO_COLUMNAS = 12;

const entero = (v: number) => String(v);

interface Props {
  area: Area;
  titulo: string;
  filtros: Filtros;
  onSesionTerminada: (error: ErrorApi) => void;
}

/** Resumen de un área en el tablero. Carga, falla y se reintenta sin afectar a las demás. */
export default function TarjetaArea({ area, titulo, filtros, onSesionTerminada }: Readonly<Props>) {
  const id = useId();
  const {
    datos: r,
    error,
    cargando,
    reintentar,
  } = useConsulta<Reporte>(rutaReporte(area, filtros), onSesionTerminada);

  return (
    <section
      className={`tarjeta area${area === 'ALERTAS' ? ' area--ancha' : ''}`}
      aria-labelledby={id}
      aria-busy={cargando}
    >
      <div className="tarjeta__cabecera">
        <h2 id={id}>{titulo}</h2>
        <EnlaceReporte area={area} titulo={titulo} />
      </div>
      {cargando && (
        <p role="status" className="cargando">
          <span className="indicador-carga" aria-hidden="true" />
          Cargando…
        </p>
      )}
      {error && <ErrorConReintento mensaje={error} onReintentar={reintentar} />}
      {r && (
        <>
          {r.sinRegistros ? (
            <EstadoVacio titulo="Sin registros en el periodo">
              No hay datos con qué calcular las cifras.
            </EstadoVacio>
          ) : (
            <>
              <Avisos avisos={r.avisos} />
              <dl className="cifras">
                {r.cifras
                  .filter((c) => EN_TABLERO[area].includes(c.clave))
                  .map((c) => (
                    <div key={c.clave}>
                      <dt>{c.nombre}</dt>
                      <dd className={claseValor(c)}>{valorDe(c.valor, c.unidad)}</dd>
                      {c.detalle && <dd className="nota nota--pequena">{c.detalle}</dd>}
                    </div>
                  ))}
              </dl>
              {area === 'ALERTAS' ? <PorRegla reporte={r} /> : <Grafico reporte={r} />}
            </>
          )}
          <Origen reporte={r} />
        </>
      )}
    </section>
  );
}

function PorRegla({ reporte }: Readonly<{ reporte: Reporte }>) {
  return (
    <>
      <ul className="area__reglas" aria-label="Alertas pendientes por regla">
        {reporte.tablas[0]?.filas.map((f) => (
          <li key={f.nombre}>
            <span>{f.nombre}</span>
            <strong>{valorDe(f.valores[0] ?? null, 'CANTIDAD')}</strong>
          </li>
        ))}
      </ul>
      <p>
        <Link to="/alertas">Revisar alertas</Link>
      </p>
    </>
  );
}

function claseValor(c: Cifra) {
  if (c.valor === null) return 'cifras__ausente';
  return c.unidad === 'BOLIVIANOS' ? 'cifras__monto' : undefined;
}

/** El gráfico de cada área, si tiene algo que comparar. Su tabla está en el reporte. */
function Grafico({ reporte: { area, tablas } }: Readonly<{ reporte: Reporte }>) {
  const id = useId();
  const tabla = tablas[0];
  if (!tabla || tabla.filas.length < 2) return null;
  const barras = area === 'TRAMITES' || area === 'POA';
  if (!barras && tabla.filas.length > MAXIMO_COLUMNAS) {
    return (
      <p className="nota">
        El gráfico muestra hasta {MAXIMO_COLUMNAS} meses. El detalle completo está en el reporte.
      </p>
    );
  }
  const cuantas = area === 'CORRESPONDENCIA' ? 2 : 1;
  const series: Serie[] = tabla.columnas
    .slice(0, cuantas)
    .map((c, i) => ({ nombre: c.nombre, color: i === 0 ? 'uno' : 'dos' }));
  const valores = tabla.filas.map((f) => f.valores.slice(0, cuantas));
  // Cantidades enteras: el eje no baja de cuatro para no marcar fracciones.
  const tope = Math.max(...valores.flat().map((v) => v ?? 0)) <= 4 ? 4 : undefined;
  const titulo = area === 'OFERTA' ? 'Grupos por semestre' : tabla.titulo;
  return (
    <div className="area__grafico" aria-labelledby={id} role="group">
      <h3 id={id}>{titulo}</h3>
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
      {barras ? (
        <GraficoBarras
          etiqueta={titulo}
          filas={tabla.filas.map((f, i) => ({
            clave: f.nombre,
            nombre: f.nombre,
            valores: valores[i] ?? [],
            nota: valorDe(valores[i]?.[0] ?? null, 'CANTIDAD'),
          }))}
          series={series}
          formato={entero}
        />
      ) : (
        <GraficoColumnas
          etiqueta={titulo}
          grupos={tabla.filas.map((f, i) => ({
            clave: i,
            etiqueta: etiquetaCorta(f.nombre),
            valores: valores[i] ?? [],
          }))}
          series={series}
          formato={entero}
          formatoEje={entero}
          tope={tope}
        />
      )}
    </div>
  );
}

/** «03/2026» → «mar»; «Semestre 2» → «2.º». Con doce meses como máximo no se repiten. */
function etiquetaCorta(nombre: string): string {
  const mes = /^(\d\d)\/\d{4}$/.exec(nombre)?.[1];
  if (mes) return MESES[Number(mes) - 1] ?? nombre;
  const semestre = /^Semestre (\d+)$/.exec(nombre)?.[1];
  return semestre ? `${semestre}.º` : 'Otros';
}
