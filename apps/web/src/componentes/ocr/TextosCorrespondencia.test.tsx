import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import type { DetalleOcr, ResumenOcr } from '../../api/ocr.ts';
import { renderConRuta } from '../../pruebas.tsx';
import Fragmento from '../correspondencia/Fragmento.tsx';
import ModuloCorrespondencia from '../correspondencia/ModuloCorrespondencia.tsx';

/** Incremento 6 (FEAT-DOC-001; CU-24–CU-26): texto de los documentos de un oficio. Datos ficticios. */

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

const RESUMEN: ResumenOcr = {
  id: 7,
  estado: 'EXTRAIDO',
  correspondenciaId: 3,
  correspondenciaAsunto: 'Oficio ficticio',
  correspondenciaReferencia: null,
  adjuntoId: 5,
  documento: 'escaneo-ficticio.tif',
  formato: 'TIFF',
  solicitadoEn: '2026-12-11T12:00:00Z',
  solicitadoPor: PERSONA,
  codigoError: null,
};

function detalle(cambios: Partial<DetalleOcr> = {}): DetalleOcr {
  return {
    resumen: RESUMEN,
    mensajeError: null,
    motor: 'tesseract 5.5.0',
    paginas: 1,
    iniciadoEn: '2026-12-11T12:00:01Z',
    finalizadoEn: '2026-12-11T12:00:05Z',
    validadoEn: null,
    validadoPor: null,
    versionActual: 1,
    texto: 'Resolucion ficticia',
    versiones: [
      { numero: 1, origen: 'MOTOR', registradoEn: '2026-12-11T12:00:05Z', registradoPor: null },
    ],
    segmentosMenorConfianza: [
      { pagina: 1, orden: 2, texto: 'linea dudosa', confianza: null },
      { pagina: 1, orden: 1, texto: 'Resolucion ficticia', confianza: 42.5 },
    ],
    totalSegmentos: 2,
    puedeReprocesar: false,
    ...cambios,
  };
}

const CONFIGURACION_OCR = { habilitado: true, formatos: ['JPEG', 'PDF', 'PNG', 'TIFF'] };
const CONFIGURACION_ADJUNTOS = {
  cargaHabilitada: true,
  extensiones: ['pdf', 'docx', 'png', 'tif'],
  tamanoMaximoBytes: 1024,
  totalMaximoPorRegistroBytes: 4096,
};
const ADJUNTO = {
  id: 5,
  nombreOriginal: 'escaneo-ficticio.tif',
  formato: 'TIFF',
  tipoContenido: 'image/tiff',
  tamanoBytes: 2048,
  sha256: 'a'.repeat(64),
  cargadoEn: '2026-12-11T12:00:00Z',
  cargadoPor: PERSONA,
};
const PROCESABLE = {
  adjuntoId: 5,
  nombre: 'escaneo-ficticio.tif',
  formato: 'TIFF',
  tamanoBytes: 2048,
  admitido: true,
  procesamientoId: null as number | null,
  estado: null as string | null,
};

function oficio(adjuntos: unknown[] = [ADJUNTO]) {
  return {
    id: 3,
    tipo: 'RECIBIDA',
    referenciaExterna: null,
    asunto: 'Oficio ficticio',
    resumen: null,
    remitente: 'Unidad ficticia',
    destinatario: null,
    unidadRelacionada: null,
    fechaDocumento: null,
    fechaRecepcion: null,
    fechaEmision: null,
    fechaSeguimiento: null,
    respuestaRegistradaEn: null,
    alertaSeguimiento: false,
    creadoEn: '2026-12-11T12:00:00Z',
    creadoPor: PERSONA,
    adjuntos,
    historial: [],
    relaciones: [],
    version: 0,
    responsable: null,
    anulacion: null,
    camposMinimosFaltantes: [],
  };
}

const ok = (body: unknown) => () => ({ status: 200, body });

function montar(
  ruta = '/',
  permisos: { puedeExtraerTexto?: boolean; puedeRevisarTexto?: boolean } = {},
) {
  return renderConRuta(
    <ModuloCorrespondencia
      puedeRegistrar
      puedeCorregir
      puedeAnular={false}
      puedeExtraerTexto
      puedeRevisarTexto
      usuarioId={1}
      onSesionTerminada={() => {}}
      {...permisos}
    />,
    ruta,
  );
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Textos por revisar', () => {
  it('lista los documentos con su estado y avisa si el OCR está apagado', async () => {
    simularApi({
      'GET /api/ocr/configuracion': ok({ ...CONFIGURACION_OCR, habilitado: false }),
      'GET /api/ocr/procesamientos?estado=EXTRAIDO&pagina=0&tamano=20': ok({
        elementos: [RESUMEN],
        pagina: 0,
        tamano: 20,
        total: 1,
      }),
    });
    montar('/textos?estado=EXTRAIDO');

    expect(await screen.findByRole('link', { name: 'escaneo-ficticio.tif' })).toHaveAttribute(
      'href',
      '/textos/7',
    );
    expect(screen.getByRole('link', { name: 'Oficio ficticio' })).toHaveAttribute('href', '/3');
    expect(screen.getByRole('heading', { level: 1, name: 'Textos de documentos' })).toBeVisible();
    expect(await screen.findByText(/no está habilitado/)).toBeInTheDocument();
  });

  it('sin permiso no abre la página ni consulta la API', async () => {
    const llamadas = simularApi({});
    montar('/textos', { puedeExtraerTexto: false });
    expect(await screen.findByText('Esta página no está disponible')).toBeInTheDocument();
    expect(llamadas).toHaveLength(0);
  });
});

describe('Registrar un oficio con su documento', () => {
  const rutas = {
    'GET /api/correspondencia/configuracion': ok(CONFIGURACION_ADJUNTOS),
    'GET /api/ocr/configuracion': ok(CONFIGURACION_OCR),
    'GET /api/correspondencia/3': ok(oficio()),
    'GET /api/ocr/correspondencia/3/adjuntos': ok([
      { ...PROCESABLE, procesamientoId: 7, estado: 'EXTRAIDO' },
    ]),
    'POST /api/correspondencia': () => ({ status: 201, body: oficio([]) }),
    'POST /api/correspondencia/3/adjuntos': () => ({ status: 201, body: ADJUNTO }),
    'POST /api/ocr/procesamientos': () => ({ status: 202, body: RESUMEN }),
  };
  const escaneo = () => new File(['x'], 'escaneo-ficticio.tif', { type: 'image/tiff' });

  async function llenar(usuario: ReturnType<typeof userEvent.setup>) {
    await usuario.click(await screen.findByLabelText('Recibida'));
    await usuario.type(screen.getByLabelText(/^Asunto/), 'Oficio ficticio');
    await usuario.type(screen.getByLabelText(/^Fecha de recepción/), '2026-12-11');
    await usuario.type(screen.getByLabelText(/^Origen o remitente/), 'Unidad ficticia');
  }

  it('guarda los datos, sube el documento y pide extraer su texto', async () => {
    const llamadas = simularApi(rutas);
    const usuario = userEvent.setup();
    const { enrutador } = montar('/nuevo');
    await llenar(usuario);
    await usuario.upload(await screen.findByLabelText(/^Documento/), escaneo());
    const casilla = await screen.findByRole('checkbox', { name: /Extraer el texto/ });
    expect(casilla).not.toBeChecked();
    await usuario.click(casilla);
    await usuario.click(screen.getByRole('button', { name: 'Registrar oficio' }));

    expect(
      await screen.findByRole('link', { name: 'Revisar texto de escaneo-ficticio.tif' }),
    ).toHaveAttribute('href', '/textos/7');
    expect(enrutador.state.location.pathname).toBe('/3');
    expect(llamadas.filter((l) => l.clave.startsWith('POST')).map((l) => l.clave)).toEqual([
      'POST /api/correspondencia',
      'POST /api/correspondencia/3/adjuntos',
      'POST /api/ocr/procesamientos',
    ]);
    expect(llamadas.find((l) => l.clave === 'POST /api/ocr/procesamientos')?.init?.body).toBe(
      JSON.stringify({ correspondenciaId: 3, adjuntoId: 5 }),
    );
  });

  it('si el documento falla, abre el oficio ya registrado y lo explica sin repetir el registro', async () => {
    const llamadas = simularApi({
      ...rutas,
      'GET /api/correspondencia/3': ok(oficio([])),
      'GET /api/ocr/correspondencia/3/adjuntos': ok([]),
      'POST /api/correspondencia/3/adjuntos': () => ({
        status: 415,
        body: { codigo: 'FORMATO_NO_ADMITIDO', mensaje: 'El contenido no es admitido.' },
      }),
    });
    const usuario = userEvent.setup();
    const { enrutador } = montar('/nuevo');
    await llenar(usuario);
    await usuario.upload(await screen.findByLabelText(/^Documento/), escaneo());
    await usuario.click(screen.getByRole('button', { name: 'Registrar oficio' }));

    expect(await screen.findByText(/El oficio se registró, pero el documento/)).toBeVisible();
    expect(enrutador.state.location.pathname).toBe('/3');
    expect(llamadas.filter((l) => l.clave === 'POST /api/correspondencia')).toHaveLength(1);
    expect(llamadas.some((l) => l.clave === 'POST /api/ocr/procesamientos')).toBe(false);
  });

  it('no ofrece extraer texto de formatos sin escaneo y no deja enviar un archivo demasiado grande', async () => {
    simularApi(rutas);
    const usuario = userEvent.setup();
    montar('/nuevo');
    await llenar(usuario);
    const campo = await screen.findByLabelText(/^Documento/);
    await usuario.upload(campo, new File(['x'], 'nota-ficticia.docx'));
    expect(screen.queryByRole('checkbox', { name: /Extraer el texto/ })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Registrar oficio' })).toBeEnabled();

    await usuario.upload(campo, new File(['x'.repeat(2000)], 'escaneo-grande.tif'));
    expect(screen.getByText(/Supera el máximo/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Registrar oficio' })).toBeDisabled();
  });
});

describe('Documentos dentro del oficio', () => {
  it('«Extraer texto» procesa un documento anterior y muestra su estado', async () => {
    let procesable = PROCESABLE;
    simularApi({
      'GET /api/correspondencia/3': ok(oficio()),
      'GET /api/correspondencia/configuracion': ok(CONFIGURACION_ADJUNTOS),
      'GET /api/ocr/configuracion': ok(CONFIGURACION_OCR),
      'GET /api/ocr/correspondencia/3/adjuntos': () => ({ status: 200, body: [procesable] }),
      'POST /api/ocr/procesamientos': () => {
        procesable = { ...PROCESABLE, procesamientoId: 7, estado: 'EN_PROCESO' };
        return { status: 202, body: { ...RESUMEN, estado: 'PENDIENTE' } };
      },
    });
    const usuario = userEvent.setup();
    montar('/3');
    await usuario.click(
      await screen.findByRole('button', { name: 'Extraer texto de escaneo-ficticio.tif' }),
    );
    expect(await screen.findByText('Texto: procesando')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^Extraer texto/ })).not.toBeInTheDocument();
  });

  it('si el OCR no responde, el oficio y el original siguen disponibles', async () => {
    simularApi({
      'GET /api/correspondencia/3': ok(oficio()),
      'GET /api/correspondencia/configuracion': ok(CONFIGURACION_ADJUNTOS),
    });
    montar('/3');
    expect(await screen.findByText(/No se pudo consultar el texto/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'escaneo-ficticio.tif' })).toBeInTheDocument();
  });

  it('cerrar el panel de adjuntar devuelve el foco al botón que lo abrió', async () => {
    simularApi({
      'GET /api/correspondencia/3': ok(oficio([])),
      'GET /api/correspondencia/configuracion': ok(CONFIGURACION_ADJUNTOS),
    });
    const usuario = userEvent.setup();
    montar('/3', { puedeExtraerTexto: false });
    const abrir = await screen.findByRole('button', { name: 'Adjuntar documento' });
    await usuario.click(abrir);
    await usuario.click(screen.getByRole('button', { name: 'Cerrar panel' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(abrir).toHaveFocus();
  });
});

describe('Revisión de un texto', () => {
  it('muestra la confianza sin umbral, exige registrar la corrección antes de validar y valida con confirmación', async () => {
    let actual = detalle();
    const llamadas = simularApi({
      'GET /api/ocr/procesamientos/7': () => ({ status: 200, body: actual }),
      'POST /api/ocr/procesamientos/7/correcciones': () => {
        actual = detalle({
          versionActual: 2,
          texto: 'Resolución ficticia',
          versiones: [
            ...actual.versiones,
            {
              numero: 2,
              origen: 'CORRECCION',
              registradoEn: '2026-12-11T12:05:00Z',
              registradoPor: PERSONA,
            },
          ],
        });
        return { status: 201, body: actual };
      },
      'POST /api/ocr/procesamientos/7/validacion': () => {
        actual = {
          ...actual,
          resumen: { ...RESUMEN, estado: 'VALIDADO' },
          validadoEn: '2026-12-11T12:06:00Z',
          validadoPor: PERSONA,
        };
        return { status: 200, body: actual };
      },
    });
    const usuario = userEvent.setup();
    montar('/textos/7');

    const texto = await screen.findByLabelText('Texto');
    expect(texto).toHaveValue('Resolucion ficticia');
    expect(screen.getByText(/No hay un umbral aprobado/)).toBeInTheDocument();
    const filas = within(screen.getByRole('region', { name: 'Líneas' })).getAllByRole('row');
    expect(filas[1]).toHaveTextContent('Sin dato');
    expect(filas[2]).toHaveTextContent('42,5');
    expect(screen.getByText(/Resultado automático de OCR/)).toBeInTheDocument();

    await usuario.clear(texto);
    await usuario.type(texto, 'Resolución ficticia');
    expect(screen.getByRole('button', { name: 'Validar texto' })).toBeDisabled();
    expect(screen.getByText(/Hay cambios sin registrar/)).toBeInTheDocument();

    await usuario.click(screen.getByRole('button', { name: 'Registrar corrección' }));
    expect(await screen.findByText('Versión 2')).toBeInTheDocument();
    const correccion = llamadas.find((l) => l.clave.endsWith('/correcciones'));
    expect(JSON.parse(String(correccion?.init?.body))).toEqual({
      versionBase: 1,
      texto: 'Resolución ficticia',
    });

    await usuario.click(screen.getByRole('button', { name: 'Validar texto' }));
    const dialogo = await screen.findByRole('alertdialog');
    expect(
      within(dialogo).getByText(/aparecerá en la búsqueda de Correspondencia/),
    ).toBeInTheDocument();
    await usuario.click(within(dialogo).getByRole('button', { name: 'Validar texto' }));

    expect(await screen.findByText(/Validado por Persona ficticia/)).toBeInTheDocument();
    const validacion = llamadas.find((l) => l.clave.endsWith('/validacion'));
    expect(JSON.parse(String(validacion?.init?.body))).toEqual({ version: 2 });
    expect(screen.queryByLabelText('Texto')).not.toBeInTheDocument();
  });

  it('una falla muestra el mensaje real, recuerda la gestión manual y permite volver a procesar', async () => {
    simularApi({
      'GET /api/ocr/procesamientos/7': () => ({
        status: 200,
        body: detalle({
          resumen: { ...RESUMEN, estado: 'FALLIDO', codigoError: 'MOTOR_NO_DISPONIBLE' },
          mensajeError: 'El servicio OCR no está disponible.',
          texto: null,
          versionActual: null,
          versiones: [],
          segmentosMenorConfianza: [],
          totalSegmentos: 0,
          puedeReprocesar: true,
        }),
      }),
    });
    montar('/textos/7');

    expect(await screen.findByText('El servicio OCR no está disponible.')).toBeInTheDocument();
    expect(screen.getByText(/siguen disponibles para la gestión manual/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Volver a procesar' })).toBeEnabled();
    expect(screen.queryByRole('button', { name: 'Validar texto' })).not.toBeInTheDocument();
  });

  it('sin permiso de revisión el texto es de solo lectura', async () => {
    simularApi({ 'GET /api/ocr/procesamientos/7': () => ({ status: 200, body: detalle() }) });
    montar('/textos/7', { puedeRevisarTexto: false });

    expect(await screen.findByText('Resolucion ficticia', { selector: 'p' })).toBeInTheDocument();
    expect(screen.queryByLabelText('Texto')).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Validar texto' })).not.toBeInTheDocument();
  });
});

describe('Búsqueda en Correspondencia', () => {
  it('resalta las coincidencias sin interpretar HTML', () => {
    renderConRuta(<Fragmento texto={'Oficio ⟦ficticio⟧ con <b>marca</b>'} />);
    expect(screen.getByText('ficticio').tagName).toBe('MARK');
    expect(screen.getByText(/<b>marca<\/b>/)).toBeInTheDocument();
  });

  it('muestra en qué documento del oficio aparece lo buscado y cuántos textos esperan revisión', async () => {
    simularApi({
      'GET /api/correspondencia/alertas': ok([]),
      'GET /api/ocr/procesamientos?estado=EXTRAIDO&pagina=0&tamano=20': ok({
        elementos: [RESUMEN],
        pagina: 0,
        tamano: 20,
        total: 4,
      }),
      'GET /api/correspondencia?texto=resolucion&pagina=0&tamano=20': ok({
        elementos: [
          {
            id: 3,
            tipo: 'RECIBIDA',
            referenciaExterna: null,
            asunto: 'Oficio ficticio',
            remitente: null,
            destinatario: null,
            fechaDocumento: null,
            fechaSeguimiento: null,
            respuestaRegistrada: false,
            alertaSeguimiento: false,
            creadoEn: '2026-12-11T12:00:00Z',
            adjuntos: 1,
            anulada: false,
            responsable: null,
            camposMinimosFaltantes: [],
            coincidencia: {
              procesamientoId: 7,
              documento: 'escaneo-ficticio.tif',
              fragmento: 'Texto de la ⟦Resolución⟧ ficticia',
            },
          },
        ],
        pagina: 0,
        tamano: 20,
        total: 1,
      }),
    });
    montar('/?texto=resolucion');

    expect(await screen.findByRole('link', { name: 'escaneo-ficticio.tif' })).toHaveAttribute(
      'href',
      '/textos/7',
    );
    expect(screen.getByText('Resolución').tagName).toBe('MARK');
    expect(
      await screen.findByRole('button', { name: 'Textos por revisar (4)' }),
    ).toBeInTheDocument();
  });
});
