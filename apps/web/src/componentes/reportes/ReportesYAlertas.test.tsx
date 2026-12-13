import { renderConRuta } from '../../pruebas.tsx';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { Alerta, RespuestaAlertas } from '../../api/alertas.ts';
import type { Area, Reporte } from '../../api/reportes.ts';
import ModuloAlertas from '../alertas/ModuloAlertas.tsx';
import { Route, Routes } from 'react-router';
import ModuloReportes from './ModuloReportes.tsx';
import ModuloTablero from './ModuloTablero.tsx';

/** Incremento 7, MOD-15 y MOD-16 (RF-08, RF-29, RF-30, RF-33; CU-28 a CU-30). Datos ficticios. */

type Ruta = () => { status: number; body?: unknown };

function simularApi(rutas: Record<string, Ruta>) {
  const llamadas: { clave: string; cuerpo?: unknown }[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init?: RequestInit) => {
      const clave = `${init?.method ?? 'GET'} ${url}`;
      llamadas.push({ clave, cuerpo: init?.body ? JSON.parse(String(init.body)) : undefined });
      if (clave === 'GET /api/auth/csrf') {
        document.cookie = 'XSRF-TOKEN=token-de-prueba';
        return new Response(null, { status: 204 });
      }
      const { status, body } = rutas[clave]?.() ?? {
        status: 404,
        body: { codigo: 'NO_SIMULADA', mensaje: `Sin simular: ${clave}` },
      };
      return new Response(body === undefined ? null : JSON.stringify(body), { status });
    }),
  );
  return llamadas;
}

const ok =
  (body: unknown): Ruta =>
  () => ({ status: 200, body });

const TITULOS: Record<Area, string> = {
  CORRESPONDENCIA: 'Correspondencia',
  TRAMITES: 'Trámites',
  OFERTA: 'Oferta académica',
  POA: 'POA',
  EVENTOS: 'Eventos',
  ALERTAS: 'Alertas',
};

const opciones = (...areas: Area[]) => ({
  areas: areas.map((area) => ({ area, titulo: TITULOS[area] })),
  desde: '2026-01-01',
  hasta: '2026-12-13',
  periodosTramites: ['2-2026'],
  periodosOferta: ['1-2026'],
  gestionesPoa: [2026],
});

const reporte = (area: Area, cambios: Partial<Reporte> = {}): Reporte => ({
  area,
  titulo: TITULOS[area],
  fuente: `Registros de ${TITULOS[area]}`,
  periodo: 'Periodo ficticio',
  actualizadoEn: '2026-12-01T12:00:00Z',
  calculadoEn: '2026-12-13T12:00:00Z',
  sinRegistros: false,
  cifras: [],
  tablas: [],
  avisos: [],
  limitaciones: ['Límite ficticio.'],
  ...cambios,
});

const OFERTA = reporte('OFERTA', {
  cifras: [
    { clave: 'grupos', nombre: 'Grupos', valor: 3, unidad: 'CANTIDAD', detalle: null },
    {
      clave: 'capacidad',
      nombre: 'Capacidad planificada',
      valor: null,
      unidad: 'CANTIDAD',
      detalle: 'No es matrícula ni demanda.',
    },
  ],
  avisos: ['Ningún grupo tiene capacidad registrada.'],
});

afterEach(() => vi.unstubAllGlobals());

describe('Tablero', () => {
  const abrir = (ruta = '/tablero') =>
    renderConRuta(<ModuloTablero onSesionTerminada={vi.fn()} />, ruta);

  it('muestra solo las áreas que entrega la API, con periodo, fuente y último registro', async () => {
    simularApi({
      'GET /api/reportes/opciones': ok(opciones('OFERTA')),
      'GET /api/reportes/oferta': ok(OFERTA),
    });
    abrir();
    const tarjeta = await screen.findByRole('region', { name: 'Oferta académica' });
    expect(await within(tarjeta).findByText('Periodo ficticio')).toBeInTheDocument();
    expect(within(tarjeta).getByText('Registros de Oferta académica')).toBeInTheDocument();
    expect(within(tarjeta).getByText('Último registro')).toBeInTheDocument();
    expect(screen.getAllByRole('region')).toHaveLength(1);
    expect(screen.queryByLabelText('POA: gestión')).not.toBeInTheDocument();
  });

  it('dice «Sin datos» cuando falta el valor, no cero', async () => {
    simularApi({
      'GET /api/reportes/opciones': ok(opciones('OFERTA')),
      'GET /api/reportes/oferta': ok(OFERTA),
    });
    abrir();
    const nombre = await screen.findByText('Capacidad planificada');
    expect(nombre.nextElementSibling).toHaveTextContent('Sin datos');
    expect(screen.getByText('No es matrícula ni demanda.')).toBeInTheDocument();
    expect(screen.getByText('Ningún grupo tiene capacidad registrada.')).toBeInTheDocument();
  });

  it('un área que falla no oculta las demás y se puede reintentar', async () => {
    let falla = true;
    simularApi({
      'GET /api/reportes/opciones': ok(opciones('OFERTA', 'EVENTOS')),
      'GET /api/reportes/oferta': ok(OFERTA),
      'GET /api/reportes/eventos': () =>
        falla
          ? { status: 500, body: { codigo: 'ERROR', mensaje: 'Fallo ficticio' } }
          : { status: 200, body: reporte('EVENTOS', { sinRegistros: true, actualizadoEn: null }) },
    });
    abrir();
    const eventos = await screen.findByRole('region', { name: 'Eventos' });
    expect(await within(eventos).findByRole('alert')).toHaveTextContent('Fallo ficticio');
    expect(await screen.findByText('Grupos')).toBeInTheDocument();
    falla = false;
    await userEvent.click(within(eventos).getByRole('button', { name: 'Reintentar' }));
    expect(await within(eventos).findByText('Sin registros en el periodo')).toBeInTheDocument();
    expect(within(eventos).getByText('Ninguno')).toBeInTheDocument();
  });

  it('el filtro vuelve a pedir solo su área y queda en la dirección', async () => {
    const llamadas = simularApi({
      'GET /api/reportes/opciones': ok(opciones('OFERTA', 'POA')),
      'GET /api/reportes/oferta': ok(OFERTA),
      'GET /api/reportes/poa': ok(reporte('POA')),
      'GET /api/reportes/poa?gestion=2026': ok(reporte('POA')),
    });
    const { enrutador } = abrir();
    await screen.findByText('Grupos');
    await userEvent.selectOptions(screen.getByLabelText('POA: gestión'), '2026');
    await waitFor(() =>
      expect(llamadas.map((l) => l.clave)).toContain('GET /api/reportes/poa?gestion=2026'),
    );
    expect(llamadas.filter((l) => l.clave.includes('/oferta'))).toHaveLength(1);
    expect(enrutador.state.location.search).toContain('gestion=2026');
  });
});

describe('Reportes', () => {
  const abrir = (puedeExportar: boolean) =>
    renderConRuta(
      <Routes>
        <Route
          path="/reportes/*"
          element={<ModuloReportes puedeExportar={puedeExportar} onSesionTerminada={vi.fn()} />}
        />
      </Routes>,
      '/reportes/oferta',
    );

  it('sin permiso no ofrece exportar', async () => {
    simularApi({
      'GET /api/reportes/opciones': ok(opciones('OFERTA')),
      'GET /api/reportes/oferta': ok(OFERTA),
    });
    abrir(false);
    expect(await screen.findByText('Límite ficticio.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Exportar CSV' })).not.toBeInTheDocument();
  });

  it('sin registros no se exporta', async () => {
    simularApi({
      'GET /api/reportes/opciones': ok(opciones('OFERTA')),
      'GET /api/reportes/oferta': ok(reporte('OFERTA', { sinRegistros: true })),
    });
    abrir(true);
    expect(await screen.findByRole('button', { name: 'Exportar CSV' })).toBeDisabled();
    expect(screen.getByText('Sin registros en el periodo')).toBeInTheDocument();
  });

  it('muestra el error si la exportación falla', async () => {
    simularApi({
      'GET /api/reportes/opciones': ok(opciones('OFERTA')),
      'GET /api/reportes/oferta': ok(OFERTA),
      'GET /api/reportes/oferta/csv': () => ({
        status: 403,
        body: { codigo: 'ACCESO_DENEGADO', mensaje: 'Su perfil no puede exportar.' },
      }),
    });
    abrir(true);
    await userEvent.click(await screen.findByRole('button', { name: 'Exportar CSV' }));
    expect(await screen.findByText(/Su perfil no puede exportar/)).toBeInTheDocument();
  });

  it('un área sin acceso se explica', async () => {
    simularApi({ 'GET /api/reportes/opciones': ok(opciones('POA')) });
    abrir(true);
    expect(await screen.findByText('Este reporte no está disponible')).toBeInTheDocument();
  });
});

describe('Alertas', () => {
  const ALERTA: Alerta = {
    regla: 'SEGUIMIENTO_VENCIDO',
    entidadId: 7,
    condicion: '2026-12-01',
    titulo: 'Seguimiento vencido: CITE-F-1',
    motivo: 'La fecha de seguimiento ya pasó.',
    factores: ['Fecha de seguimiento: 01/12/2026'],
    fuente: 'Correspondencia',
    periodo: 'A la fecha',
    desde: '2026-12-01',
    limitacion: 'Depende de la fecha que anotó el personal.',
    estado: 'PENDIENTE',
    puedeAtender: true,
    atenciones: [],
  };
  const respuesta = (...alertas: Alerta[]): RespuestaAlertas => ({
    calculadoEn: '2026-12-13T12:00:00Z',
    reglas: [
      {
        regla: 'SEGUIMIENTO_VENCIDO',
        nombre: 'Seguimiento vencido',
        descripcion: 'Regla ficticia.',
      },
    ],
    alertas,
    aviso: 'Aviso ficticio.',
  });
  const abrir = (estimaciones = false) =>
    renderConRuta(
      <ModuloAlertas consultaEstimaciones={estimaciones} onSesionTerminada={vi.fn()} />,
      '/alertas',
    );

  it('explica el motivo y registra la atención con una nota', async () => {
    let actual = ALERTA;
    const llamadas = simularApi({
      'GET /api/alertas': () => ({ status: 200, body: respuesta(actual) }),
      'POST /api/alertas/atenciones': () => {
        actual = { ...ALERTA, estado: 'ATENDIDA' };
        return { status: 201, body: actual };
      },
    });
    abrir();
    await userEvent.click(await screen.findByRole('button', { name: ALERTA.titulo }));
    const panel = screen.getByRole('dialog');
    expect(within(panel).getByText('Fecha de seguimiento: 01/12/2026')).toBeInTheDocument();
    expect(within(panel).getByText(ALERTA.limitacion)).toBeInTheDocument();
    expect(within(panel).getByRole('link', { name: 'Abrir el registro' })).toHaveAttribute(
      'href',
      '/correspondencia/7',
    );
    const enviar = within(panel).getByRole('button', { name: 'Registrar atención' });
    expect(enviar).toBeDisabled();
    await userEvent.type(within(panel).getByLabelText(/Qué se hizo/), 'Se llamó a la unidad.');
    await userEvent.click(enviar);
    expect(await screen.findByText('Sin alertas pendientes')).toBeInTheDocument();
    expect(llamadas.find((l) => l.clave.startsWith('POST'))?.cuerpo).toEqual({
      regla: 'SEGUIMIENTO_VENCIDO',
      entidadId: 7,
      condicion: '2026-12-01',
      estado: 'ATENDIDA',
      nota: 'Se llamó a la unidad.',
    });
  });

  it('si el perfil no puede atenderla, solo la consulta', async () => {
    simularApi({ 'GET /api/alertas': ok(respuesta({ ...ALERTA, puedeAtender: false })) });
    abrir();
    await userEvent.click(await screen.findByRole('button', { name: ALERTA.titulo }));
    expect(screen.queryByRole('button', { name: 'Registrar atención' })).not.toBeInTheDocument();
    expect(screen.getByText(/no registrar su atención/)).toBeInTheDocument();
  });

  it('un error de carga no se presenta como «sin alertas»', async () => {
    simularApi({
      'GET /api/alertas': () => ({
        status: 500,
        body: { codigo: 'ERROR', mensaje: 'Fallo ficticio' },
      }),
    });
    abrir();
    expect(await screen.findByRole('alert')).toHaveTextContent('Fallo ficticio');
    expect(screen.queryByText('Sin alertas pendientes')).not.toBeInTheDocument();
  });

  it('informa que no hay estimaciones y qué falta, solo con permiso', async () => {
    const rutas = {
      'GET /api/alertas': ok(respuesta()),
      'GET /api/reportes/estimaciones': ok({
        disponible: false,
        calculadoEn: '2026-12-13T12:00:00Z',
        motivo: 'No hay matrícula registrada.',
        datos: [{ nombre: 'Matrícula', registrado: 'ninguna', falta: 'matrícula por periodo' }],
      }),
    };
    const llamadas = simularApi(rutas);
    const { unmount } = abrir(true);
    expect(await screen.findByText('No hay matrícula registrada.')).toBeInTheDocument();
    unmount();
    llamadas.length = 0;
    abrir(false);
    await screen.findByText('Sin alertas pendientes');
    expect(screen.queryByText(/Estimaciones de demanda/)).not.toBeInTheDocument();
    expect(llamadas.map((l) => l.clave)).not.toContain('GET /api/reportes/estimaciones');
  });
});
