import { renderConRuta } from '../../pruebas.tsx';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type {
  Actividad,
  Avance,
  DetalleGestion,
  LecturaPoa,
  ReportePoa,
  ResumenGestion,
} from '../../api/poa.ts';
import { escala, hallazgos, variacion } from './analisisPoa.ts';
import ModuloPoa from './ModuloPoa.tsx';

/** MOD-11 (RF-22, CU-22): lectura, registro y análisis del POA. Datos ficticios. */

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
const PDF = (nombre: string) => new File(['%PDF-1.7'], nombre, { type: 'application/pdf' });

const gestion = (anio: number, total: number, cambios: Partial<ResumenGestion> = {}) =>
  ({
    id: anio - 2022,
    anio,
    actividades: 2,
    cumplidas: 1,
    enCurso: 0,
    pendientes: 1,
    conAvance: 1,
    avancePromedio: 50,
    presupuestoTotal: total,
    presupuestoAsignado: total,
    montoEjecutado: total * 0.6,
    porcentajeEjecucion: 60,
    firmado: true,
    digital: false,
    registradoEn: '2026-12-10T12:00:00Z',
    registradoPor: PERSONA,
    ...cambios,
  }) satisfies ResumenGestion;

const ACTIVIDAD: Actividad = {
  id: 11,
  orden: 1,
  codigo: '1.1',
  descripcion: 'Actividad ficticia A',
  indicador: null,
  meta: 'Meta ficticia A',
  responsable: 'Unidad ficticia',
  presupuestoAsignado: 600,
  avance: null,
  historial: [],
};

const DETALLE: DetalleGestion = {
  gestion: gestion(2026, 1000),
  observacion: null,
  documentos: [
    {
      id: 9,
      tipo: 'FIRMADO',
      nombre: 'poa-ficticio.pdf',
      tamanoBytes: 1024,
      registradoEn: '2026-12-10T12:00:00Z',
      registradoPor: PERSONA,
    },
  ],
  conMontos: true,
  actividades: [ACTIVIDAD],
  partidas: [{ codigo: '99900', descripcion: 'Partida ficticia', monto: 1000 }],
  aviso: 'Datos tomados del documento del POA.',
};

const historica = (
  descripcion: string,
  ...filas: [number, number, 'CUMPLIDA' | 'EN_CURSO' | null][]
) => ({
  descripcion,
  gestiones: filas.map(([anio, presupuesto, estado]) => ({
    anio,
    meta: null,
    presupuesto,
    ejecutado: estado && presupuesto,
    avance: estado && (estado === 'CUMPLIDA' ? 100 : 40),
    estado,
  })),
});

const REPORTE: ReportePoa = {
  conMontos: true,
  gestiones: [gestion(2024, 500), gestion(2025, 800), gestion(2026, 1000)],
  actividades: [
    historica(
      'Actividad ficticia A',
      [2024, 300, 'EN_CURSO'],
      [2025, 300, 'EN_CURSO'],
      [2026, 600, null],
    ),
    historica('Actividad ficticia B', [2024, 200, 'CUMPLIDA'], [2025, 500, 'CUMPLIDA']),
    historica('Actividad ficticia C', [2026, 400, 'CUMPLIDA']),
  ],
  partidas: [
    {
      codigo: '99900',
      descripcion: 'Partida ficticia',
      gestiones: [
        { anio: 2025, monto: 800 },
        { anio: 2026, monto: 1000 },
      ],
    },
  ],
};

const sinMontos = (g: ResumenGestion): ResumenGestion => ({
  ...g,
  presupuestoTotal: null,
  presupuestoAsignado: null,
  montoEjecutado: null,
  porcentajeEjecucion: null,
});

beforeEach(() => {
  URL.createObjectURL = vi.fn(() => 'blob:ficticio');
  URL.revokeObjectURL = vi.fn();
});

afterEach(() => {
  vi.unstubAllGlobals();
});

test('el análisis describe los cambios entre gestiones sin pronosticar', () => {
  const textos = hallazgos(REPORTE, REPORTE.gestiones).map((h) => `${h.titulo}. ${h.detalle}`);
  expect(textos[0]).toBe(
    'El presupuesto de 2026 subió 25\u00a0% respecto de 2025. Son Bs 200,00 más. Desde 2024 el cambio es de +100\u00a0%.',
  );
  expect(textos[1]).toMatch(/«Actividad ficticia A» concentra 60\u00a0% de lo asignado/);
  expect(textos[2]).toMatch(/subió Bs 300,00.*Pasó de Bs 300,00 en 2025 a Bs 600,00 en 2026/);
  expect(textos[3]).toMatch(
    /No estaban en 2025: «Actividad ficticia C».*ya no: «Actividad ficticia B»/,
  );
  expect(textos[4]).toMatch(/no llegó a cumplirse en 2 de 2 gestiones anteriores/);
  expect(variacion(0, 10)).toBeNull();
  expect(variacion(null, 10)).toBeNull();
  expect(escala(456_000)).toEqual([0, 200_000, 400_000, 600_000]);
});

test('el Director ve el análisis, los gráficos y las tablas equivalentes', async () => {
  simularApi({ 'GET /api/poa/reporte': () => ({ status: 200, body: REPORTE }) });
  renderConRuta(<ModuloPoa puedeRegistrar puedeVerMontos onSesionTerminada={vi.fn()} />);

  expect(await screen.findByText(/El presupuesto de 2026 subió/)).toBeInTheDocument();
  const grafico = screen.getByRole('group', { name: 'Presupuesto por gestión' });
  expect(
    within(grafico).getByLabelText('2026. Presupuesto total: Bs 1.000,00. Ejecutado: Bs 600,00.'),
  ).toBeInTheDocument();
  expect(screen.getByRole('heading', { name: 'En qué se gasta' })).toBeInTheDocument();

  const tabla = screen.getByRole('table', { name: /Comparación por gestión/ });
  expect(within(tabla).getByRole('columnheader', { name: 'Ejecutado' })).toBeInTheDocument();
  expect(within(tabla).getByRole('link', { name: 'POA 2026' })).toBeInTheDocument();
  const historia = screen.getByRole('table', { name: /Actividades a lo largo de los años/ });
  expect(within(historia).getByRole('columnheader', { name: '2024' })).toBeInTheDocument();
});

test('sin avances registrados no muestra ejecución ni la toma como cero', async () => {
  const g = gestion(2026, 1000, { conAvance: 0, avancePromedio: 0, montoEjecutado: 0 });
  simularApi({
    'GET /api/poa/reporte': () => ({ status: 200, body: { ...REPORTE, gestiones: [g] } }),
  });
  renderConRuta(<ModuloPoa puedeRegistrar puedeVerMontos onSesionTerminada={vi.fn()} />);

  await screen.findByRole('group', { name: 'Presupuesto por gestión' });
  expect(screen.queryByText('Avance físico promedio')).not.toBeInTheDocument();
  expect(screen.queryByText('del presupuesto ejecutado')).not.toBeInTheDocument();
  expect(screen.getByLabelText('2026. Presupuesto total: Bs 1.000,00.')).toBeInTheDocument();
});

test('quien no es Director ve el avance sin montos, documentos ni acciones', async () => {
  const usuario = userEvent.setup();
  simularApi({
    'GET /api/poa/reporte': () => ({
      status: 200,
      body: {
        conMontos: false,
        gestiones: REPORTE.gestiones.map(sinMontos),
        actividades: REPORTE.actividades.map((a) => ({
          ...a,
          gestiones: a.gestiones.map((g) => ({ ...g, presupuesto: null, ejecutado: null })),
        })),
        partidas: [],
      },
    }),
    'GET /api/poa/4': () => ({
      status: 200,
      body: {
        ...DETALLE,
        gestion: sinMontos(DETALLE.gestion),
        documentos: [],
        partidas: [],
        conMontos: false,
        actividades: [{ ...ACTIVIDAD, presupuestoAsignado: null }],
      },
    }),
  });
  renderConRuta(
    <ModuloPoa puedeRegistrar={false} puedeVerMontos={false} onSesionTerminada={vi.fn()} />,
  );

  const tabla = await screen.findByRole('table', { name: /Comparación por gestión/ });
  expect(screen.getByText(/solo los ve el Director/)).toBeInTheDocument();
  expect(await within(tabla).findByRole('link', { name: 'POA 2026' })).toBeInTheDocument();
  expect(screen.queryByText(/Bs /)).not.toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Registrar POA' })).not.toBeInTheDocument();

  await usuario.click(within(tabla).getByRole('link', { name: 'POA 2026' }));
  expect(await screen.findByRole('table', { name: /Actividades/ })).toBeInTheDocument();
  expect(screen.queryByRole('tab', { name: /Documentos/ })).not.toBeInTheDocument();
  expect(screen.queryByRole('tab', { name: /Distribución/ })).not.toBeInTheDocument();
  expect(screen.queryByRole('button', { name: /Registrar avance/ })).not.toBeInTheDocument();
});

test('lee el documento, avisa lo que falta y registra lo comprobado con ambos PDF', async () => {
  const usuario = userEvent.setup();
  const lectura: LecturaPoa = {
    anio: 2026,
    presupuestoTotal: 1000,
    digital: false,
    actividades: [
      {
        codigo: '1.1',
        descripcion: 'Actividad ficticia A',
        indicador: 'Equipos',
        meta: '10 equipos',
        responsable: 'Unidad ficticia',
        presupuesto: 600,
      },
      {
        codigo: '1.2',
        descripcion: 'Actividad ficticia B',
        indicador: null,
        meta: null,
        responsable: null,
        presupuesto: null,
      },
    ],
    partidas: [{ codigo: '99900', descripcion: 'Partida ficticia', monto: 1000 }],
    avisos: ['Actividades cuyo presupuesto no se pudo leer: 1.'],
  };
  const llamadas = simularApi({
    'POST /api/poa/lectura': () => ({ status: 200, body: lectura }),
    'POST /api/poa': () => ({ status: 201, body: DETALLE }),
    'GET /api/poa/4': () => ({ status: 200, body: DETALLE }),
  });
  renderConRuta(<ModuloPoa puedeRegistrar puedeVerMontos onSesionTerminada={vi.fn()} />, '/nuevo');

  const boton = await screen.findByRole('button', { name: 'Leer los datos del documento' });
  expect(boton).toBeDisabled();
  await usuario.upload(screen.getByLabelText('POA firmado (PDF escaneado)'), PDF('firmado.pdf'));
  await usuario.upload(screen.getByLabelText('POA digital (PDF)'), PDF('digital.pdf'));
  await usuario.click(boton);

  expect(await screen.findByText(/Se leyeron 2 actividades y 1 partidas/)).toBeInTheDocument();
  expect(screen.getByText(/leído con OCR: compruebe cada monto/)).toBeInTheDocument();
  expect(screen.getByLabelText('Gestión (año)')).toHaveValue(2026);
  expect(screen.getByText('Falta')).toBeInTheDocument();
  // Con los dos documentos se lee el digital.
  const leido = llamadas.find((l) => l.clave === 'POST /api/poa/lectura')?.init?.body as FormData;
  expect((leido.get('documento') as File).name).toBe('digital.pdf');

  await usuario.click(screen.getByRole('button', { name: 'Registrar POA' }));
  expect(llamadas.some((l) => l.clave === 'POST /api/poa')).toBe(false);

  await usuario.click(screen.getByRole('button', { name: 'Editar Actividad ficticia B' }));
  await usuario.type(screen.getByLabelText('Presupuesto asignado (Bs)'), '300');
  await usuario.click(screen.getByRole('button', { name: 'Guardar cambios' }));
  expect(screen.getByText(/Faltan Bs 100,00 para el presupuesto total/)).toBeInTheDocument();
  await usuario.click(screen.getByRole('button', { name: 'Registrar POA' }));

  expect(await screen.findByRole('heading', { name: 'POA 2026' })).toBeInTheDocument();
  const cuerpo = llamadas.find((l) => l.clave === 'POST /api/poa')?.init?.body as FormData;
  expect(JSON.parse(await (cuerpo.get('datos') as Blob).text())).toEqual({
    anio: 2026,
    presupuestoTotal: 1000,
    observacion: null,
    actividades: [
      {
        codigo: '1.1',
        descripcion: 'Actividad ficticia A',
        indicador: 'Equipos',
        meta: '10 equipos',
        responsable: 'Unidad ficticia',
        presupuestoAsignado: 600,
      },
      {
        codigo: '1.2',
        descripcion: 'Actividad ficticia B',
        indicador: null,
        meta: null,
        responsable: null,
        presupuestoAsignado: 300,
      },
    ],
    partidas: [{ codigo: '99900', descripcion: 'Partida ficticia', monto: 1000 }],
  });
  expect((cuerpo.get('firmado') as File).name).toBe('firmado.pdf');
  expect((cuerpo.get('digital') as File).name).toBe('digital.pdf');
}, 20_000);

test('si no se reconoce el documento se puede completar a mano', async () => {
  const usuario = userEvent.setup();
  simularApi({
    'POST /api/poa/lectura': () => ({
      status: 400,
      body: { codigo: 'POA_NO_RECONOCIDO', mensaje: 'No se reconoció ninguna tabla.' },
    }),
  });
  renderConRuta(<ModuloPoa puedeRegistrar puedeVerMontos onSesionTerminada={vi.fn()} />, '/nuevo');

  await usuario.upload(await screen.findByLabelText('POA digital (PDF)'), PDF('digital.pdf'));
  await usuario.click(screen.getByRole('button', { name: 'Leer los datos del documento' }));
  expect(await screen.findByText('No se reconoció ninguna tabla.')).toBeInTheDocument();

  await usuario.click(screen.getByRole('button', { name: 'Agregar actividad' }));
  const cajon = screen.getByRole('form', { name: 'Agregar actividad' });
  await usuario.type(within(cajon).getByLabelText('Actividad'), 'Escrita a mano');
  await usuario.type(within(cajon).getByLabelText('Presupuesto asignado (Bs)'), '50');
  await usuario.click(within(cajon).getByRole('button', { name: 'Agregar' }));
  expect(screen.getByText('Escrita a mano')).toBeInTheDocument();
}, 15_000);

test('muestra los documentos guardados y agrega el que falta', async () => {
  const usuario = userEvent.setup();
  const digital = { ...DETALLE.documentos[0]!, id: 10, tipo: 'DIGITAL', nombre: 'nuevo.pdf' };
  const llamadas = simularApi({
    'GET /api/poa/4': () => ({ status: 200, body: DETALLE }),
    'GET /api/poa/4/documentos/9': () => ({ status: 200, body: {} }),
    'GET /api/poa/4/documentos/10': () => ({ status: 200, body: {} }),
    'POST /api/poa/4/documentos?tipo=DIGITAL': () => ({
      status: 201,
      body: { ...DETALLE, documentos: [digital, ...DETALLE.documentos] },
    }),
  });
  renderConRuta(<ModuloPoa puedeRegistrar puedeVerMontos onSesionTerminada={vi.fn()} />, '/4');

  await usuario.click(await screen.findByRole('tab', { name: /Documentos/ }));
  expect(await screen.findByTitle('POA firmado: poa-ficticio.pdf')).toBeInTheDocument();
  expect(screen.getByRole('link', { name: /Descargar poa-ficticio.pdf/ })).toHaveAttribute(
    'href',
    '/api/poa/4/documentos/9',
  );
  await usuario.click(screen.getByRole('button', { name: 'Agregar digital' }));
  await usuario.upload(screen.getByLabelText('Documento (PDF)'), PDF('nuevo.pdf'));
  await usuario.click(screen.getByRole('button', { name: 'Agregar documento' }));
  expect(await screen.findByTitle('POA digital: nuevo.pdf')).toBeInTheDocument();
  expect(llamadas.some((l) => l.clave === 'POST /api/poa/4/documentos?tipo=DIGITAL')).toBe(true);
}, 15_000);

test('el Director registra el avance de una actividad', async () => {
  const usuario = userEvent.setup();
  const avance: Avance = {
    id: 1,
    fechaCorte: '2026-06-30',
    porcentajeAvance: 40,
    montoEjecutado: 200,
    estado: 'EN_CURSO',
    observacion: null,
    documento: null,
    registradoEn: '2026-12-10T12:00:00Z',
    registradoPor: PERSONA,
  };
  const llamadas = simularApi({
    'GET /api/poa/4': () => ({ status: 200, body: DETALLE }),
    'POST /api/poa/actividades/11/avances': () => ({
      status: 201,
      body: { ...DETALLE, actividades: [{ ...ACTIVIDAD, avance }] },
    }),
  });
  renderConRuta(<ModuloPoa puedeRegistrar puedeVerMontos onSesionTerminada={vi.fn()} />, '/4');

  await usuario.click(
    await screen.findByRole('button', { name: /Registrar avance de la actividad 1/ }),
  );
  await usuario.type(screen.getByLabelText('Fecha de corte'), '2026-06-30');
  await usuario.type(screen.getByLabelText('Avance físico (%)'), '40');
  await usuario.type(screen.getByLabelText('Monto ejecutado acumulado (Bs)'), '200');
  const cajon = screen.getByRole('form', { name: /Registrar avance/ });
  await usuario.click(within(cajon).getByRole('button', { name: 'Registrar avance' }));

  const actividades = await screen.findByRole('table', { name: /Actividades/ });
  expect(await within(actividades).findByText('40 %')).toBeInTheDocument();
  const envio = llamadas.find((l) => l.clave === 'POST /api/poa/actividades/11/avances');
  expect(JSON.parse(await ((envio?.init?.body as FormData).get('datos') as Blob).text())).toEqual({
    fechaCorte: '2026-06-30',
    porcentajeAvance: 40,
    montoEjecutado: 200,
    estado: 'EN_CURSO',
    observacion: null,
  });
}, 15_000);
