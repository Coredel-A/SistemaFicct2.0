/**
 * Cliente HTTP de la API central. Envía la cookie de sesión (HttpOnly, gestionada por el
 * navegador) y el token CSRF en la cabecera `X-XSRF-TOKEN` de las peticiones que modifican datos.
 */

export class ErrorApi extends Error {
  readonly estado: number;
  readonly codigo: string;
  readonly detalles: string[];

  constructor(estado: number, codigo: string, mensaje: string, detalles: string[] = []) {
    super(mensaje);
    this.name = 'ErrorApi';
    this.estado = estado;
    this.codigo = codigo;
    this.detalles = detalles;
  }

  /** La sesión no existe o terminó (inactividad, duración máxima o cuenta desactivada). */
  get esSesionTerminada(): boolean {
    return this.estado === 401;
  }
}

interface CuerpoError {
  codigo?: string;
  mensaje?: string;
  detalles?: string[];
}

const COOKIE_CSRF = 'XSRF-TOKEN';

function leerCookie(nombre: string): string | undefined {
  return document.cookie
    .split(';')
    .map((parte) => parte.trim())
    .find((parte) => parte.startsWith(`${nombre}=`))
    ?.slice(nombre.length + 1);
}

async function obtenerTokenCsrf(renovar = false): Promise<string> {
  let token = renovar ? undefined : leerCookie(COOKIE_CSRF);
  if (!token) {
    let respuesta: Response;
    try {
      respuesta = await fetch('/api/auth/csrf', { credentials: 'same-origin' });
    } catch {
      throw errorSinConexion();
    }
    if (!respuesta.ok) {
      throw new ErrorApi(
        respuesta.status,
        'CSRF_NO_DISPONIBLE',
        `No se pudo contactar con la API (HTTP ${respuesta.status}).`,
      );
    }
    token = leerCookie(COOKIE_CSRF);
  }
  if (!token) {
    throw new ErrorApi(
      0,
      'CSRF_NO_DISPONIBLE',
      'No se pudo preparar la solicitud. Recargue la página.',
    );
  }
  return decodeURIComponent(token);
}

type Metodo = 'GET' | 'POST' | 'PUT';

interface Opciones {
  metodo?: Metodo;
  cuerpo?: unknown;
}

export async function solicitar<T>(ruta: string, opciones: Opciones = {}): Promise<T> {
  const metodo = opciones.metodo ?? 'GET';

  const enviar = async (renovarCsrf: boolean): Promise<Response> => {
    const cabeceras: Record<string, string> = { Accept: 'application/json' };
    const esFormulario = opciones.cuerpo instanceof FormData;
    // Con FormData el navegador fija Content-Type (multipart con su separador).
    if (opciones.cuerpo !== undefined && !esFormulario) {
      cabeceras['Content-Type'] = 'application/json';
    }
    if (metodo !== 'GET') {
      cabeceras['X-XSRF-TOKEN'] = await obtenerTokenCsrf(renovarCsrf);
    }
    try {
      return await fetch(ruta, {
        method: metodo,
        headers: cabeceras,
        body:
          opciones.cuerpo === undefined
            ? undefined
            : esFormulario
              ? (opciones.cuerpo as FormData)
              : JSON.stringify(opciones.cuerpo),
        credentials: 'same-origin',
      });
    } catch {
      throw errorSinConexion();
    }
  };

  let respuesta = await enviar(false);
  let datos = await leerJson(respuesta);
  // El token CSRF rota al iniciar o cerrar sesión: se renueva y se reintenta una sola vez.
  if (metodo !== 'GET' && respuesta.status === 403 && datos?.codigo === 'CSRF_INVALIDO') {
    respuesta = await enviar(true);
    datos = await leerJson(respuesta);
  }

  if (!respuesta.ok) {
    throw new ErrorApi(
      respuesta.status,
      datos?.codigo ?? 'ERROR',
      // Sin cuerpo de la API (p. ej., el proxy de desarrollo no alcanzó el servidor): se informa el
      // código HTTP real en vez de un mensaje genérico.
      datos?.mensaje ?? `El servidor respondió con un error (HTTP ${respuesta.status}).`,
      datos?.detalles ?? [],
    );
  }
  return datos as T;
}

function errorSinConexion(): ErrorApi {
  return new ErrorApi(0, 'SIN_CONEXION', 'No se pudo conectar con el servidor.');
}

async function leerJson(
  respuesta: Response,
): Promise<(CuerpoError & Record<string, unknown>) | null> {
  if (respuesta.status === 204) {
    return null;
  }
  try {
    return (await respuesta.json()) as CuerpoError & Record<string, unknown>;
  } catch {
    return null;
  }
}
