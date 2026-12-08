import { useEffect, useState, type ReactNode } from 'react';
import { cerrarSesion, tienePermiso, type Sesion } from '../api/autenticacion.ts';
import { ErrorApi } from '../api/cliente.ts';
import { alertasCorrespondencia, type ResumenCorrespondencia } from '../api/correspondencia.ts';
import { fecha } from '../formato.ts';
import AdministracionCuentas from './AdministracionCuentas.tsx';
import EtiquetaResponsable from './correspondencia/EtiquetaResponsable.tsx';
import ModuloCorrespondencia from './correspondencia/ModuloCorrespondencia.tsx';

interface Props {
  sesion: Sesion;
  /** Indicador del estado de la API central. */
  estadoApi: ReactNode;
  onSesionCerrada: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

type Seccion = 'inicio' | 'correspondencia' | 'cuentas';

const HORA = new Intl.DateTimeFormat('es-BO', {
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
});

/**
 * Vista de la sesión iniciada. Las secciones visibles dependen de los permisos de la sesión; la API
 * vuelve a autorizar cada operación.
 */
export default function Panel({
  sesion,
  estadoApi,
  onSesionCerrada,
  onSesionTerminada,
}: Readonly<Props>) {
  const [cerrando, setCerrando] = useState(false);
  const [seccion, setSeccion] = useState<Seccion>('inicio');
  const [abrirOficio, setAbrirOficio] = useState<number>();
  const puedeConsultar = tienePermiso(sesion, 'CONSULTAR_CORRESPONDENCIA');
  const puedeRegistrar = tienePermiso(sesion, 'REGISTRAR_CORRESPONDENCIA');
  const puedeCorregir = tienePermiso(sesion, 'CORREGIR_CORRESPONDENCIA');
  const puedeAnular = tienePermiso(sesion, 'ANULAR_CORRESPONDENCIA');
  const administraCuentas = tienePermiso(sesion, 'ADMINISTRAR_CUENTAS');
  const minutosInactividad = Math.round(sesion.inactividadMaximaSegundos / 60);
  const expira = new Date(sesion.expiraComoMaximoEn);

  async function salir() {
    setCerrando(true);
    try {
      await cerrarSesion();
    } catch {
      // Aunque falle la llamada, la interfaz vuelve al inicio; el servidor vence la sesión.
    } finally {
      onSesionCerrada();
    }
  }

  function ir(destino: Seccion, oficio?: number) {
    setAbrirOficio(oficio);
    setSeccion(destino);
  }

  const secciones: { id: Seccion; etiqueta: string; visible: boolean }[] = [
    { id: 'inicio', etiqueta: 'Inicio', visible: true },
    { id: 'correspondencia', etiqueta: 'Correspondencia', visible: puedeConsultar },
    { id: 'cuentas', etiqueta: 'Cuentas', visible: administraCuentas },
  ];

  return (
    <div className="pagina">
      <a className="saltar-contenido" href="#contenido">
        Saltar al contenido
      </a>
      <header className="barra">
        <div className="barra__interior">
          <div className="marca">
            <span className="marca__sigla">FICCT · UAGRM</span>
            <span className="marca__nombre">Dirección de Carrera de Ingeniería en Sistemas</span>
          </div>
          <div className="barra__acciones">
            {estadoApi}
            <section aria-label="Sesión" className="usuario">
              <p className="usuario__datos">
                <span className="usuario__nombre">{sesion.nombreCompleto}</span>
                <span className="usuario__perfil">{sesion.perfilDescripcion}</span>
              </p>
              <button
                type="button"
                className="boton boton--claro"
                onClick={salir}
                disabled={cerrando}
              >
                {cerrando ? 'Cerrando…' : 'Cerrar sesión'}
              </button>
            </section>
          </div>
        </div>
        <nav className="navegacion" aria-label="Secciones">
          <ul className="navegacion__lista">
            {secciones
              .filter((s) => s.visible)
              .map((s) => (
                <li key={s.id}>
                  <button
                    type="button"
                    className="navegacion__enlace"
                    aria-current={seccion === s.id ? 'page' : undefined}
                    onClick={() => ir(s.id)}
                  >
                    {s.etiqueta}
                  </button>
                </li>
              ))}
          </ul>
        </nav>
      </header>

      <main id="contenido" className="contenido" tabIndex={-1}>
        {seccion === 'inicio' && (
          <>
            <div className="encabezado-pagina">
              <h1>Inicio</h1>
              <p className="nota">
                Por seguridad, la sesión se cierra tras {minutosInactividad} minutos sin actividad
                {Number.isNaN(expira.getTime())
                  ? ''
                  : ` y, como máximo, a las ${HORA.format(expira)}`}
                .
              </p>
            </div>
            {puedeConsultar ? (
              <ResumenAlertas
                usuarioId={sesion.id}
                onAbrir={(id) => ir('correspondencia', id)}
                onVerCorrespondencia={() => ir('correspondencia')}
                onSesionTerminada={onSesionTerminada}
              />
            ) : (
              <section className="tarjeta tarjeta--vacia" aria-labelledby="titulo-perfil">
                <h2 id="titulo-perfil">Perfil {sesion.perfilDescripcion}</h2>
                <p>Su sesión está activa. No tiene secciones habilitadas por ahora.</p>
              </section>
            )}
          </>
        )}
        {seccion === 'correspondencia' && puedeConsultar && (
          <ModuloCorrespondencia
            key={abrirOficio ?? 'lista'}
            puedeRegistrar={puedeRegistrar}
            puedeCorregir={puedeCorregir}
            puedeAnular={puedeAnular}
            usuarioId={sesion.id}
            abrirId={abrirOficio}
            onSesionTerminada={onSesionTerminada}
          />
        )}
        {seccion === 'cuentas' && administraCuentas && (
          <AdministracionCuentas sesion={sesion} onSesionTerminada={onSesionTerminada} />
        )}
      </main>
    </div>
  );
}

/**
 * Bandeja compartida de avisos (RF-08): oficios no anulados con fecha de seguimiento alcanzada y
 * sin respuesta. Identifica los asignados a la persona en sesión y permite ver solo esos.
 */
function ResumenAlertas({
  usuarioId,
  onAbrir,
  onVerCorrespondencia,
  onSesionTerminada,
}: Readonly<{
  usuarioId: number;
  onAbrir: (id: number) => void;
  onVerCorrespondencia: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [alertas, setAlertas] = useState<ResumenCorrespondencia[]>();
  const [error, setError] = useState<string>();
  const [soloMias, setSoloMias] = useState(false);

  useEffect(() => {
    let vigente = true;
    alertasCorrespondencia(soloMias)
      .then((lista) => {
        if (vigente) setAlertas(lista);
      })
      .catch((e: unknown) => {
        if (!vigente) return;
        if (e instanceof ErrorApi && e.esSesionTerminada) onSesionTerminada(e);
        else setError(e instanceof ErrorApi ? e.message : 'No se pudieron cargar las alertas.');
      });
    return () => {
      vigente = false;
    };
  }, [onSesionTerminada, soloMias]);

  return (
    <section className="tarjeta" aria-labelledby="titulo-resumen-alertas">
      <div className="seccion__encabezado seccion__encabezado--acciones">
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
        <button type="button" className="boton boton--secundario" onClick={onVerCorrespondencia}>
          Ir a correspondencia
        </button>
      </div>
      {error && (
        <p role="alert" className="mensaje mensaje--error">
          {error}
        </p>
      )}
      {!error && alertas === undefined && <p className="nota">Cargando alertas…</p>}
      {alertas?.length === 0 && (
        <p className="nota">
          {soloMias
            ? 'No hay avisos asignados a usted.'
            : 'No hay oficios con fecha de seguimiento alcanzada sin respuesta.'}
        </p>
      )}
      {alertas && alertas.length > 0 && (
        <>
          <p className="mensaje mensaje--aviso">
            {alertas.length === 1
              ? 'Hay 1 oficio con fecha de seguimiento alcanzada y sin respuesta registrada.'
              : `Hay ${alertas.length} oficios con fecha de seguimiento alcanzada y sin respuesta registrada.`}
          </p>
          <ul className="lista-alertas">
            {alertas.slice(0, 8).map((a) => (
              <li key={a.id}>
                <button type="button" className="enlace" onClick={() => onAbrir(a.id)}>
                  N.º {a.id} · {a.asunto ?? a.referenciaExterna ?? 'Sin asunto'}
                </button>{' '}
                <span className="nota nota--pequena">seguimiento: {fecha(a.fechaSeguimiento)}</span>{' '}
                <EtiquetaResponsable responsable={a.responsable} usuarioId={usuarioId} />
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  );
}
