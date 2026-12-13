import { renderConRuta } from '../../pruebas.tsx';
import { buscarDocentesSimulado, paginaDe } from '../../paginaDePrueba.ts';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { Permiso, Sesion } from '../../api/autenticacion.ts';
import type { ResumenDocente } from '../../api/docentes.ts';
import type { DetalleMalla, ResumenMalla } from '../../api/malla.ts';
import type { DetalleMesaCurso, ResumenMesaCurso, ResumenVersionMesa } from '../../api/mesas.ts';
import Panel from '../Panel.tsx';
import ModuloMesas from './ModuloMesas.tsx';

/**
 * Incremento 4, MOD-07: mesa examinadora, mesa extraordinaria y curso de verano. Materias,
 * docentes, aulas y documentos ficticios.
 */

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
      const ruta =
        rutas[clave] ??
        (clave.startsWith('GET /api/docentes?')
          ? () => ({ status: 200, body: buscarDocentesSimulado(url, DOCENTES) })
          : undefined);
      const { status, body } = ruta ? ruta(init) : { status: 404, body: { codigo: 'NO_SIMULADA' } };
      return new Response(body === undefined ? null : JSON.stringify(body), {
        status,
        headers: { 'Content-Type': 'application/json' },
      });
    }),
  );
  return llamadas;
}

/** Lee la parte JSON `datos` de un envío multipart. */
async function datosEnviados(init?: RequestInit): Promise<Record<string, unknown>> {
  const cuerpo = init?.body as FormData;
  return JSON.parse(await (cuerpo.get('datos') as Blob).text()) as Record<string, unknown>;
}

const PERSONA = { id: 1, nombreCompleto: 'Persona ficticia' };

const MALLA: ResumenMalla = {
  vigente: false,
  id: 7,
  carreraCodigo: 'PRB',
  carreraNombre: 'Carrera ficticia',
  planCodigo: null,
  numero: 1,
  fuente: 'Documento ficticio',
  vigenteDesde: null,
  observacion: null,
  basadaEnId: null,
  basadaEnNumero: null,
  duracionAnios: 2,
  cantidadSemestres: 4,
  documento: null,
  materias: 2,
  electivas: 0,
  relaciones: 0,
  registradoEn: '2026-12-09T12:00:00Z',
  registradoPor: PERSONA,
};

const DETALLE_MALLA: DetalleMalla = {
  vigencias: [],
  version: MALLA,
  materias: [
    {
      id: 1,
      sigla: 'PRB-101',
      nombre: 'Materia uno',
      semestre: 1,
      electiva: false,
      grupoElectivo: null,
    },
    {
      id: 2,
      sigla: 'PRB-201',
      nombre: 'Materia dos',
      semestre: 2,
      electiva: false,
      grupoElectivo: null,
    },
  ],
  relaciones: [],
  aviso: '',
};

function docente(id: number, nombreCompleto: string): ResumenDocente {
  return {
    correoInstitucional: null,
    categoria: null,
    id,
    nombreCompleto,
    identificador: null,
    estado: 'ACTIVO',
    estadoDesde: '2026-02-01',
    registradoEn: '2026-12-09T12:00:00Z',
    registradoPor: PERSONA,
  };
}

// Muchos docentes: el buscador evita desplazar una lista completa.
const DOCENTES: ResumenDocente[] = [
  docente(5, 'Pérez Ficticio Ana'),
  docente(6, 'Gómez Prueba Luis'),
  ...Array.from({ length: 40 }, (_, i) => docente(100 + i, `Docente Relleno ${i + 1}`)),
];

const RESUMEN: ResumenMesaCurso = {
  id: 3,
  tipo: 'MESA_EXAMINADORA',
  carreraCodigo: 'PRB',
  carreraNombre: 'Carrera ficticia',
  periodo: '2-2026',
  mallaVersionId: 7,
  mallaNumero: 1,
  ultimaVersion: 2,
  estado: 'BORRADOR',
  ultimaActualizacion: '2026-12-09T13:00:00Z',
  registradoEn: '2026-12-09T12:00:00Z',
  registradoPor: PERSONA,
};

const V1: ResumenVersionMesa = {
  oficios: [],
  id: 30,
  numero: 1,
  motivoCambio: null,
  sesiones: 1,
  documento: null,
  estado: 'BORRADOR',
  cambios: [],
  registradoEn: '2026-12-09T12:00:00Z',
  registradoPor: PERSONA,
};

const V2: ResumenVersionMesa = {
  ...V1,
  id: 31,
  numero: 2,
  motivoCambio: 'Cambio de aula ficticio',
  sesiones: 2,
  registradoEn: '2026-12-09T13:00:00Z',
};

const DETALLE: DetalleMesaCurso = {
  registro: RESUMEN,
  historial: [V2, V1],
  seleccionada: {
    version: V2,
    sesiones: [
      {
        id: 301,
        orden: 1,
        materiaSigla: 'PRB-101',
        materiaNombre: 'Materia uno',
        fecha: '2026-12-14',
        diaSemana: 1,
        horaInicio: '08:00:00',
        horaFin: '10:00:00',
        aula: 'Aula ficticia 1',
        aplicaA: 'REPITENTES',
        docentes: [
          { id: 5, nombreCompleto: 'Pérez Ficticio Ana' },
          { id: 6, nombreCompleto: 'Gómez Prueba Luis' },
        ],
      },
      {
        id: 302,
        orden: 2,
        materiaSigla: 'PRB-201',
        materiaNombre: 'Materia dos',
        fecha: '2026-12-19',
        diaSemana: 6,
        horaInicio: '14:30:00',
        horaFin: null,
        aula: null,
        aplicaA: 'TODOS',
        docentes: [],
      },
    ],
  },
  aviso: 'Borrador para revisión humana. La inscripción se realiza en CPD.',
};

const DETALLE_V1: DetalleMesaCurso = {
  ...DETALLE,
  seleccionada: {
    version: V1,
    sesiones: [{ ...DETALLE.seleccionada.sesiones[0]!, aula: 'Aula ficticia anterior' }],
  },
};

const DOCUMENTO = {
  id: 44,
  nombre: 'autorizacion-ficticia.pdf',
  formato: 'PDF',
  tamanoBytes: 2048,
  sha256: 'a'.repeat(64),
};

const EXTRAORDINARIA: DetalleMesaCurso = {
  ...DETALLE,
  registro: { ...RESUMEN, id: 4, tipo: 'MESA_EXTRAORDINARIA', ultimaVersion: 1 },
  historial: [{ ...V1, documento: DOCUMENTO }],
  seleccionada: {
    version: { ...V1, documento: DOCUMENTO },
    sesiones: [DETALLE.seleccionada.sesiones[1]!],
  },
};

function sesion(permisos: Permiso[]): Sesion {
  return {
    id: 1,
    nombreUsuario: 'usuario-ficticio',
    nombreCompleto: 'Persona ficticia',
    perfil: 'SECRETARIA',
    perfilDescripcion: 'Secretaría/Auxiliar',
    permisos,
    inactividadMaximaSegundos: 1800,
    expiraComoMaximoEn: '2026-12-09T20:00:00Z',
  };
}

const RUTAS_FORMULARIO = {
  'GET /api/mallas?pagina=0&tamano=100': () => ({ status: 200, body: paginaDe([MALLA], 100) }),
  'GET /api/mallas/7': () => ({ status: 200, body: DETALLE_MALLA }),
  'GET /api/mesas-cursos/configuracion-documento': () => ({
    status: 200,
    body: { cargaHabilitada: true, extensiones: ['pdf'], tamanoMaximoBytes: 26214400 },
  }),
};

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
});

afterEach(() => {
  vi.unstubAllGlobals();
});

async function llenarCabecera(usuario: ReturnType<typeof userEvent.setup>) {
  await usuario.type(screen.getByLabelText('Periodo'), '2-2026');
  await usuario.selectOptions(
    await screen.findByLabelText('Versión de malla'),
    await screen.findByRole('option', { name: /PRB · versión 1/ }),
  );
  await usuario.selectOptions(
    await screen.findByLabelText('Materia de la sesión 1'),
    await screen.findByRole('option', { name: 'PRB-101 · Materia uno' }),
  );
  await usuario.type(screen.getByLabelText('Fecha de la sesión 1'), '2026-12-14');
  await usuario.type(screen.getByLabelText('Hora de inicio de la sesión 1'), '08:00');
}

describe('Incremento 4: mesas y cursos de verano', () => {
  it('el panel muestra Mesas y cursos solo con su permiso', () => {
    simularApi({});
    const { unmount } = renderConRuta(
      <Panel
        sesion={sesion(['CONSULTAR_SESION_PROPIA'])}
        estadoApi={null}
        onSesionCerrada={vi.fn()}
        onSesionTerminada={vi.fn()}
      />,
    );
    expect(screen.queryByRole('link', { name: 'Mesas y cursos' })).not.toBeInTheDocument();
    unmount();
    renderConRuta(
      <Panel
        sesion={sesion(['CONSULTAR_SESION_PROPIA', 'CONSULTAR_MESAS_Y_CURSOS'])}
        estadoApi={null}
        onSesionCerrada={vi.fn()}
        onSesionTerminada={vi.fn()}
      />,
    );
    expect(screen.getByRole('link', { name: 'Mesas y cursos' })).toBeInTheDocument();
  });

  it('cada proceso se consulta por separado; se ve el día derivado, a quién se dirige y el historial', async () => {
    const usuario = userEvent.setup();
    const llamadas = simularApi({
      'GET /api/mesas-cursos?tipo=MESA_EXAMINADORA&pagina=0&tamano=20': () => ({
        status: 200,
        body: paginaDe([RESUMEN]),
      }),
      'GET /api/mesas-cursos?tipo=CURSO_VERANO&pagina=0&tamano=20': () => ({
        status: 200,
        body: paginaDe([]),
      }),
      'GET /api/mesas-cursos/3': () => ({ status: 200, body: DETALLE }),
      'GET /api/mesas-cursos/3?version=1': () => ({ status: 200, body: DETALLE_V1 }),
    });
    renderConRuta(<ModuloMesas puedeRegistrar={false} onSesionTerminada={vi.fn()} />);

    await usuario.click(screen.getByRole('link', { name: 'Curso de verano' }));
    expect(await screen.findByText('No hay registros.')).toBeInTheDocument();
    expect(
      llamadas.some(
        (l) => l.clave === 'GET /api/mesas-cursos?tipo=CURSO_VERANO&pagina=0&tamano=20',
      ),
    ).toBe(true);

    await usuario.click(screen.getByRole('link', { name: 'Mesa examinadora' }));
    expect(screen.queryByRole('button', { name: /^Registrar/ })).not.toBeInTheDocument();
    await usuario.click(await screen.findByRole('link', { name: /^2-2026.*mesa examinadora/ }));

    expect(
      await screen.findByRole('heading', { name: 'Mesa examinadora · 2-2026 · versión 2' }),
    ).toBeInTheDocument();
    const sesiones = screen.getByRole('table', { name: /Sesiones/ });
    expect(within(sesiones).getByText('lunes 14/12/2026')).toBeInTheDocument();
    expect(within(sesiones).getByText('sábado 19/12/2026')).toBeInTheDocument();
    expect(within(sesiones).getByText('Solo repitentes')).toBeInTheDocument();
    expect(within(sesiones).getByText('Todos')).toBeInTheDocument();
    expect(within(sesiones).getByText('Gómez Prueba Luis')).toBeInTheDocument();

    const historial = screen.getByRole('table', { name: 'Historial de versiones' });
    expect(within(historial).getByText('Cambio de aula ficticio')).toBeInTheDocument();
    await usuario.click(within(historial).getByRole('link', { name: 'Ver versión 1' }));
    expect(
      await screen.findByRole('heading', { name: 'Mesa examinadora · 2-2026 · versión 1' }),
    ).toBeInTheDocument();
    expect(screen.getByText(/la más reciente es la 2/)).toBeInTheDocument();
    expect(screen.getByText('Aula ficticia anterior')).toBeInTheDocument();
  });

  it('la vista imprimible lista las sesiones y se marca como borrador', async () => {
    const usuario = userEvent.setup();
    const imprimir = vi.fn();
    vi.stubGlobal('print', imprimir);
    simularApi({
      'GET /api/mesas-cursos?tipo=MESA_EXAMINADORA&pagina=0&tamano=20': () => ({
        status: 200,
        body: paginaDe([RESUMEN]),
      }),
      'GET /api/mesas-cursos/3': () => ({ status: 200, body: DETALLE }),
    });
    renderConRuta(<ModuloMesas puedeRegistrar={false} onSesionTerminada={vi.fn()} />);
    await usuario.click(await screen.findByRole('link', { name: /^2-2026.*mesa examinadora/ }));
    await usuario.click(await screen.findByRole('button', { name: 'Vista previa imprimible' }));

    const vista = screen.getByRole('article', { name: 'Mesa examinadora · periodo 2-2026' });
    expect(within(vista).getByRole('note')).toHaveTextContent(/no es un comunicado oficial/i);
    const filas = within(within(vista).getByRole('table')).getAllByRole('row').slice(1);
    expect(
      within(filas[0]!)
        .getAllByRole('cell')
        .map((c) => c.textContent),
    ).toEqual([
      '1',
      'PRB-101',
      'Materia uno',
      'Pérez Ficticio Ana; Gómez Prueba Luis',
      'lunes',
      '14/12/2026',
      '08:00–10:00',
      'Aula ficticia 1',
      'Solo repitentes',
    ]);
    expect(
      within(filas[1]!)
        .getAllByRole('cell')
        .map((c) => c.textContent),
    ).toEqual(['2', 'PRB-201', 'Materia dos', '—', 'sábado', '19/12/2026', '14:30', '—', 'Todos']);

    await usuario.click(screen.getByRole('button', { name: 'Imprimir' }));
    expect(imprimir).toHaveBeenCalledTimes(1);
  });

  it('registra una mesa examinadora buscando docentes por nombre y marcando a quién se dirige', async () => {
    const usuario = userEvent.setup();
    const llamadas = simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/mesas-cursos?tipo=MESA_EXAMINADORA&pagina=0&tamano=20': () => ({
        status: 200,
        body: paginaDe([]),
      }),
      'POST /api/mesas-cursos': () => ({ status: 201, body: DETALLE }),
      'GET /api/mesas-cursos/3': () => ({ status: 200, body: DETALLE }),
    });
    renderConRuta(<ModuloMesas puedeRegistrar onSesionTerminada={vi.fn()} />);
    await usuario.click(await screen.findByRole('button', { name: 'Registrar mesa examinadora' }));

    // Sin descripción, sin datos de comunicado y sin documento en la mesa examinadora.
    expect(screen.queryByLabelText(/Descripción/)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/Título|Número del comunicado/)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/Documento de autorización/)).not.toBeInTheDocument();
    expect(screen.queryByPlaceholderText(/tal como fue comunicado/)).not.toBeInTheDocument();

    await llenarCabecera(usuario);
    expect(screen.getByText('Día: lunes (según la fecha)')).toBeInTheDocument();
    await usuario.click(screen.getByRole('radio', { name: 'Solo repitentes en la sesión 1' }));

    // El buscador solo muestra coincidencias, sin tildes ni mayúsculas.
    const buscador = screen.getByRole('combobox', {
      name: 'Buscar docente para docentes de la sesión 1',
    });
    expect(screen.queryAllByRole('option', { name: /Docente Relleno/ })).toHaveLength(0);
    await usuario.type(buscador, 'perez');
    const opciones = await screen.findAllByRole('option', { name: /Ficticio/ });
    expect(opciones).toHaveLength(1);
    await usuario.keyboard('{Enter}');
    expect(
      within(screen.getByRole('list', { name: 'Docentes de la sesión 1' })).getByText(
        'Pérez Ficticio Ana',
      ),
    ).toBeInTheDocument();
    expect(buscador).toHaveValue('');
    await usuario.type(buscador, 'GOMEZ');
    await usuario.click(await screen.findByRole('option', { name: 'Gómez Prueba Luis' }));
    await usuario.click(screen.getByRole('button', { name: 'Quitar a Gómez Prueba Luis' }));
    await usuario.type(buscador, 'gómez');
    await usuario.click(await screen.findByRole('option', { name: 'Gómez Prueba Luis' }));
    // Las sugerencias se piden al servidor con el texto escrito: nunca el directorio completo.
    const busquedas = llamadas.filter((l) => l.clave.startsWith('GET /api/docentes?'));
    expect(busquedas.length).toBeGreaterThan(0);
    expect(busquedas.every((l) => l.clave.includes('texto=') && l.clave.includes('tamano=8'))).toBe(
      true,
    );

    await usuario.click(screen.getByRole('button', { name: 'Ver vista previa' }));
    expect(screen.getByRole('article')).toHaveTextContent('sin registrar');

    await usuario.click(screen.getByRole('button', { name: 'Registrar' }));
    await screen.findByRole('heading', { name: 'Mesa examinadora · 2-2026 · versión 2' });

    const envio = llamadas.find((l) => l.clave === 'POST /api/mesas-cursos');
    expect((envio?.init?.body as FormData).get('documento')).toBeNull();
    expect(await datosEnviados(envio?.init)).toEqual({
      tipo: 'MESA_EXAMINADORA',
      periodo: '2-2026',
      mallaVersionId: 7,
      sesiones: [
        {
          materiaSigla: 'PRB-101',
          fecha: '2026-12-14',
          horaInicio: '08:00',
          horaFin: null,
          aula: null,
          aplicaA: 'REPITENTES',
          docenteIds: [5, 6],
        },
      ],
    });
    // Los docentes no se toman de la oferta.
    expect(llamadas.some((l) => l.clave.includes('/api/ofertas'))).toBe(false);
  });

  it('gestiona varias sesiones de a una, con resumen, avisos, errores y vista previa', async () => {
    const usuario = userEvent.setup();
    const llamadas = simularApi({
      ...RUTAS_FORMULARIO,
      'POST /api/mesas-cursos': () => ({ status: 201, body: DETALLE }),
      'GET /api/mesas-cursos/3': () => ({ status: 200, body: DETALLE }),
    });
    renderConRuta(<ModuloMesas puedeRegistrar onSesionTerminada={vi.fn()} />, '/nueva');
    await llenarCabecera(usuario);
    await usuario.type(screen.getByLabelText('Hora de fin de la sesión 1'), '10:00');
    await usuario.type(screen.getByLabelText('Aula de la sesión 1'), 'Aula ficticia');

    // Al agregar se abre la nueva, con el foco en su materia, y la anterior queda resumida.
    await usuario.click(screen.getByRole('button', { name: 'Agregar sesión' }));
    expect(screen.getByLabelText('Materia de la sesión 2')).toHaveFocus();
    expect(screen.queryByLabelText('Materia de la sesión 1')).not.toBeInTheDocument();
    const primera = screen.getByRole('button', { name: /^Sesión 1/ });
    expect(primera).toHaveAttribute('aria-expanded', 'false');
    expect(primera).toHaveTextContent('PRB-101 · Materia uno');
    expect(primera).toHaveTextContent('Lun 14/12/2026 · 08:00–10:00 · sin docentes');
    expect(primera).toHaveTextContent('Advertencia');
    expect(screen.getByRole('button', { name: /^Sesión 2.*Pendiente/ })).toBeInTheDocument();

    // Registrar con datos incompletos no envía nada: abre la sesión y señala el campo.
    await usuario.click(primera);
    await usuario.click(screen.getByRole('button', { name: 'Registrar' }));
    expect(llamadas.some((l) => l.clave.startsWith('POST'))).toBe(false);
    const materia = screen.getByLabelText('Materia de la sesión 2');
    expect(materia).toHaveFocus();
    expect(materia).toHaveAccessibleDescription('Elija la materia.');
    expect(screen.getByRole('button', { name: /^Sesión 2.*Error/ })).toBeInTheDocument();

    // Misma aula a la misma hora: avisa y deja registrar.
    await usuario.selectOptions(materia, 'PRB-201');
    await usuario.type(screen.getByLabelText('Fecha de la sesión 2'), '2026-12-14');
    await usuario.type(screen.getByLabelText('Hora de inicio de la sesión 2'), '07:00');
    await usuario.type(screen.getByLabelText('Hora de fin de la sesión 2'), '09:00');
    await usuario.type(screen.getByLabelText('Aula de la sesión 2'), 'aula ficticia');
    expect(screen.getByRole('list', { name: 'Avisos de la sesión 1' })).toHaveTextContent(
      'Choca con el horario de la sesión 2: aula «Aula ficticia».',
    );

    // La vista previa acompaña los cambios y sigue el orden de la lista.
    await usuario.click(screen.getByRole('button', { name: 'Ver vista previa' }));
    const filas = () =>
      within(screen.getByRole('article'))
        .getAllByRole('row')
        .slice(1)
        .map((x) => x.textContent);
    expect(filas()[0]).toContain('Materia uno');
    await usuario.click(screen.getByRole('button', { name: 'Ordenar por fecha y hora' }));
    expect(filas()[0]).toContain('Materia dos');
    await usuario.click(screen.getByRole('button', { name: 'Ocultar vista previa' }));
    expect(screen.queryByRole('article')).not.toBeInTheDocument();

    // Quitar pide confirmación si hay datos; una sesión vacía se quita sin preguntar.
    await usuario.click(screen.getByRole('button', { name: 'Agregar sesión' }));
    await usuario.click(screen.getByRole('button', { name: 'Quitar sesión 3' }));
    expect(screen.getByRole('heading', { name: 'Sesiones (2)' })).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Quitar sesión 1' }));
    const confirmacion = await screen.findByRole('alertdialog');
    await usuario.click(within(confirmacion).getByRole('button', { name: 'Quitar sesión' }));
    expect(screen.getByRole('heading', { name: 'Sesiones (1)' })).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Registrar' }));
    await screen.findByRole('heading', { name: 'Mesa examinadora · 2-2026 · versión 2' });
    const envio = llamadas.find((l) => l.clave === 'POST /api/mesas-cursos');
    expect((await datosEnviados(envio?.init)).sesiones).toEqual([
      {
        materiaSigla: 'PRB-101',
        fecha: '2026-12-14',
        horaInicio: '08:00',
        horaFin: '10:00',
        aula: 'Aula ficticia',
        aplicaA: 'TODOS',
        docenteIds: [],
      },
    ]);
  });

  it('la mesa extraordinaria exige adjuntar el documento que la autoriza', async () => {
    const usuario = userEvent.setup();
    const llamadas = simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/mesas-cursos?tipo=MESA_EXTRAORDINARIA&pagina=0&tamano=20': () => ({
        status: 200,
        body: paginaDe([]),
      }),
      'POST /api/mesas-cursos': () => ({ status: 201, body: EXTRAORDINARIA }),
      'GET /api/mesas-cursos/4': () => ({ status: 200, body: EXTRAORDINARIA }),
    });
    renderConRuta(<ModuloMesas puedeRegistrar onSesionTerminada={vi.fn()} />);
    await usuario.click(screen.getByRole('link', { name: 'Mesa extraordinaria' }));
    await usuario.click(
      await screen.findByRole('button', { name: 'Registrar mesa extraordinaria' }),
    );
    await llenarCabecera(usuario);

    await usuario.click(screen.getByRole('button', { name: 'Registrar' }));
    expect(
      await screen.findByText('Adjunte el documento que autoriza este proceso.'),
    ).toBeInTheDocument();
    expect(llamadas.some((l) => l.clave === 'POST /api/mesas-cursos')).toBe(false);

    const archivo = new File(['%PDF-1.4 ficticio'], 'autorizacion-ficticia.pdf', {
      type: 'application/pdf',
    });
    await usuario.upload(screen.getByLabelText('Documento de autorización'), archivo);
    await usuario.click(screen.getByRole('button', { name: 'Registrar' }));
    await screen.findByRole('heading', { name: 'Mesa extraordinaria · 2-2026 · versión 1' });

    const envio = llamadas.find((l) => l.clave === 'POST /api/mesas-cursos');
    expect(((envio?.init?.body as FormData).get('documento') as File).name).toBe(
      'autorizacion-ficticia.pdf',
    );
    expect((await datosEnviados(envio?.init)).tipo).toBe('MESA_EXTRAORDINARIA');
    expect(screen.getByRole('link', { name: 'autorizacion-ficticia.pdf' })).toHaveAttribute(
      'href',
      '/api/mesas-cursos/4/documentos/44',
    );
  });

  it('la mesa extraordinaria informa si la carga de documentos está deshabilitada', async () => {
    const usuario = userEvent.setup();
    simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/mesas-cursos/configuracion-documento': () => ({
        status: 200,
        body: { cargaHabilitada: false, extensiones: ['pdf'], tamanoMaximoBytes: 26214400 },
      }),
      'GET /api/mesas-cursos?tipo=MESA_EXTRAORDINARIA&pagina=0&tamano=20': () => ({
        status: 200,
        body: paginaDe([]),
      }),
    });
    renderConRuta(<ModuloMesas puedeRegistrar onSesionTerminada={vi.fn()} />);
    await usuario.click(screen.getByRole('link', { name: 'Mesa extraordinaria' }));
    await usuario.click(
      await screen.findByRole('button', { name: 'Registrar mesa extraordinaria' }),
    );
    expect(await screen.findByText(/carga de documentos está deshabilitada/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Registrar' })).toBeDisabled();
  });

  it('una versión nueva copia las sesiones, exige motivo y envía la última versión conocida', async () => {
    const usuario = userEvent.setup();
    const llamadas = simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/mesas-cursos?tipo=MESA_EXAMINADORA&pagina=0&tamano=20': () => ({
        status: 200,
        body: paginaDe([RESUMEN]),
      }),
      'GET /api/mesas-cursos/3': () => ({ status: 200, body: DETALLE }),
      'GET /api/mesas-cursos/3?version=1': () => ({ status: 200, body: DETALLE_V1 }),
      'POST /api/mesas-cursos/3/versiones': () => ({ status: 201, body: DETALLE }),
    });
    renderConRuta(<ModuloMesas puedeRegistrar onSesionTerminada={vi.fn()} />);
    await usuario.click(await screen.findByRole('link', { name: /^2-2026.*mesa examinadora/ }));
    await usuario.click(await screen.findByRole('link', { name: 'Ver versión 1' }));
    await usuario.click(
      await screen.findByRole('button', { name: 'Registrar versión nueva a partir de esta' }),
    );

    expect(screen.getByText(/se creará la versión 3/)).toBeInTheDocument();
    expect(await screen.findByLabelText('Aula de la sesión 1')).toHaveValue(
      'Aula ficticia anterior',
    );
    expect(screen.getByRole('radio', { name: 'Solo repitentes en la sesión 1' })).toBeChecked();
    expect(
      await within(await screen.findByRole('list', { name: 'Docentes de la sesión 1' })).findByText(
        'Gómez Prueba Luis',
      ),
    ).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Registrar versión nueva' }));
    expect(llamadas.some((l) => l.clave.startsWith('POST'))).toBe(false);

    await usuario.type(screen.getByLabelText('Motivo del cambio'), 'Cambio de aula ficticio');
    await usuario.click(screen.getByRole('radio', { name: 'Todos en la sesión 1' }));
    await usuario.click(screen.getByRole('button', { name: 'Registrar versión nueva' }));
    await screen.findByRole('heading', { name: 'Mesa examinadora · 2-2026 · versión 2' });

    const envio = llamadas.find((l) => l.clave === 'POST /api/mesas-cursos/3/versiones');
    const datos = await datosEnviados(envio?.init);
    expect(datos.basadaEnNumero).toBe(2);
    expect(datos.motivoCambio).toBe('Cambio de aula ficticio');
    expect(datos.sesiones).toEqual([
      {
        materiaSigla: 'PRB-101',
        fecha: '2026-12-14',
        horaInicio: '08:00',
        horaFin: '10:00',
        aula: 'Aula ficticia anterior',
        aplicaA: 'TODOS',
        docenteIds: [5, 6],
      },
    ]);
  });
  it('en una versión aceptada se registra el oficio de remisión al CPD', async () => {
    const aceptada = { ...V2, estado: 'ACEPTADO' as const };
    const ACEPTADO: DetalleMesaCurso = {
      ...DETALLE,
      registro: { ...RESUMEN, estado: 'ACEPTADO' },
      historial: [aceptada, V1],
      seleccionada: { ...DETALLE.seleccionada, version: aceptada },
    };
    const OFICIO = {
      id: 1,
      codigo: 'OF-FICTICIO-001/2026',
      fecha: '2026-12-15',
      observacion: null,
      registradoEn: '2026-12-15T12:00:00Z',
      registradoPor: PERSONA,
    };
    const llamadas = simularApi({
      'GET /api/mesas-cursos/3': () => ({ status: 200, body: ACEPTADO }),
      'POST /api/mesas-cursos/3/versiones/2/oficios': () => ({
        status: 201,
        body: {
          ...ACEPTADO,
          seleccionada: {
            ...ACEPTADO.seleccionada,
            version: { ...aceptada, oficios: [OFICIO] },
          },
        },
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMesas puedeRegistrar onSesionTerminada={vi.fn()} />, '/registro/3');

    expect(
      await screen.findByText('Aún no se registró el oficio de remisión.'),
    ).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Registrar oficio al CPD' }));
    const cajon = screen.getByRole('form', { name: 'Registrar oficio al CPD' });
    await usuario.type(within(cajon).getByLabelText('Código del oficio'), 'OF-FICTICIO-001/2026');
    await usuario.type(within(cajon).getByLabelText('Fecha del oficio'), '2026-12-15');
    await usuario.click(within(cajon).getByRole('button', { name: 'Registrar oficio' }));

    expect(
      JSON.parse(
        String(
          llamadas.find((l) => l.clave === 'POST /api/mesas-cursos/3/versiones/2/oficios')?.init
            ?.body,
        ),
      ),
    ).toEqual({ codigo: 'OF-FICTICIO-001/2026', fecha: '2026-12-15', observacion: null });
    expect(await screen.findByRole('cell', { name: 'OF-FICTICIO-001/2026' })).toBeInTheDocument();
  });

  it('un borrador no muestra la remisión al CPD', async () => {
    simularApi({ 'GET /api/mesas-cursos/3': () => ({ status: 200, body: DETALLE }) });
    renderConRuta(<ModuloMesas puedeRegistrar onSesionTerminada={vi.fn()} />, '/registro/3');
    expect(
      await screen.findByRole('heading', { name: 'Mesa examinadora · 2-2026 · versión 2' }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Registrar oficio al CPD' }),
    ).not.toBeInTheDocument();
  });
});
