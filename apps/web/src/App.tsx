import { useEffect, useState } from 'react';
import { fetchApiHealth, type ApiHealth } from './apiHealth.ts';

const healthLabel: Record<ApiHealth, string> = {
  cargando: 'Verificando…',
  disponible: 'Disponible',
  'no-disponible': 'No disponible',
};

/** Pantalla del esqueleto técnico (Incremento 0). No contiene funciones de negocio. */
export default function App() {
  const [health, setHealth] = useState<ApiHealth>('cargando');

  useEffect(() => {
    const controller = new AbortController();
    fetchApiHealth(controller.signal).then((result) => {
      if (!controller.signal.aborted) {
        setHealth(result);
      }
    });
    return () => controller.abort();
  }, []);

  return (
    <main className="app">
      <h1>Sistema de Gestión de la Dirección de Carrera</h1>
      <p>Ingeniería en Sistemas – FICCT</p>
      <section aria-labelledby="estado-titulo" className="estado">
        <h2 id="estado-titulo">Estado del sistema</h2>
        <p role="status">
          API central: <strong data-estado={health}>{healthLabel[health]}</strong>
        </p>
      </section>
    </main>
  );
}
