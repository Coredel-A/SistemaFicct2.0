import { renderConRuta } from '../../pruebas.tsx';
import { paginaDe } from '../../paginaDePrueba.ts';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { DetalleDocente, ResumenDocente } from '../../api/docentes.ts';
import ModuloDocentes from './ModuloDocentes.tsx';

/** Incremento 4, MOD-09: directorio mínimo de docentes. Nombres y fuentes ficticios. */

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

const RESUMEN: ResumenDocente = {
  id: 5,
  nombreCompleto: 'Docente ficticio uno',
  identificador: 'DOC-001',
  correoInstitucional: 'docente.uno@ejemplo.test',
  categoria: 'INTERINO',
  estado: 'ACTIVO',
  estadoDesde: '2026-02-01',
  registradoEn: '2026-12-09T12:00:00Z',
  registradoPor: PERSONA,
};

const DETALLE: DetalleDocente = {
  docente: RESUMEN,
  historial: [
    {
      id: 1,
      estado: 'ACTIVO',
      desde: '2026-02-01',
      fuente: 'Memorándum ficticio 01/2026',
      registradoEn: '2026-12-09T12:00:00Z',
      registradoPor: PERSONA,
    },
  ],
  historialDatos: [
    {
      id: 1,
      correoInstitucional: 'docente.uno@ejemplo.test',
      categoria: 'INTERINO',
      fuente: 'Memorándum ficticio 01/2026',
      registradoEn: '2026-12-09T12:00:00Z',
      registradoPor: PERSONA,
    },
  ],
  asignaciones: [
    {
      ofertaId: 3,
      carreraCodigo: 'PRB',
      periodo: '1-2026',
      ofertaNumero: 1,
      materiaSigla: 'PRB-101',
      materiaNombre: 'Materia ficticia',
      grupoCodigo: 'SA',
    },
  ],
  origen: null,
  aviso: 'No acredita por sí solo la condición laboral.',
};

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Incremento 4: directorio de docentes', () => {
  it('quien solo consulta ve activos, historial y asignaciones, sin registrar', async () => {
    simularApi({
      'GET /api/docentes?pagina=0&tamano=20&estado=ACTIVO': () => ({
        status: 200,
        body: paginaDe([RESUMEN]),
      }),
      'GET /api/docentes/5': () => ({ status: 200, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloDocentes puedeAdministrar={false} onSesionTerminada={vi.fn()} />);

    expect(await screen.findByRole('cell', { name: 'Docente ficticio uno' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registrar docente' })).not.toBeInTheDocument();
    await usuario.click(screen.getByRole('link', { name: 'Docente ficticio uno' }));

    expect((await screen.findAllByText('Memorándum ficticio 01/2026')).length).toBe(2);
    expect(screen.getByText('PRB-101')).toBeInTheDocument();
    expect(screen.getByText(/No acredita/)).toBeInTheDocument();
    expect(screen.getAllByText('Interino').length).toBeGreaterThan(0);
    expect(screen.getAllByText('docente.uno@ejemplo.test').length).toBeGreaterThan(0);
    expect(screen.queryByRole('button', { name: 'Registrar baja' })).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Actualizar correo o categoría' }),
    ).not.toBeInTheDocument();
  });

  it('quien administra registra un docente con su fuente y luego su baja', async () => {
    const llamadas = simularApi({
      'GET /api/docentes?pagina=0&tamano=20&estado=ACTIVO': () => ({
        status: 200,
        body: paginaDe([]),
      }),
      'POST /api/docentes': () => ({ status: 201, body: DETALLE }),
      'GET /api/docentes/5': () => ({ status: 200, body: DETALLE }),
      'POST /api/docentes/5/vigencias': () => ({
        status: 201,
        body: {
          ...DETALLE,
          docente: { ...RESUMEN, estado: 'INACTIVO', estadoDesde: '2026-07-01' },
          historial: [
            { ...DETALLE.historial[0], id: 2, estado: 'INACTIVO', desde: '2026-07-01' },
            ...DETALLE.historial,
          ],
        },
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloDocentes puedeAdministrar onSesionTerminada={vi.fn()} />);

    await usuario.click(await screen.findByRole('button', { name: 'Registrar docente' }));
    await usuario.type(screen.getByLabelText('Nombre completo'), 'Docente ficticio uno');
    await usuario.type(screen.getByLabelText('Código de docente'), 'DOC-001');
    await usuario.type(screen.getByLabelText('Correo institucional'), 'docente.uno@ejemplo.test');
    await usuario.selectOptions(screen.getByLabelText('Categoría'), 'INTERINO');
    await usuario.type(screen.getByLabelText('Activo desde'), '2026-02-01');
    await usuario.type(
      screen.getByLabelText('Fuente institucional'),
      'Memorándum ficticio 01/2026',
    );
    await usuario.click(screen.getByRole('button', { name: 'Registrar docente' }));

    const alta = llamadas.find((l) => l.clave === 'POST /api/docentes');
    expect(JSON.parse(String(alta?.init?.body))).toEqual({
      nombreCompleto: 'Docente ficticio uno',
      identificador: 'DOC-001',
      correoInstitucional: 'docente.uno@ejemplo.test',
      categoria: 'INTERINO',
      activoDesde: '2026-02-01',
      fuente: 'Memorándum ficticio 01/2026',
      postulacionOrigenId: null,
    });

    await usuario.click(await screen.findByRole('button', { name: 'Registrar baja' }));
    const cajon = screen.getByRole('form', { name: 'Registrar baja' });
    await usuario.type(within(cajon).getByLabelText('Inactivo desde'), '2026-07-01');
    await usuario.type(within(cajon).getByLabelText('Fuente institucional'), 'Nota ficticia');
    await usuario.click(within(cajon).getByRole('button', { name: 'Registrar baja' }));

    const baja = llamadas.find((l) => l.clave === 'POST /api/docentes/5/vigencias');
    expect(JSON.parse(String(baja?.init?.body))).toEqual({
      estado: 'INACTIVO',
      desde: '2026-07-01',
      fuente: 'Nota ficticia',
    });
    expect(
      await screen.findByRole('button', { name: 'Registrar reactivación' }),
    ).toBeInTheDocument();
  });

  it('el Director registra un docente desde su postulación y ve el origen', async () => {
    const conOrigen = { ...DETALLE, origen: { postulacionId: 12, convocatoriaId: 3 } };
    const llamadas = simularApi({
      'POST /api/docentes': () => ({ status: 201, body: conOrigen }),
      'GET /api/docentes/5': () => ({ status: 200, body: conOrigen }),
    });
    const usuario = userEvent.setup();
    renderConRuta(
      <ModuloDocentes puedeAdministrar onSesionTerminada={vi.fn()} />,
      '/nuevo?postulacion=12&nombre=Postulante%20ficticio',
    );

    expect(await screen.findByLabelText('Nombre completo')).toHaveValue('Postulante ficticio');
    expect(screen.getByText(/vinculado a su postulación/)).toBeInTheDocument();
    await usuario.type(screen.getByLabelText('Código de docente'), 'DOC-002');
    await usuario.type(screen.getByLabelText('Correo institucional'), 'docente.dos@ejemplo.test');
    await usuario.selectOptions(screen.getByLabelText('Categoría'), 'INVITADO');
    await usuario.type(screen.getByLabelText('Activo desde'), '2026-02-01');
    await usuario.type(screen.getByLabelText('Fuente institucional'), 'Resolución ficticia');
    await usuario.click(screen.getByRole('button', { name: 'Registrar docente' }));

    const alta = llamadas.find((l) => l.clave === 'POST /api/docentes');
    expect(JSON.parse(String(alta?.init?.body))).toMatchObject({
      nombreCompleto: 'Postulante ficticio',
      postulacionOrigenId: 12,
    });
    expect(await screen.findByRole('link', { name: 'Su postulación' })).toHaveAttribute(
      'href',
      '/postulantes/3/postulaciones/12',
    );
  });

  it('quien administra actualiza la categoría con su fuente', async () => {
    const llamadas = simularApi({
      'GET /api/docentes/5': () => ({ status: 200, body: DETALLE }),
      'POST /api/docentes/5/datos': () => ({
        status: 201,
        body: { ...DETALLE, docente: { ...RESUMEN, categoria: 'TITULAR' } },
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloDocentes puedeAdministrar onSesionTerminada={vi.fn()} />, '/5');

    await usuario.click(
      await screen.findByRole('button', { name: 'Actualizar correo o categoría' }),
    );
    const cajon = screen.getByRole('form', { name: 'Actualizar correo o categoría' });
    expect(within(cajon).getByLabelText('Correo institucional')).toHaveValue(
      'docente.uno@ejemplo.test',
    );
    await usuario.selectOptions(within(cajon).getByLabelText('Categoría'), 'TITULAR');
    await usuario.type(within(cajon).getByLabelText('Fuente institucional'), 'Resolución ficticia');
    await usuario.click(within(cajon).getByRole('button', { name: 'Registrar datos' }));

    const cambio = llamadas.find((l) => l.clave === 'POST /api/docentes/5/datos');
    expect(JSON.parse(String(cambio?.init?.body))).toEqual({
      correoInstitucional: 'docente.uno@ejemplo.test',
      categoria: 'TITULAR',
      fuente: 'Resolución ficticia',
    });
    expect(
      await screen.findByText('Correo y categoría registrados en el historial.'),
    ).toBeInTheDocument();
  });
});
