import { renderConRuta } from '../../pruebas.tsx';
import { paginaDe } from '../../paginaDePrueba.ts';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { Permiso, Sesion } from '../../api/autenticacion.ts';
import type {
  Borrador,
  ContenidoBorrador,
  DetalleMalla,
  MateriaBorrador,
  ResumenMalla,
} from '../../api/malla.ts';
import Panel from '../Panel.tsx';
import ModuloMalla from './ModuloMalla.tsx';

/** Incremento 4, MOD-08: malla curricular versionada. Materias y carreras ficticias. */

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

const RESUMEN: ResumenMalla = {
  vigente: false,
  id: 7,
  carreraCodigo: 'PRB',
  carreraNombre: 'Carrera ficticia',
  planCodigo: 'PLAN-PRUEBA',
  numero: 1,
  fuente: 'Documento ficticio',
  vigenteDesde: '2026-01-01',
  observacion: null,
  basadaEnId: null,
  basadaEnNumero: null,
  duracionAnios: 2,
  cantidadSemestres: 4,
  documento: {
    nombre: 'resolucion-ficticia.pdf',
    formato: 'PDF',
    tamanoBytes: 1024,
    sha256: 'a'.repeat(64),
  },
  materias: 4,
  electivas: 1,
  relaciones: 2,
  registradoEn: '2026-12-09T12:00:00Z',
  registradoPor: { id: 1, nombreCompleto: 'Persona ficticia' },
};

const DETALLE: DetalleMalla = {
  vigencias: [],
  version: RESUMEN,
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
      sigla: 'PRB-102',
      nombre: 'Materia dos',
      semestre: 1,
      electiva: false,
      grupoElectivo: null,
    },
    {
      id: 3,
      sigla: 'PRB-201',
      nombre: 'Materia tres',
      semestre: 2,
      electiva: false,
      grupoElectivo: null,
    },
    {
      id: 4,
      sigla: 'PRB-E01',
      nombre: 'Electiva ficticia',
      semestre: null,
      electiva: true,
      grupoElectivo: 'Grupo A',
    },
  ],
  relaciones: [
    { id: 1, tipo: 'PRERREQUISITO', origen: 'PRB-101', destino: 'PRB-201', nota: null },
    { id: 2, tipo: 'PRERREQUISITO', origen: 'PRB-102', destino: 'PRB-201', nota: 'Nota ficticia' },
  ],
  aviso: 'El registro no acredita que sea la malla oficial vigente.',
};

const SIN_RESTRICCION = {
  restringido: false,
  carreraCodigo: null,
  carreraNombre: null,
  planes: [],
};

const CONFIGURACION = {
  cargaHabilitada: true,
  extensiones: ['pdf'],
  tamanoMaximoBytes: 25 * 1024 * 1024,
};

const DOCUMENTO = new File(['%PDF-1.4 ficticio'], 'resolucion-ficticia.pdf', {
  type: 'application/pdf',
});

function borrador(contenido: Partial<ContenidoBorrador> = {}, version = 1): Borrador {
  const c: ContenidoBorrador = {
    carreraCodigo: 'PRB',
    carreraNombre: 'Carrera ficticia',
    planCodigo: 'PLAN-1',
    vigenteDesde: null,
    duracionAnios: 2,
    cantidadSemestres: 4,
    materias: [],
    ...contenido,
  };
  return {
    resumen: {
      id: 3,
      version,
      carreraNombre: c.carreraNombre,
      planCodigo: c.planCodigo,
      materias: c.materias.length,
      basadaEnId: null,
      basadaEnNumero: null,
      actualizadoEn: '2026-12-12T12:00:00Z',
      actualizadoPor: { id: 1, nombreCompleto: 'Persona ficticia' },
    },
    contenido: c,
  };
}

const enBorrador = (clave: string, cambio: Partial<MateriaBorrador> = {}): MateriaBorrador => ({
  clave,
  sigla: `PRB-${clave}`,
  nombre: `Materia ${clave}`,
  semestre: 1,
  electiva: false,
  grupoElectivo: null,
  area: null,
  mencion: null,
  porComprobar: false,
  prerrequisitos: [],
  ...cambio,
});

/** API de un borrador que se guarda de verdad: cada PUT aumenta la versión. */
function simularBorrador(inicial: Borrador, rutas: Parameters<typeof simularApi>[0] = {}) {
  let actual = inicial;
  return simularApi({
    'GET /api/mallas/borradores/3': () => ({ status: 200, body: actual }),
    'PUT /api/mallas/borradores/3': (init) => {
      const d = JSON.parse(String(init?.body)) as { version: number; contenido: ContenidoBorrador };
      actual = borrador(d.contenido, d.version + 1);
      return { status: 200, body: actual };
    },
    'GET /api/mallas/alcance': () => ({ status: 200, body: SIN_RESTRICCION }),
    'GET /api/mallas/configuracion-documento': () => ({ status: 200, body: CONFIGURACION }),
    ...rutas,
  });
}

const guardado = (llamadas: ReturnType<typeof simularApi>) =>
  (
    JSON.parse(String(llamadas.filter((l) => l.clave.startsWith('PUT')).at(-1)?.init?.body)) as {
      contenido: ContenidoBorrador;
    }
  ).contenido;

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

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Incremento 4: malla curricular', () => {
  it('quien solo consulta ve las versiones y la vista por semestre, sin registrar', async () => {
    simularApi({
      'GET /api/mallas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([RESUMEN]) }),
      'GET /api/mallas/7': () => ({ status: 200, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    renderConRuta(
      <Panel
        sesion={sesion(['CONSULTAR_SESION_PROPIA', 'CONSULTAR_MALLA'])}
        estadoApi={null}
        onSesionCerrada={() => {}}
        onSesionTerminada={() => {}}
      />,
    );

    await usuario.click(screen.getByRole('link', { name: 'Malla curricular' }));
    expect(await screen.findByText('Carrera ficticia')).toBeInTheDocument();
    expect(screen.queryByText('Documento ficticio')).not.toBeInTheDocument();
    // El plan vuelve a mostrarse: la vigencia y las equivalencias son por plan (2026-12-11).
    expect(screen.getByRole('columnheader', { name: 'Plan' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Nueva malla' })).not.toBeInTheDocument();

    await usuario.click(screen.getByRole('link', { name: /versión 1 de PRB/ }));
    expect(
      await screen.findByText('Plan PLAN-PRUEBA · 2 años · 4 semestres · 4 materias'),
    ).toBeInTheDocument();
    for (const campo of ['Fuente', 'Vigente desde (según la fuente)', 'Basada en']) {
      expect(screen.queryByText(campo)).not.toBeInTheDocument();
    }
    expect(
      screen.queryByRole('button', { name: 'Preparar versión nueva' }),
    ).not.toBeInTheDocument();

    const diagrama = screen.getByRole('group', { name: 'Diagrama de la malla por semestre' });
    const semestre1 = within(diagrama).getByRole('region', { name: 'Semestre 1' });
    expect(within(semestre1).getByText('PRB-101')).toBeInTheDocument();
    expect(within(semestre1).getByText('PRB-102')).toBeInTheDocument();
    const semestre2 = within(diagrama).getByRole('region', { name: 'Semestre 2' });
    expect(within(semestre2).getByText('PRB-201')).toBeInTheDocument();
    const sinSemestre = within(diagrama).getByRole('region', { name: 'Electivas sin semestre' });
    expect(within(sinSemestre).getByText('Electiva · Grupo A')).toBeInTheDocument();

    await usuario.click(screen.getByRole('tab', { name: 'Prerrequisitos 2' }));
    expect(
      screen.getByRole('table', { name: /^Materias que son prerrequisito ?\(2\)$/ }),
    ).toBeInTheDocument();
    await usuario.click(screen.getByRole('tab', { name: 'Datos y vigencia' }));
    expect(screen.getByText(DETALLE.aviso)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'resolucion-ficticia.pdf' })).toHaveAttribute(
      'href',
      '/api/mallas/7/documento',
    );
  });

  it('la navegación no muestra la malla sin el permiso de consulta', () => {
    simularApi({});
    renderConRuta(
      <Panel
        sesion={sesion(['CONSULTAR_SESION_PROPIA'])}
        estadoApi={null}
        onSesionCerrada={() => {}}
        onSesionTerminada={() => {}}
      />,
    );
    expect(screen.queryByRole('link', { name: 'Malla curricular' })).not.toBeInTheDocument();
  });

  it('la Dirección empieza en blanco y arma la malla materia por materia, con guardado en cada paso', async () => {
    const llamadas = simularBorrador(borrador(), {
      'GET /api/mallas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([]) }),
      'GET /api/mallas?pagina=0&tamano=100': () => ({ status: 200, body: paginaDe([], 100) }),
      'GET /api/mallas/borradores': () => ({ status: 200, body: [] }),
      'POST /api/mallas/borradores': () => ({ status: 201, body: borrador() }),
    });
    const usuario = userEvent.setup();
    const { container } = renderConRuta(
      <ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />,
    );
    expect(await screen.findByText('No hay versiones de malla registradas.')).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Nueva malla' }));
    await usuario.click(await screen.findByRole('button', { name: 'Empezar en blanco' }));

    // Los semestres declarados se ven aunque no tengan materias.
    expect(await screen.findByRole('region', { name: 'Semestre 4' })).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Agregar materia' }));
    let cajon = screen.getByRole('form', { name: 'Agregar materia' });
    await usuario.type(within(cajon).getByLabelText(/Sigla/), 'PRB-101');
    await usuario.type(within(cajon).getByLabelText('Nombre'), 'Materia uno');
    await usuario.click(within(cajon).getByRole('button', { name: 'Guardar materia' }));
    expect(
      within(await screen.findByRole('region', { name: 'Semestre 1' })).getByText('PRB-101'),
    ).toBeInTheDocument();

    // El nombre basta: la sigla puede quedar pendiente.
    await usuario.click(screen.getByRole('button', { name: 'Agregar materia' }));
    cajon = screen.getByRole('form', { name: 'Agregar materia' });
    await usuario.type(within(cajon).getByLabelText('Nombre'), 'Materia dos');
    await usuario.selectOptions(within(cajon).getByLabelText('Semestre'), '2');
    await usuario.selectOptions(
      within(cajon).getByLabelText('Prerrequisitos'),
      'PRB-101 · Materia uno',
    );
    await usuario.type(within(cajon).getByLabelText(/Área/), 'Área ficticia');
    await usuario.click(within(cajon).getByRole('button', { name: 'Guardar materia' }));
    await waitFor(() => expect(container.querySelectorAll('path[data-relacion]')).toHaveLength(1));
    const [uno, dos] = guardado(llamadas).materias;
    expect(dos).toMatchObject({
      sigla: '',
      nombre: 'Materia dos',
      semestre: 2,
      area: 'Área ficticia',
      prerrequisitos: [{ clave: uno?.clave, nota: null }],
    });
  });

  it('editar, eliminar y dar por comprobada actúan sobre el borrador', async () => {
    const llamadas = simularBorrador(
      borrador({
        materias: [
          enBorrador('a', { porComprobar: true }),
          enBorrador('b', { porComprobar: true }),
          enBorrador('c', { semestre: 2, prerrequisitos: [{ clave: 'a', nota: 'Nota' }] }),
        ],
      }),
    );
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />, '/borradores/3');
    await usuario.click(await screen.findByRole('tab', { name: 'Materias 3' }));
    await usuario.click(screen.getByRole('button', { name: 'Dar por comprobada PRB-a' }));
    await waitFor(() =>
      expect(guardado(llamadas).materias.map((m) => m.porComprobar)).toEqual([false, true, false]),
    );

    // Editar una materia leída también la da por comprobada.
    await usuario.click(await screen.findByRole('button', { name: 'Editar PRB-b' }));
    const cajon = screen.getByRole('form', { name: 'Editar materia' });
    await usuario.clear(within(cajon).getByLabelText('Nombre'));
    await usuario.type(within(cajon).getByLabelText('Nombre'), 'Nombre corregido');
    await usuario.click(within(cajon).getByRole('button', { name: 'Guardar materia' }));
    expect(await screen.findByText('Nombre corregido')).toBeInTheDocument();
    expect(guardado(llamadas).materias[1]).toMatchObject({ porComprobar: false });

    await usuario.click(screen.getByRole('button', { name: 'Eliminar PRB-a' }));
    expect(screen.getByRole('alertdialog')).toHaveTextContent('prerrequisitos de 1 materia');
    await usuario.click(screen.getByRole('button', { name: 'Eliminar materia' }));
    await waitFor(() =>
      expect(guardado(llamadas).materias.map((m) => [m.clave, m.prerrequisitos])).toEqual([
        ['b', []],
        ['c', []],
      ]),
    );
  });

  it('si otra ventana guardó antes, el cambio no se pierde en silencio', async () => {
    simularBorrador(borrador(), {
      'PUT /api/mallas/borradores/3': () => ({
        status: 409,
        body: { codigo: 'BORRADOR_CAMBIADO', mensaje: 'El borrador cambió en otra ventana.' },
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />, '/borradores/3');
    await usuario.click(await screen.findByRole('button', { name: 'Datos del plan' }));
    const cajon = screen.getByRole('form', { name: 'Datos del plan' });
    // Años y semestres son datos independientes.
    await usuario.clear(within(cajon).getByLabelText('Duración (años)'));
    await usuario.type(within(cajon).getByLabelText('Duración (años)'), '5');
    expect(within(cajon).getByLabelText('Cantidad de semestres')).toHaveValue(4);
    await usuario.click(within(cajon).getByRole('button', { name: 'Guardar datos' }));
    expect(await within(cajon).findByRole('alert')).toHaveTextContent('cambió en otra ventana');
    expect(within(cajon).getByLabelText('Duración (años)')).toHaveValue(5);
  });

  it('lee un archivo, muestra lo reconocido con sus avisos y crea el borrador', async () => {
    const leidas = [enBorrador('l1', { porComprobar: true })];
    const llamadas = simularBorrador(borrador({ materias: leidas }), {
      'GET /api/mallas?pagina=0&tamano=100': () => ({ status: 200, body: paginaDe([], 100) }),
      'POST /api/mallas/lectura': () => ({
        status: 200,
        body: { cantidadSemestres: 9, materias: leidas, avisos: ['Las flechas no se leen.'] },
      }),
      'POST /api/mallas/borradores': () => ({
        status: 201,
        body: borrador({ materias: leidas }),
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />, '/nueva');
    await usuario.upload(
      screen.getByLabelText('Excel, CSV, PDF o imagen de la malla'),
      new File(['x'], 'malla.png', { type: 'image/png' }),
    );
    await usuario.click(screen.getByRole('button', { name: 'Leer archivo' }));
    expect(await screen.findByText('Las flechas no se leen.')).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Crear borrador con estas materias' }));
    expect(await screen.findByRole('button', { name: /^PRB-l1/ })).toBeInTheDocument();
    expect(
      JSON.parse(
        String(llamadas.find((l) => l.clave === 'POST /api/mallas/borradores')?.init?.body),
      ),
    ).toMatchObject({ basadaEnId: null, contenido: { cantidadSemestres: 9, materias: leidas } });
  });

  it('una versión nueva parte de otra sin modificarla y conserva sus notas', async () => {
    const llamadas = simularBorrador(borrador(), {
      'GET /api/mallas/7': () => ({ status: 200, body: DETALLE }),
      'POST /api/mallas/borradores': () => ({ status: 201, body: borrador() }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />, '/7');
    await usuario.click(await screen.findByRole('button', { name: 'Preparar versión nueva' }));
    expect(await screen.findByText('Borrador')).toBeInTheDocument();
    const datos = JSON.parse(
      String(llamadas.find((l) => l.clave === 'POST /api/mallas/borradores')?.init?.body),
    ) as { basadaEnId: number; contenido: ContenidoBorrador };
    expect(datos.basadaEnId).toBe(7);
    expect(datos.contenido.materias).toHaveLength(4);
    expect(datos.contenido.materias[2]?.prerrequisitos).toEqual([
      { clave: 'v1', nota: null },
      { clave: 'v2', nota: 'Nota ficticia' },
    ]);
  });

  it('el registro enumera lo que falta y, completo, envía el documento aprobado', async () => {
    const incompleto = borrador({
      duracionAnios: null,
      materias: [enBorrador('a', { sigla: '', porComprobar: true })],
    });
    simularBorrador(incompleto);
    const usuario = userEvent.setup();
    const { unmount } = renderConRuta(
      <ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />,
      '/borradores/3',
    );
    await usuario.click(await screen.findByRole('button', { name: 'Registrar versión' }));
    let cajon = screen.getByRole('form', { name: 'Registrar versión' });
    for (const falta of ['Duración en años', '1 materia por comprobar', '1 materia sin sigla']) {
      expect(within(cajon).getByText(falta)).toBeInTheDocument();
    }
    expect(within(cajon).getByRole('button', { name: 'Registrar versión' })).toBeDisabled();
    unmount();

    const llamadas = simularBorrador(borrador({ materias: [enBorrador('a')] }), {
      'POST /api/mallas/borradores/3/registro': () => ({ status: 201, body: DETALLE }),
      'GET /api/mallas/7': () => ({ status: 200, body: DETALLE }),
    });
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />, '/borradores/3');
    await usuario.click(await screen.findByRole('button', { name: 'Registrar versión' }));
    cajon = screen.getByRole('form', { name: 'Registrar versión' });
    expect(await within(cajon).findByText(/PDF; máximo 25 MiB/)).toBeInTheDocument();
    await usuario.upload(within(cajon).getByLabelText('Documento aprobado'), DOCUMENTO);
    await usuario.click(within(cajon).getByRole('button', { name: 'Registrar versión' }));
    expect(await screen.findByText('Carrera ficticia · versión 1')).toBeInTheDocument();
    const cuerpo = llamadas.find((l) => l.clave.endsWith('/registro'))?.init?.body as FormData;
    expect(cuerpo.get('version')).toBe('1');
    expect((cuerpo.get('documento') as File).name).toBe('resolucion-ficticia.pdf');
  });

  it('con el alcance restringido la carrera es fija y solo se registra un plan habilitado', async () => {
    simularBorrador(borrador({ planCodigo: 'PLAN-9', materias: [enBorrador('a')] }), {
      'GET /api/mallas/alcance': () => ({
        status: 200,
        body: {
          restringido: true,
          carreraCodigo: 'PRB',
          carreraNombre: 'Carrera ficticia restringida',
          planes: ['PLAN-1', 'PLAN-2'],
        },
      }),
      'GET /api/mallas/configuracion-documento': () => ({
        status: 200,
        body: { ...CONFIGURACION, cargaHabilitada: false },
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />, '/borradores/3');
    await usuario.click(await screen.findByRole('button', { name: 'Datos del plan' }));
    expect(screen.getByLabelText('Código de carrera')).toHaveAttribute('readonly');
    expect(screen.getByLabelText('Nombre de la carrera')).toHaveValue(
      'Carrera ficticia restringida',
    );
    await usuario.click(screen.getByRole('button', { name: 'Cancelar' }));
    await usuario.click(screen.getByRole('button', { name: 'Registrar versión' }));
    expect(screen.getByText(/plan habilitado \(PLAN-1, PLAN-2\)/)).toBeInTheDocument();
    expect(await screen.findByText(/carga de documentos está deshabilitada/)).toBeInTheDocument();
  });

  it('exportar a PDF prepara la hoja con la marca de borrador y abre la impresión', async () => {
    const imprimir = vi.fn();
    vi.stubGlobal('print', imprimir);
    simularBorrador(
      borrador({
        materias: [
          enBorrador('a'),
          enBorrador('b', { semestre: 2, prerrequisitos: [{ clave: 'a', nota: null }] }),
        ],
      }),
    );
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />, '/borradores/3');
    await usuario.click(await screen.findByRole('button', { name: 'Exportar a PDF' }));
    const hoja = screen.getByRole('article', { name: 'Malla para imprimir' });
    expect(within(hoja).getByText('Borrador sin aprobar')).toBeInTheDocument();
    expect(within(hoja).getByRole('row', { name: /PRB-b Materia b.*PRB-a/ })).toBeInTheDocument();
    await waitFor(() => expect(imprimir).toHaveBeenCalledOnce());
    fireEvent(window, new Event('afterprint'));
    await waitFor(() => expect(hoja).not.toBeInTheDocument());
  });

  it('la Dirección marca la versión vigente y registra una equivalencia con otro plan', async () => {
    const OTRA: ResumenMalla = { ...RESUMEN, id: 8, planCodigo: 'PLAN-NUEVO', numero: 2 };
    const PERSONA = { id: 1, nombreCompleto: 'Persona ficticia' };
    const llamadas = simularApi({
      'GET /api/mallas/7': () => ({ status: 200, body: DETALLE }),
      'GET /api/mallas/7/equivalencias': () => ({ status: 200, body: [] }),
      'POST /api/mallas/7/vigencia': () => ({
        status: 201,
        body: {
          ...DETALLE,
          version: { ...RESUMEN, vigente: true },
          vigencias: [
            {
              id: 1,
              versionId: 7,
              versionNumero: 1,
              motivo: 'Resolución ficticia',
              registradoEn: '2026-12-11T12:00:00Z',
              registradoPor: PERSONA,
            },
          ],
        },
      }),
      'GET /api/mallas?pagina=0&tamano=100&carrera=PRB': () => ({
        status: 200,
        body: paginaDe([RESUMEN, OTRA]),
      }),
      'GET /api/mallas/8': () => ({
        status: 200,
        body: {
          ...DETALLE,
          version: OTRA,
          materias: [{ ...DETALLE.materias[0], id: 21, sigla: 'NUE-101', nombre: 'Materia nueva' }],
        },
      }),
      'POST /api/mallas/equivalencias': () => ({
        status: 201,
        body: {
          id: 5,
          origen: {
            id: 1,
            versionId: 7,
            planCodigo: 'PLAN-PRUEBA',
            versionNumero: 1,
            sigla: 'PRB-101',
            nombre: 'Materia uno',
            semestre: 1,
          },
          destino: {
            id: 21,
            versionId: 8,
            planCodigo: 'PLAN-NUEVO',
            versionNumero: 2,
            sigla: 'NUE-101',
            nombre: 'Materia nueva',
            semestre: 1,
          },
          resolucion: 'Resolución ficticia 02/2026',
          observacion: null,
          registradoEn: '2026-12-11T12:00:00Z',
          registradoPor: PERSONA,
          anulacion: null,
        },
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />, '/7');

    await usuario.click(await screen.findByRole('button', { name: 'Marcar como vigente' }));
    const cajon = screen.getByRole('form', { name: 'Marcar como vigente' });
    await usuario.type(
      within(cajon).getByLabelText('Motivo y resolución de respaldo'),
      'Resolución ficticia',
    );
    await usuario.click(within(cajon).getByRole('button', { name: 'Marcar como vigente' }));
    expect(await screen.findByText('Vigente del plan PLAN-PRUEBA')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Retirar vigencia' })).toBeInTheDocument();
    expect(
      JSON.parse(
        String(llamadas.find((l) => l.clave === 'POST /api/mallas/7/vigencia')?.init?.body),
      ),
    ).toEqual({ motivo: 'Resolución ficticia' });

    await usuario.click(screen.getByRole('tab', { name: 'Equivalencias' }));
    await usuario.click(await screen.findByRole('button', { name: 'Registrar equivalencia' }));
    const formulario = screen.getByRole('form', { name: 'Registrar equivalencia' });
    await usuario.selectOptions(
      within(formulario).getByLabelText('Materia del plan PLAN-PRUEBA'),
      '1',
    );
    // Solo se ofrecen versiones de otros planes de la carrera.
    const otroPlan = within(formulario).getByLabelText('Otro plan');
    await waitFor(() => expect(otroPlan).toBeEnabled());
    expect(within(otroPlan).getAllByRole('option')).toHaveLength(2);
    await usuario.selectOptions(otroPlan, '8');
    const destino = within(formulario).getByLabelText('Materia equivalente');
    await waitFor(() => expect(destino).toBeEnabled());
    await usuario.selectOptions(destino, '21');
    await usuario.type(
      within(formulario).getByLabelText('Resolución que la respalda'),
      'Resolución ficticia 02/2026',
    );
    await usuario.click(within(formulario).getByRole('button', { name: 'Registrar equivalencia' }));

    expect(
      JSON.parse(
        String(llamadas.find((l) => l.clave === 'POST /api/mallas/equivalencias')?.init?.body),
      ),
    ).toEqual({
      materiaOrigenId: 1,
      materiaDestinoId: 21,
      resolucion: 'Resolución ficticia 02/2026',
      observacion: null,
    });
    expect(
      await screen.findByRole('cell', { name: /NUE-101 · Materia nueva/ }),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /^Anular.*PRB-101 → NUE-101$/ })).toBeInTheDocument();
  });
});
