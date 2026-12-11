import { renderConRuta } from '../../pruebas.tsx';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { DetalleGestion, ResumenGestion } from '../../api/poa.ts';
import ModuloPoa from './ModuloPoa.tsx';

/** Incremento 5, MOD-11 (RF-22): POA con montos solo para el Director. Datos ficticios. */

interface Respuesta {
  status: number;
  body?: unknown;
}

function simularApi(rutas: Record<string, (init?: RequestInit) => Respuesta>) {
  const llamadas: { clave: string; init?: RequestInit }[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init?: RequestInit) => {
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
    }),
  );
  return llamadas;
}

const PERSONA = { id: 1, nombreCompleto: 'Persona ficticia' };

const RESUMEN: ResumenGestion = {
  id: 4,
  anio: 2026,
  actividades: 2,
  cumplidas: 1,
  enCurso: 0,
  pendientes: 1,
  avancePromedio: 50,
  presupuestoTotal: 1000,
  presupuestoAsignado: 1000,
  montoEjecutado: 600,
  porcentajeEjecucion: 60,
  registradoEn: '2026-12-10T12:00:00Z',
  registradoPor: PERSONA,
};

const DETALLE: DetalleGestion = {
  gestion: RESUMEN,
  observacion: null,
  documento: { id: 9, nombre: 'poa-ficticio.pdf', tamanoBytes: 1024 },
  conMontos: true,
  actividades: [
    {
      id: 11,
      orden: 1,
      descripcion: 'Actividad ficticia A',
      meta: 'Meta ficticia A',
      presupuestoAsignado: 600,
      avance: null,
      historial: [],
    },
  ],
  aviso: 'Datos cargados a mano desde el POA firmado.',
};

const SIN_MONTOS: ResumenGestion = {
  ...RESUMEN,
  presupuestoTotal: null,
  presupuestoAsignado: null,
  montoEjecutado: null,
  porcentajeEjecucion: null,
};

afterEach(() => {
  vi.unstubAllGlobals();
});

test('el Director compara gestiones con montos y registra el avance de una actividad', async () => {
  const usuario = userEvent.setup();
  const llamadas = simularApi({
    'GET /api/poa': () => ({ status: 200, body: [RESUMEN] }),
    'GET /api/poa/4': () => ({ status: 200, body: DETALLE }),
    'POST /api/poa/actividades/11/avances': () => ({
      status: 201,
      body: {
        ...DETALLE,
        actividades: [
          {
            ...DETALLE.actividades[0],
            avance: {
              id: 1,
              fechaCorte: '2026-06-30',
              porcentajeAvance: 40,
              montoEjecutado: 200,
              estado: 'EN_CURSO',
              observacion: null,
              documento: null,
              registradoEn: '2026-12-10T12:00:00Z',
              registradoPor: PERSONA,
            },
          },
        ],
      },
    }),
  });
  renderConRuta(<ModuloPoa puedeRegistrar puedeVerMontos onSesionTerminada={vi.fn()} />);

  const tabla = await screen.findByRole('table', { name: /Comparación por gestión/ });
  expect(within(tabla).getByRole('columnheader', { name: 'Ejecutado' })).toBeInTheDocument();
  expect(await within(tabla).findByText('60 %')).toBeInTheDocument();
  await usuario.click(within(tabla).getByRole('link', { name: 'POA 2026' }));

  expect(await screen.findByRole('link', { name: 'poa-ficticio.pdf' })).toHaveAttribute(
    'href',
    '/api/poa/4/documentos/9',
  );
  await usuario.click(screen.getByRole('button', { name: /Registrar avance de la actividad 1/ }));
  await usuario.type(screen.getByLabelText('Fecha de corte'), '2026-06-30');
  await usuario.type(screen.getByLabelText('Avance físico (%)'), '40');
  await usuario.type(screen.getByLabelText('Monto ejecutado acumulado (Bs)'), '200');
  const cajon = screen.getByRole('form', { name: /Registrar avance/ });
  await usuario.click(within(cajon).getByRole('button', { name: 'Registrar avance' }));

  const actividades = await screen.findByRole('table', { name: /Actividades/ });
  expect(await within(actividades).findByText('40 %')).toBeInTheDocument();
  const envio = llamadas.find((l) => l.clave === 'POST /api/poa/actividades/11/avances');
  const cuerpo = envio?.init?.body as FormData;
  expect(JSON.parse(await (cuerpo.get('datos') as Blob).text())).toEqual({
    fechaCorte: '2026-06-30',
    porcentajeAvance: 40,
    montoEjecutado: 200,
    estado: 'EN_CURSO',
    observacion: null,
  });
});

test('quien no es Director ve el avance sin montos ni acciones de registro', async () => {
  simularApi({
    'GET /api/poa': () => ({ status: 200, body: [SIN_MONTOS] }),
    'GET /api/poa/4': () => ({
      status: 200,
      body: {
        ...DETALLE,
        gestion: SIN_MONTOS,
        documento: null,
        conMontos: false,
        actividades: [{ ...DETALLE.actividades[0], presupuestoAsignado: null }],
      },
    }),
  });
  const usuario = userEvent.setup();
  renderConRuta(
    <ModuloPoa puedeRegistrar={false} puedeVerMontos={false} onSesionTerminada={vi.fn()} />,
  );

  const tabla = await screen.findByRole('table', { name: /Comparación por gestión/ });
  expect(screen.getByText(/solo los ve el Director/)).toBeInTheDocument();
  expect(within(tabla).queryByRole('columnheader', { name: 'Ejecutado' })).not.toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Registrar POA' })).not.toBeInTheDocument();

  await usuario.click(await within(tabla).findByRole('link', { name: 'POA 2026' }));
  expect(await screen.findByRole('table', { name: /Actividades/ })).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: /Registrar avance/ })).not.toBeInTheDocument();
  expect(screen.queryByText('poa-ficticio.pdf')).not.toBeInTheDocument();
  expect(screen.queryByText(/ejecución/)).not.toBeInTheDocument();
});

test('el Director registra el POA con sus actividades y el PDF firmado', async () => {
  const usuario = userEvent.setup();
  const llamadas = simularApi({
    'POST /api/poa': () => ({ status: 201, body: DETALLE }),
    'GET /api/poa/4': () => ({ status: 200, body: DETALLE }),
  });
  renderConRuta(<ModuloPoa puedeRegistrar puedeVerMontos onSesionTerminada={vi.fn()} />, '/nuevo');

  await usuario.type(await screen.findByLabelText('Gestión (año)'), '2026');
  await usuario.type(screen.getByLabelText('Presupuesto total (Bs)'), '1000');
  await usuario.upload(
    screen.getByLabelText('POA firmado (PDF)'),
    new File(['%PDF-1.7'], 'poa.pdf', { type: 'application/pdf' }),
  );
  await usuario.type(screen.getByLabelText('Actividad 1'), 'Actividad ficticia A');
  await usuario.type(screen.getAllByLabelText('Meta')[0]!, 'Meta A');
  await usuario.type(screen.getAllByLabelText('Presupuesto asignado (Bs)')[0]!, '600');
  await usuario.click(screen.getByRole('button', { name: 'Agregar actividad' }));
  await usuario.type(screen.getByLabelText('Actividad 2'), 'Actividad ficticia B');
  await usuario.type(screen.getAllByLabelText('Meta')[1]!, 'Meta B');
  await usuario.type(screen.getAllByLabelText('Presupuesto asignado (Bs)')[1]!, '500');
  expect(screen.getByText(/Supera el presupuesto total/)).toBeInTheDocument();
  await usuario.click(screen.getByRole('button', { name: 'Registrar POA' }));

  expect(await screen.findByRole('heading', { name: 'POA 2026' })).toBeInTheDocument();
  const envio = llamadas.find((l) => l.clave === 'POST /api/poa');
  const cuerpo = envio?.init?.body as FormData;
  expect(JSON.parse(await (cuerpo.get('datos') as Blob).text())).toEqual({
    anio: 2026,
    presupuestoTotal: 1000,
    observacion: null,
    actividades: [
      { descripcion: 'Actividad ficticia A', meta: 'Meta A', presupuestoAsignado: 600 },
      { descripcion: 'Actividad ficticia B', meta: 'Meta B', presupuestoAsignado: 500 },
    ],
  });
  expect(cuerpo.get('documento')).toBeInstanceOf(File);
}, 15_000);
