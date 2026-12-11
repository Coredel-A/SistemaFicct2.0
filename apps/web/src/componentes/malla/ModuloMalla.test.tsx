import { renderConRuta } from '../../pruebas.tsx';
import { paginaDe } from '../../paginaDePrueba.ts';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { Permiso, Sesion } from '../../api/autenticacion.ts';
import type { DetalleMalla, ResumenMalla } from '../../api/malla.ts';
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

/** Bloque del formulario (fieldset) de un semestre; los <optgroup> también son grupos. */
const bloque = (nombre: string) =>
  screen
    .getAllByRole('group', { name: nombre })
    .find((e) => e.tagName === 'FIELDSET') as HTMLElement;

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
    expect(screen.queryByRole('button', { name: 'Registrar versión' })).not.toBeInTheDocument();

    await usuario.click(screen.getByRole('link', { name: /versión 1 de PRB/ }));
    expect(await screen.findByText(DETALLE.aviso)).toBeInTheDocument();
    for (const campo of ['Fuente', 'Vigente desde (según la fuente)', 'Basada en']) {
      expect(screen.queryByText(campo)).not.toBeInTheDocument();
    }
    expect(
      screen.queryByRole('button', { name: 'Registrar versión nueva a partir de esta' }),
    ).not.toBeInTheDocument();

    const diagrama = screen.getByRole('group', { name: 'Diagrama de la malla por semestre' });
    const semestre1 = within(diagrama).getByRole('region', { name: 'Semestre 1' });
    expect(within(semestre1).getByText('PRB-101')).toBeInTheDocument();
    expect(within(semestre1).getByText('PRB-102')).toBeInTheDocument();
    const semestre2 = within(diagrama).getByRole('region', { name: 'Semestre 2' });
    expect(within(semestre2).getByText('PRB-201')).toBeInTheDocument();
    const sinSemestre = within(diagrama).getByRole('region', { name: 'Electivas sin semestre' });
    expect(within(sinSemestre).getByText('Electiva · Grupo A')).toBeInTheDocument();

    const leyenda = screen.getByRole('list', { name: 'Leyenda' });
    expect(within(leyenda).getByText(/Prerrequisito según la fuente/)).toBeInTheDocument();
    expect(within(leyenda).getByText(/Electiva/)).toBeInTheDocument();

    const tabla = screen.getByRole('table', { name: /Prerrequisitos registrados \(2 materias\)/ });
    expect(within(tabla).queryByText('Nota ficticia')).not.toBeInTheDocument();
    expect(within(tabla).queryByRole('columnheader', { name: /Nota/ })).not.toBeInTheDocument();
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

  it('la Dirección arma la malla por semestre, la ve en la vista previa y la registra con su documento', async () => {
    const llamadas = simularApi({
      'GET /api/mallas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([]) }),
      'GET /api/mallas/alcance': () => ({ status: 200, body: SIN_RESTRICCION }),
      'GET /api/mallas/configuracion-documento': () => ({ status: 200, body: CONFIGURACION }),
      'POST /api/mallas': () => ({ status: 201, body: DETALLE }),
      'GET /api/mallas/7': () => ({ status: 200, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    const { container } = renderConRuta(
      <ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />,
    );

    expect(await screen.findByText('No hay versiones de malla registradas.')).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Registrar versión' }));

    // Sin observación ni fuente de texto: el documento fuente es un archivo.
    expect(screen.queryByLabelText(/Observación/)).not.toBeInTheDocument();
    expect(screen.getByLabelText('Documento fuente')).toHaveAttribute('type', 'file');
    expect(await screen.findByText(/PDF; máximo 25 MiB/)).toBeInTheDocument();

    await usuario.type(screen.getByLabelText('Código de carrera'), 'PRB');
    await usuario.type(screen.getByLabelText('Nombre de la carrera'), 'Carrera ficticia');
    await usuario.upload(screen.getByLabelText('Documento fuente'), DOCUMENTO);
    await usuario.type(screen.getByLabelText('Duración de la carrera (años)'), '1');
    await usuario.type(screen.getByLabelText('Cantidad de semestres'), '2');

    // La vista previa muestra los semestres declarados aunque aún no tengan materias.
    const previa = screen.getByRole('region', { name: 'Vista previa de la malla' });
    expect(within(previa).getByRole('region', { name: 'Semestre 2' })).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Agregar materia al semestre 1' }));
    const s1 = bloque('Semestre 1');
    await usuario.type(within(s1).getByLabelText('Sigla'), 'PRB-101');
    await usuario.type(within(s1).getByLabelText('Nombre'), 'Materia uno');
    expect(
      within(within(previa).getByRole('region', { name: 'Semestre 1' })).getByText('PRB-101'),
    ).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Agregar materia al semestre 2' }));
    const s2 = bloque('Semestre 2');
    await usuario.type(within(s2).getByLabelText('Sigla'), 'PRB-201');
    await usuario.type(within(s2).getByLabelText('Nombre'), 'Materia tres');
    await usuario.selectOptions(
      screen.getByLabelText('Agregar prerrequisito a PRB-201'),
      'PRB-101 · Materia uno',
    );
    expect(
      within(screen.getByRole('list', { name: 'Prerrequisitos de PRB-201' })).getByText('PRB-101'),
    ).toBeInTheDocument();
    expect(container.querySelector('path[data-relacion="PRB-101>PRB-201"]')).not.toBeNull();

    await usuario.click(screen.getByRole('button', { name: 'Agregar electiva sin semestre' }));
    const electivas = bloque('Electivas sin semestre');
    await usuario.type(within(electivas).getByLabelText('Sigla'), 'PRB-E01');
    await usuario.type(within(electivas).getByLabelText('Nombre'), 'Electiva ficticia');
    await usuario.type(within(electivas).getByLabelText('Grupo electivo (opcional)'), 'Grupo A');
    expect(
      within(within(previa).getByRole('region', { name: 'Electivas sin semestre' })).getByText(
        'PRB-E01',
      ),
    ).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Registrar versión' }));
    expect(await screen.findByText(DETALLE.aviso)).toBeInTheDocument();

    const cuerpo = llamadas.find((l) => l.clave === 'POST /api/mallas')?.init?.body as FormData;
    expect(cuerpo).toBeInstanceOf(FormData);
    expect((cuerpo.get('documento') as File).name).toBe('resolucion-ficticia.pdf');
    expect(JSON.parse(await (cuerpo.get('datos') as Blob).text())).toEqual({
      carreraCodigo: 'PRB',
      carreraNombre: 'Carrera ficticia',
      planCodigo: null,
      vigenteDesde: null,
      duracionAnios: 1,
      cantidadSemestres: 2,
      basadaEnId: null,
      materias: [
        {
          sigla: 'PRB-101',
          nombre: 'Materia uno',
          semestre: 1,
          electiva: false,
          grupoElectivo: null,
        },
        {
          sigla: 'PRB-201',
          nombre: 'Materia tres',
          semestre: 2,
          electiva: false,
          grupoElectivo: null,
        },
        {
          sigla: 'PRB-E01',
          nombre: 'Electiva ficticia',
          semestre: null,
          electiva: true,
          grupoElectivo: 'Grupo A',
        },
      ],
      relaciones: [{ origen: 'PRB-101', destino: 'PRB-201', nota: null }],
    });
  });

  it('una versión nueva parte de otra sin modificarla, exige el documento y muestra los errores de la API', async () => {
    const llamadas = simularApi({
      'GET /api/mallas/7': () => ({ status: 200, body: DETALLE }),
      'GET /api/mallas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([RESUMEN]) }),
      'GET /api/mallas/alcance': () => ({ status: 200, body: SIN_RESTRICCION }),
      'GET /api/mallas/configuracion-documento': () => ({ status: 200, body: CONFIGURACION }),
      'POST /api/mallas': () => ({
        status: 400,
        body: {
          codigo: 'SIGLA_DUPLICADA',
          mensaje: 'Cada sigla debe aparecer una sola vez en la versión.',
          detalles: ['PRB-101'],
        },
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />);

    await usuario.click(await screen.findByRole('link', { name: /versión 1 de PRB/ }));
    expect(await screen.findByText('2 años · 4 semestres')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'resolucion-ficticia.pdf' })).toHaveAttribute(
      'href',
      '/api/mallas/7/documento',
    );
    await usuario.click(
      screen.getByRole('button', { name: 'Registrar versión nueva a partir de esta' }),
    );
    expect(
      screen.getByText(/a partir de la versión 1; esa versión no se modifica/),
    ).toBeInTheDocument();
    expect(screen.getByLabelText('Cantidad de semestres')).toHaveValue(4);
    expect(screen.getByLabelText('Duración de la carrera (años)')).toHaveValue(2);
    const electivas = bloque('Electivas sin semestre');
    expect(within(electivas).getByLabelText('Sigla')).toHaveValue('PRB-E01');
    const previos = screen.getByRole('list', { name: 'Prerrequisitos de PRB-201' });
    expect(within(previos).getByText('PRB-101')).toBeInTheDocument();
    expect(within(previos).getByText('PRB-102')).toBeInTheDocument();

    // Reducir los semestres no borra materias: las señala para moverlas o quitarlas.
    await usuario.clear(screen.getByLabelText('Cantidad de semestres'));
    await usuario.type(screen.getByLabelText('Cantidad de semestres'), '1');
    expect(
      screen.getByRole('group', { name: 'Semestre 2 (fuera de la cantidad declarada)' }),
    ).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Registrar versión' }));
    let alerta = await screen.findByRole('alert');
    expect(alerta).toHaveTextContent('Adjunte el documento fuente.');
    expect(alerta).toHaveTextContent('Hay materias en semestres mayores que 1: PRB-201.');
    expect(llamadas.some((l) => l.clave === 'POST /api/mallas')).toBe(false);

    await usuario.clear(screen.getByLabelText('Cantidad de semestres'));
    await usuario.type(screen.getByLabelText('Cantidad de semestres'), '4');
    await usuario.upload(screen.getByLabelText('Documento fuente'), DOCUMENTO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar versión' }));

    alerta = await screen.findByRole('alert');
    await waitFor(() => expect(alerta).toHaveTextContent('Cada sigla debe aparecer una sola vez'));
    expect(alerta).toHaveTextContent('PRB-101');
    const cuerpo = llamadas.find((l) => l.clave === 'POST /api/mallas')?.init?.body as FormData;
    const datos = JSON.parse(await (cuerpo.get('datos') as Blob).text()) as {
      basadaEnId: number;
      materias: unknown[];
      relaciones: { origen: string; destino: string; nota: string | null }[];
    };
    expect(datos.basadaEnId).toBe(7);
    expect(datos.materias).toHaveLength(4);
    // La nota registrada en la versión base se conserva aunque el formulario no la edite.
    expect(datos.relaciones).toEqual([
      { origen: 'PRB-101', destino: 'PRB-201', nota: null },
      { origen: 'PRB-102', destino: 'PRB-201', nota: 'Nota ficticia' },
    ]);
  });

  it('con el alcance restringido la carrera es fija y el plan se elige de la lista', async () => {
    simularApi({
      'GET /api/mallas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([]) }),
      'GET /api/mallas/alcance': () => ({
        status: 200,
        body: {
          restringido: true,
          carreraCodigo: 'PRB',
          carreraNombre: 'Carrera ficticia restringida',
          planes: ['PLAN-1', 'PLAN-2'],
        },
      }),
      'GET /api/mallas/configuracion-documento': () => ({ status: 200, body: CONFIGURACION }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />);
    await usuario.click(await screen.findByRole('button', { name: 'Registrar versión' }));
    const plan = await screen.findByRole('combobox', { name: 'Plan' });
    expect(plan).toBeRequired();
    expect(
      within(plan)
        .getAllByRole('option')
        .map((o) => o.textContent),
    ).toEqual(['Elija el plan', 'PLAN-1', 'PLAN-2']);
    expect(screen.getByLabelText('Código de carrera')).toHaveValue('PRB');
    expect(screen.getByLabelText('Código de carrera')).toHaveAttribute('readonly');
    expect(screen.getByLabelText('Nombre de la carrera')).toHaveValue(
      'Carrera ficticia restringida',
    );
  });

  it('si la carga de documentos está deshabilitada, se informa y no se puede registrar', async () => {
    simularApi({
      'GET /api/mallas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([]) }),
      'GET /api/mallas/alcance': () => ({ status: 200, body: SIN_RESTRICCION }),
      'GET /api/mallas/configuracion-documento': () => ({
        status: 200,
        body: { ...CONFIGURACION, cargaHabilitada: false },
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloMalla puedeAdministrar onSesionTerminada={() => {}} />);
    await usuario.click(await screen.findByRole('button', { name: 'Registrar versión' }));
    expect(await screen.findByText(/carga de documentos está deshabilitada/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Registrar versión' })).toBeDisabled();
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

    await usuario.click(screen.getByRole('button', { name: 'Registrar equivalencia' }));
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
