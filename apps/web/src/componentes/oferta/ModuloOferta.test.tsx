import { renderConRuta } from '../../pruebas.tsx';
import { buscarDocentesSimulado, paginaDe } from '../../paginaDePrueba.ts';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { Permiso, Sesion } from '../../api/autenticacion.ts';
import type { ResumenDocente } from '../../api/docentes.ts';
import type { DetalleMalla, ResumenMalla } from '../../api/malla.ts';
import type { DetalleOferta, ResumenOferta } from '../../api/oferta.ts';
import Panel from '../Panel.tsx';
import ModuloOferta from './ModuloOferta.tsx';

/** Incremento 4, MOD-06: oferta por periodo. Carreras, materias y docentes ficticios. */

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
          ? () => ({ status: 200, body: buscarDocentesSimulado(url, [DOCENTE]) })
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

const MODALIDADES = [
  { codigo: 'PRESENCIAL', nombre: 'Presencial', habilitada: true },
  { codigo: 'VIRTUAL', nombre: 'Virtual', habilitada: false },
];

/** Escribe parte del nombre en el buscador del grupo y elige la sugerencia del servidor. */
async function elegirDocente(
  usuario: ReturnType<typeof userEvent.setup>,
  grupo: string,
  texto: string,
  nombre: string,
) {
  const buscador = screen.getByRole('combobox', {
    name: `Buscar docente para docente de ${grupo.toLowerCase()}`,
  });
  await usuario.type(buscador, texto);
  await usuario.click(await screen.findByRole('option', { name: nombre }));
}

const DOCENTE: ResumenDocente = {
  correoInstitucional: null,
  categoria: null,
  id: 5,
  nombreCompleto: 'Docente ficticio A',
  identificador: null,
  estado: 'ACTIVO',
  estadoDesde: '2026-02-01',
  registradoEn: '2026-12-09T12:00:00Z',
  registradoPor: PERSONA,
};

const RESUMEN: ResumenOferta = {
  id: 9,
  carreraCodigo: 'PRB',
  carreraNombre: 'Carrera ficticia',
  periodo: '1-2026',
  numero: 1,
  mallaVersionId: 7,
  mallaNumero: 1,
  basadaEnId: null,
  basadaEnNumero: null,
  basadaEnPeriodo: null,
  fuente: 'Planificación ficticia',
  grupos: 2,
  sesiones: 2,
  estado: 'BORRADOR',
  oficioCorreccion: null,
  registradoEn: '2026-12-09T12:00:00Z',
  registradoPor: PERSONA,
};

const DETALLE: DetalleOferta = {
  oferta: RESUMEN,
  grupos: [
    {
      id: 11,
      materiaSigla: 'PRB-101',
      materiaNombre: 'Materia uno',
      semestre: 1,
      electiva: false,
      codigo: 'SA',
      modalidad: 'PRESENCIAL',
      capacidad: null,
      capacidadOrigen: null,
      docente: { id: 5, nombreCompleto: 'Docente ficticio A' },
      compartido: null,
      sesiones: [{ id: 1, dia: 1, horaInicio: '07:00:00', horaFin: '08:30:00' }],
    },
    {
      id: 12,
      materiaSigla: 'PRB-201',
      materiaNombre: 'Materia dos',
      semestre: 2,
      electiva: false,
      codigo: 'SB',
      modalidad: 'PRESENCIAL',
      capacidad: 60,
      capacidadOrigen: 'Aula ficticia',
      docente: { id: 6, nombreCompleto: 'Docente ficticio inactivo' },
      compartido: null,
      sesiones: [{ id: 2, dia: 1, horaInicio: '08:00:00', horaFin: '09:30:00' }],
    },
  ],
  advertencias: [
    { tipo: 'DOCENTE_SOLAPADO', mensaje: 'Cruce ficticio de prueba.', grupos: [11, 12] },
  ],
  cambios: [],
  documentos: [],
  aviso: 'El registro no la convierte en la oferta oficial publicada.',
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
  'GET /api/ofertas/modalidades': () => ({ status: 200, body: MODALIDADES }),
};

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Incremento 4: oferta por periodo', () => {
  it('el panel muestra Docentes y Oferta solo con sus permisos', () => {
    simularApi({});
    const { unmount } = renderConRuta(
      <Panel
        sesion={sesion(['CONSULTAR_SESION_PROPIA'])}
        estadoApi={null}
        onSesionCerrada={vi.fn()}
        onSesionTerminada={vi.fn()}
      />,
    );
    expect(screen.queryByRole('link', { name: 'Docentes' })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Oferta académica' })).not.toBeInTheDocument();
    unmount();
    renderConRuta(
      <Panel
        sesion={sesion(['CONSULTAR_SESION_PROPIA', 'CONSULTAR_DOCENTES', 'CONSULTAR_OFERTA'])}
        estadoApi={null}
        onSesionCerrada={vi.fn()}
        onSesionTerminada={vi.fn()}
      />,
    );
    expect(screen.getByRole('link', { name: 'Docentes' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Oferta académica' })).toBeInTheDocument();
  });

  it('quien consulta ve materias, horario y advertencias, sin registrar', async () => {
    const llamadas = simularApi({
      'GET /api/ofertas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([RESUMEN]) }),
      'GET /api/ofertas/9': () => ({ status: 200, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloOferta puedeRegistrar={false} onSesionTerminada={vi.fn()} />);

    expect(screen.queryByRole('button', { name: 'Registrar oferta' })).not.toBeInTheDocument();
    // Vacía al entrar: no consulta las ofertas hasta que se busca.
    expect(screen.getByText(/pulse Buscar/)).toBeInTheDocument();
    expect(llamadas.some((l) => l.clave.startsWith('GET /api/ofertas?'))).toBe(false);
    await usuario.click(screen.getByRole('button', { name: 'Buscar' }));
    await usuario.click(await screen.findByRole('link', { name: /^1-2026/ }));

    // Resumen y una fila por materia, sin formularios.
    const resumen = await screen.findByRole('list', { name: 'Resumen de la oferta' });
    expect(resumen).toHaveTextContent('2 Materias programadas');
    expect(screen.getByRole('row', { name: /PRB-101.*Con cruces/ })).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Registrar oferta nueva a partir de esta' }),
    ).not.toBeInTheDocument();

    // El semestre limita las filas, pero el buscador recorre toda la oferta.
    await usuario.click(screen.getByRole('button', { name: 'Semestre 2' }));
    expect(screen.queryByRole('row', { name: /PRB-101/ })).not.toBeInTheDocument();
    await usuario.type(screen.getByLabelText('Buscar materia'), 'materia uno');
    expect(screen.getByRole('row', { name: /PRB-101/ })).toBeInTheDocument();

    // Los grupos se abren en el panel lateral, en solo lectura.
    await usuario.clear(screen.getByLabelText('Buscar materia'));
    await usuario.click(screen.getByRole('button', { name: 'Ver grupos de PRB-201' }));
    const panel = screen.getByRole('dialog', { name: 'PRB-201 · Materia dos' });
    expect(within(panel).getByText('Capacidad 60 (Aula ficticia)')).toBeInTheDocument();
    expect(within(panel).queryByRole('button', { name: /Editar/ })).not.toBeInTheDocument();
    await usuario.click(within(panel).getByRole('button', { name: 'Cerrar panel' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    // Horario: conserva el semestre y marca las advertencias.
    await usuario.click(screen.getByRole('tab', { name: 'Horario' }));
    const bloques = () =>
      within(screen.getByRole('list', { name: 'lunes' })).getAllByRole('button');
    expect(bloques()).toHaveLength(1);
    await usuario.click(screen.getByRole('button', { name: 'Todos los semestres' }));
    expect(bloques()).toHaveLength(2);
    expect(bloques()[0]).toHaveTextContent('(con advertencia)');
    await usuario.selectOptions(screen.getByLabelText('Docente'), 'Docente ficticio A');
    expect(bloques()).toHaveLength(1);
    await usuario.click(bloques()[0] as HTMLElement);
    expect(screen.getByRole('dialog', { name: 'lunes, 07:00–08:30' })).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Cerrar panel' }));
    await usuario.click(screen.getByRole('button', { name: 'Lista' }));
    expect(screen.getByRole('row', { name: /lunes 07:00–08:30 PRB-101 · SA/ })).toBeInTheDocument();

    // Cada advertencia lleva a sus grupos.
    await usuario.click(screen.getByRole('tab', { name: 'Advertencias 1' }));
    expect(screen.getByText('Cruce ficticio de prueba.')).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Ver PRB-101 · SA' }));
    expect(screen.getByRole('dialog', { name: 'PRB-101 · Materia uno' })).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Cerrar panel' }));

    await usuario.click(screen.getByRole('tab', { name: 'Estado y documentos' }));
    expect(screen.getByText('Planificación ficticia')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /Estado/ })).toBeInTheDocument();
  });

  it('los grupos con el mismo horario comparten un bloque', async () => {
    const [uno, dos] = DETALLE.grupos;
    simularApi({
      'GET /api/ofertas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([RESUMEN]) }),
      'GET /api/ofertas/9': () => ({
        status: 200,
        body: { ...DETALLE, grupos: [uno, { ...dos, sesiones: uno?.sesiones }] },
      }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloOferta puedeRegistrar={false} onSesionTerminada={vi.fn()} />);
    await usuario.click(screen.getByRole('button', { name: 'Buscar' }));
    await usuario.click(await screen.findByRole('link', { name: /^1-2026/ }));
    await usuario.click(await screen.findByRole('tab', { name: 'Horario' }));
    const bloque = within(screen.getByRole('list', { name: 'lunes' })).getByRole('button');
    await usuario.click(bloque);
    const panel = screen.getByRole('dialog');
    expect(panel).toHaveTextContent('2 grupos en este horario');
    expect(within(panel).getByText('PRB-101 · SA')).toBeInTheDocument();
    expect(within(panel).getByText('PRB-201 · SB')).toBeInTheDocument();
  });

  async function empezarDesdeCero(usuario: ReturnType<typeof userEvent.setup>) {
    renderConRuta(<ModuloOferta puedeRegistrar onSesionTerminada={vi.fn()} />);
    await usuario.click(await screen.findByRole('button', { name: 'Registrar oferta' }));
    await usuario.type(await screen.findByLabelText('Fuente'), 'Planificación ficticia');
    await usuario.type(screen.getByLabelText('Periodo'), '1-2026');
    await screen.findByRole('option', { name: /PRB · versión 1/ });
    await usuario.selectOptions(screen.getByLabelText('Versión de malla'), '7');
    await screen.findByRole('row', { name: /PRB-101 · Materia uno/ });
  }

  it('registra una oferta editando los grupos de a uno, con advertencias en vivo', async () => {
    const llamadas = simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/ofertas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([]) }),
      'POST /api/ofertas': () => ({ status: 201, body: DETALLE }),
      'GET /api/ofertas/9': () => ({ status: 200, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    await empezarDesdeCero(usuario);
    // Ningún formulario de grupo a la vista hasta pedirlo.
    expect(screen.queryByLabelText('Código de grupo')).not.toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Agregar grupo de PRB-101' }));
    // La modalidad virtual se muestra, pero no se puede elegir (DEC-F-010).
    expect(screen.getByRole('option', { name: 'Virtual (no habilitada)' })).toBeDisabled();
    await usuario.type(screen.getByLabelText('Código de grupo'), 'SA');
    await elegirDocente(usuario, 'PRB-101 grupo SA', 'docente fic', 'Docente ficticio A');
    await usuario.type(screen.getByLabelText('Inicio de la sesión 1'), '07:00');
    await usuario.type(screen.getByLabelText('Fin de la sesión 1'), '08:30');
    expect(
      screen.queryByRole('region', { name: 'Advertencias de este grupo' }),
    ).not.toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Aplicar' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.getByRole('row', { name: /PRB-101.*Completa/ })).toBeInTheDocument();

    // Un segundo grupo del mismo docente que se cruza se advierte al editar, sin bloquear.
    await usuario.click(screen.getByRole('button', { name: 'Agregar grupo de PRB-201' }));
    await usuario.type(screen.getByLabelText('Código de grupo'), 'SA');
    await elegirDocente(usuario, 'PRB-201 grupo SA', 'docente fic', 'Docente ficticio A');
    await usuario.type(screen.getByLabelText('Inicio de la sesión 1'), '08:00');
    await usuario.type(screen.getByLabelText('Fin de la sesión 1'), '09:00');
    expect(screen.getByRole('region', { name: 'Advertencias de este grupo' })).toHaveTextContent(
      /Docente ficticio A tiene PRB-101 grupo SA y PRB-201 grupo SA/,
    );
    await usuario.click(screen.getByRole('button', { name: 'Aplicar' }));
    expect(screen.getByRole('tab', { name: 'Advertencias 1' })).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Registrar oferta' }));
    const envio = llamadas.find((l) => l.clave === 'POST /api/ofertas');
    const comun = {
      codigo: 'SA',
      modalidad: 'PRESENCIAL',
      capacidad: null,
      capacidadOrigen: null,
      docenteId: 5,
      compartido: null,
    };
    expect(JSON.parse(String(envio?.init?.body))).toEqual({
      periodo: '1-2026',
      mallaVersionId: 7,
      basadaEnId: null,
      fuente: 'Planificación ficticia',
      oficioCorreccion: null,
      grupos: [
        {
          materiaSigla: 'PRB-101',
          ...comun,
          sesiones: [{ dia: 1, horaInicio: '07:00', horaFin: '08:30' }],
        },
        {
          materiaSigla: 'PRB-201',
          ...comun,
          sesiones: [{ dia: 1, horaInicio: '08:00', horaFin: '09:00' }],
        },
      ],
    });
    expect(await screen.findByRole('heading', { name: /Oferta 1-2026/ })).toBeInTheDocument();
  });

  it('no aplica grupos incompletos ni pierde una edición sin confirmarlo', async () => {
    const llamadas = simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/ofertas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([]) }),
    });
    const usuario = userEvent.setup();
    await empezarDesdeCero(usuario);
    await usuario.click(screen.getByRole('button', { name: 'Registrar oferta' }));
    expect(await screen.findByText('Agregue al menos un grupo.')).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Agregar grupo de PRB-101' }));
    await usuario.type(screen.getByLabelText('Capacidad (opcional)'), '80');
    await usuario.click(screen.getByLabelText('Grupo compartido'));
    await usuario.click(screen.getByRole('button', { name: 'Aplicar' }));
    expect(screen.getByText('PRB-101: indique el código del grupo.')).toBeInTheDocument();
    expect(screen.getByText(/indique el origen de la capacidad/)).toBeInTheDocument();
    expect(screen.getByText(/con qué carrera o facultad se comparte/)).toBeInTheDocument();
    expect(screen.getByText(/cada sesión necesita inicio y un fin posterior/)).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Cerrar panel' }));
    await usuario.click(screen.getByRole('button', { name: 'Seguir editando' }));
    expect(screen.getByLabelText('Capacidad (opcional)')).toHaveValue(80);
    await usuario.click(screen.getByRole('button', { name: 'Cancelar edición' }));
    await usuario.click(screen.getByRole('button', { name: 'Descartar' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.getByRole('row', { name: /PRB-101.*Sin grupos/ })).toBeInTheDocument();
    expect(llamadas.some((l) => l.clave === 'POST /api/ofertas')).toBe(false);
  });

  it('una oferta nueva desde otra copia sus grupos y quita docentes que ya no están activos', async () => {
    const llamadas = simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/ofertas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([RESUMEN]) }),
      'GET /api/ofertas/9': () => ({ status: 200, body: DETALLE }),
      'POST /api/ofertas': () => ({ status: 201, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloOferta puedeRegistrar onSesionTerminada={vi.fn()} />);
    await usuario.click(screen.getByRole('button', { name: 'Buscar' }));
    await usuario.click(await screen.findByRole('link', { name: /^1-2026/ }));
    await usuario.click(
      await screen.findByRole('button', { name: 'Registrar oferta nueva a partir de esta' }),
    );
    expect(await screen.findByText(/Se quitó el docente de 1 grupo/)).toBeInTheDocument();
    expect(screen.getByLabelText('Periodo')).toHaveValue('');
    // Empieza por el primer semestre, pero se registran todos los grupos.
    expect(await screen.findByRole('row', { name: /PRB-101/ })).toBeInTheDocument();
    expect(screen.queryByRole('row', { name: /PRB-201/ })).not.toBeInTheDocument();
    expect(screen.getByText('2 grupos por registrar')).toBeInTheDocument();

    await usuario.type(screen.getByLabelText('Periodo'), '2-2026');
    await usuario.type(screen.getByLabelText('Fuente'), 'Planificación ficticia 2');
    await usuario.click(screen.getByRole('button', { name: 'Registrar oferta' }));
    const envio = JSON.parse(
      String(llamadas.find((l) => l.clave === 'POST /api/ofertas')?.init?.body),
    ) as { basadaEnId: number; grupos: unknown[] };
    expect(envio.basadaEnId).toBe(9);
    expect(envio.grupos).toHaveLength(2);
    expect(envio.grupos[0]).toMatchObject({ materiaSigla: 'PRB-101', docenteId: 5 });
    expect(envio.grupos[1]).toMatchObject({
      capacidad: 60,
      capacidadOrigen: 'Aula ficticia',
      docenteId: null,
    });
  });

  it('al registrar ofrece una oferta anterior como referencia y señala lo que cambia', async () => {
    simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/ofertas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([RESUMEN]) }),
      'GET /api/ofertas/9': () => ({ status: 200, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloOferta puedeRegistrar onSesionTerminada={vi.fn()} />);
    await usuario.click(screen.getByRole('button', { name: 'Registrar oferta' }));
    await usuario.click(
      await screen.findByRole('button', {
        name: 'Usar como referencia la oferta 1-2026 versión 1',
      }),
    );

    // El docente inactivo se quitó de PRB-201: cuenta como cambio.
    expect(await screen.findByRole('tab', { name: 'Cambios 1' })).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Gestionar de PRB-101' }));
    await usuario.click(screen.getByRole('button', { name: 'Quitar PRB-101 grupo SA' }));
    expect(screen.getByRole('tab', { name: 'Cambios 2', hidden: true })).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Restaurar PRB-101 grupo SA' }));
    expect(screen.getByRole('tab', { name: 'Cambios 1', hidden: true })).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Editar PRB-101 grupo SA' }));
    const inicio = screen.getByLabelText('Inicio de la sesión 1');
    await usuario.clear(inicio);
    await usuario.type(inicio, '07:30');
    await usuario.click(screen.getByRole('button', { name: 'Aplicar' }));
    // Vuelve a los grupos de la materia.
    expect(screen.getByRole('dialog', { name: 'PRB-101 · Materia uno' })).toHaveTextContent(
      'Modificado',
    );
    await usuario.click(screen.getByRole('button', { name: 'Cerrar panel' }));

    await usuario.click(screen.getByRole('tab', { name: 'Cambios 2' }));
    expect(
      screen.getByRole('region', { name: 'Cambios respecto de la referencia' }),
    ).toHaveTextContent('0 nuevos, 2 modificados y 0 quitados');
    await usuario.click(screen.getByRole('button', { name: 'Editar PRB-201 grupo SB' }));
    expect(screen.getByRole('dialog', { name: 'Editar grupo SB' })).toBeInTheDocument();
  });

  it('la oferta en curso solo la corrige el Director con oficio y luego se cierra', async () => {
    const enCurso: DetalleOferta = {
      ...DETALLE,
      oferta: { ...RESUMEN, estado: 'EN_CURSO' },
      advertencias: [
        ...DETALLE.advertencias,
        {
          tipo: 'CAPACIDAD_SOBRE_FRENO',
          mensaje: 'PRB-101 grupo SA: capacidad de 120, mayor que el freno de 100.',
          grupos: [DETALLE.grupos[0]?.id ?? 0],
        },
      ],
    };
    const llamadas = simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/ofertas/9': () => ({ status: 200, body: enCurso }),
      'POST /api/ofertas/9/estado': () => ({
        status: 201,
        body: { ...enCurso, oferta: { ...enCurso.oferta, estado: 'CERRADO' } },
      }),
    });
    const usuario = userEvent.setup();
    const { unmount } = renderConRuta(
      <ModuloOferta puedeRegistrar onSesionTerminada={vi.fn()} />,
      '/9',
    );
    // Coordinación: no corrige el periodo en curso.
    await usuario.click(await screen.findByRole('tab', { name: /Advertencias/ }));
    expect(screen.getByRole('button', { name: /Capacidad sobre el freno/ })).toBeInTheDocument();
    expect(screen.getByText(/capacidad de 120/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Registrar/ })).not.toBeInTheDocument();
    unmount();

    renderConRuta(
      <ModuloOferta puedeRegistrar puedeCorregirEnCurso onSesionTerminada={vi.fn()} />,
      '/9',
    );
    expect(
      await screen.findByRole('button', { name: 'Registrar corrección con oficio al CPD' }),
    ).toBeInTheDocument();
    await usuario.click(screen.getByRole('tab', { name: 'Estado y documentos' }));
    await usuario.click(screen.getByRole('button', { name: 'Cerrar el periodo' }));
    const cierre = llamadas.find((l) => l.clave === 'POST /api/ofertas/9/estado');
    const cuerpo = cierre?.init?.body as FormData;
    expect(JSON.parse(await (cuerpo.get('datos') as Blob).text())).toEqual({
      estado: 'CERRADO',
      observacion: null,
    });
    expect(
      screen.queryByRole('button', { name: 'Registrar corrección con oficio al CPD' }),
    ).not.toBeInTheDocument();
  });

  it('aunque haya ofertas anteriores, se puede empezar desde cero', async () => {
    simularApi({
      ...RUTAS_FORMULARIO,
      'GET /api/ofertas?pagina=0&tamano=20': () => ({ status: 200, body: paginaDe([RESUMEN]) }),
    });
    const usuario = userEvent.setup();
    renderConRuta(<ModuloOferta puedeRegistrar onSesionTerminada={vi.fn()} />);
    await usuario.click(screen.getByRole('button', { name: 'Registrar oferta' }));
    await usuario.click(await screen.findByRole('button', { name: 'Empezar desde cero' }));
    expect(await screen.findByText('0 grupos por registrar')).toBeInTheDocument();
    expect(screen.queryByRole('tab', { name: /Cambios/ })).not.toBeInTheDocument();
  });
});
