import { paginaDe } from './paginaDePrueba.ts';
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

/** Rutas que toda sesión con permisos de correspondencia consulta al entrar (inicio). */
const RUTAS_BASE: Record<string, Ruta> = {
  'GET /api/correspondencia/alertas': () => ({ status: 200, body: [] }),
};

/**
 * Simula la API por "MÉTODO ruta". Si no hay una ruta con la consulta exacta, se busca sin la
 * parte "?…". Registra las llamadas para inspeccionarlas.
 */
function simularApi(rutasPropias: Record<string, Ruta>) {
  const rutas = { ...RUTAS_BASE, ...rutasPropias };
  const llamadas: { clave: string; init?: RequestInit }[] = [];
  const fn = vi.fn(async (url: string, init?: RequestInit) => {
    const clave = `${init?.method ?? 'GET'} ${url}`;
    llamadas.push({ clave, init });
    if (clave === 'GET /api/auth/csrf') {
      document.cookie = 'XSRF-TOKEN=token-de-prueba';
      return new Response(null, { status: 204 });
    }
    const ruta = rutas[clave] ?? rutas[clave.replace(/\?.*$/, '')];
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
  // Matriz inicial: los tres perfiles consultan y registran correspondencia.
  const comunes: Permiso[] = [
    'CONSULTAR_SESION_PROPIA',
    'CONSULTAR_CORRESPONDENCIA',
    'REGISTRAR_CORRESPONDENCIA',
    'CORREGIR_CORRESPONDENCIA',
  ];
  const permisos: Permiso[] = perfil === 'DIRECTOR' ? [...comunes, 'ADMINISTRAR_CUENTAS'] : comunes;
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
      const secciones = screen.getByRole('navigation', { name: 'Secciones' });
      expect(within(secciones).queryByRole('link', { name: 'Cuentas' })).toBeNull();
      const administrativa = within(secciones).getByRole('list', {
        name: 'Gestión administrativa',
      });
      expect(within(administrativa).getByRole('link', { name: 'Correspondencia' })).toBeVisible();
      // Un grupo sin secciones permitidas no aparece.
      expect(within(secciones).queryByText('Administración')).toBeNull();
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
      'GET /api/cuentas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe(cuentas) }),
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

    await usuario.click(await screen.findByRole('link', { name: 'Cuentas' }));
    const tabla = await screen.findByRole('table', { name: 'Cuentas internas' });
    expect(await within(tabla).findByText('usuario-director')).toBeInTheDocument();
    expect(within(tabla).queryByRole('button', { name: /Desactivar/ })).toBeNull();

    await usuario.click(screen.getByRole('button', { name: 'Nueva cuenta' }));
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
      'GET /api/cuentas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([]) }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Cuentas' }));
    await usuario.click(await screen.findByRole('button', { name: 'Nueva cuenta' }));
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
      'GET /api/cuentas?pagina=0&tamano=20': () => ({
        status: 401,
        body: { codigo: 'SESION_EXPIRADA', mensaje: 'Su sesión expiró. Inicie sesión nuevamente.' },
      }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Cuentas' }));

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

// ---------------------------------------------------------------------------------------------
// Incremento 2: correspondencia (FEAT-CORR-001, RF-05..RF-08, RF-24)
// ---------------------------------------------------------------------------------------------

const PERSONA = { id: 1, nombreCompleto: 'Persona ficticia SECRETARIA' };

function resumen(id: number, extra: Record<string, unknown> = {}) {
  return {
    id,
    tipo: 'RECIBIDA',
    referenciaExterna: `REF-FICTICIA-${id}`,
    asunto: `Asunto ficticio ${id}`,
    remitente: 'Unidad ficticia',
    destinatario: null,
    fechaDocumento: '2026-12-01',
    fechaSeguimiento: null,
    respuestaRegistrada: false,
    alertaSeguimiento: false,
    creadoEn: '2026-12-07T12:00:00Z',
    adjuntos: 0,
    anulada: false,
    responsable: null,
    camposMinimosFaltantes: [],
    ...extra,
  };
}

function detalle(id: number, extra: Record<string, unknown> = {}) {
  return {
    id,
    tipo: 'RECIBIDA',
    referenciaExterna: `REF-FICTICIA-${id}`,
    asunto: `Asunto ficticio ${id}`,
    resumen: null,
    remitente: 'Unidad ficticia',
    destinatario: null,
    unidadRelacionada: null,
    fechaDocumento: '2026-12-01',
    fechaRecepcion: '2026-12-02',
    fechaEmision: null,
    fechaSeguimiento: null,
    respuestaRegistradaEn: null,
    alertaSeguimiento: false,
    creadoEn: '2026-12-07T12:00:00Z',
    creadoPor: PERSONA,
    adjuntos: [],
    historial: [
      {
        id: 1,
        tipo: 'REGISTRO',
        tipoEtiqueta: 'Registro',
        fechaActuacion: null,
        descripcion: null,
        origenExterno: null,
        adjuntoId: null,
        correspondenciaRelacionadaId: null,
        valorAnterior: null,
        valorNuevo: null,
        registradoEn: '2026-12-07T12:00:00Z',
        registradoPor: PERSONA,
        cambios: [],
      },
    ],
    relaciones: [],
    version: 0,
    responsable: null,
    anulacion: null,
    camposMinimosFaltantes: [],
    ...extra,
  };
}

const CONFIGURACION = {
  cargaHabilitada: true,
  extensiones: ['pdf', 'docx', 'png'],
  tamanoMaximoBytes: 25 * 1024 * 1024,
  totalMaximoPorRegistroBytes: 100 * 1024 * 1024,
};

const PAGINA_VACIA = { elementos: [], pagina: 0, tamano: 20, total: 0 };

describe('Incremento 2: correspondencia', () => {
  it('el inicio muestra las alertas internas de seguimiento y abre el oficio', async () => {
    const llamadas = simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('COORDINACION') }),
      'GET /api/correspondencia/alertas': () => ({
        status: 200,
        body: [resumen(7, { fechaSeguimiento: '2026-12-01', alertaSeguimiento: true })],
      }),
      'GET /api/correspondencia/7': () => ({
        status: 200,
        body: detalle(7, { fechaSeguimiento: '2026-12-01', alertaSeguimiento: true }),
      }),
      'GET /api/correspondencia/configuracion': () => ({ status: 200, body: CONFIGURACION }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    expect(
      await screen.findByText(/Hay 1 oficio con fecha de seguimiento alcanzada/),
    ).toBeInTheDocument();
    await usuario.click(screen.getByRole('link', { name: /N\.º 7 · Asunto ficticio 7/ }));

    expect(await screen.findByRole('heading', { name: 'Asunto ficticio 7' })).toBeInTheDocument();
    expect(screen.getByText(/se alcanzó y no hay una respuesta registrada/)).toBeInTheDocument();
    // Las alertas son solo internas: ninguna llamada envía notificaciones.
    expect(llamadas.some((l) => l.init?.method && l.init.method !== 'GET')).toBe(false);
  });

  it('busca con filtros estructurados y muestra los resultados', async () => {
    const llamadas = simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('SECRETARIA') }),
      'GET /api/correspondencia': () => ({
        status: 200,
        body: { elementos: [resumen(3)], pagina: 0, tamano: 20, total: 1 },
      }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    const tabla = await screen.findByRole('table', { name: /^Resultados/ });
    expect(await within(tabla).findByText('Asunto ficticio 3')).toBeInTheDocument();

    await usuario.type(screen.getByLabelText(/Texto/), 'ficticio');
    await usuario.selectOptions(screen.getByLabelText('Tipo'), 'EMITIDA');
    await usuario.click(screen.getByRole('button', { name: 'Buscar' }));

    await waitFor(() => {
      const busquedas = llamadas.filter((l) => l.clave.startsWith('GET /api/correspondencia?'));
      const ultima = new URL(busquedas.at(-1)?.clave.slice(4) ?? '', 'http://x');
      expect(ultima.searchParams.get('texto')).toBe('ficticio');
      expect(ultima.searchParams.get('tipo')).toBe('EMITIDA');
      expect(ultima.searchParams.get('pagina')).toBe('0');
    });
  });

  it('registra un oficio recibido con sus campos mínimos y token CSRF', async () => {
    const llamadas = simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('SECRETARIA') }),
      'GET /api/correspondencia': () => ({ status: 200, body: PAGINA_VACIA }),
      'POST /api/correspondencia': () => ({ status: 201, body: detalle(11) }),
      'GET /api/correspondencia/11': () => ({ status: 200, body: detalle(11) }),
      'GET /api/correspondencia/configuracion': () => ({ status: 200, body: CONFIGURACION }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar oficio' }));
    const formulario = await screen.findByRole('form', { name: 'Registrar oficio' });
    await usuario.click(within(formulario).getByLabelText('Recibida'));
    await usuario.type(within(formulario).getByLabelText(/^Asunto/), 'Asunto ficticio 11');
    await usuario.type(within(formulario).getByLabelText(/^Fecha de recepción/), '2026-12-02');
    await usuario.type(within(formulario).getByLabelText(/^Origen o remitente/), 'Unidad ficticia');
    await usuario.click(within(formulario).getByRole('button', { name: 'Registrar oficio' }));

    expect(await screen.findByRole('heading', { name: 'Asunto ficticio 11' })).toBeInTheDocument();
    const alta = llamadas.find((l) => l.clave === 'POST /api/correspondencia');
    // Solo los campos completados; sin número oficial ni fecha de registro (la asigna el sistema).
    expect(JSON.parse(String(alta?.init?.body))).toEqual({
      tipo: 'RECIBIDA',
      asunto: 'Asunto ficticio 11',
      fechaRecepcion: '2026-12-02',
      remitente: 'Unidad ficticia',
    });
    expect(new Headers(alta?.init?.headers).get('X-XSRF-TOKEN')).toBe('token-de-prueba');
  });

  it('muestra los errores de validación de la API sin perder lo escrito', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('COORDINACION') }),
      'GET /api/correspondencia': () => ({ status: 200, body: PAGINA_VACIA }),
      'POST /api/correspondencia': () => ({
        status: 400,
        body: {
          codigo: 'DATOS_INVALIDOS',
          mensaje: 'Los datos enviados no son válidos.',
          detalles: ['asunto: el tamaño debe estar entre 0 y 500'],
        },
      }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar oficio' }));
    const formulario = await screen.findByRole('form', { name: 'Registrar oficio' });
    await usuario.type(within(formulario).getByLabelText(/^Asunto/), 'Asunto ficticio');
    await usuario.type(within(formulario).getByLabelText(/^Fecha de recepción/), '2026-12-02');
    await usuario.type(within(formulario).getByLabelText(/^Origen o remitente/), 'Unidad');
    await usuario.click(within(formulario).getByRole('button', { name: 'Registrar oficio' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Los datos enviados no son válidos.',
    );
    expect(screen.getByText(/el tamaño debe estar entre 0 y 500/)).toBeInTheDocument();
    expect(within(formulario).getByLabelText(/^Asunto/)).toHaveValue('Asunto ficticio');
  });

  it('registra una respuesta externa y la muestra en el historial', async () => {
    let actual = detalle(5);
    const llamadas = simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('SECRETARIA') }),
      'GET /api/correspondencia': () => ({
        status: 200,
        body: { elementos: [resumen(5)], pagina: 0, tamano: 20, total: 1 },
      }),
      'GET /api/correspondencia/5': () => ({ status: 200, body: actual }),
      'GET /api/correspondencia/configuracion': () => ({ status: 200, body: CONFIGURACION }),
      'POST /api/correspondencia/5/respuestas': () => {
        actual = detalle(5, {
          respuestaRegistradaEn: '2026-12-07T13:00:00Z',
          historial: [
            ...actual.historial,
            {
              ...actual.historial[0],
              id: 2,
              tipo: 'RESPUESTA_EXTERNA',
              tipoEtiqueta: 'Respuesta externa',
              origenExterno: 'Unidad externa ficticia',
              descripcion: 'Respuesta ficticia',
            },
          ],
        });
        return { status: 201, body: actual };
      },
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 5\)$/ }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar respuesta externa' }));
    const formulario = screen.getByRole('form', { name: 'Nueva respuesta externa' });
    await usuario.type(
      within(formulario).getByLabelText('Origen (unidad que responde)'),
      'Unidad externa ficticia',
    );
    await usuario.type(within(formulario).getByLabelText(/^Descripción/), 'Respuesta ficticia');
    await usuario.click(within(formulario).getByRole('button', { name: 'Registrar respuesta' }));

    expect(await screen.findByText('Respuesta externa registrada.')).toHaveAttribute(
      'role',
      'status',
    );
    expect(screen.getByText('Origen externo: Unidad externa ficticia')).toBeInTheDocument();
    const envio = llamadas.find((l) => l.clave === 'POST /api/correspondencia/5/respuestas');
    expect(JSON.parse(String(envio?.init?.body))).toEqual({
      origenExterno: 'Unidad externa ficticia',
      descripcion: 'Respuesta ficticia',
    });
  });

  it('adjunta un documento como multipart con token CSRF', async () => {
    let actual = detalle(9);
    const llamadas = simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('SECRETARIA') }),
      'GET /api/correspondencia': () => ({
        status: 200,
        body: { elementos: [resumen(9)], pagina: 0, tamano: 20, total: 1 },
      }),
      'GET /api/correspondencia/9': () => ({ status: 200, body: actual }),
      'GET /api/correspondencia/configuracion': () => ({ status: 200, body: CONFIGURACION }),
      'POST /api/correspondencia/9/adjuntos': () => {
        const adjunto = {
          id: 4,
          nombreOriginal: 'oficio-ficticio.pdf',
          formato: 'PDF',
          tipoContenido: 'application/pdf',
          tamanoBytes: 12,
          sha256: 'a'.repeat(64),
          cargadoEn: '2026-12-07T13:00:00Z',
          cargadoPor: PERSONA,
        };
        actual = detalle(9, { adjuntos: [adjunto] });
        return { status: 201, body: adjunto };
      },
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 9\)$/ }));
    const archivo = new File(['%PDF-1.7\n%%EOF'], 'oficio-ficticio.pdf', {
      type: 'application/pdf',
    });
    await usuario.click(await screen.findByRole('button', { name: 'Adjuntar documento' }));
    await usuario.upload(screen.getByLabelText('Documento'), archivo);
    await usuario.click(screen.getByRole('button', { name: 'Subir documento' }));

    expect(await screen.findByRole('link', { name: 'oficio-ficticio.pdf' })).toHaveAttribute(
      'href',
      '/api/correspondencia/9/adjuntos/4/contenido',
    );
    const carga = llamadas.find((l) => l.clave === 'POST /api/correspondencia/9/adjuntos');
    expect(carga?.init?.body).toBeInstanceOf(FormData);
    expect((carga?.init?.body as FormData).get('archivo')).toBeInstanceOf(File);
    const cabeceras = new Headers(carga?.init?.headers);
    expect(cabeceras.get('X-XSRF-TOKEN')).toBe('token-de-prueba');
    // El navegador fija el multipart con su separador: el cliente no debe forzar JSON.
    expect(cabeceras.get('Content-Type')).toBeNull();
  });

  it('informa el rechazo de un archivo por la API', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('SECRETARIA') }),
      'GET /api/correspondencia': () => ({
        status: 200,
        body: { elementos: [resumen(9)], pagina: 0, tamano: 20, total: 1 },
      }),
      'GET /api/correspondencia/9': () => ({ status: 200, body: detalle(9) }),
      'GET /api/correspondencia/configuracion': () => ({ status: 200, body: CONFIGURACION }),
      'POST /api/correspondencia/9/adjuntos': () => ({
        status: 415,
        body: {
          codigo: 'EXTENSION_NO_COINCIDE',
          mensaje: 'El contenido del archivo no coincide con su extensión.',
        },
      }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 9\)$/ }));
    await usuario.click(await screen.findByRole('button', { name: 'Adjuntar documento' }));
    await usuario.upload(
      screen.getByLabelText('Documento'),
      new File(['no es pdf'], 'falso.pdf', { type: 'application/pdf' }),
    );
    await usuario.click(screen.getByRole('button', { name: 'Subir documento' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'El contenido del archivo no coincide con su extensión.',
    );
  });

  it('con la carga deshabilitada no ofrece subir documentos', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('SECRETARIA') }),
      'GET /api/correspondencia': () => ({
        status: 200,
        body: { elementos: [resumen(9)], pagina: 0, tamano: 20, total: 1 },
      }),
      'GET /api/correspondencia/9': () => ({ status: 200, body: detalle(9) }),
      'GET /api/correspondencia/configuracion': () => ({
        status: 200,
        body: { ...CONFIGURACION, cargaHabilitada: false },
      }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 9\)$/ }));

    expect(
      await screen.findByText(/La carga de documentos está deshabilitada/),
    ).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Adjuntar documento' })).toBeNull();
  });

  it('registra una reiterativa relacionada con el oficio original', async () => {
    const original = detalle(20, { tipo: 'EMITIDA', fechaRecepcion: null });
    const reiterativa = detalle(21, {
      tipo: 'EMITIDA',
      fechaRecepcion: null,
      asunto: 'Reiteración ficticia',
      relaciones: [
        {
          id: 1,
          tipo: 'REITERATIVA_DE',
          sentido: 'SALIENTE',
          correspondenciaId: 20,
          correspondenciaTipo: 'EMITIDA',
          correspondenciaAsunto: 'Asunto ficticio 20',
          correspondenciaReferencia: null,
          registradoEn: '2026-12-07T13:00:00Z',
        },
      ],
    });
    const llamadas = simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('COORDINACION') }),
      'GET /api/correspondencia': () => ({
        status: 200,
        body: {
          elementos: [resumen(20, { tipo: 'EMITIDA' })],
          pagina: 0,
          tamano: 20,
          total: 1,
        },
      }),
      'GET /api/correspondencia/20': () => ({ status: 200, body: original }),
      'GET /api/correspondencia/21': () => ({ status: 200, body: reiterativa }),
      'GET /api/correspondencia/configuracion': () => ({ status: 200, body: CONFIGURACION }),
      'POST /api/correspondencia/20/reiterativas': () => ({ status: 201, body: reiterativa }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 20\)$/ }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar reiterativa' }));
    const formulario = await screen.findByRole('form', { name: 'Reiterativa del oficio N.º 20' });
    expect(within(formulario).queryByText('Tipo')).toBeNull();
    await usuario.type(within(formulario).getByLabelText(/^Asunto/), 'Reiteración ficticia');
    await usuario.type(within(formulario).getByLabelText(/^Fecha de emisión/), '2026-12-05');
    await usuario.type(
      within(formulario).getByLabelText(/^Destino o destinatario/),
      'Unidad ficticia',
    );
    await usuario.click(within(formulario).getByRole('button', { name: 'Registrar reiterativa' }));

    expect(
      await screen.findByRole('heading', { name: 'Reiteración ficticia' }),
    ).toBeInTheDocument();
    expect(screen.getByText('Es reiterativa de')).toBeInTheDocument();
    const envio = llamadas.find((l) => l.clave === 'POST /api/correspondencia/20/reiterativas');
    expect(JSON.parse(String(envio?.init?.body))).toEqual({
      asunto: 'Reiteración ficticia',
      fechaEmision: '2026-12-05',
      destinatario: 'Unidad ficticia',
    });
  });

  it('sin permiso de registro solo permite consultar', async () => {
    const soloConsulta: Sesion = {
      ...sesion('SECRETARIA'),
      permisos: ['CONSULTAR_SESION_PROPIA', 'CONSULTAR_CORRESPONDENCIA'],
    };
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: soloConsulta }),
      'GET /api/correspondencia': () => ({
        status: 200,
        body: { elementos: [resumen(9)], pagina: 0, tamano: 20, total: 1 },
      }),
      'GET /api/correspondencia/9': () => ({ status: 200, body: detalle(9) }),
      'GET /api/correspondencia/configuracion': () => ({ status: 200, body: CONFIGURACION }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    expect(await screen.findByRole('table', { name: /^Resultados/ })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registrar oficio' })).toBeNull();
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 9\)$/ }));
    expect(await screen.findByRole('heading', { name: 'Historial' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registrar reiterativa' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Corregir datos' })).toBeNull();
    expect(screen.queryByLabelText('Adjuntar documento')).toBeNull();
  });

  it('sin permiso de consulta no muestra la sección de correspondencia', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({
        status: 200,
        body: { ...sesion('SECRETARIA'), permisos: ['CONSULTAR_SESION_PROPIA'] },
      }),
    });
    render(<App />);

    expect(await screen.findByText('Persona ficticia SECRETARIA')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Correspondencia' })).toBeNull();
    expect(screen.getByText(/No tiene secciones habilitadas/)).toBeInTheDocument();
  });
  // ---------- base provisional del 2026-12-08 (DEC-F-015) ----------

  /** Rutas para abrir el detalle de un oficio desde la lista. */
  function rutasDetalle(id: number, obtener: () => unknown, sesionActual = sesion('SECRETARIA')) {
    return {
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesionActual }),
      'GET /api/correspondencia': () => ({
        status: 200,
        body: { elementos: [resumen(id)], pagina: 0, tamano: 20, total: 1 },
      }),
      [`GET /api/correspondencia/${id}`]: () => ({ status: 200, body: obtener() }),
      'GET /api/correspondencia/configuracion': () => ({ status: 200, body: CONFIGURACION }),
    } satisfies Record<string, Ruta>;
  }

  it('cada oficio tiene su dirección: se abre directamente y la ruta lleva a la lista', async () => {
    simularApi(rutasDetalle(7, () => detalle(7)));
    window.history.replaceState(null, '', '/correspondencia/7');
    const usuario = userEvent.setup();
    render(<App />);

    expect(await screen.findByRole('heading', { name: 'Asunto ficticio 7' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Correspondencia', current: 'page' })).toBeVisible();
    const migas = screen.getByRole('navigation', { name: 'Ruta' });
    await usuario.click(within(migas).getByRole('link', { name: 'Correspondencia' }));
    expect(await screen.findByRole('table', { name: /^Resultados/ })).toBeInTheDocument();
    expect(window.location.pathname).toBe('/correspondencia');
  });

  it('los filtros quedan en la dirección y se conservan al volver de un oficio', async () => {
    const llamadas = simularApi(rutasDetalle(7, () => detalle(7)));
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.type(await screen.findByLabelText('Texto'), 'ficticio');
    await usuario.click(screen.getByRole('button', { name: 'Buscar' }));
    await waitFor(() => expect(window.location.search).toBe('?texto=ficticio'));
    expect(screen.getByRole('button', { name: 'Quitar filtro «ficticio»' })).toBeVisible();

    await usuario.click(await screen.findByRole('link', { name: /\(oficio 7\)$/ }));
    await screen.findByRole('heading', { name: 'Asunto ficticio 7' });
    const migas = screen.getByRole('navigation', { name: 'Ruta' });
    await usuario.click(within(migas).getByRole('link', { name: 'Correspondencia' }));
    expect(await screen.findByLabelText('Texto')).toHaveValue('ficticio');
    expect(window.location.search).toBe('?texto=ficticio');
    expect(llamadas.some((l) => l.clave.includes('texto=ficticio'))).toBe(true);
  });

  it('avisa antes de salir de un formulario con cambios sin registrar', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('SECRETARIA') }),
      'GET /api/correspondencia': () => ({ status: 200, body: PAGINA_VACIA }),
      'GET /api/correspondencia/alertas': () => ({ status: 200, body: [] }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar oficio' }));
    const formulario = await screen.findByRole('form', { name: 'Registrar oficio' });
    await usuario.type(within(formulario).getByLabelText(/^Asunto/), 'Borrador ficticio');

    await usuario.click(screen.getByRole('link', { name: 'Inicio' }));
    const aviso = await screen.findByRole('alertdialog', { name: 'Hay cambios sin registrar' });
    await usuario.click(within(aviso).getByRole('button', { name: 'Seguir editando' }));
    expect(screen.queryByRole('alertdialog')).toBeNull();
    expect(within(formulario).getByLabelText(/^Asunto/)).toHaveValue('Borrador ficticio');

    await usuario.click(screen.getByRole('link', { name: 'Inicio' }));
    await usuario.click(
      within(await screen.findByRole('alertdialog')).getByRole('button', {
        name: 'Salir sin registrar',
      }),
    );
    expect(await screen.findByRole('heading', { name: 'Inicio' })).toBeInTheDocument();
  });

  it('marca como obligatorios los campos mínimos según la dirección del oficio', async () => {
    simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('SECRETARIA') }),
      'GET /api/correspondencia': () => ({ status: 200, body: PAGINA_VACIA }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar oficio' }));
    const formulario = await screen.findByRole('form', { name: 'Registrar oficio' });
    const f = within(formulario);
    expect(f.getByLabelText(/^Asunto/)).toBeRequired();
    expect(f.getByLabelText(/^Fecha de recepción/)).toBeRequired();
    expect(f.getByLabelText(/^Origen o remitente/)).toBeRequired();
    expect(f.getByLabelText(/^Destino o destinatario/)).not.toBeRequired();
    // Número oficial opcional y sin campo para la fecha de registro.
    expect(f.getByLabelText('Referencia o número del documento')).not.toBeRequired();
    expect(f.queryByLabelText(/fecha de registro/i)).toBeNull();

    await usuario.click(f.getByLabelText('Emitida'));
    expect(f.getByLabelText(/^Fecha de emisión/)).toBeRequired();
    expect(f.getByLabelText(/^Destino o destinatario/)).toBeRequired();
    expect(f.queryByLabelText(/^Origen o remitente/)).toBeNull();
  });

  it('corrige datos enviando solo los cambios, con motivo y versión', async () => {
    let actual = detalle(30, { version: 4 });
    const llamadas = simularApi({
      ...rutasDetalle(30, () => actual),
      'POST /api/correspondencia/30/correcciones': () => {
        actual = detalle(30, {
          version: 5,
          asunto: 'Asunto corregido',
          historial: [
            ...actual.historial,
            {
              ...actual.historial[0],
              id: 2,
              tipo: 'CORRECCION',
              tipoEtiqueta: 'Corrección de datos',
              descripcion: 'Error de transcripción',
              cambios: [
                {
                  campo: 'asunto',
                  etiqueta: 'Asunto',
                  valorAnterior: 'Asunto ficticio 30',
                  valorNuevo: 'Asunto corregido',
                },
              ],
            },
          ],
        });
        return { status: 200, body: actual };
      },
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 30\)$/ }));
    await usuario.click(await screen.findByRole('button', { name: 'Corregir datos' }));
    const formulario = screen.getByRole('form', { name: 'Corregir datos' });
    const guardar = within(formulario).getByRole('button', { name: 'Guardar corrección' });
    expect(guardar).toBeDisabled();
    const asunto = within(formulario).getByLabelText('Asunto');
    await usuario.clear(asunto);
    await usuario.type(asunto, 'Asunto corregido');
    expect(guardar).toBeDisabled(); // falta el motivo
    await usuario.type(
      within(formulario).getByLabelText('Motivo de la corrección'),
      'Error de transcripción',
    );
    await usuario.click(guardar);

    expect(await screen.findByText('Corrección registrada.')).toBeInTheDocument();
    expect(screen.getByText('Motivo: Error de transcripción')).toBeInTheDocument();
    expect(screen.getByText('Asunto ficticio 30', { selector: 'del' })).toBeInTheDocument();
    expect(screen.getByText('Asunto corregido', { selector: 'ins' })).toBeInTheDocument();
    const envio = llamadas.find((l) => l.clave === 'POST /api/correspondencia/30/correcciones');
    expect(JSON.parse(String(envio?.init?.body))).toEqual({
      version: 4,
      motivo: 'Error de transcripción',
      cambios: { asunto: 'Asunto corregido' },
    });
    expect(new Headers(envio?.init?.headers).get('X-XSRF-TOKEN')).toBe('token-de-prueba');
  });

  it('sin permiso de anulación no se ofrece anular; con él pide motivo', async () => {
    simularApi(rutasDetalle(31, () => detalle(31)));
    const usuario = userEvent.setup();
    const { unmount } = render(<App />);
    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 31\)$/ }));
    expect(await screen.findByRole('button', { name: 'Corregir datos' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Anular registro' })).toBeNull();
    unmount();
    window.history.replaceState(null, '', '/');

    const conAnulacion: Sesion = {
      ...sesion('DIRECTOR'),
      permisos: [...sesion('DIRECTOR').permisos, 'ANULAR_CORRESPONDENCIA'],
    };
    const llamadas = simularApi({
      ...rutasDetalle(31, () => detalle(31, { version: 2 }), conAnulacion),
      'POST /api/correspondencia/31/anulacion': () => ({
        status: 200,
        body: detalle(31, {
          version: 3,
          anulacion: {
            anuladaEn: '2026-12-08T13:00:00Z',
            anuladaPor: PERSONA,
            motivo: 'Registro duplicado',
          },
        }),
      }),
    });
    render(<App />);
    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 31\)$/ }));
    await usuario.click(await screen.findByRole('button', { name: 'Anular registro' }));
    const formulario = screen.getByRole('form', { name: 'Anular registro' });
    await usuario.type(
      within(formulario).getByLabelText('Motivo de la anulación'),
      'Registro duplicado',
    );
    await usuario.click(within(formulario).getByRole('button', { name: 'Anular registro' }));

    expect(await screen.findByText('Registro anulado')).toBeInTheDocument();
    const envio = llamadas.find((l) => l.clave === 'POST /api/correspondencia/31/anulacion');
    expect(JSON.parse(String(envio?.init?.body))).toEqual({
      version: 2,
      motivo: 'Registro duplicado',
    });
  });

  it('un registro anulado se muestra con su motivo y sin formularios de cambio', async () => {
    simularApi(
      rutasDetalle(32, () =>
        detalle(32, {
          anulacion: {
            anuladaEn: '2026-12-08T13:00:00Z',
            anuladaPor: PERSONA,
            motivo: 'Registro duplicado',
          },
        }),
      ),
    );
    const usuario = userEvent.setup();
    render(<App />);
    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 32\)$/ }));

    expect(await screen.findByText('Registro anulado')).toBeInTheDocument();
    expect(screen.getByText(/Motivo: Registro duplicado/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Corregir datos' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Registrar reiterativa' })).toBeNull();
    expect(screen.queryByRole('form', { name: 'Nueva actuación' })).toBeNull();
    expect(screen.queryByLabelText('Adjuntar documento')).toBeNull();
  });

  it('un registro anterior incompleto se consulta con su indicador', async () => {
    simularApi(
      rutasDetalle(33, () =>
        detalle(33, {
          asunto: null,
          remitente: null,
          fechaRecepcion: null,
          camposMinimosFaltantes: ['asunto', 'fechaRecepcion', 'remitente'],
        }),
      ),
    );
    const usuario = userEvent.setup();
    render(<App />);
    await usuario.click(await screen.findByRole('link', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('link', { name: /\(oficio 33\)$/ }));

    expect(
      await screen.findByText(
        /Datos mínimos incompletos: Asunto, Fecha de recepción, Origen o remitente/,
      ),
    ).toBeInTheDocument();
    expect(screen.getByText('Fecha de registro')).toBeInTheDocument();
  });

  it('la bandeja identifica los avisos asignados y puede mostrar solo esos', async () => {
    const llamadas = simularApi({
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: sesion('SECRETARIA') }),
      'GET /api/correspondencia/alertas': () => ({
        status: 200,
        body: [
          resumen(40, {
            alertaSeguimiento: true,
            fechaSeguimiento: '2026-12-01',
            responsable: PERSONA,
          }),
          resumen(41, {
            alertaSeguimiento: true,
            fechaSeguimiento: '2026-12-01',
            responsable: { id: 99, nombreCompleto: 'Otra persona ficticia' },
          }),
        ],
      }),
      'GET /api/correspondencia/alertas?asignadosAMi=true': () => ({
        status: 200,
        body: [resumen(40, { alertaSeguimiento: true, responsable: PERSONA })],
      }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    expect(await screen.findByText('Asignado a usted')).toBeInTheDocument();
    expect(screen.getByText('Responsable: Otra persona ficticia')).toBeInTheDocument();
    await usuario.click(screen.getByLabelText('Solo asignados a mí'));
    await waitFor(() => expect(screen.queryByText(/Otra persona ficticia/)).toBeNull());
    expect(
      llamadas.some((l) => l.clave === 'GET /api/correspondencia/alertas?asignadosAMi=true'),
    ).toBe(true);
    // Solo consultas: la bandeja no envía comunicaciones.
    expect(llamadas.every((l) => (l.init?.method ?? 'GET') === 'GET')).toBe(true);
  });
});

describe('Incremento 3: solicitudes y casos especiales', () => {
  const TIPOS = [
    {
      codigo: 'CASO_ESPECIAL_ACADEMICO',
      nombre: 'Caso especial académico',
      casoEspecial: true,
      habilitado: true,
      nota: null,
    },
    {
      codigo: 'EXENCION_CUP_PSA',
      nombre: 'Exención de pruebas de ingreso CUP/PSA',
      casoEspecial: false,
      habilitado: false,
      nota: 'No habilitado (DEC-F-008).',
    },
  ];
  const LIMITE = {
    vigente: {
      id: 1,
      valor: 5,
      vigenteDesde: '2026-12-08',
      motivo: 'Valor provisional inicial (DEC-F-003).',
      fuente: null,
      registradoEn: '2026-12-08T00:00:00Z',
      registradoPor: null,
    },
    historial: [] as unknown[],
  };
  LIMITE.historial = [LIMITE.vigente];
  const persona = { id: 1, nombreCompleto: 'Persona ficticia' };
  const indicadores = { derivaciones: 1, derivacionesSinRespuesta: 0, respuestasExternas: 1 };
  const DETALLE = {
    id: 7,
    tipoTramite: TIPOS[0],
    estudianteNombre: 'Estudiante ficticio',
    estudianteRegistro: null,
    periodo: '2027-1',
    fechaRecepcion: '2026-12-01',
    descripcion: null,
    ppa: 48.5,
    materias: Array.from({ length: 6 }, (_, i) => ({ materia: `MAT-${i + 1}`, grupo: null })),
    limiteMaterias: {
      parametroId: 1,
      valor: 5,
      vigenteDesde: '2026-12-08',
      materiasSolicitadas: 6,
      supera: true,
    },
    requisitos: null,
    creadoEn: '2026-12-08T12:00:00Z',
    creadoPor: persona,
    indicadores,
    adjuntos: [],
    historial: [
      {
        id: 1,
        tipo: 'REGISTRO',
        tipoEtiqueta: 'Registro de la solicitud',
        ambito: 'INTERNO',
        fechaEvento: '2026-12-01',
        descripcion: null,
        unidadExterna: null,
        resultadoComunicado: null,
        derivacionId: null,
        adjuntoId: null,
        correspondenciaId: null,
        registradoEn: '2026-12-08T12:00:00Z',
        registradoPor: persona,
      },
      {
        id: 3,
        tipo: 'RESPUESTA_EXTERNA',
        tipoEtiqueta: 'Respuesta de unidad externa',
        ambito: 'EXTERNO',
        fechaEvento: '2026-12-07',
        descripcion: null,
        unidadExterna: 'CPD (ficticio)',
        resultadoComunicado: 'Observado',
        derivacionId: 2,
        adjuntoId: null,
        correspondenciaId: null,
        registradoEn: '2026-12-08T12:00:00Z',
        registradoPor: persona,
      },
    ],
  };

  function sesionCon(perfil: Perfil, extra: Permiso[]): Sesion {
    const base = sesion(perfil);
    return {
      ...base,
      permisos: [...base.permisos, 'CONSULTAR_SOLICITUDES', 'REGISTRAR_SOLICITUDES', ...extra],
    };
  }

  function rutasSolicitudes(s: Sesion): Record<string, Ruta> {
    return {
      'GET /actuator/health': HEALTH_UP,
      'GET /api/auth/sesion': () => ({ status: 200, body: s }),
      'GET /api/tramites': () => ({ status: 200, body: TIPOS }),
      'GET /api/casos-especiales/limite-materias': () => ({ status: 200, body: LIMITE }),
      'GET /api/solicitudes': () => ({
        status: 200,
        body: { elementos: [], pagina: 0, tamano: 20, total: 0 },
      }),
    };
  }

  it('registra un caso especial que supera el límite con advertencia y sin rechazo', async () => {
    const llamadas = simularApi({
      ...rutasSolicitudes(sesionCon('SECRETARIA', [])),
      'POST /api/solicitudes': () => ({ status: 201, body: DETALLE }),
      'GET /api/solicitudes/7': () => ({ status: 200, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Solicitudes' }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar solicitud' }));
    // La exención CUP/PSA aparece, pero no se puede elegir.
    expect(
      await screen.findByRole('option', { name: /Exención de pruebas de ingreso CUP\/PSA/ }),
    ).toBeDisabled();
    await usuario.selectOptions(
      screen.getByLabelText('Tipo de trámite'),
      'CASO_ESPECIAL_ACADEMICO',
    );
    await usuario.type(screen.getByLabelText('Periodo'), '2027-1');
    await usuario.type(screen.getByLabelText('Nombre del estudiante'), 'Estudiante ficticio');
    await usuario.type(screen.getByLabelText('Fecha de recepción'), '2026-12-01');
    await usuario.type(screen.getByLabelText('PPA (referencia, opcional)'), '48.5');
    for (let i = 0; i < 6; i++) {
      if (i > 0) await usuario.click(screen.getByRole('button', { name: 'Agregar materia' }));
      await usuario.type(screen.getByLabelText(`Materia ${i + 1}`), `MAT-${i + 1}`);
    }
    expect(screen.getByText(/Se registrará igualmente/)).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Registrar' }));

    expect(await screen.findByText(/No es un rechazo/)).toBeInTheDocument();
    const alta = llamadas.find((l) => l.clave === 'POST /api/solicitudes');
    const enviado = JSON.parse(String(alta?.init?.body)) as { ppa: number; materias: unknown[] };
    expect(enviado.ppa).toBe(48.5);
    expect(enviado.materias).toHaveLength(6);
    // La respuesta externa se distingue y no se presenta como decisión interna.
    expect(screen.getByText('Unidad externa')).toBeInTheDocument();
    expect(screen.getByText(/no es una decisión de la Dirección/)).toBeInTheDocument();
  });

  it('coordinación compara por PPA sin decisión y sin configurar parámetros', async () => {
    const llamadas = simularApi({
      ...rutasSolicitudes(sesionCon('COORDINACION', ['COMPARAR_CASOS_ESPECIALES'])),
      'GET /api/casos-especiales/cupos': () => ({
        status: 200,
        body: { periodo: '2027-1', vigentes: [], historial: [] },
      }),
      'GET /api/casos-especiales/comparacion': () => ({
        status: 200,
        body: {
          periodo: '2027-1',
          orden: 'PPA_DESCENDENTE',
          aviso: 'Vista de apoyo. El orden no admite, rechaza ni prioriza.',
          limiteVigente: LIMITE.vigente,
          totalSolicitudes: 2,
          solicitudesSinPpa: 1,
          solicitudes: [
            {
              posicion: 1,
              solicitudId: 7,
              estudianteNombre: 'Estudiante con PPA bajo',
              estudianteRegistro: null,
              ppa: 45,
              empatePpa: false,
              fechaRecepcion: '2026-12-01',
              materias: [{ materia: 'MAT-1', grupo: null }],
              limiteMaterias: null,
              indicadores,
            },
            {
              posicion: 2,
              solicitudId: 8,
              estudianteNombre: 'Estudiante sin PPA',
              estudianteRegistro: null,
              ppa: null,
              empatePpa: false,
              fechaRecepcion: '2026-12-02',
              materias: [],
              limiteMaterias: null,
              indicadores,
            },
          ],
          materias: [
            {
              materia: 'MAT-1',
              grupo: null,
              solicitudes: 1,
              cuposDisponibles: null,
              origenCupos: null,
              cuposRegistradosEn: null,
            },
          ],
        },
      }),
    });
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('link', { name: 'Solicitudes' }));
    await usuario.click(await screen.findByRole('tab', { name: 'Casos especiales' }));
    await usuario.type(screen.getByLabelText('Periodo'), '2027-1');
    await usuario.click(screen.getByRole('button', { name: 'Consultar' }));

    expect(await screen.findByText(/no admite, rechaza ni prioriza/)).toBeInTheDocument();
    const tabla = screen.getByRole('table', { name: /Solicitudes del periodo 2027-1/ });
    expect(within(tabla).getByText('Estudiante con PPA bajo')).toBeInTheDocument();
    expect(within(tabla).getByText('Sin PPA')).toBeInTheDocument();
    expect(screen.getByText('Sin dato registrado')).toBeInTheDocument();
    expect(
      llamadas.some((l) =>
        l.clave.startsWith('GET /api/casos-especiales/comparacion?periodo=2027-1'),
      ),
    ).toBe(true);
    // Sin permisos de Dirección: no hay formularios de límite ni de cupos.
    expect(
      screen.queryByRole('form', { name: 'Cambiar límite de materias' }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole('form', { name: 'Registrar cupo de referencia' }),
    ).not.toBeInTheDocument();
    // Ninguna operación de escritura se envió al comparar.
    expect(llamadas.some((l) => l.clave.startsWith('POST'))).toBe(false);
  });

  it('secretaría no ve la comparación; el director ve el formulario del límite', async () => {
    simularApi(rutasSolicitudes(sesionCon('SECRETARIA', [])));
    const usuario = userEvent.setup();
    const { unmount } = render(<App />);
    await usuario.click(await screen.findByRole('link', { name: 'Solicitudes' }));
    await usuario.click(await screen.findByRole('tab', { name: 'Casos especiales' }));
    expect(await screen.findByText(/disponible para Dirección y Coordinación/)).toBeInTheDocument();
    expect(screen.queryByLabelText('Ordenar por')).not.toBeInTheDocument();
    unmount();

    simularApi(
      rutasSolicitudes(
        sesionCon('DIRECTOR', [
          'COMPARAR_CASOS_ESPECIALES',
          'CONFIGURAR_LIMITE_MATERIAS',
          'REGISTRAR_CUPOS_REFERENCIA',
        ]),
      ),
    );
    render(<App />);
    await usuario.click(await screen.findByRole('link', { name: 'Solicitudes' }));
    await usuario.click(await screen.findByRole('tab', { name: 'Casos especiales' }));
    expect(
      await screen.findByRole('form', { name: 'Cambiar límite de materias' }),
    ).toBeInTheDocument();
    expect(screen.getByRole('form', { name: 'Registrar cupo de referencia' })).toBeInTheDocument();
    expect(await screen.findByText(/Valor inicial/)).toBeInTheDocument();
  });
});
