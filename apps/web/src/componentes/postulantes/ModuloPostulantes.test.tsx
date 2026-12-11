import { renderConRuta } from '../../pruebas.tsx';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type {
  DetalleConvocatoria,
  DetallePostulacion,
  ResumenPostulacion,
} from '../../api/postulantes.ts';
import { paginaDe } from '../../paginaDePrueba.ts';
import ModuloPostulantes from './ModuloPostulantes.tsx';

/** Incremento 5, MOD-10 (validación del 2026-12-11): estados, datos mínimos y recepción física. */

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

const CONVOCATORIA: DetalleConvocatoria = {
  convocatoria: {
    id: 3,
    titulo: 'Convocatoria ficticia 2026',
    fechaInicio: '2026-11-02',
    fechaCierre: '2026-11-20',
    estado: 'ABIERTA',
    postulaciones: 1,
    registradoEn: '2026-12-09T12:00:00Z',
    registradoPor: PERSONA,
  },
  criterios: 'Criterio ficticio A.\nCriterio ficticio B.',
  historial: [
    { estado: 'ABIERTA', registradoEn: '2026-12-09T13:00:00Z', registradoPor: PERSONA },
    { estado: 'BORRADOR', registradoEn: '2026-12-09T12:00:00Z', registradoPor: PERSONA },
  ],
  aviso: 'Los criterios son el texto registrado para esta convocatoria.',
};

const CERRADA: DetalleConvocatoria = {
  ...CONVOCATORIA,
  convocatoria: { ...CONVOCATORIA.convocatoria, estado: 'CERRADA' },
};

const POSTULACION: ResumenPostulacion = {
  id: 8,
  convocatoriaId: 3,
  nombrePostulante: 'Postulante ficticio',
  fechaRecepcion: '2026-11-10',
  recibidaFueraDeFechas: false,
  estado: 'RECIBIDA',
  curriculums: 1,
  registradoEn: '2026-12-09T12:00:00Z',
  registradoPor: PERSONA,
};

const DETALLE: DetallePostulacion = {
  postulacion: POSTULACION,
  convocatoriaTitulo: CONVOCATORIA.convocatoria.titulo,
  convocatoriaEstado: 'ABIERTA',
  datos: {
    ci: '0000000 FIC',
    correo: 'postulante.ficticio@example.org',
    telefono: '70000000',
    tieneDiplomado: true,
    tieneMaestria: false,
    areaInteres: 'Bases de datos (área ficticia)',
  },
  observacion: null,
  curriculums: [
    {
      id: 21,
      nombre: 'cv-ficticio.pdf',
      formato: 'PDF',
      tamanoBytes: 2048,
      sha256: 'a'.repeat(64),
      registradoEn: '2026-12-09T13:00:00Z',
      registradoPor: PERSONA,
    },
  ],
  historial: [
    {
      estado: 'RECIBIDA',
      resultado: null,
      registradoEn: '2026-12-09T12:00:00Z',
      registradoPor: PERSONA,
    },
  ],
  aviso: 'Un postulante no es un docente activo.',
};

const CONFIGURACION = {
  cargaHabilitada: true,
  extensiones: ['pdf'],
  tamanoMaximoBytes: 25 * 1024 * 1024,
};

const LISTA = 'GET /api/convocatorias-docentes?pagina=0&tamano=20';
const POSTULACIONES = 'GET /api/convocatorias-docentes/3/postulaciones?pagina=0&tamano=20';

afterEach(() => {
  vi.unstubAllGlobals();
});

async function llenarDatosMinimos(usuario: ReturnType<typeof userEvent.setup>, recepcion: string) {
  await usuario.type(screen.getByLabelText('Nombre completo'), 'Postulante ficticio');
  await usuario.type(screen.getByLabelText('CI'), '0000000 FIC');
  await usuario.type(screen.getByLabelText('Correo'), 'postulante.ficticio@example.org');
  await usuario.type(screen.getByLabelText('Teléfono'), '70000000');
  await usuario.selectOptions(screen.getByLabelText('¿Tiene diplomado?'), 'SI');
  await usuario.selectOptions(screen.getByLabelText('¿Tiene maestría?'), 'NO');
  await usuario.type(screen.getByLabelText('Área de interés o materias'), 'Bases de datos');
  await usuario.type(screen.getByLabelText('Fecha de recepción'), recepcion);
}

test('el Director registra la postulación con sus datos mínimos y su CV', async () => {
  const usuario = userEvent.setup();
  let postulaciones = [] as ResumenPostulacion[];
  const llamadas = simularApi({
    [LISTA]: () => ({ status: 200, body: paginaDe([CONVOCATORIA.convocatoria]) }),
    'GET /api/convocatorias-docentes/3': () => ({ status: 200, body: CONVOCATORIA }),
    [POSTULACIONES]: () => ({ status: 200, body: paginaDe(postulaciones) }),
    'POST /api/convocatorias-docentes/3/postulaciones': () => {
      const tardia: ResumenPostulacion = {
        ...POSTULACION,
        estado: 'FUERA_DE_PLAZO',
        fechaRecepcion: '2026-11-25',
      };
      postulaciones = [tardia];
      return { status: 201, body: { ...DETALLE, postulacion: tardia } };
    },
    'GET /api/postulaciones-docentes/configuracion-cv': () => ({
      status: 200,
      body: CONFIGURACION,
    }),
  });

  renderConRuta(
    <ModuloPostulantes
      puedeRegistrar
      puedeGestionarCv
      puedeRecibir={false}
      onSesionTerminada={vi.fn()}
    />,
  );

  const lista = await screen.findByRole('table', { name: /Convocatorias/ });
  expect(await within(lista).findByText('Abierta')).toBeInTheDocument();
  await usuario.click(within(lista).getByRole('link', { name: 'Convocatoria ficticia 2026' }));
  expect(await screen.findByText(/Criterio ficticio B/)).toBeInTheDocument();
  expect(await screen.findByText('No hay postulaciones registradas.')).toBeInTheDocument();
  // El paso siguiente de una convocatoria abierta es cerrarla.
  expect(screen.getByRole('button', { name: 'Cerrar convocatoria' })).toBeInTheDocument();

  await usuario.click(screen.getByRole('button', { name: 'Registrar postulación' }));
  await llenarDatosMinimos(usuario, '2026-11-25');
  // La fecha cae fuera de la convocatoria: se avisa antes de registrar.
  expect(screen.getByText(/quedará fuera de plazo/)).toBeInTheDocument();
  const cajon = screen.getByRole('form', { name: 'Registrar postulación' });
  const registrar = within(cajon).getByRole('button', { name: 'Registrar postulación' });
  expect(registrar).toBeDisabled();
  const pdf = new File(['%PDF-1.7 ficticio'], 'cv-ficticio.pdf', { type: 'application/pdf' });
  await usuario.upload(screen.getByLabelText('Currículum (PDF)'), pdf);
  await usuario.click(registrar);

  const tabla = await screen.findByRole('table', { name: /Postulaciones/ });
  expect(await within(tabla).findByText('Fuera de plazo')).toBeInTheDocument();
  const envio = llamadas.find(
    (l) => l.clave === 'POST /api/convocatorias-docentes/3/postulaciones',
  );
  const cuerpo = envio?.init?.body as FormData;
  expect(JSON.parse(await (cuerpo.get('datos') as Blob).text())).toEqual({
    nombrePostulante: 'Postulante ficticio',
    ci: '0000000 FIC',
    correo: 'postulante.ficticio@example.org',
    telefono: '70000000',
    tieneDiplomado: true,
    tieneMaestria: false,
    areaInteres: 'Bases de datos',
    fechaRecepcion: '2026-11-25',
    observacion: null,
  });
  expect(cuerpo.get('curriculum')).toBeInstanceOf(File);
}, 15_000);

test('con la convocatoria cerrada el Director registra la evaluación con su resultado', async () => {
  const usuario = userEvent.setup();
  const evaluada: DetallePostulacion = {
    ...DETALLE,
    convocatoriaEstado: 'CERRADA',
    postulacion: { ...POSTULACION, estado: 'EN_EVALUACION' },
  };
  const llamadas = simularApi({
    'GET /api/postulaciones-docentes/8': () => ({ status: 200, body: evaluada }),
    'POST /api/postulaciones-docentes/8/estado': () => ({
      status: 201,
      body: {
        ...evaluada,
        postulacion: { ...POSTULACION, estado: 'NO_SELECCIONADA' },
        historial: [
          {
            estado: 'NO_SELECCIONADA',
            resultado: 'Comunicado por correo',
            registradoEn: '2026-12-10T12:00:00Z',
            registradoPor: PERSONA,
          },
          ...DETALLE.historial,
        ],
      },
    }),
  });

  renderConRuta(
    <ModuloPostulantes
      puedeRegistrar
      puedeGestionarCv
      puedeRecibir={false}
      onSesionTerminada={vi.fn()}
    />,
    '/3/postulaciones/8',
  );

  expect(await screen.findByText('postulante.ficticio@example.org')).toBeInTheDocument();
  expect(screen.getByRole('link', { name: /Descargar cv-ficticio.pdf/ })).toHaveAttribute(
    'href',
    '/api/postulaciones-docentes/8/curriculums/21',
  );
  expect(screen.getByRole('link', { name: 'Registrar como docente' })).toHaveAttribute(
    'href',
    '/docentes/nuevo?postulacion=8&nombre=Postulante+ficticio',
  );
  // Con la convocatoria cerrada ya no se reemplaza el CV.
  expect(screen.queryByRole('button', { name: 'Reemplazar CV' })).not.toBeInTheDocument();

  await usuario.click(screen.getByRole('button', { name: 'Registrar evaluación' }));
  await usuario.selectOptions(screen.getByLabelText('Nuevo estado'), 'NO_SELECCIONADA');
  expect(screen.getByLabelText(/Resultado comunicado/)).toBeRequired();
  await usuario.type(screen.getByLabelText(/Resultado comunicado/), 'Comunicado por correo');
  const cajon = screen.getByRole('form', { name: 'Registrar evaluación' });
  await usuario.click(within(cajon).getByRole('button', { name: 'Registrar evaluación' }));

  expect(await screen.findByText('Comunicado por correo')).toBeInTheDocument();
  const envio = llamadas.find((l) => l.clave === 'POST /api/postulaciones-docentes/8/estado');
  expect(JSON.parse(envio?.init?.body as string)).toEqual({
    estado: 'NO_SELECCIONADA',
    resultado: 'Comunicado por correo',
  });
});

test('Secretaría registra la recepción física sin ver postulaciones', async () => {
  const usuario = userEvent.setup();
  const llamadas = simularApi({
    [LISTA]: () => ({ status: 200, body: paginaDe([CERRADA.convocatoria]) }),
    'GET /api/convocatorias-docentes/3': () => ({ status: 200, body: CERRADA }),
    'GET /api/postulaciones-docentes/configuracion-cv': () => ({
      status: 200,
      body: CONFIGURACION,
    }),
    'POST /api/convocatorias-docentes/3/recepciones': () => ({
      status: 201,
      body: {
        id: 41,
        convocatoriaId: 3,
        convocatoriaTitulo: CONVOCATORIA.convocatoria.titulo,
        fechaRecepcion: '2026-11-10',
        estado: 'RECIBIDA',
        registradoEn: '2026-12-10T12:00:00Z',
      },
    }),
  });

  renderConRuta(
    <ModuloPostulantes
      puedeRegistrar={false}
      puedeGestionarCv={false}
      puedeRecibir
      onSesionTerminada={vi.fn()}
    />,
  );

  const lista = await screen.findByRole('table', { name: /Convocatorias/ });
  expect(await within(lista).findByText('Cerrada')).toBeInTheDocument();
  expect(within(lista).queryByText('Postulaciones')).not.toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Registrar convocatoria' })).not.toBeInTheDocument();
  await usuario.click(within(lista).getByRole('link', { name: 'Convocatoria ficticia 2026' }));
  expect(await screen.findByText(/Criterio ficticio B/)).toBeInTheDocument();
  expect(screen.queryByRole('table', { name: /Postulaciones/ })).not.toBeInTheDocument();
  expect(screen.queryByRole('button', { name: /Finalizar/ })).not.toBeInTheDocument();

  await usuario.click(screen.getByRole('button', { name: 'Registrar recepción' }));
  await llenarDatosMinimos(usuario, '2026-11-10');
  await usuario.upload(
    screen.getByLabelText('Currículum (PDF)'),
    new File(['%PDF-1.7'], 'cv.pdf', { type: 'application/pdf' }),
  );
  const cajon = screen.getByRole('form', { name: 'Registrar recepción' });
  await usuario.click(within(cajon).getByRole('button', { name: 'Registrar recepción' }));

  expect(await screen.findByText(/Recepción n.º 41 registrada/)).toBeInTheDocument();
  // Ni la lista de postulaciones ni el detalle de una postulación.
  expect(llamadas.some((l) => /\/postulaciones\?|postulaciones-docentes\/\d/.test(l.clave))).toBe(
    false,
  );
}, 15_000);

test('con la carga deshabilitada no permite registrar la postulación', async () => {
  simularApi({
    'GET /api/postulaciones-docentes/configuracion-cv': () => ({
      status: 200,
      body: { ...CONFIGURACION, cargaHabilitada: false },
    }),
    'GET /api/convocatorias-docentes/3': () => ({ status: 200, body: CONVOCATORIA }),
    [POSTULACIONES]: () => ({ status: 200, body: paginaDe([]) }),
  });
  const usuario = userEvent.setup();
  renderConRuta(
    <ModuloPostulantes
      puedeRegistrar
      puedeGestionarCv
      puedeRecibir={false}
      onSesionTerminada={vi.fn()}
    />,
    '/3',
  );

  await usuario.click(await screen.findByRole('button', { name: 'Registrar postulación' }));
  expect(await screen.findByText(/carga de documentos está deshabilitada/)).toBeInTheDocument();
  expect(screen.getByLabelText('Currículum (PDF)')).toBeDisabled();
  const cajon = screen.getByRole('form', { name: 'Registrar postulación' });
  expect(within(cajon).getByRole('button', { name: 'Registrar postulación' })).toBeDisabled();
});
