import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  obtenerReporte,
  type ActividadHistorica,
  type ReportePoa,
  type ResumenGestion,
} from '../../api/poa.ts';
import { monto, montoCorto, porcentaje } from '../../formato.ts';
import { EstadoVacio, Indicador } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useNavegacionModulo } from '../navegacion.tsx';
import TablaDatos, { type Columna } from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { conSigno, hallazgos, variacion } from './analisisPoa.ts';
import { GraficoBarras, GraficoColumnas, TarjetaGrafico, type Serie } from './graficos.tsx';
import { SIN_MONTOS } from './textos.ts';

const TOTAL: Serie = { nombre: 'Presupuesto total', color: 'uno' };
const EJECUTADO: Serie = { nombre: 'Ejecutado', color: 'dos' };

/**
 * Análisis del POA (RF-22, CU-22): qué trae la última gestión y cómo cambió frente a las
 * anteriores. Se arma con los datos que el Director comprobó al registrar cada documento.
 */
export default function ResumenPoa({
  puedeRegistrar,
  puedeVerMontos,
  onSesionTerminada,
}: Readonly<{
  puedeRegistrar: boolean;
  puedeVerMontos: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const { ir } = useNavegacionModulo();
  const [reporte, setReporte] = useState<ReportePoa>();
  const [periodo, setPeriodo] = useState(5);
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerReporte()
      .then((r) => vigente && setReporte(r))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  const todas = reporte?.gestiones ?? [];
  const gestiones = periodo === 0 ? todas : todas.slice(-periodo);

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="POA"
        descripcion="Planes Operativos Anuales recibidos por la Dirección: el presupuesto, las actividades y cómo cambian entre gestiones."
        acciones={
          puedeRegistrar && (
            <button type="button" className="boton boton--primario" onClick={() => ir('/nuevo')}>
              Registrar POA
            </button>
          )
        }
      />
      {!puedeVerMontos && <p className="nota">{SIN_MONTOS}</p>}
      <MensajeError error={error} />
      {todas.length > 5 && (
        <div className="campo poa-periodo">
          <label htmlFor="poa-periodo">Periodo</label>
          <select
            id="poa-periodo"
            value={periodo}
            onChange={(e) => setPeriodo(Number(e.target.value))}
          >
            <option value={5}>Últimas 5 gestiones</option>
            {todas.length > 10 && <option value={10}>Últimas 10 gestiones</option>}
            <option value={0}>Todas las gestiones ({todas.length})</option>
          </select>
        </div>
      )}
      {reporte && gestiones.length > 0 && <Analisis reporte={reporte} gestiones={gestiones} />}
      <Comparacion
        gestiones={reporte && [...gestiones].reverse()}
        error={Boolean(error)}
        conMontos={puedeVerMontos}
        puedeRegistrar={puedeRegistrar}
      />
      {reporte && gestiones.length > 1 && <Historia reporte={reporte} gestiones={gestiones} />}
    </div>
  );
}

function Analisis({
  reporte,
  gestiones,
}: Readonly<{ reporte: ReportePoa; gestiones: ResumenGestion[] }>) {
  const ultima = gestiones.at(-1)!;
  const previa = gestiones.at(-2);
  const conMontos = reporte.conMontos;
  const cambio = variacion(previa?.presupuestoTotal, ultima.presupuestoTotal);
  const hechos = hallazgos(reporte, gestiones);
  const conAvance = gestiones.some((g) => g.conAvance > 0);
  const series = conAvance ? [TOTAL, EJECUTADO] : [TOTAL];
  const periodo =
    gestiones.length === 1 ? `Gestión ${ultima.anio}` : `${gestiones[0]!.anio}–${ultima.anio}`;

  const partidas = reporte.partidas
    .map((p) => ({
      ...p,
      ahora: p.gestiones.find((g) => g.anio === ultima.anio)?.monto ?? null,
      antes: previa ? (p.gestiones.find((g) => g.anio === previa.anio)?.monto ?? null) : null,
    }))
    .filter((p) => p.ahora !== null || p.antes !== null)
    .sort((a, b) => (b.ahora ?? 0) - (a.ahora ?? 0));
  const partidasPrevias = previa && partidas.some((p) => p.antes !== null);

  return (
    <>
      <ul className="indicadores poa-indicadores" aria-label={`Gestión ${ultima.anio}`}>
        {conMontos && (
          <Indicador
            icono="documento"
            valor={monto(ultima.presupuestoTotal)}
            titulo={`presupuesto ${ultima.anio}`}
            detalle={previa && cambio !== null && `${conSigno(cambio)} frente a ${previa.anio}`}
          />
        )}
        <Indicador
          icono="materia"
          valor={ultima.actividades}
          titulo={`actividades en ${ultima.anio}`}
          detalle={previa && `${previa.actividades} en ${previa.anio}`}
        />
        {ultima.conAvance > 0 && (
          <>
            <Indicador
              icono="correcto"
              valor={ultima.cumplidas}
              titulo="cumplidas"
              detalle={`${ultima.enCurso} en curso · ${ultima.pendientes} ${ultima.pendientes === 1 ? 'pendiente' : 'pendientes'}`}
            />
            <Indicador
              icono="cambios"
              valor={porcentaje(conMontos ? ultima.porcentajeEjecucion : ultima.avancePromedio)}
              titulo={conMontos ? 'del presupuesto ejecutado' : 'de avance físico'}
              detalle={conMontos && `${porcentaje(ultima.avancePromedio)} de avance físico`}
            />
          </>
        )}
      </ul>

      {hechos.length > 0 && (
        <section className="tarjeta" aria-labelledby="titulo-hallazgos">
          <h2 id="titulo-hallazgos">Lo más destacado</h2>
          <ul className="poa-hallazgos">
            {hechos.map((h) => (
              <li key={h.clave}>
                <strong>{h.titulo}</strong>
                <span>{h.detalle}</span>
              </li>
            ))}
          </ul>
        </section>
      )}

      <div className="poa-graficos">
        {conMontos && (
          <TarjetaGrafico
            titulo="Presupuesto por gestión"
            descripcion={`${periodo}, en bolivianos. Fuente: POA registrados${conAvance ? ' y sus avances' : ''}.`}
            series={series}
          >
            <GraficoColumnas
              etiqueta="Presupuesto por gestión"
              series={series}
              formato={monto}
              formatoEje={montoCorto}
              grupos={gestiones.map((g) => ({
                clave: g.anio,
                etiqueta: String(g.anio),
                valores: [g.presupuestoTotal, g.conAvance > 0 ? g.montoEjecutado : null],
              }))}
            />
          </TarjetaGrafico>
        )}
        {conAvance && (
          <TarjetaGrafico
            titulo="Avance físico promedio"
            descripcion={`${periodo}, promedio de las actividades según su último avance registrado.`}
            series={[{ nombre: 'Avance físico', color: 'uno' }]}
          >
            <GraficoColumnas
              etiqueta="Avance físico promedio por gestión"
              series={[{ nombre: 'Avance físico', color: 'uno' }]}
              formato={porcentaje}
              formatoEje={(v) => `${Math.round(v)} %`}
              tope={100}
              grupos={gestiones.map((g) => ({
                clave: g.anio,
                etiqueta: String(g.anio),
                valores: [g.conAvance > 0 ? g.avancePromedio : null],
              }))}
            />
          </TarjetaGrafico>
        )}
        {partidas.length > 0 && (
          <TarjetaGrafico
            titulo="En qué se gasta"
            descripcion={`Presupuesto por partida de gasto en ${ultima.anio}${partidasPrevias ? ` y ${previa.anio}` : ''}.`}
            series={[
              { nombre: String(ultima.anio), color: 'uno' },
              ...(partidasPrevias
                ? [{ nombre: String(previa.anio), color: 'previa' } satisfies Serie]
                : []),
            ]}
          >
            <GraficoBarras
              etiqueta="Presupuesto por partida"
              formato={monto}
              series={[
                { nombre: String(ultima.anio), color: 'uno' },
                ...(partidasPrevias
                  ? [{ nombre: String(previa.anio), color: 'previa' } satisfies Serie]
                  : []),
              ]}
              filas={partidas.map((p) => ({
                clave: `${p.codigo}-${p.descripcion}`,
                nombre: p.codigo ? `${p.codigo} · ${p.descripcion}` : p.descripcion,
                valores: [p.ahora, p.antes],
                nota: monto(p.ahora),
              }))}
            />
          </TarjetaGrafico>
        )}
      </div>
    </>
  );
}

function Comparacion({
  gestiones,
  error,
  conMontos,
  puedeRegistrar,
}: Readonly<{
  gestiones: ResumenGestion[] | undefined;
  error: boolean;
  conMontos: boolean;
  puedeRegistrar: boolean;
}>) {
  const { ruta } = useNavegacionModulo();
  const siHayAvance = (g: ResumenGestion, texto: string) => (g.conAvance > 0 ? texto : '—');
  const columnas: Columna<ResumenGestion>[] = [
    { titulo: 'Gestión', celda: (g) => <Link to={ruta(`/${g.id}`)}>POA {g.anio}</Link> },
    { titulo: 'Actividades', celda: (g) => g.actividades, clase: 'tabla__numero' },
    {
      titulo: 'Cumplidas',
      celda: (g) => siHayAvance(g, String(g.cumplidas)),
      clase: 'tabla__numero',
    },
    {
      titulo: 'Avance físico',
      celda: (g) => siHayAvance(g, porcentaje(g.avancePromedio)),
      clase: 'tabla__numero',
    },
  ];
  if (conMontos) {
    columnas.push(
      { titulo: 'Presupuesto', celda: (g) => monto(g.presupuestoTotal), clase: 'tabla__numero' },
      {
        titulo: 'Ejecutado',
        celda: (g) => siHayAvance(g, monto(g.montoEjecutado)),
        clase: 'tabla__numero',
      },
      {
        titulo: 'Ejecución',
        celda: (g) => siHayAvance(g, porcentaje(g.porcentajeEjecucion)),
        clase: 'tabla__numero',
      },
      {
        titulo: 'Documentos',
        celda: (g) =>
          [g.firmado && 'Firmado', g.digital && 'Digital'].filter(Boolean).join(' y ') || '—',
      },
    );
  }
  return (
    <TablaDatos
      titulo="Comparación por gestión"
      total={gestiones?.length}
      filas={gestiones}
      error={error}
      clave={(g) => g.id}
      vacio={
        <EstadoVacio titulo="Sin POA registrados" icono="documento">
          {puedeRegistrar
            ? 'Suba el POA de una gestión: el sistema lee sus datos y usted los comprueba.'
            : 'El Director aún no registró ningún POA.'}
        </EstadoVacio>
      }
      columnas={columnas}
    />
  );
}

/** Cada actividad a lo largo de los años: presupuesto para el Director y avance para los demás. */
function Historia({
  reporte,
  gestiones,
}: Readonly<{ reporte: ReportePoa; gestiones: ResumenGestion[] }>) {
  const anios = gestiones.map((g) => g.anio);
  const filas = reporte.actividades.filter((a) => a.gestiones.some((g) => anios.includes(g.anio)));
  const columnas: Columna<ActividadHistorica>[] = [
    { titulo: 'Actividad', celda: (a) => <span className="celda-principal">{a.descripcion}</span> },
    ...anios.map((anio) => ({
      titulo: String(anio),
      clase: 'tabla__numero',
      celda: (a: ActividadHistorica) => {
        const g = a.gestiones.find((x) => x.anio === anio);
        if (!g) return '—';
        const avance = g.avance === null ? 'Sin avance' : porcentaje(g.avance);
        return reporte.conMontos ? (
          <>
            <span className="celda-principal">{monto(g.presupuesto)}</span>
            {g.avance !== null && <span className="celda-secundaria">{avance} de avance</span>}
          </>
        ) : (
          avance
        );
      },
    })),
  ];
  return (
    <>
      <TablaDatos
        titulo="Actividades a lo largo de los años"
        total={filas.length}
        filas={filas}
        clave={(a) => a.descripcion}
        vacio="Sin actividades."
        columnas={columnas}
      />
      <p className="nota">
        Una actividad se reconoce en otra gestión si su nombre es el mismo. Si el POA la escribió de
        otra forma, aparece en otra fila.
      </p>
    </>
  );
}
