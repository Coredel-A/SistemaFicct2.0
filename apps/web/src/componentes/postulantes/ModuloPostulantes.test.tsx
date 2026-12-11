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

/** Incremento 5, MOD-10: convocatorias, postulaciones y CV. Datos ficticios. */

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
    postulaciones: 1,
    registradoEn: '2026-12-09T12:00:00Z',
    registradoPor: PERSONA,
  },
  criterios: 'Criterio ficticio A.\nCriterio ficticio B.',
  aviso: 'Los criterios son el texto registrado para esta convocatoria.',
};

const POSTULACION: ResumenPostulacion = {
  id: 8,
  convocatoriaId: 3,
  nombrePostulante: 'Postulante ficticio',
  fechaRecepcion: '2026-11-25',
  recibidaFueraDeFechas: true,
  curriculums: 0,
  registradoEn: '2026-12-09T12:00:00Z',
  registradoPor: PERSONA,
};

const DETALLE_POSTULACION: DetallePostulacion = {
  postulacion: POSTULACION,
  convocatoriaTitulo: CONVOCATORIA.convocatoria.titulo,
  observacion: null,
  curriculums: [],
  aviso: 'Un postulante no es un docente activo.',
};

const CON_CV: DetallePostulacion = {
  ...DETALLE_POSTULACION,
  postulacion: { ...POSTULACION, curriculums: 1 },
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

test('registra la postulación con su CV en el mismo formulario y ofrece la descarga', async () => {
  const usuario = userEvent.setup();
  let postulaciones = [] as ResumenPostulacion[];
  const llamadas = simularApi({
    [LISTA]: () => ({ status: 200, body: paginaDe([CONVOCATORIA.convocatoria]) }),
    'GET /api/convocatorias-docentes/3': () => ({ status: 200, body: CONVOCATORIA }),
    [POSTULACIONES]: () => ({ status: 200, body: paginaDe(postulaciones) }),
    'POST /api/convocatorias-docentes/3/postulaciones': () => {
      postulaciones = [{ ...POSTULACION, curriculums: 1 }];
      return { status: 201, body: CON_CV };
    },
    'GET /api/postulaciones-docentes/8': () => ({ status: 200, body: CON_CV }),
    'GET /api/postulaciones-docentes/configuracion-cv': () => ({
      status: 200,
      body: CONFIGURACION,
    }),
  });

  renderConRuta(<ModuloPostulantes puedeRegistrar puedeGestionarCv onSesionTerminada={vi.fn()} />);

  await usuario.click(await screen.findByRole('button', { name: /Ver Convocatoria ficticia/ }));
  expect(await screen.findByText(/Criterio ficticio B/)).toBeInTheDocument();
  expect(screen.queryByText('Fuente')).not.toBeInTheDocument();
  expect(await screen.findByText('No hay postulaciones registradas.')).toBeInTheDocument();

  await usuario.type(screen.getByLabelText('Nombre del postulante'), 'Postulante ficticio');
  await usuario.type(screen.getByLabelText('Fecha de recepción'), '2026-11-25');
  const registrar = screen.getByRole('button', { name: 'Registrar postulación' });
  // Sin el CV no se puede registrar.
  expect(registrar).toBeDisabled();
  const pdf = new File(['%PDF-1.7 ficticio'], 'cv-ficticio.pdf', { type: 'application/pdf' });
  await usuario.upload(await screen.findByLabelText('Currículum (PDF)'), pdf);
  await usuario.click(registrar);

  const tabla = await screen.findByRole('table', { name: /Postulaciones \(1\)/ });
  expect(within(tabla).getByText('Fuera de las fechas de la convocatoria')).toBeInTheDocument();
  const envio = llamadas.find(
    (l) => l.clave === 'POST /api/convocatorias-docentes/3/postulaciones',
  );
  const cuerpo = envio?.init?.body as FormData;
  expect(JSON.parse(await (cuerpo.get('datos') as Blob).text())).toEqual({
    nombrePostulante: 'Postulante ficticio',
    fechaRecepcion: '2026-11-25',
    observacion: null,
  });
  expect(cuerpo.get('curriculum')).toBeInstanceOf(File);

  await usuario.click(within(tabla).getByRole('button', { name: /Ver Postulante ficticio/ }));
  expect(await screen.findByText(/no es un docente activo/)).toBeInTheDocument();
  // El detalle ya no ofrece adjuntar un CV después.
  expect(screen.queryByRole('button', { name: /Adjuntar/ })).not.toBeInTheDocument();
  const enlace = await screen.findByRole('link', { name: /Descargar cv-ficticio.pdf/ });
  expect(enlace).toHaveAttribute('href', '/api/postulaciones-docentes/8/curriculums/21');
  // Desde la postulación se registra al docente, vinculado a ella (definición del 2026-12-11).
  expect(screen.getByRole('link', { name: 'Registrar como docente' })).toHaveAttribute(
    'href',
    '/docentes/nuevo?postulacion=8&nombre=Postulante+ficticio',
  );
});

test('con la carga deshabilitada no permite registrar la postulación', async () => {
  simularApi({
    'GET /api/postulaciones-docentes/configuracion-cv': () => ({
      status: 200,
      body: { ...CONFIGURACION, cargaHabilitada: false },
    }),
    [LISTA]: () => ({ status: 200, body: paginaDe([CONVOCATORIA.convocatoria]) }),
    'GET /api/convocatorias-docentes/3': () => ({ status: 200, body: CONVOCATORIA }),
    [POSTULACIONES]: () => ({ status: 200, body: paginaDe([]) }),
  });
  const usuario = userEvent.setup();
  renderConRuta(<ModuloPostulantes puedeRegistrar puedeGestionarCv onSesionTerminada={vi.fn()} />);

  await usuario.click(await screen.findByRole('button', { name: /Ver Convocatoria ficticia/ }));

  expect(await screen.findByText(/carga de documentos está deshabilitada/)).toBeInTheDocument();
  expect(screen.getByLabelText('Currículum (PDF)')).toBeDisabled();
  expect(screen.getByRole('button', { name: 'Registrar postulación' })).toBeDisabled();
});
