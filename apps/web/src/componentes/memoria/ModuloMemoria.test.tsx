import { renderConRuta } from '../../pruebas.tsx';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { DetalleEvento, DetallePasantia, Participante, Titulado } from '../../api/memoria.ts';
import { paginaDe } from '../../paginaDePrueba.ts';
import ModuloMemoria from './ModuloMemoria.tsx';

/** Incremento 5, MOD-12 (RF-23): memoria institucional. Personas y documentos ficticios. */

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
const PDF = { id: 9, nombre: 'respaldo.pdf', tamanoBytes: 1024 };

const TITULADO: Titulado = {
  id: 2,
  estudianteNombre: 'Estudiante Ficticio',
  estudianteRegistro: 'F0000001',
  modalidad: 'Modalidad ficticia',
  fechaDefensa: '2024-05-10',
  notaFinal: 85.5,
  numeroTitulo: null,
  observacion: null,
  acta: PDF,
  registradoEn: '2026-12-10T12:00:00Z',
  registradoPor: PERSONA,
};

const PASANTIA: DetallePasantia = {
  pasantia: {
    id: 6,
    tipo: 'PASANTIA',
    estudianteNombre: 'Estudiante Pasante',
    estudianteRegistro: 'F0000002',
    empresaDestino: 'Empresa Ficticia S.A.',
    fechaSolicitud: '2026-09-01',
    estado: 'ACEPTADA_POR_EMPRESA',
    registradoEn: '2026-12-10T12:00:00Z',
    registradoPor: PERSONA,
  },
  carta: PDF,
  historial: [],
};

const PARTICIPANTE: Participante = {
  id: 31,
  nombreCompleto: 'Asistente Ficticio',
  registroUniversitario: null,
  correo: 'asistente.ficticio@example.org',
  celular: null,
  certificados: 0,
  registradoEn: '2026-12-10T12:00:00Z',
};

const EVENTO: DetalleEvento = {
  evento: {
    id: 5,
    nombre: 'Seminario ficticio',
    tipo: 'Seminario',
    fechaInicio: '2026-10-05',
    fechaFin: '2026-10-05',
    lugarOEnlace: 'Auditorio ficticio',
    expositor: 'Expositor Ficticio',
    participantesEstimados: 40,
    asistentes: 1,
    registradoEn: '2026-12-10T12:00:00Z',
    registradoPor: PERSONA,
  },
  documentos: [],
  aviso: 'Los certificados se adjuntan en PDF; el sistema no los envía.',
};

afterEach(() => {
  vi.unstubAllGlobals();
});

function render(ruta: string, puedeDarVistoBueno = false) {
  return renderConRuta(
    <ModuloMemoria
      puedeRegistrar
      puedeDarVistoBueno={puedeDarVistoBueno}
      onSesionTerminada={vi.fn()}
    />,
    ruta,
  );
}

test('registra un titulado con su acta y luego su número de título', async () => {
  const usuario = userEvent.setup();
  let titulados: Titulado[] = [];
  const llamadas = simularApi({
    'GET /api/titulados?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe(titulados) }),
    'GET /api/titulados/resumen': () => ({
      status: 200,
      body: {
        desde: 2021,
        hasta: 2026,
        filas: titulados.length
          ? [{ anio: 2024, modalidad: 'Modalidad ficticia', cantidad: 1 }]
          : [],
      },
    }),
    'GET /api/titulados/modalidades': () => ({ status: 200, body: ['Modalidad ficticia'] }),
    'POST /api/titulados': () => {
      titulados = [TITULADO];
      return { status: 201, body: TITULADO };
    },
    'POST /api/titulados/2/titulo': () => {
      titulados = [{ ...TITULADO, numeroTitulo: 'T-0001' }];
      return { status: 201, body: titulados[0] };
    },
  });
  render('/titulados');

  expect(await screen.findByText('Sin titulados')).toBeInTheDocument();
  await usuario.click(screen.getByRole('button', { name: 'Registrar titulado' }));
  await usuario.type(screen.getByLabelText('Nombre del estudiante'), 'Estudiante Ficticio');
  await usuario.type(screen.getByLabelText('Registro universitario'), 'F0000001');
  await usuario.type(screen.getByLabelText('Modalidad de titulación'), 'Modalidad ficticia');
  await usuario.type(screen.getByLabelText('Fecha de defensa'), '2024-05-10');
  await usuario.type(screen.getByLabelText('Nota final (0–100)'), '85.5');
  const cajon = screen.getByRole('form', { name: 'Registrar titulado' });
  const registrar = within(cajon).getByRole('button', { name: 'Registrar titulado' });
  // Sin el acta no se registra.
  expect(registrar).toBeDisabled();
  await usuario.upload(
    screen.getByLabelText('Acta de defensa (PDF)'),
    new File(['%PDF-1.7'], 'acta.pdf', { type: 'application/pdf' }),
  );
  await usuario.click(registrar);

  const tabla = await screen.findByRole('table', { name: /^Titulados\s*\(/ });
  expect(await within(tabla).findByText('Estudiante Ficticio')).toBeInTheDocument();
  const resumen = await screen.findByRole('table', { name: /por año y modalidad/ });
  expect(within(resumen).getAllByText('1').length).toBeGreaterThan(0);
  const envio = llamadas.find((l) => l.clave === 'POST /api/titulados');
  expect(JSON.parse(await ((envio?.init?.body as FormData).get('datos') as Blob).text())).toEqual({
    estudianteNombre: 'Estudiante Ficticio',
    estudianteRegistro: 'F0000001',
    modalidad: 'Modalidad ficticia',
    fechaDefensa: '2024-05-10',
    notaFinal: 85.5,
    observacion: null,
  });

  await usuario.click(within(tabla).getByRole('button', { name: /Registrar número/ }));
  await usuario.type(screen.getByLabelText('Número de título en provisión nacional'), 'T-0001');
  const cajonNumero = screen.getByRole('form', { name: 'Registrar número de título' });
  await usuario.click(within(cajonNumero).getByRole('button', { name: 'Registrar número' }));
  expect(await within(tabla).findByText('T-0001')).toBeInTheDocument();
}, 15_000);

test('solo el Director da el visto bueno a una pasantía aceptada', async () => {
  simularApi({ 'GET /api/pasantias/6': () => ({ status: 200, body: PASANTIA }) });
  const { unmount } = render('/pasantias/6');

  expect(await screen.findByText(/falta la entrevista y el visto bueno/)).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Dar visto bueno' })).not.toBeInTheDocument();
  unmount();

  const usuario = userEvent.setup();
  const llamadas = simularApi({
    'GET /api/pasantias/6': () => ({ status: 200, body: PASANTIA }),
    'POST /api/pasantias/6/estado': () => ({
      status: 201,
      body: {
        ...PASANTIA,
        pasantia: { ...PASANTIA.pasantia, estado: 'CON_VISTO_BUENO' },
        historial: [
          {
            estado: 'CON_VISTO_BUENO',
            observacion: 'Entrevista realizada',
            documento: null,
            registradoEn: '2026-12-10T13:00:00Z',
            registradoPor: PERSONA,
          },
        ],
      },
    }),
  });
  render('/pasantias/6', true);
  await usuario.click(await screen.findByRole('button', { name: 'Dar visto bueno' }));
  await usuario.type(screen.getByLabelText(/Observación/), 'Entrevista realizada');
  const cajon = screen.getByRole('form', { name: 'Dar visto bueno' });
  await usuario.click(within(cajon).getByRole('button', { name: 'Dar visto bueno' }));

  expect(await screen.findByText('Entrevista realizada')).toBeInTheDocument();
  const envio = llamadas.find((l) => l.clave === 'POST /api/pasantias/6/estado');
  expect(JSON.parse(await ((envio?.init?.body as FormData).get('datos') as Blob).text())).toEqual({
    estado: 'CON_VISTO_BUENO',
    observacion: 'Entrevista realizada',
  });
});

test('la carta enviada exige el PDF del Director', async () => {
  simularApi({
    'GET /api/pasantias/6': () => ({
      status: 200,
      body: { ...PASANTIA, pasantia: { ...PASANTIA.pasantia, estado: 'SOLICITADA' } },
    }),
  });
  const usuario = userEvent.setup();
  render('/pasantias/6');

  await usuario.click(await screen.findByRole('button', { name: 'Registrar carta enviada' }));
  const cajon = screen.getByRole('form', { name: 'Registrar carta enviada' });
  const registrar = within(cajon).getByRole('button', { name: 'Registrar carta enviada' });
  expect(registrar).toBeDisabled();
  await usuario.upload(
    screen.getByLabelText('Carta del Director (PDF)'),
    new File(['%PDF-1.7'], 'carta.pdf', { type: 'application/pdf' }),
  );
  expect(registrar).toBeEnabled();
});

test('registra asistentes con datos mínimos y vincula su certificado', async () => {
  const usuario = userEvent.setup();
  let participantes: Participante[] = [];
  const llamadas = simularApi({
    'GET /api/eventos/5': () => ({
      status: 200,
      body: { ...EVENTO, evento: { ...EVENTO.evento, asistentes: 0 } },
    }),
    'GET /api/eventos/5/participantes?pagina=0&tamano=20': () => ({
      status: 200,
      body: paginaDe(participantes),
    }),
    'POST /api/eventos/5/participantes': () => {
      participantes = [PARTICIPANTE];
      return { status: 201, body: PARTICIPANTE };
    },
    'POST /api/eventos/5/documentos': () => {
      participantes = [{ ...PARTICIPANTE, certificados: 1 }];
      return {
        status: 201,
        body: {
          ...EVENTO,
          documentos: [
            {
              id: 1,
              tipo: 'CERTIFICADO',
              participanteId: 31,
              participanteNombre: 'Asistente Ficticio',
              documento: PDF,
              registradoEn: '2026-12-10T13:00:00Z',
              registradoPor: PERSONA,
            },
          ],
        },
      };
    },
  });
  render('/eventos/5');

  expect(await screen.findByText('Sin asistentes')).toBeInTheDocument();
  await usuario.click(screen.getByRole('button', { name: 'Registrar asistente' }));
  expect(screen.getByLabelText(/Celular/)).not.toBeRequired();
  expect(screen.getByLabelText(/Registro universitario/)).not.toBeRequired();
  await usuario.type(screen.getByLabelText('Nombre completo'), 'Asistente Ficticio');
  await usuario.type(screen.getByLabelText('Correo'), 'asistente.ficticio@example.org');
  const cajon = screen.getByRole('form', { name: 'Registrar asistente' });
  await usuario.click(within(cajon).getByRole('button', { name: 'Registrar asistente' }));

  const tabla = await screen.findByRole('table', { name: /Asistentes/ });
  await usuario.click(
    await within(tabla).findByRole('button', { name: /certificado de Asistente Ficticio/ }),
  );
  await usuario.upload(
    screen.getByLabelText('Documento (PDF)'),
    new File(['%PDF-1.7'], 'certificado.pdf', { type: 'application/pdf' }),
  );
  const cajonDoc = screen.getByRole('form', { name: 'Adjuntar certificado' });
  await usuario.click(within(cajonDoc).getByRole('button', { name: 'Adjuntar certificado' }));

  expect(await screen.findByText('Certificado de Asistente Ficticio')).toBeInTheDocument();
  const asistente = llamadas.find((l) => l.clave === 'POST /api/eventos/5/participantes');
  expect(JSON.parse(asistente?.init?.body as string)).toEqual({
    nombreCompleto: 'Asistente Ficticio',
    registroUniversitario: null,
    correo: 'asistente.ficticio@example.org',
    celular: null,
  });
  const documento = llamadas.find((l) => l.clave === 'POST /api/eventos/5/documentos');
  expect(
    JSON.parse(await ((documento?.init?.body as FormData).get('datos') as Blob).text()),
  ).toEqual({ tipo: 'CERTIFICADO', participanteId: 31 });
});

test('la pestaña de eventos muestra el mes frente a la meta de referencia', async () => {
  const anio = new Date().getFullYear();
  const mes = new Date().getMonth() + 1;
  simularApi({
    'GET /api/eventos?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([EVENTO.evento]) }),
    [`GET /api/eventos/meta?anio=${anio}`]: () => ({
      status: 200,
      body: {
        anio,
        meta: 2,
        meses: Array.from({ length: 12 }, (_, i) => ({
          mes: i + 1,
          eventos: i + 1 === mes ? 1 : 2,
        })),
      },
    }),
  });
  render('/eventos');

  const meta = await screen.findByRole('list', { name: `Meta de eventos ${anio}` });
  expect(within(meta).getByText('1 de 2')).toBeInTheDocument();
  expect(within(meta).getByText('Meta de referencia: 2 por mes')).toBeInTheDocument();
  const tabla = await screen.findByRole('table', { name: /Eventos/ });
  expect(within(tabla).getByRole('link', { name: 'Seminario ficticio' })).toHaveAttribute(
    'href',
    '/eventos/5',
  );
  expect(within(tabla).getByText('1 de 40')).toBeInTheDocument();
});
