import { useState } from 'react';
import { Navigate, Route, Routes, useLocation, useNavigate, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  descargarCsv,
  FILTROS_INICIALES,
  rutaReporte,
  type Area,
  type Filtros,
  type Opciones,
  type Reporte,
} from '../../api/reportes.ts';
import { EstadoVacio } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import type { NombreIcono } from '../Icono.tsx';
import MensajeError from '../MensajeError.tsx';
import { useFiltrosUrl } from '../navegacion.tsx';
import Pestanas from '../Pestanas.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useConsulta } from '../useConsulta.ts';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import { Avisos, CamposFiltro, ErrorConReintento, Origen } from './comun.tsx';
import { valorDe } from './valorDe.ts';

interface Props {
  puedeExportar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const ICONO: Record<Area, NombreIcono> = {
  CORRESPONDENCIA: 'documento',
  TRAMITES: 'cambios',
  OFERTA: 'horario',
  POA: 'correcto',
  EVENTOS: 'grupo',
  ALERTAS: 'alerta',
};

/**
 * Reportes por área con su exportación (Incremento 7, MOD-16; RF-33, CU-30). Son las mismas cifras
 * del tablero, en tablas. Direcciones: `/reportes/:area`.
 */
export default function ModuloReportes(props: Readonly<Props>) {
  const {
    datos: opciones,
    error,
    reintentar,
  } = useConsulta<Opciones>('/api/reportes/opciones', props.onSesionTerminada);
  if (error) return <ErrorConReintento mensaje={error} onReintentar={reintentar} />;
  if (!opciones) return <p className="nota">Cargando…</p>;
  const primera = opciones.areas[0]?.area.toLowerCase();
  return (
    <Routes>
      {primera && <Route index element={<Navigate to={primera} replace />} />}
      <Route path=":area" element={<PaginaReporte opciones={opciones} {...props} />} />
    </Routes>
  );
}

function PaginaReporte({ opciones, ...props }: Readonly<Props & { opciones: Opciones }>) {
  const { area: valor } = useParams();
  const { search } = useLocation();
  const navegar = useNavigate();
  const [filtros, actualizar] = useFiltrosUrl('reportes', FILTROS_INICIALES);
  const actual = opciones.areas.find((a) => a.area.toLowerCase() === valor);
  if (!actual) {
    return (
      <EstadoVacio titulo="Este reporte no está disponible" icono="alerta">
        No existe o su perfil no tiene acceso.
      </EstadoVacio>
    );
  }
  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Reportes"
        descripcion="Cifras agregadas de lo registrado en el sistema. Lo exportado lleva el periodo y la fuente de cada cifra."
      />
      <Pestanas
        etiqueta="Áreas"
        pestanas={opciones.areas.map((a) => ({
          id: a.area.toLowerCase(),
          titulo: a.titulo,
          icono: ICONO[a.area],
        }))}
        activa={actual.area.toLowerCase()}
        onCambiar={(id) => navegar({ pathname: `/reportes/${id}`, search }, { replace: true })}
      >
        {actual.area !== 'ALERTAS' && (
          <CamposFiltro
            areas={[actual.area]}
            opciones={opciones}
            filtros={filtros}
            onCambiar={actualizar}
          />
        )}
        <Contenido area={actual.area} filtros={filtros} {...props} />
      </Pestanas>
    </div>
  );
}

function Contenido({
  area,
  filtros,
  puedeExportar,
  onSesionTerminada,
}: Readonly<Props & { area: Area; filtros: Filtros }>) {
  const {
    datos: r,
    error,
    reintentar,
  } = useConsulta<Reporte>(rutaReporte(area, filtros), onSesionTerminada);
  const { error: errorExportar, setError, manejar } = useManejoErrores(onSesionTerminada);
  const [exportando, setExportando] = useState(false);
  const notificar = useNotificar();

  async function exportar() {
    setExportando(true);
    setError(undefined);
    try {
      await descargarCsv(area, filtros);
      notificar('Reporte exportado.');
    } catch (e) {
      manejar(e);
    } finally {
      setExportando(false);
    }
  }

  if (error) return <ErrorConReintento mensaje={error} onReintentar={reintentar} />;
  if (!r) {
    return (
      <p role="status" className="cargando">
        <span className="indicador-carga" aria-hidden="true" />
        Cargando…
      </p>
    );
  }
  return (
    <div className="reporte">
      <section className="tarjeta" aria-labelledby="titulo-reporte">
        <div className="tarjeta__cabecera">
          <h2 id="titulo-reporte">{r.titulo}</h2>
          {puedeExportar && (
            <button
              type="button"
              className="boton boton--primario"
              disabled={r.sinRegistros || exportando}
              onClick={exportar}
            >
              {exportando ? 'Exportando…' : 'Exportar CSV'}
            </button>
          )}
        </div>
        <Origen reporte={r} />
        <MensajeError error={errorExportar} />
      </section>
      {r.sinRegistros ? (
        <EstadoVacio titulo="Sin registros en el periodo">
          No hay datos con qué calcular las cifras. Cambie el filtro para ver otro periodo.
        </EstadoVacio>
      ) : (
        <>
          <Avisos avisos={r.avisos} />
          <TablaDatos
            titulo="Resumen"
            filas={r.cifras}
            clave={(c) => c.clave}
            vacio="Sin cifras."
            columnas={[
              { titulo: 'Indicador', celda: (c) => c.nombre },
              { titulo: 'Valor', celda: (c) => valorDe(c.valor, c.unidad), clase: 'tabla__numero' },
              { titulo: 'Aclaración', celda: (c) => c.detalle ?? '—' },
            ]}
          />
          {r.tablas.map((t) => (
            <TablaDatos
              key={t.clave}
              titulo={t.titulo}
              filas={t.filas}
              clave={(f) => f.nombre}
              vacio="Sin datos."
              columnas={[
                { titulo: t.encabezado, celda: (f) => f.nombre },
                ...t.columnas.map((c, i) => ({
                  titulo: c.nombre,
                  celda: (f: (typeof t.filas)[number]) => valorDe(f.valores[i] ?? null, c.unidad),
                  clase: 'tabla__numero',
                })),
              ]}
            />
          ))}
        </>
      )}
      <ul className="nota reporte__limites" aria-label="Cómo leer estas cifras">
        {r.limitaciones.map((l) => (
          <li key={l}>{l}</li>
        ))}
      </ul>
    </div>
  );
}
