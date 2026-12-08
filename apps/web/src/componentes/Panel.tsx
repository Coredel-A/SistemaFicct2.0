import { useState, type ReactNode } from 'react';
import { cerrarSesion, tienePermiso, type Sesion } from '../api/autenticacion.ts';
import { ErrorApi } from '../api/cliente.ts';
import AdministracionCuentas from './AdministracionCuentas.tsx';

interface Props {
  sesion: Sesion;
  /** Indicador del estado de la API central. */
  estadoApi: ReactNode;
  onSesionCerrada: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

const HORA = new Intl.DateTimeFormat('es-BO', {
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
});

/** Vista de la sesión iniciada. Las acciones visibles dependen de los permisos de la sesión. */
export default function Panel({
  sesion,
  estadoApi,
  onSesionCerrada,
  onSesionTerminada,
}: Readonly<Props>) {
  const [cerrando, setCerrando] = useState(false);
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
      </header>

      <main id="contenido" className="contenido" tabIndex={-1}>
        <div className="encabezado-pagina">
          <h1>Inicio</h1>
          <p className="nota">
            Por seguridad, la sesión se cierra tras {minutosInactividad} minutos sin actividad
            {Number.isNaN(expira.getTime()) ? '' : ` y, como máximo, a las ${HORA.format(expira)}`}.
          </p>
        </div>

        {tienePermiso(sesion, 'ADMINISTRAR_CUENTAS') ? (
          <AdministracionCuentas sesion={sesion} onSesionTerminada={onSesionTerminada} />
        ) : (
          <section className="tarjeta tarjeta--vacia" aria-labelledby="titulo-perfil">
            <h2 id="titulo-perfil">Perfil {sesion.perfilDescripcion}</h2>
            <p>
              Su sesión está activa. Las funciones de su perfil se habilitarán en los próximos
              incrementos.
            </p>
          </section>
        )}
      </main>
    </div>
  );
}
