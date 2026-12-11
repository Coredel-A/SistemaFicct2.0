import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { createBrowserRouter, RouterProvider } from 'react-router';
import { fetchApiHealth, type ApiHealth } from './apiHealth.ts';
import { obtenerSesion, type Sesion } from './api/autenticacion.ts';
import type { ErrorApi } from './api/cliente.ts';
import EstadoApi from './componentes/EstadoApi.tsx';
import InicioSesion from './componentes/InicioSesion.tsx';
import Panel from './componentes/Panel.tsx';

/** Cada cuánto se vuelve a consultar el health check (también al volver a la pestaña). */
const INTERVALO_HEALTH_MS = 30_000;

type Estado =
  | { tipo: 'cargando' }
  | { tipo: 'anonimo'; aviso?: string }
  | { tipo: 'autenticado'; sesion: Sesion };

interface DatosPanel {
  sesion: Sesion;
  estadoApi: ReactNode;
  onSesionCerrada: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

/** La sesión llega al panel por contexto: las rutas se crean una sola vez. */
const ContextoPanel = createContext<DatosPanel | null>(null);

function PanelConSesion() {
  const datos = useContext(ContextoPanel);
  return datos ? <Panel {...datos} /> : null;
}

/**
 * Cada sección y registro tiene su dirección (ADR-014): recargar o compartir el enlace conserva la
 * pantalla. Sin sesión se muestra el inicio de sesión y, al entrar, se vuelve a esa dirección.
 */
function crearRutas() {
  return createBrowserRouter([{ path: '*', element: <PanelConSesion /> }]);
}

export default function App() {
  const [health, setHealth] = useState<ApiHealth>('cargando');
  const [estado, setEstado] = useState<Estado>({ tipo: 'cargando' });
  const [rutas] = useState(crearRutas);

  useEffect(() => {
    const controller = new AbortController();
    const consultar = () => {
      fetchApiHealth(controller.signal).then((result) => {
        if (!controller.signal.aborted) {
          setHealth(result);
        }
      });
    };
    const alVolver = () => {
      if (document.visibilityState === 'visible') consultar();
    };
    consultar();
    const intervalo = window.setInterval(consultar, INTERVALO_HEALTH_MS);
    document.addEventListener('visibilitychange', alVolver);
    return () => {
      controller.abort();
      window.clearInterval(intervalo);
      document.removeEventListener('visibilitychange', alVolver);
    };
  }, []);

  useEffect(() => {
    let vigente = true;
    obtenerSesion()
      .then((sesion) => {
        if (vigente) setEstado(sesion ? { tipo: 'autenticado', sesion } : { tipo: 'anonimo' });
      })
      .catch(() => {
        // Sin API no hay sesión que recuperar; el indicador de estado muestra el problema.
        if (vigente) setEstado({ tipo: 'anonimo' });
      });
    return () => {
      vigente = false;
    };
  }, []);

  const sesionTerminada = useCallback((error: ErrorApi) => {
    setEstado({ tipo: 'anonimo', aviso: error.message });
  }, []);
  const sesionCerrada = useCallback(() => {
    setEstado({ tipo: 'anonimo', aviso: 'Sesión cerrada.' });
  }, []);

  const estadoApi = (invertido?: boolean) => <EstadoApi health={health} invertido={invertido} />;

  if (estado.tipo === 'autenticado') {
    return (
      <ContextoPanel.Provider
        value={{
          sesion: estado.sesion,
          estadoApi: estadoApi(true),
          onSesionCerrada: sesionCerrada,
          onSesionTerminada: sesionTerminada,
        }}
      >
        <RouterProvider router={rutas} />
      </ContextoPanel.Provider>
    );
  }

  return (
    <main className="acceso">
      <div className="acceso__contenedor">
        <header className="marca marca--acceso">
          <span className="marca__sigla">FICCT · UAGRM</span>
          <span className="marca__nombre">Dirección de Carrera de Ingeniería en Sistemas</span>
        </header>

        {estado.tipo === 'cargando' ? (
          <section className="tarjeta tarjeta--acceso" aria-busy="true">
            <p role="status" className="cargando">
              <span className="indicador-carga" aria-hidden="true" />
              Cargando…
            </p>
            {estadoApi()}
          </section>
        ) : (
          <InicioSesion
            aviso={estado.aviso}
            estadoApi={estadoApi()}
            onSesionIniciada={(sesion) => setEstado({ tipo: 'autenticado', sesion })}
          />
        )}

        <p className="acceso__pie">Sistema de uso interno de la Dirección de Carrera.</p>
      </div>
    </main>
  );
}
