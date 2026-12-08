import { useCallback, useEffect, useState } from 'react';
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

export default function App() {
  const [health, setHealth] = useState<ApiHealth>('cargando');
  const [estado, setEstado] = useState<Estado>({ tipo: 'cargando' });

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

  const estadoApi = (invertido?: boolean) => <EstadoApi health={health} invertido={invertido} />;

  if (estado.tipo === 'autenticado') {
    return (
      <Panel
        sesion={estado.sesion}
        estadoApi={estadoApi(true)}
        onSesionCerrada={() => setEstado({ tipo: 'anonimo', aviso: 'Sesión cerrada.' })}
        onSesionTerminada={sesionTerminada}
      />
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
