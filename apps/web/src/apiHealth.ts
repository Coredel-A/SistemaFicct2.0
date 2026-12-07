export type ApiHealth = 'cargando' | 'disponible' | 'no-disponible';

/** Consulta el health check público de la API central. Nunca lanza: cualquier fallo es "no-disponible". */
export async function fetchApiHealth(signal?: AbortSignal): Promise<ApiHealth> {
  try {
    const response = await fetch('/actuator/health', {
      headers: { Accept: 'application/json' },
      signal,
    });
    if (!response.ok) {
      return 'no-disponible';
    }
    const body: unknown = await response.json();
    const status =
      typeof body === 'object' && body !== null && 'status' in body ? body.status : undefined;
    return status === 'UP' ? 'disponible' : 'no-disponible';
  } catch {
    return 'no-disponible';
  }
}
