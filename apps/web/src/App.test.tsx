import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import App from './App.tsx';
import type { Perfil, Permiso, Sesion } from './api/autenticacion.ts';

interface Respuesta {
  status: number;
  body?: unknown;
}

type Ruta = (init: RequestInit | undefined) => Respuesta;

/** Simula la API por "MÉTODO ruta". Registra las llamadas para inspeccionarlas. */
function simularApi(rutas: Record<string, Ruta>) {
  const llamadas: { clave: string; init?: RequestInit }[] = [];
  const fn = vi.fn(async (url: string, init?: RequestInit) => {
    const clave = `${init?.method ?? 'GET'} ${url}`;
    llamadas.push({ clave, init });
    if (clave === 'GET /api/auth/csrf') {
      document.cookie = 'XSRF-TOKEN=token-de-prueba';
      return new Response(null, { status: 204 });
    }
    const ruta = rutas[clave];
    const { status, body } = ruta ? ruta(init) : { status: 404, body: { codigo: 'NO_SIMULADA' } };
    return new Response(body === undefined ? null : JSON.stringify(body), {
      status,
      headers: { 'Content-Type': 'application/json' },
    });
  });
  vi.stubGlobal('fetch', fn);
  return llamadas;
}

function sesion(perfil: Perfil): Sesion {
  const permisos: Permiso[] =
    perfil === 'DIRECTOR'
      ? ['CONSULTAR_SESION_PROPIA', 'ADMINISTRAR_CUENTAS']
      : ['CONSULTAR_SESION_PROPIA'];
  return {
    id: 1,
    nombreUsuario: `usuario-${perfil.toLowerCase()}`,
    nombreCompleto: `Persona ficticia ${perfil}`,
    perfil,
    perfilDescripcion: perfil,
    permisos,
    inactividadMaximaSegundos: 1800,
    expiraComoMaximoEn: '2026-12-08T08:00:00Z',
  };
}

const HEALTH_UP: Ruta = () => ({ status: 200, body: { status: 'UP' } });
const SIN_SESION: Ruta = () => ({
  status: 401,
  body: { codigo: 'NO_AUTENTICADO', mensaje: 'Debe iniciar sesión.' },
});

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Incremento 1: inicio y cierre de sesión', () => {
  it('sin sesión muestra el formulario de inicio y el estado de la API', async () => {
    simularApi({ 'GET /actuator/health': HEALTH_UP, 'GET /api/auth/sesion': SIN_SESION });

    render(<App />);

    expect(await screen.findByRole('form', { name: 'Inicio de sesión' })).toBeInTheDocument();
    expect(await screen.findByText('Disponible')).toBeInTheDocument();
  });

  it('inicia sesión enviando el token CSRF y muestra el panel', async () => {
    const llamadas = simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': SIN_SESION,
      'POST /api/auth/login': () => ({ status: 200, body: sesion('SECRETARIA') }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.type(await screen.findByLabelText('Nombre de usuario'), 'usuario-secretaria');
    await usuario.type(screen.getByLabelText('Contraseña'), 'contrasena-ficticia');
    await usuario.click(screen.getByRole('button', { name: 'Ingresar' }));

    expect(await screen.findByText('Persona ficticia SECRETARIA')).toBeInTheDocument();
    const login = llamadas.find((l) => l.clave === 'POST /api/auth/login');
    expect(new Headers(login?.init?.headers).get('X-XSRF-TOKEN')).toBe('token-de-prueba');
  });

  it('muestra el error de credenciales sin revelar detalles', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': SIN_SESION,
      'POST /api/auth/login': () => ({
        status: 401,
        body: { codigo: 'CREDENCIALES_INVALIDAS', mensaje: 'Usuario o contraseña incorrectos.' },
      }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.type(await screen.findByLabelText('Nombre de usuario'), 'alguien');
    await usuario.type(screen.getByLabelText('Contraseña'), 'incorrecta');
    await usuario.click(screen.getByRole('button', { name: 'Ingresar' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Usuario o contraseña incorrectos.');
    expect(screen.getByLabelText('Contraseña')).toHaveValue('');
  });

  it('cerrar sesión vuelve al formulario de inicio', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('COORDINACION') }),
      'POST /api/auth/logout': () => ({ status: 204 }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('button', { name: 'Cerrar sesión' }));

    expect(await screen.findByRole('form', { name: 'Inicio de sesión' })).toBeInTheDocument();
    expect(screen.getByText('Sesión cerrada.')).toBeInTheDocument();
  });
});

describe('Incremento 1: acciones según el perfil', () => {
  it.each<Perfil>(['COORDINACION', 'SECRETARIA'])(
    '%s no ve la administración de cuentas',
    async (perfil) => {
      simularApi({
        'GET /actuator/health': HEALTH_UP,
        'GET /api/auth/sesion': () => ({ status: 200, body: sesion(perfil) }),
      });

      render(<App />);

      expect(await screen.findByText(`Persona ficticia ${perfil}`)).toBeInTheDocument();
      expect(screen.queryByRole('heading', { name: 'Administración de cuentas' })).toBeNull();
    },
  );

  it('el Director ve las cuentas y crea una nueva', async () => {
    let cuentas = [
      {
        id: 1,
        nombreUsuario: 'usuario-director',
        nombreCompleto: 'Persona ficticia DIRECTOR',
        perfil: 'DIRECTOR',
        perfilDescripcion: 'Director de Carrera',
        activo: true,
        creadoEn: '2026-12-07T10:00:00Z',
        desactivadoEn: null,
      },
    ];
    const llamadas = simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('DIRECTOR') }),
      'GET /api/cuentas': () => ({ status: 200, body: cuentas }),
      'POST /api/cuentas': (init) => {
        const datos = JSON.parse(String(init?.body));
        const nueva = {
          ...datos,
          id: 2,
          perfilDescripcion: 'Secretaría/Auxiliar',
          activo: true,
          creadoEn: '2026-12-07T11:00:00Z',
          desactivadoEn: null,
        };
        delete nueva.contrasenaInicial;
        cuentas = [...cuentas, nueva];
        return { status: 201, body: nueva };
      },
    });
    const usuario = userEvent.setup();
    render(<App />);

    const tabla = await screen.findByRole('table', { name: 'Cuentas internas' });
    expect(await within(tabla).findByText('usuario-director')).toBeInTheDocument();
    expect(within(tabla).queryByRole('button', { name: /Desactivar/ })).toBeNull();

    await usuario.type(screen.getByLabelText('Nombre de usuario'), 'nueva-secretaria');
    await usuario.type(screen.getByLabelText('Nombre completo'), 'Persona ficticia nueva');
    await usuario.type(screen.getByLabelText('Contraseña inicial'), 'Contrasena-ficticia-1');
    await usuario.click(screen.getByRole('button', { name: 'Crear cuenta' }));

    expect(
      await within(tabla).findByRole('cell', { name: 'nueva-secretaria' }),
    ).toBeInTheDocument();
    expect(
      within(tabla).getByRole('button', { name: /Desactivar nueva-secretaria/ }),
    ).toBeVisible();
    const alta = llamadas.find((l) => l.clave === 'POST /api/cuentas');
    expect(JSON.parse(String(alta?.init?.body))).toMatchObject({
      nombreUsuario: 'nueva-secretaria',
      perfil: 'SECRETARIA',
    });
    expect(new Headers(alta?.init?.headers).get('X-XSRF-TOKEN')).toBe('token-de-prueba');
  });

  it('las opciones de perfil no incluyen Director', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('DIRECTOR') }),
      'GET /api/cuentas': () => ({ status: 200, body: [] }),
    });

    render(<App />);

    const selector = await screen.findByLabelText('Perfil');
    const opciones = within(selector)
      .getAllByRole('option')
      .map((o) => o.getAttribute('value'));
    expect(opciones).toEqual(['COORDINACION', 'SECRETARIA']);
  });
});

describe('Incremento 1: expiración de sesión', () => {
  it('si la sesión expiró, vuelve al inicio con el aviso del servidor', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('DIRECTOR') }),
      'GET /api/cuentas': () => ({
        status: 401,
        body: { codigo: 'SESION_EXPIRADA', mensaje: 'Su sesión expiró. Inicie sesión nuevamente.' },
      }),
    });

    render(<App />);

    expect(
      await screen.findByText('Su sesión expiró. Inicie sesión nuevamente.'),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.getByRole('form', { name: 'Inicio de sesión' })).toBeInTheDocument(),
    );
  });

  it('si la API no responde, se informa sin romper la pantalla', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));

    render(<App />);

    expect(await screen.findByText('No disponible')).toBeInTheDocument();
    expect(await screen.findByRole('form', { name: 'Inicio de sesión' })).toBeInTheDocument();
  });

  it('si la API responde sin cuerpo (p. ej., el proxy no la alcanza), muestra el código HTTP real', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => new Response('', { status: 500 })),
    );
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.type(await screen.findByLabelText('Nombre de usuario'), 'alguien');
    await usuario.type(screen.getByLabelText('Contraseña'), 'cualquiera');
    await usuario.click(screen.getByRole('button', { name: 'Ingresar' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('HTTP 500');
    expect(screen.getByText('No disponible')).toBeInTheDocument();
  });

  it('el indicador de la API se actualiza sin recargar la página', async () => {
    let arriba = false;
    simularApi({
      'GET /actuator/health': () =>
        arriba
          ? { status: 200, body: { status: 'UP' } }
          : { status: 503, body: { status: 'DOWN' } },
      'GET /api/auth/sesion': SIN_SESION,
    });
    render(<App />);
    expect(await screen.findByText('No disponible')).toBeInTheDocument();

    arriba = true;
    Object.defineProperty(document, 'visibilityState', { value: 'visible', configurable: true });
    document.dispatchEvent(new Event('visibilitychange'));

    expect(await screen.findByText('Disponible')).toBeInTheDocument();
  });
});
