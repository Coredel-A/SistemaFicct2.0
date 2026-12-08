import type { ApiHealth } from '../apiHealth.ts';

const ETIQUETAS: Record<ApiHealth, string> = {
  cargando: 'Verificando…',
  disponible: 'Disponible',
  'no-disponible': 'No disponible',
};

interface Props {
  health: ApiHealth;
  /** Variante sobre fondo oscuro (barra superior). */
  invertido?: boolean;
}

/** Indicador del health check público de la API central. Refleja el resultado real, sin suavizarlo. */
export default function EstadoApi({ health, invertido = false }: Readonly<Props>) {
  return (
    <p
      role="status"
      className={`estado-api${invertido ? ' estado-api--invertido' : ''}`}
      data-estado={health}
    >
      <span className="estado-api__punto" aria-hidden="true" />
      API central: <strong>{ETIQUETAS[health]}</strong>
    </p>
  );
}
