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
      expect(within(secciones).queryByRole('button', { name: 'Cuentas' })).toBeNull();
      expect(within(secciones).getByRole('button', { name: 'Correspondencia' })).toBeVisible();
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

    await usuario.click(await screen.findByRole('button', { name: 'Cuentas' }));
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
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('button', { name: 'Cuentas' }));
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
    const usuario = userEvent.setup();
    render(<App />);

    await usuario.click(await screen.findByRole('button', { name: 'Cuentas' }));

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
      },
    ],
    relaciones: [],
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
    await usuario.click(screen.getByRole('button', { name: /N\.º 7 · Asunto ficticio 7/ }));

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

    await usuario.click(await screen.findByRole('button', { name: 'Correspondencia' }));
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

  it('registra un oficio con token CSRF enviando solo los campos completados', async () => {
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

    await usuario.click(await screen.findByRole('button', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar oficio' }));
    const formulario = await screen.findByRole('form', { name: 'Registrar oficio' });
    await usuario.click(within(formulario).getByLabelText('Recibida'));
    await usuario.type(within(formulario).getByLabelText('Asunto'), 'Asunto ficticio 11');
    await usuario.click(within(formulario).getByRole('button', { name: 'Registrar oficio' }));

    expect(await screen.findByRole('heading', { name: 'Asunto ficticio 11' })).toBeInTheDocument();
    const alta = llamadas.find((l) => l.clave === 'POST /api/correspondencia');
    expect(JSON.parse(String(alta?.init?.body))).toEqual({
      tipo: 'RECIBIDA',
      asunto: 'Asunto ficticio 11',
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

    await usuario.click(await screen.findByRole('button', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar oficio' }));
    const formulario = await screen.findByRole('form', { name: 'Registrar oficio' });
    await usuario.type(within(formulario).getByLabelText('Asunto'), 'Asunto ficticio');
    await usuario.click(within(formulario).getByRole('button', { name: 'Registrar oficio' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Los datos enviados no son válidos.',
    );
    expect(screen.getByText(/el tamaño debe estar entre 0 y 500/)).toBeInTheDocument();
    expect(within(formulario).getByLabelText('Asunto')).toHaveValue('Asunto ficticio');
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

    await usuario.click(await screen.findByRole('button', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Ver oficio 5' }));
    await usuario.click(await screen.findByLabelText('Respuesta externa'));
    const formulario = screen.getByRole('form', { name: 'Nueva respuesta externa' });
    await usuario.type(
      within(formulario).getByLabelText('Origen (unidad que responde)'),
      'Unidad externa ficticia',
    );
    await usuario.type(within(formulario).getByLabelText('Descripción'), 'Respuesta ficticia');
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

    await usuario.click(await screen.findByRole('button', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Ver oficio 9' }));
    const archivo = new File(['%PDF-1.7\n%%EOF'], 'oficio-ficticio.pdf', {
      type: 'application/pdf',
    });
    await usuario.upload(await screen.findByLabelText('Adjuntar documento'), archivo);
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

    await usuario.click(await screen.findByRole('button', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Ver oficio 9' }));
    await usuario.upload(
      await screen.findByLabelText('Adjuntar documento'),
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

    await usuario.click(await screen.findByRole('button', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Ver oficio 9' }));

    expect(
      await screen.findByText(/La carga de documentos está deshabilitada/),
    ).toBeInTheDocument();
    expect(screen.queryByLabelText('Adjuntar documento')).toBeNull();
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

    await usuario.click(await screen.findByRole('button', { name: 'Correspondencia' }));
    await usuario.click(await screen.findByRole('button', { name: 'Ver oficio 20' }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar reiterativa' }));
    const formulario = await screen.findByRole('form', { name: 'Reiterativa del oficio N.º 20' });
    expect(within(formulario).queryByText('Tipo')).toBeNull();
    await usuario.type(within(formulario).getByLabelText('Asunto'), 'Reiteración ficticia');
    await usuario.click(within(formulario).getByRole('button', { name: 'Registrar reiterativa' }));

    expect(
      await screen.findByRole('heading', { name: 'Reiteración ficticia' }),
    ).toBeInTheDocument();
    expect(screen.getByText('Es reiterativa de')).toBeInTheDocument();
    const envio = llamadas.find((l) => l.clave === 'POST /api/correspondencia/20/reiterativas');
    expect(JSON.parse(String(envio?.init?.body))).toEqual({ asunto: 'Reiteración ficticia' });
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

    await usuario.click(await screen.findByRole('button', { name: 'Correspondencia' }));
    expect(await screen.findByRole('table', { name: /^Resultados/ })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registrar oficio' })).toBeNull();
    await usuario.click(await screen.findByRole('button', { name: 'Ver oficio 9' }));
    expect(await screen.findByRole('heading', { name: 'Historial' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registrar reiterativa' })).toBeNull();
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
    expect(screen.queryByRole('button', { name: 'Correspondencia' })).toBeNull();
    expect(screen.getByText(/No tiene secciones habilitadas/)).toBeInTheDocument();
  });
});
