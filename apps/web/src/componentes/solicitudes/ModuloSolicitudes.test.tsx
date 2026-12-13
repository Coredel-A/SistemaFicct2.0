import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type {
  DetalleSolicitud,
  DetalleTemporada,
  FilaTemporada,
  LecturaDocumento,
  TipoTramite,
  VersionRequisitos,
} from '../../api/solicitudes.ts';
import { paginaDe } from '../../paginaDePrueba.ts';
import { renderConRuta } from '../../pruebas.tsx';
import ModuloSolicitudes from './ModuloSolicitudes.tsx';

/** Incremento 3 (FEAT-SOL-001): temporadas, recepción y solicitudes. Personas ficticias. */

interface Respuesta {
  status: number;
  body?: unknown;
}

const PERSONA = { id: 1, nombreCompleto: 'Persona ficticia' };

const CASO: TipoTramite = {
  codigo: 'CASO_ESPECIAL_ACADEMICO',
  nombre: 'Caso especial académico',
  casoEspecial: true,
  habilitado: true,
  nota: null,
  pideProcedencia: false,
  unidadSugerida: null,
};
const CAMBIO: TipoTramite = {
  ...CASO,
  codigo: 'CAMBIO_CARRERA',
  nombre: 'Cambio de carrera',
  casoEspecial: false,
  pideProcedencia: true,
  unidadSugerida: 'CPD',
};
const LIMITE = {
  id: 1,
  valor: 5,
  vigenteDesde: '2026-12-08',
  motivo: 'Valor provisional inicial.',
  fuente: null,
  registradoEn: '2026-12-08T00:00:00Z',
  registradoPor: null,
};
const LISTA: VersionRequisitos = {
  id: 4,
  tipoTramite: 'CAMBIO_CARRERA',
  numero: 1,
  fuente: 'Documento ficticio',
  vigenteDesde: '2026-12-07',
  observacion: null,
  registradoEn: '2026-12-07T00:00:00Z',
  registradoPor: null,
  requisitos: [
    { id: 41, orden: 1, descripcion: 'Histórico académico', origen: 'BASE' },
    { id: 42, orden: 2, descripcion: 'Fólder rojo', origen: 'LOCAL' },
  ],
};

const hecho = (id: number, tipo: string, tipoEtiqueta: string, cambio: object = {}) =>
  ({
    id,
    tipo,
    tipoEtiqueta,
    ambito: 'INTERNO',
    fechaEvento: '2026-12-01',
    descripcion: null,
    unidadExterna: null,
    resultadoComunicado: null,
    derivacionId: null,
    adjuntoId: null,
    correspondenciaId: null,
    registradoEn: '2026-12-08T12:00:00Z',
    registradoPor: PERSONA,
    cambios: [],
    ...cambio,
  }) as DetalleSolicitud['historial'][number];

const DETALLE: DetalleSolicitud = {
  id: 7,
  tipoTramite: CAMBIO,
  estudianteNombre: 'Estudiante Ficticio',
  estudianteRegistro: 'F0000001',
  periodo: '1-2027',
  fechaRecepcion: '2026-12-01',
  descripcion: null,
  ppa: 48.5,
  procedencia: 'Ciudad ficticia',
  materias: [],
  limiteMaterias: null,
  requisitos: LISTA,
  verificaciones: [{ requisitoId: 41, situacion: 'FALTA' }],
  creadoEn: '2026-12-08T12:00:00Z',
  creadoPor: PERSONA,
  version: 3,
  situacion: 'RECIBIDA',
  determinaciones: [],
  recepcion: null,
  temporadaId: 3,
  anulacion: null,
  indicadores: { derivaciones: 0, derivacionesSinRespuesta: 0, respuestasExternas: 0 },
  adjuntos: [],
  historial: [hecho(1, 'REGISTRO', 'Registro de la solicitud')],
};

const TEMPORADA: DetalleTemporada = {
  temporada: {
    id: 3,
    tipoTramite: CASO,
    periodo: '1-2027',
    estado: 'ABIERTA',
    desde: '2026-12-01',
    hasta: '2100-12-31',
    solicitudes: {
      total: 2,
      recibidas: 2,
      enRevision: 0,
      observadas: 0,
      aprobadas: 0,
      rechazadas: 0,
      finalizadas: 0,
    },
  },
  fechas: [
    {
      id: 1,
      clase: 'APERTURA',
      desde: '2026-12-01',
      hasta: '2100-12-31',
      archivo: { id: 21, nombre: 'comunicado.pdf', tamanoBytes: 10 },
      documento: null,
      autoridad: null,
      observacion: null,
      registradoEn: '2026-12-01T12:00:00Z',
      registradoPor: PERSONA,
    },
  ],
};
const cerrada: DetalleTemporada = {
  ...TEMPORADA,
  temporada: { ...TEMPORADA.temporada, estado: 'CERRADA', hasta: '2026-12-05' },
};
const fila = (solicitudId: number, cambio: Partial<FilaTemporada> = {}): FilaTemporada => ({
  solicitudId,
  estudianteNombre: `Estudiante ${solicitudId}`,
  estudianteRegistro: null,
  ppa: 70,
  fechaRecepcion: '2026-12-02',
  materias: [{ materia: 'INF312', grupo: 'SA' }],
  superaLimite: false,
  documentos: 3,
  requisitosFaltantes: 0,
  requisitosSinVerificar: 0,
  situacion: 'RECIBIDA',
  ...cambio,
});

const BASE: Record<string, () => Respuesta> = {
  'GET /api/temporadas': () => ({ status: 200, body: paginaDe([TEMPORADA.temporada]) }),
  'GET /api/temporadas/3': () => ({ status: 200, body: TEMPORADA }),
  'GET /api/temporadas/3/solicitudes': () => ({ status: 200, body: paginaDe([]) }),
  'GET /api/ocr/configuracion': () => ({
    status: 200,
    body: { habilitado: true, formatos: ['PDF', 'JPEG', 'PNG', 'TIFF'] },
  }),
  'GET /api/tramites': () => ({ status: 200, body: [CAMBIO, CASO] }),
  'GET /api/solicitudes/periodos': () => ({ status: 200, body: ['1-2027'] }),
  'GET /api/solicitudes': () => ({ status: 200, body: paginaDe([]) }),
  'GET /api/solicitudes/7': () => ({ status: 200, body: DETALLE }),
  'GET /api/casos-especiales/limite-materias': () => ({
    status: 200,
    body: { vigente: LIMITE, historial: [LIMITE] },
  }),
  'GET /api/correspondencia/configuracion': () => ({
    status: 200,
    body: {
      cargaHabilitada: true,
      extensiones: ['pdf', 'jpg', 'png'],
      tamanoMaximoBytes: 1_000_000,
      totalMaximoPorRegistroBytes: 2_000_000,
    },
  }),
};

const textoDe = (parte: Blob) =>
  new Promise<string>((listo) => {
    const lector = new FileReader();
    lector.onload = () => listo(lector.result as string);
    lector.readAsText(parte);
  });

function simularApi(rutas: Record<string, () => Respuesta> = {}) {
  const llamadas: { clave: string; cuerpo?: unknown; datos?: Blob; archivo?: string }[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init?: RequestInit) => {
      const clave = `${init?.method ?? 'GET'} ${url}`;
      if (clave === 'GET /api/auth/csrf') {
        document.cookie = 'XSRF-TOKEN=token-de-prueba';
        return new Response(null, { status: 204 });
      }
      llamadas.push({
        clave,
        cuerpo: typeof init?.body === 'string' ? JSON.parse(init.body) : undefined,
        ...(init?.body instanceof FormData && {
          datos: (init.body.get('datos') as Blob | null) ?? undefined,
          archivo: ((init.body.get('archivo') ?? init.body.get('documento')) as File | null)?.name,
        }),
      });
      const todas = { ...BASE, ...rutas };
      const ruta = todas[clave] ?? todas[clave.replace(/\?.*$/, '')];
      const { status, body } = ruta ? ruta() : { status: 404, body: { codigo: 'NO_SIMULADA' } };
      return new Response(JSON.stringify(body), {
        status,
        headers: { 'Content-Type': 'application/json' },
      });
    }),
  );
  return {
    llamadas,
    enviado: (clave: string) => llamadas.find((l) => l.clave === clave)?.cuerpo,
    /** Parte JSON de un envío multipart. */
    datos: async (clave: string) => {
      const parte = llamadas.find((l) => l.clave === clave)?.datos;
      return parte && (JSON.parse(await textoDe(parte)) as unknown);
    },
    escrituras: () => llamadas.filter((l) => !l.clave.startsWith('GET')),
  };
}

type Perfil = 'DIRECTOR' | 'COORDINACION' | 'SECRETARIA';

function render(ruta: string, perfil: Perfil = 'DIRECTOR') {
  const director = perfil === 'DIRECTOR';
  return renderConRuta(
    <ModuloSolicitudes
      puedeRegistrar
      puedeCorregir
      puedeAnular={director}
      puedeDeterminar={director}
      puedeRevisar={perfil !== 'SECRETARIA'}
      puedeAdministrarTemporadas={perfil !== 'SECRETARIA'}
      puedeLeerDocumentos
      puedeAdministrarRequisitos={director}
      puedeConfigurarLimite={director}
      onSesionTerminada={vi.fn()}
    />,
    ruta,
  );
}

afterEach(() => {
  vi.unstubAllGlobals();
  sessionStorage.clear();
});

describe('Temporadas', () => {
  it('Coordinación crea una temporada y adjunta, si lo tiene, el documento que la autoriza', async () => {
    const api = simularApi({ 'POST /api/temporadas': () => ({ status: 201, body: TEMPORADA }) });
    const usuario = userEvent.setup();
    render('/', 'COORDINACION');

    await usuario.click(await screen.findByRole('button', { name: 'Nueva temporada' }));
    const cajon = within(screen.getByRole('dialog'));
    await usuario.selectOptions(cajon.getByLabelText('Trámite'), CASO.codigo);
    await usuario.type(cajon.getByLabelText('Periodo'), '1-2027');
    await usuario.type(cajon.getByLabelText('Se recibe desde'), '2026-12-01');
    await usuario.type(cajon.getByLabelText('Hasta'), '2100-12-31');
    await usuario.upload(
      cajon.getByLabelText(/Documento que lo autoriza/),
      new File(['%PDF'], 'comunicado.pdf', { type: 'application/pdf' }),
    );
    expect(cajon.queryByLabelText(/Autoridad|Observaci/)).toBeNull();
    await usuario.click(cajon.getByRole('button', { name: 'Crear temporada' }));

    // Queda dentro de la temporada, lista para recibir.
    expect(await screen.findByRole('button', { name: 'Recibir documentos' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'comunicado.pdf' })).toHaveAttribute(
      'href',
      '/api/temporadas/3/documentos/21',
    );
    expect(api.llamadas.find((l) => l.clave === 'POST /api/temporadas')?.archivo).toBe(
      'comunicado.pdf',
    );
    expect(await api.datos('POST /api/temporadas')).toEqual({
      tipoTramite: CASO.codigo,
      periodo: '1-2027',
      desde: '2026-12-01',
      hasta: '2100-12-31',
    });
  });

  it('cerrada no recibe documentos; ampliar el plazo solo pide el nuevo cierre', async () => {
    const api = simularApi({
      'GET /api/temporadas/3': () => ({ status: 200, body: cerrada }),
      'POST /api/temporadas/3/fechas': () => ({ status: 201, body: TEMPORADA }),
    });
    const usuario = userEvent.setup();
    const { unmount } = render('/temporadas/3', 'SECRETARIA');
    expect(await screen.findByText(/ya no se reciben documentos/)).toBeInTheDocument();
    for (const nombre of ['Recibir documentos', 'Cambiar fechas', 'Pasar a revisión']) {
      expect(screen.queryByRole('button', { name: nombre })).toBeNull();
    }
    unmount();

    render('/temporadas/3', 'COORDINACION');
    await usuario.click(await screen.findByRole('button', { name: 'Cambiar fechas' }));
    const cajon = within(screen.getByRole('dialog'));
    expect(cajon.queryByLabelText('Se recibe desde')).toBeNull();
    await usuario.type(cajon.getByLabelText('Nuevo cierre'), '2100-12-31');
    await usuario.click(cajon.getByRole('button', { name: 'Guardar fechas' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    // Sin documento también se guarda.
    expect(await api.datos('POST /api/temporadas/3/fechas')).toEqual({
      clase: 'AMPLIACION',
      hasta: '2100-12-31',
    });
  });

  it('la lista empieza por el PPA más alto, se reordena y se filtra', async () => {
    const api = simularApi({
      'GET /api/temporadas/3/solicitudes': () => ({
        status: 200,
        body: paginaDe([fila(8), fila(9, { ppa: null, requisitosSinVerificar: 2 })]),
      }),
    });
    const usuario = userEvent.setup();
    render('/temporadas/3', 'SECRETARIA');
    expect(await screen.findByText('Sin PPA')).toBeInTheDocument();
    expect(screen.getAllByText('INF312 (SA)')).toHaveLength(2);
    expect(screen.getByText('2 sin verificar')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^Registrar resultado/ })).toBeNull();
    const pedidas = () => api.llamadas.filter((l) => l.clave.includes('/3/solicitudes'));
    expect(pedidas()[0]?.clave).toContain('orden=PPA_DESCENDENTE');

    await usuario.selectOptions(screen.getByLabelText('Ordenar por'), 'PPA_ASCENDENTE');
    await waitFor(() => expect(pedidas().at(-1)?.clave).toContain('orden=PPA_ASCENDENTE'));
    await usuario.selectOptions(screen.getByLabelText('Requisitos'), 'COMPLETOS');
    await usuario.click(screen.getByRole('button', { name: 'Buscar' }));
    await waitFor(() => expect(pedidas().at(-1)?.clave).toContain('requisitos=COMPLETOS'));
    expect(pedidas().at(-1)?.clave).toContain('orden=PPA_ASCENDENTE');
  });

  it('Coordinación pasa las recibidas a revisión, con confirmación, y no registra resultados', async () => {
    const api = simularApi({
      'GET /api/temporadas/3/solicitudes': () => ({ status: 200, body: paginaDe([fila(8)]) }),
      'POST /api/temporadas/3/revision': () => ({ status: 200, body: TEMPORADA }),
    });
    const usuario = userEvent.setup();
    render('/temporadas/3', 'COORDINACION');
    await usuario.click(await screen.findByRole('button', { name: 'Pasar a revisión' }));
    expect(screen.queryByRole('button', { name: /^Registrar resultado/ })).toBeNull();
    const aviso = within(screen.getByRole('alertdialog'));
    expect(aviso.getByText(/2 solicitudes recibidas pasarán/)).toBeInTheDocument();
    await usuario.click(aviso.getByRole('button', { name: 'Pasar a revisión' }));
    expect(await screen.findByText('Solicitudes en revisión.')).toBeInTheDocument();
    expect(api.escrituras().map((l) => l.clave)).toEqual(['POST /api/temporadas/3/revision']);
  });

  it('el Director resuelve desde la lista y se recuerdan la fecha y las autoridades', async () => {
    const caso: DetalleSolicitud = {
      ...DETALLE,
      tipoTramite: CASO,
      materias: [{ materia: 'INF312', grupo: 'SA' }],
    };
    const api = simularApi({
      'GET /api/temporadas/3/solicitudes': () => ({
        status: 200,
        body: paginaDe([fila(7), fila(9, { situacion: 'FINALIZADA' })]),
      }),
      'GET /api/solicitudes/7': () => ({ status: 200, body: caso }),
      'POST /api/solicitudes/7/determinaciones': () => ({ status: 201, body: caso }),
    });
    const usuario = userEvent.setup();
    render('/temporadas/3');
    const resolver = { name: 'Registrar resultado de Estudiante 7' };
    await usuario.click(await screen.findByRole('button', resolver));
    let cajon = within(await screen.findByRole('dialog'));
    expect(cajon.getByText(/PPA 48.5 · INF312 \(SA\)/)).toBeInTheDocument();
    await usuario.click(cajon.getByLabelText('Rechazada'));
    await usuario.click(cajon.getByRole('button', { name: /No hay cupo en el grupo/ }));
    await usuario.click(cajon.getByLabelText(/^Director/));
    await usuario.type(cajon.getByLabelText('Fecha en que se resolvió'), '2026-12-05');
    await usuario.click(cajon.getByRole('button', { name: 'Guardar resultado' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    expect(api.enviado('POST /api/solicitudes/7/determinaciones')).toEqual({
      resultado: 'RECHAZADA',
      fecha: '2026-12-05',
      autoridades: ['DIRECTOR'],
      motivo: 'No hay cupo en el grupo solicitado.',
    });

    await usuario.click(screen.getByRole('button', resolver));
    cajon = within(await screen.findByRole('dialog'));
    expect(cajon.getByLabelText('Fecha en que se resolvió')).toHaveValue('2026-12-05');
    expect(cajon.getByLabelText(/^Director/)).toBeChecked();
    expect(cajon.getByLabelText('Rechazada')).not.toBeChecked();
    expect(screen.queryByRole('button', { name: /resultado de Estudiante 9/ })).toBeNull();
  });
});

describe('Recepción de documentos', () => {
  const pdf = (nombre: string) => new File(['%PDF'], nombre, { type: 'application/pdf' });
  const lectura = (cambio: Partial<LecturaDocumento>): LecturaDocumento => ({
    documento: 'OTRO',
    estudianteNombre: null,
    estudianteRegistro: null,
    ppa: null,
    descripcion: null,
    materias: [],
    ...cambio,
  });

  it('lee varios documentos, llena solo lo vacío y sube todos al registrar', async () => {
    const lecturas = [
      lectura({
        documento: 'BOLETA',
        estudianteNombre: 'OTRO ORDEN',
        estudianteRegistro: 'F0000002',
      }),
      lectura({
        documento: 'CARTA',
        estudianteNombre: 'ESTUDIANTE LEIDO',
        estudianteRegistro: 'F0000001',
        materias: [{ materia: 'INF312', grupo: 'SA' }],
      }),
    ];
    const api = simularApi({
      'POST /api/solicitudes/lectura': () => ({ status: 200, body: lecturas.shift() }),
      'POST /api/solicitudes': () => ({ status: 201, body: DETALLE }),
      'POST /api/solicitudes/7/adjuntos': () => ({ status: 201, body: {} }),
    });
    const usuario = userEvent.setup();
    render('/temporadas/3/recibir', 'SECRETARIA');

    const selector = await screen.findByLabelText(/^Documentos/);
    await usuario.upload(selector, [pdf('boleta.pdf'), pdf('carta.pdf')]);
    // Se pueden agregar más después, y quitar.
    await usuario.upload(selector, [pdf('malla.pdf'), pdf('sobra.pdf')]);
    await usuario.click(screen.getByRole('button', { name: 'Quitar sobra.pdf' }));
    await usuario.click(screen.getByRole('button', { name: 'Quitar malla.pdf' }));
    await usuario.type(screen.getByLabelText(/^Registro universitario/), 'ESCRITO-1');
    await usuario.click(screen.getByRole('button', { name: 'Leer datos de los documentos' }));

    // La carta vale más que la boleta; lo escrito a mano no se toca.
    await waitFor(() =>
      expect(screen.getByLabelText('Nombre del estudiante')).toHaveValue('ESTUDIANTE LEIDO'),
    );
    expect(screen.getByLabelText(/^Registro universitario/)).toHaveValue('ESCRITO-1');
    expect(screen.getByLabelText('Materia 1')).toHaveValue('INF312');
    expect(screen.getByText(/registros distintos \(F0000001 y F0000002\)/)).toBeInTheDocument();
    expect(screen.getByText(/Ningún documento indica el PPA/)).toBeInTheDocument();
    expect(screen.getAllByText(/compruébelo/)).toHaveLength(2);
    // Al corregir un dato leído, deja de estar por comprobar.
    await usuario.type(screen.getByLabelText('Nombre del estudiante'), ' X');
    expect(screen.getAllByText(/compruébelo/)).toHaveLength(1);

    await usuario.type(screen.getByLabelText(/^PPA/), '71.5');
    await usuario.click(screen.getByRole('button', { name: 'Registrar solicitud' }));
    expect(
      await screen.findByText(/Solicitud de Estudiante Ficticio registrada/),
    ).toBeInTheDocument();
    expect(api.enviado('POST /api/solicitudes')).toMatchObject({
      tipoTramite: CASO.codigo,
      periodo: '1-2027',
      estudianteNombre: 'ESTUDIANTE LEIDO X',
      estudianteRegistro: 'ESCRITO-1',
      ppa: 71.5,
      materias: [{ materia: 'INF312', grupo: 'SA' }],
    });
    expect(api.llamadas.filter((l) => l.clave.endsWith('/adjuntos')).map((l) => l.archivo)).toEqual(
      ['boleta.pdf', 'carta.pdf'],
    );
  });

  it('se puede llenar a mano; si un documento falla, la solicitud no se pierde', async () => {
    const api = simularApi({
      'POST /api/solicitudes': () => ({ status: 201, body: DETALLE }),
      'POST /api/solicitudes/lectura': () => ({
        status: 503,
        body: { codigo: 'MOTOR_NO_DISPONIBLE', mensaje: 'El servicio OCR no está disponible.' },
      }),
      'POST /api/solicitudes/7/adjuntos': () => ({
        status: 400,
        body: { codigo: 'ARCHIVO_NO_VALIDO', mensaje: 'El archivo está dañado.' },
      }),
    });
    const usuario = userEvent.setup();
    render('/temporadas/3/recibir', 'SECRETARIA');
    await usuario.upload(await screen.findByLabelText(/^Documentos/), [pdf('carta.pdf')]);
    await usuario.click(screen.getByRole('button', { name: 'Leer datos de los documentos' }));
    expect(
      await screen.findByText(/No se pudo leer: El servicio OCR no está disponible/),
    ).toBeInTheDocument();

    await usuario.type(screen.getByLabelText('Nombre del estudiante'), 'Estudiante Ficticio');
    for (let i = 0; i < 6; i++) {
      if (i > 0) await usuario.click(screen.getByRole('button', { name: 'Agregar materia' }));
      await usuario.type(screen.getByLabelText(`Materia ${i + 1}`), `MAT-${i + 1}`);
    }
    expect(screen.getByText(/Se registrará igualmente/)).toBeInTheDocument();
    await usuario.click(screen.getByRole('button', { name: 'Registrar solicitud' }));
    expect(await screen.findByText('carta.pdf: El archivo está dañado.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Abrir la solicitud' })).toHaveAttribute('href', '/7');
    const enviado = api.enviado('POST /api/solicitudes') as Record<string, unknown>;
    expect(enviado.materias).toHaveLength(6);
    expect(enviado).not.toHaveProperty('ppa');
  });

  it('fuera de las fechas no muestra el formulario', async () => {
    simularApi({ 'GET /api/temporadas/3': () => ({ status: 200, body: cerrada }) });
    render('/temporadas/3/recibir');
    expect(await screen.findByText(/debe ampliar el plazo/)).toBeInTheDocument();
    expect(screen.queryByRole('form')).toBeNull();
  });
});

describe('Expediente de una solicitud', () => {
  it('el Director registra lo que resolvieron las autoridades; si no aprueba, pide motivo', async () => {
    const resuelta: DetalleSolicitud = {
      ...DETALLE,
      situacion: 'RECHAZADA',
      determinaciones: [
        {
          id: 5,
          actuacionId: 2,
          resultado: 'RECHAZADA',
          fecha: '2026-12-05',
          autoridades: ['DIRECTOR', 'DECANO'],
          motivo: 'Motivo ficticio',
          registradoEn: '2026-12-08T12:00:00Z',
          registradoPor: PERSONA,
        },
      ],
      historial: [...DETALLE.historial, hecho(2, 'DETERMINACION', 'Determinación')],
    };
    const api = simularApi({
      'POST /api/solicitudes/7/determinaciones': () => ({ status: 201, body: resuelta }),
    });
    const usuario = userEvent.setup();
    render('/7');

    await usuario.click(await screen.findByRole('button', { name: 'Registrar resultado' }));
    const cajon = within(screen.getByRole('dialog'));
    expect(cajon.getByText(/Falta 1 requisito/)).toBeInTheDocument();
    const guardar = cajon.getByRole('button', { name: 'Guardar resultado' });
    expect(guardar).toBeDisabled();
    await usuario.click(cajon.getByLabelText('Rechazada'));
    await usuario.click(cajon.getByLabelText(/^Director/));
    await usuario.click(cajon.getByLabelText(/^Decan/));
    await usuario.type(cajon.getByLabelText('Fecha en que se resolvió'), '2026-12-05');
    const motivo = cajon.getByLabelText('Motivo');
    expect(motivo).toBeRequired();
    await usuario.type(motivo, 'Motivo ficticio');
    await usuario.click(guardar);

    expect(await screen.findByText('Determinación: rechazada')).toBeInTheDocument();
    expect(api.enviado('POST /api/solicitudes/7/determinaciones')).toEqual({
      resultado: 'RECHAZADA',
      fecha: '2026-12-05',
      autoridades: ['DIRECTOR', 'DECANO'],
      motivo: 'Motivo ficticio',
    });
  });

  it('verifica requisitos enviando solo lo que cambió', async () => {
    const api = simularApi({
      'POST /api/solicitudes/7/requisitos': () => ({ status: 200, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    render('/7', 'SECRETARIA');

    await usuario.click(await screen.findByRole('button', { name: 'Verificar requisitos' }));
    const requisito = within(screen.getByRole('group', { name: 'Fólder rojo' }));
    await usuario.click(requisito.getByLabelText('Cumple'));
    await usuario.click(screen.getByRole('button', { name: 'Guardar requisitos' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    expect(api.enviado('POST /api/solicitudes/7/requisitos')).toEqual({
      requisitos: [{ requisitoId: 42, situacion: 'CUMPLE' }],
    });
  });

  it('corrige con motivo y versión; Secretaría no determina ni anula', async () => {
    const api = simularApi({
      'POST /api/solicitudes/7/correcciones': () => ({ status: 200, body: DETALLE }),
    });
    const usuario = userEvent.setup();
    render('/7', 'SECRETARIA');

    await usuario.click(await screen.findByRole('button', { name: 'Corregir datos' }));
    expect(screen.queryByRole('button', { name: 'Registrar resultado' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Anular' })).toBeNull();
    const guardar = screen.getByRole('button', { name: 'Guardar corrección' });
    const ppa = screen.getByLabelText(/^PPA/);
    await usuario.clear(ppa);
    await usuario.type(ppa, '58.5');
    expect(guardar).toBeDisabled();
    await usuario.type(screen.getByLabelText('Motivo de la corrección'), 'Error de transcripción');
    await usuario.click(guardar);
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    expect(api.enviado('POST /api/solicitudes/7/correcciones')).toMatchObject({
      version: 3,
      ppa: 58.5,
      motivo: 'Error de transcripción',
    });
  });

  it('distingue la respuesta externa y deja una solicitud anulada solo para consulta', async () => {
    simularApi({
      'GET /api/solicitudes/7': () => ({
        status: 200,
        body: {
          ...DETALLE,
          situacion: 'ANULADA',
          anulacion: {
            anuladaEn: '2026-12-09T12:00:00Z',
            anuladaPor: PERSONA,
            motivo: 'Registro duplicado',
          },
          historial: [
            hecho(1, 'RESPUESTA_EXTERNA', 'Respuesta de unidad externa', {
              ambito: 'EXTERNO',
              unidadExterna: 'CPD (ficticio)',
              resultadoComunicado: 'Observado',
            }),
          ],
        },
      }),
    });
    render('/7');
    expect(await screen.findByText(/Registro duplicado/)).toBeInTheDocument();
    expect(screen.getByText(/No es una decisión de la Dirección/)).toBeInTheDocument();
    for (const nombre of [/^Registrar/, /^Corregir/, /^Verificar/, /^Anular/]) {
      expect(screen.queryByRole('button', { name: nombre })).toBeNull();
    }
  });
});

describe('Estados', () => {
  it('Coordinación pasa a revisión y finaliza lo resuelto', async () => {
    let situacion: DetalleSolicitud['situacion'] = 'RECIBIDA';
    const cambiar = (nueva: typeof situacion) => () => {
      situacion = nueva;
      return { status: 200, body: { ...DETALLE, situacion } };
    };
    const api = simularApi({
      'GET /api/solicitudes/7': () => ({ status: 200, body: { ...DETALLE, situacion } }),
      'POST /api/solicitudes/7/revision': cambiar('EN_REVISION'),
      'POST /api/solicitudes/7/finalizacion': cambiar('FINALIZADA'),
    });
    const usuario = userEvent.setup();
    const { unmount } = render('/7', 'COORDINACION');
    expect(await screen.findByRole('link', { name: 'Cambio de carrera 1-2027' })).toHaveAttribute(
      'href',
      '/temporadas/3',
    );
    await usuario.click(screen.getByRole('button', { name: 'Pasar a revisión' }));
    expect(await screen.findByText('En revisión')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Finalizar trámite' })).toBeNull();
    unmount();

    situacion = 'APROBADA';
    render('/7', 'COORDINACION');
    await usuario.click(await screen.findByRole('button', { name: 'Finalizar trámite' }));
    const cajon = within(screen.getByRole('dialog'));
    await usuario.type(cajon.getByLabelText(/^Cómo se cerró/), 'Inscripción ficticia');
    await usuario.click(cajon.getByRole('button', { name: 'Finalizar trámite' }));
    expect(await screen.findByText('Finalizada')).toBeInTheDocument();
    expect(api.enviado('POST /api/solicitudes/7/finalizacion')).toEqual({
      descripcion: 'Inscripción ficticia',
    });
  });
});

describe('Requisitos', () => {
  it('el límite de materias está con los casos especiales y solo lo cambia el Director', async () => {
    simularApi({
      'GET /api/tramites/CASO_ESPECIAL_ACADEMICO/requisitos': () => ({ status: 200, body: [] }),
    });
    const ruta = '/requisitos?tramite=CASO_ESPECIAL_ACADEMICO';
    const { unmount } = render(ruta, 'COORDINACION');
    expect(await screen.findByText(/5 materias por solicitud/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Cambiar límite' })).toBeNull();
    unmount();
    render(ruta);
    expect(await screen.findByRole('button', { name: 'Cambiar límite' })).toBeInTheDocument();
  });

  it('la lista nueva parte de la actual y avisa si quita lo que pide la universidad', async () => {
    const api = simularApi({
      'GET /api/tramites/CAMBIO_CARRERA/requisitos': () => ({ status: 200, body: [LISTA] }),
      'POST /api/tramites/CAMBIO_CARRERA/requisitos': () => ({
        status: 201,
        body: { ...LISTA, id: 5, numero: 2 },
      }),
    });
    const usuario = userEvent.setup();
    render('/requisitos');

    await usuario.click(await screen.findByRole('button', { name: 'Registrar lista nueva' }));
    await usuario.click(screen.getByRole('button', { name: 'Quitar requisito 1' }));
    expect(screen.getByText(/La Dirección no puede omitirlos/)).toBeInTheDocument();
    await usuario.type(screen.getByLabelText('Documento o fuente'), 'Resolución ficticia');
    await usuario.type(screen.getByLabelText('Vigente desde'), '2027-01-10');
    await usuario.click(screen.getByRole('button', { name: 'Guardar lista' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    expect(api.enviado('POST /api/tramites/CAMBIO_CARRERA/requisitos')).toEqual({
      fuente: 'Resolución ficticia',
      vigenteDesde: '2027-01-10',
      requisitos: [{ descripcion: 'Fólder rojo', origen: 'LOCAL' }],
    });
  });
});
