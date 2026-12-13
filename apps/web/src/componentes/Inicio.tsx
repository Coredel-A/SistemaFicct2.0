import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { obtenerAlertas } from '../api/alertas.ts';
import { tienePermiso, type Sesion } from '../api/autenticacion.ts';
import { ErrorApi } from '../api/cliente.ts';
import { listarCoberturas } from '../api/cobertura.ts';
import {
  alertasCorrespondencia,
  buscarCorrespondencia,
  type ResumenCorrespondencia,
} from '../api/correspondencia.ts';
import { fecha } from '../formato.ts';
import { EstadoVacio, Indicador } from './comunes.tsx';
import EtiquetaResponsable from './correspondencia/EtiquetaResponsable.tsx';
import EncabezadoPagina from './EncabezadoPagina.tsx';

const HORA = new Intl.DateTimeFormat('es-BO', {
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
});

interface Props {
  sesion: Sesion;
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Inicio (patrón P5): lo que requiere atención, según los permisos de la sesión. Solo usa datos
 * que la API ya entrega; no calcula prioridades nuevas.
 */
export default function Inicio({ sesion, onSesionTerminada }: Readonly<Props>) {
  const correspondencia = tienePermiso(sesion, 'CONSULTAR_CORRESPONDENCIA');
  const cobertura = tienePermiso(sesion, 'CONSULTAR_COBERTURA');
  const alertas = tienePermiso(sesion, 'CONSULTAR_ALERTAS');
  const [pendientes, setPendientes] = useState<number>();
  const [sinRespuesta, setSinRespuesta] = useState<number>();
  const [porCubrir, setPorCubrir] = useState<number>();
  const [vencidos, setVencidos] = useState<number>();
  const minutos = Math.round(sesion.inactividadMaximaSegundos / 60);
  const expira = new Date(sesion.expiraComoMaximoEn);

  useEffect(() => {
    let vigente = true;
    const ignorar = (e: unknown) => {
      if (vigente && e instanceof ErrorApi && e.esSesionTerminada) onSesionTerminada(e);
    };
    if (alertas) {
      obtenerAlertas()
        .then(
          (r) => vigente && setPendientes(r.alertas.filter((a) => a.estado === 'PENDIENTE').length),
        )
        .catch(ignorar);
    }
    if (correspondencia) {
      buscarCorrespondencia({ soloSinRespuesta: true, pagina: 0, tamano: 1 })
        .then((p) => vigente && setSinRespuesta(p.total))
        .catch(ignorar);
    }
    if (cobertura) {
      listarCoberturas('POR_CUBRIR', 0)
        .then((p) => vigente && setPorCubrir(p.total))
        .catch(ignorar);
    }
    return () => {
      vigente = false;
    };
  }, [alertas, correspondencia, cobertura, onSesionTerminada]);

  const hayIndicadores = alertas || correspondencia || cobertura;

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Inicio"
        descripcion={`Hola, ${sesion.nombreCompleto}. Por seguridad, la sesión se cierra tras ${minutos} minutos sin actividad${
          Number.isNaN(expira.getTime()) ? '' : ` y, como máximo, a las ${HORA.format(expira)}`
        }.`}
      />
      {hayIndicadores ? (
        <>
          <ul className="indicadores" aria-label="Pendientes">
            {alertas && (
              <Indicador
                icono="alerta"
                valor={pendientes ?? '…'}
                titulo="Alertas por atender"
                tono={pendientes ? 'aviso' : undefined}
                ruta="/alertas"
              />
            )}
            {correspondencia && (
              <Indicador
                icono="alerta"
                valor={vencidos ?? '…'}
                titulo="Oficios con seguimiento vencido"
                tono={vencidos ? 'aviso' : 'bien'}
                ruta="/correspondencia?soloAlertas=si"
              />
            )}
            {correspondencia && (
              <Indicador
                icono="documento"
                valor={sinRespuesta ?? '…'}
                titulo="Oficios sin respuesta registrada"
                ruta="/correspondencia?soloSinRespuesta=si"
              />
            )}
            {cobertura && (
              <Indicador
                icono="docente"
                valor={porCubrir ?? '…'}
                titulo="Casos de cobertura por cubrir"
                tono={porCubrir ? 'aviso' : undefined}
                ruta="/cobertura?estado=POR_CUBRIR"
              />
            )}
          </ul>
          {correspondencia && (
            <AlertasCorrespondencia
              usuarioId={sesion.id}
              onCantidad={setVencidos}
              onSesionTerminada={onSesionTerminada}
            />
          )}
        </>
      ) : (
        <section className="tarjeta" aria-labelledby="titulo-perfil">
          <h2 id="titulo-perfil">Perfil {sesion.perfilDescripcion}</h2>
          <p>Su sesión está activa. No tiene secciones habilitadas por ahora.</p>
        </section>
      )}
    </div>
  );
}

/**
 * Bandeja compartida de avisos (RF-08): oficios no anulados con fecha de seguimiento alcanzada y
 * sin respuesta. Identifica los asignados a la persona en sesión y permite ver solo esos.
 */
function AlertasCorrespondencia({
  usuarioId,
  onCantidad,
  onSesionTerminada,
}: Readonly<{
  usuarioId: number;
  onCantidad: (n: number) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [alertas, setAlertas] = useState<ResumenCorrespondencia[]>();
  const [error, setError] = useState<string>();
  const [soloMias, setSoloMias] = useState(false);

  useEffect(() => {
    let vigente = true;
    alertasCorrespondencia(soloMias)
      .then((lista) => {
        if (!vigente) return;
        setAlertas(lista);
        if (!soloMias) onCantidad(lista.length);
      })
      .catch((e: unknown) => {
        if (!vigente) return;
        if (e instanceof ErrorApi && e.esSesionTerminada) onSesionTerminada(e);
        else setError(e instanceof ErrorApi ? e.message : 'No se pudieron cargar las alertas.');
      });
    return () => {
      vigente = false;
    };
  }, [onCantidad, onSesionTerminada, soloMias]);

  return (
    <section className="tarjeta tarjeta--lista" aria-labelledby="titulo-resumen-alertas">
      <div className="tarjeta__cabecera">
        <h2 id="titulo-resumen-alertas">Seguimiento de correspondencia</h2>
        <label className="casilla">
          <input
            type="checkbox"
            checked={soloMias}
            onChange={(e) => {
              setAlertas(undefined);
              setSoloMias(e.target.checked);
            }}
          />
          Solo asignados a mí
        </label>
      </div>
      {error && (
        <p role="alert" className="mensaje mensaje--error">
          {error}
        </p>
      )}
      {!error && alertas === undefined && <p className="nota">Cargando alertas…</p>}
      {alertas?.length === 0 && (
        <EstadoVacio titulo="Sin avisos pendientes" icono="correcto">
          {soloMias
            ? 'No hay avisos asignados a usted.'
            : 'No hay oficios con fecha de seguimiento alcanzada sin respuesta.'}
        </EstadoVacio>
      )}
      {alertas && alertas.length > 0 && (
        <>
          <p className="nota">
            {alertas.length === 1
              ? 'Hay 1 oficio con fecha de seguimiento alcanzada y sin respuesta registrada.'
              : `Hay ${alertas.length} oficios con fecha de seguimiento alcanzada y sin respuesta registrada.`}
          </p>
          <ul className="lista-pendientes">
            {alertas.slice(0, 8).map((a) => (
              <li key={a.id}>
                <Link to={`/correspondencia/${a.id}`}>
                  N.º {a.id} · {a.asunto ?? a.referenciaExterna ?? 'Sin asunto'}
                </Link>
                <span className="nota nota--pequena">seguimiento: {fecha(a.fechaSeguimiento)}</span>
                <EtiquetaResponsable responsable={a.responsable} usuarioId={usuarioId} />
              </li>
            ))}
          </ul>
          {alertas.length > 8 && (
            <Link to="/correspondencia?soloAlertas=si">Ver los {alertas.length} avisos</Link>
          )}
        </>
      )}
    </section>
  );
}
