import { useState } from 'react';
import { claveAlerta, type Alerta, type RespuestaAlertas } from '../../api/alertas.ts';
import type { ErrorApi } from '../../api/cliente.ts';
import type { Estimaciones } from '../../api/reportes.ts';
import { fecha, fechaHora } from '../../formato.ts';
import { Campo, EstadoVacio } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import { useFiltrosUrl } from '../navegacion.tsx';
import { usePaginaLocal } from '../oferta/usePaginaLocal.ts';
import { Paginacion } from '../Paginacion.tsx';
import { ErrorConReintento } from '../reportes/comun.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useConsulta } from '../useConsulta.ts';
import { useNotificar } from '../useNotificar.ts';
import DetalleAlerta from './DetalleAlerta.tsx';
import { EtiquetaAlerta } from './EtiquetaAlerta.tsx';

interface Props {
  consultaEstimaciones: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const FILTRO_INICIAL = { estado: 'PENDIENTE', regla: '' };
const POR_PAGINA = 20;

/**
 * Alertas operativas (Incremento 7, MOD-15; RF-08, RF-29; CU-28; patrón P7). Consultivas: se revisan
 * y se deja constancia; el sistema no resuelve ni notifica. Sin prioridades ni colores por gravedad,
 * porque no hay un criterio aprobado: van de la más antigua a la más reciente.
 */
export default function ModuloAlertas({
  consultaEstimaciones,
  onSesionTerminada,
}: Readonly<Props>) {
  const {
    datos: r,
    error,
    reintentar,
  } = useConsulta<RespuestaAlertas>('/api/alertas', onSesionTerminada);
  const [filtro, actualizar] = useFiltrosUrl('alertas', FILTRO_INICIAL);
  const [abierta, setAbierta] = useState<Alerta>();
  const notificar = useNotificar();

  const visibles = r?.alertas.filter(
    (a) =>
      (filtro.estado === 'TODAS' || a.estado === filtro.estado) &&
      (!filtro.regla || a.regla === filtro.regla),
  );
  const { resultado, irA } = usePaginaLocal(
    visibles ?? [],
    POR_PAGINA,
    `${filtro.estado}|${filtro.regla}`,
  );

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Alertas"
        descripcion={
          r?.aviso ?? 'Hechos registrados que conviene revisar. El sistema informa; no decide.'
        }
      />
      <div className="barra-filtros" role="group" aria-label="Filtrar alertas">
        <div className="barra-filtros__fila">
          <Campo id="alertas-estado" etiqueta="Situación">
            <select
              id="alertas-estado"
              value={filtro.estado}
              onChange={(e) => actualizar({ estado: e.target.value })}
            >
              <option value="PENDIENTE">Pendientes</option>
              <option value="ATENDIDA">Atendidas</option>
              <option value="TODAS">Todas</option>
            </select>
          </Campo>
          <Campo id="alertas-regla" etiqueta="Regla">
            <select
              id="alertas-regla"
              value={filtro.regla}
              onChange={(e) => actualizar({ regla: e.target.value })}
            >
              <option value="">Todas</option>
              {r?.reglas.map((x) => (
                <option key={x.regla} value={x.regla}>
                  {x.nombre}
                </option>
              ))}
            </select>
          </Campo>
        </div>
      </div>

      {error && <ErrorConReintento mensaje={error} onReintentar={reintentar} />}

      <TablaDatos
        titulo="Alertas"
        total={visibles?.length}
        filas={r && resultado.elementos}
        error={Boolean(error)}
        clave={claveAlerta}
        vacio={
          filtro.estado === 'PENDIENTE' ? (
            <EstadoVacio titulo="Sin alertas pendientes" icono="correcto">
              Se revisaron las reglas y ninguna tiene algo por atender.
            </EstadoVacio>
          ) : (
            <EstadoVacio titulo="Sin alertas">No hay alertas con esos filtros.</EstadoVacio>
          )
        }
        columnas={[
          {
            titulo: 'Alerta',
            celda: (a) => (
              <>
                <button
                  type="button"
                  className="enlace celda-principal"
                  onClick={() => setAbierta(a)}
                >
                  {a.titulo}
                </button>
                <span className="celda-secundaria">{a.motivo}</span>
              </>
            ),
          },
          { titulo: 'Desde', celda: (a) => fecha(a.desde) },
          {
            titulo: 'Periodo y fuente',
            celda: (a) => (
              <>
                {a.periodo}
                <span className="celda-secundaria">{a.fuente}</span>
              </>
            ),
          },
          { titulo: 'Situación', celda: (a) => <EtiquetaAlerta estado={a.estado} /> },
        ]}
        pie={r && <Paginacion resultado={resultado} onCambiar={irA} />}
      />

      {r && (
        <section className="tarjeta" aria-labelledby="titulo-reglas">
          <h2 id="titulo-reglas">Qué se revisa</h2>
          <ul className="alerta__factores">
            {r.reglas.map((x) => (
              <li key={x.regla}>
                <strong>{x.nombre}:</strong> {x.descripcion}
              </li>
            ))}
          </ul>
          <p className="nota nota--pequena">Calculado el {fechaHora(r.calculadoEn)}.</p>
        </section>
      )}
      {consultaEstimaciones && <EstadoEstimaciones onSesionTerminada={onSesionTerminada} />}

      {abierta && r && (
        <DetalleAlerta
          alerta={abierta}
          calculadoEn={r.calculadoEn}
          onAtendida={(a) => {
            setAbierta(undefined);
            reintentar();
            notificar(
              a.estado === 'ATENDIDA'
                ? 'Atención registrada. La alerta pasó a atendidas.'
                : 'La alerta volvió a pendientes.',
            );
          }}
          onNoVigente={reintentar}
          onCerrar={() => setAbierta(undefined)}
          onSesionTerminada={onSesionTerminada}
        />
      )}
    </div>
  );
}

/** Por qué no hay estimaciones de demanda (RF-30, CU-29): qué datos hay y cuáles faltan. */
function EstadoEstimaciones({
  onSesionTerminada,
}: Readonly<{ onSesionTerminada: (error: ErrorApi) => void }>) {
  const { datos, error, reintentar } = useConsulta<Estimaciones>(
    '/api/reportes/estimaciones',
    onSesionTerminada,
  );
  return (
    <section className="tarjeta" aria-labelledby="titulo-estimaciones">
      <h2 id="titulo-estimaciones">Estimaciones de demanda: no disponibles</h2>
      {error && <ErrorConReintento mensaje={error} onReintentar={reintentar} />}
      {datos && (
        <>
          <p>{datos.motivo}</p>
          <dl className="estimaciones">
            {datos.datos.map((d) => (
              <div key={d.nombre}>
                <dt>{d.nombre}</dt>
                <dd>Hoy: {d.registrado}</dd>
                <dd>Falta: {d.falta}</dd>
              </div>
            ))}
          </dl>
        </>
      )}
    </section>
  );
}
