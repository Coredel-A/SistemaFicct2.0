import { useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { Link } from 'react-router';
import { ErrorApi } from '../../api/cliente.ts';
import { configuracionAdjuntos, type ConfiguracionAdjuntos } from '../../api/correspondencia.ts';
import { configuracionOcr, type ConfiguracionOcr } from '../../api/ocr.ts';
import {
  detalleTemporada,
  leerDocumento,
  limiteMaterias,
  registrarSolicitud,
  type LecturaDocumento,
  type Temporada,
} from '../../api/solicitudes.ts';
import { fecha } from '../../formato.ts';
import { Campo } from '../comunes.tsx';
import { admiteTexto, motivoDe, problemaDeArchivo } from '../correspondencia/documento.ts';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { busquedaGuardada, useAvisoCambios, useNavegacionModulo } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import CampoDocumentos from './CampoDocumentos.tsx';
import { documentosValidos, subirDocumentos, unirLecturas } from './documentos.ts';
import EditorMaterias from './EditorMaterias.tsx';
import {
  DOCUMENTO_LEIDO,
  hoy,
  LISTA_TEMPORADAS,
  listaDeTemporada,
  materiasLlenas,
  type MateriaEscrita,
} from './textos.ts';
import { useCampos } from './useCampos.ts';

interface Props {
  temporadaId: number;
  /** Puede pedir que se lean los documentos. */
  puedeLeer: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const VACIO = {
  estudianteNombre: '',
  estudianteRegistro: '',
  fechaRecepcion: '',
  descripcion: '',
  ppa: '',
  procedencia: '',
};
type Dato = keyof typeof VACIO | 'materias';
type Lectura =
  | { estado: 'leyendo' }
  | { estado: 'leido'; valor: LecturaDocumento }
  | { estado: 'fallo'; motivo: string };
const SIN_MATERIAS: MateriaEscrita[] = [{ materia: '', grupo: '' }];

/**
 * Recepción de los documentos de un estudiante (CU-09): primero los documentos, después los datos.
 * Lo que se lea de ellos llena solo los campos vacíos y queda marcado para que la persona lo
 * revise; todo se puede escribir a mano.
 */
export default function RecibirDocumentos({
  temporadaId,
  puedeLeer,
  onSesionTerminada,
}: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const notificar = useNotificar();
  const [temporada, setTemporada] = useState<Temporada>();
  const [limite, setLimite] = useState<number>();
  const [adjuntos, setAdjuntos] = useState<ConfiguracionAdjuntos>();
  const [ocr, setOcr] = useState<ConfiguracionOcr>();
  const {
    datos,
    cambiar,
    campo,
    sucio: escrito,
  } = useCampos('sol', { ...VACIO, fechaRecepcion: hoy() });
  const [materias, setMaterias] = useState(SIN_MATERIAS);
  const [archivos, setArchivos] = useState<File[]>([]);
  const [lecturas, setLecturas] = useState<ReadonlyMap<File, Lectura>>(new Map());
  const [leidos, setLeidos] = useState<ReadonlySet<Dato>>(new Set());
  const [avisos, setAvisos] = useState<string[]>([]);
  const [leyendo, setLeyendo] = useState(false);
  const [guardando, setGuardando] = useState(false);
  const [incompleta, setIncompleta] = useState<{ id: number; nombre: string; fallos: string[] }>();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const sucio =
    escrito || archivos.length > 0 || JSON.stringify(materias) !== JSON.stringify(SIN_MATERIAS);
  const { aviso: avisoSalida, liberar } = useAvisoCambios(sucio && !incompleta);
  const volver = `/temporadas/${temporadaId}${busquedaGuardada(listaDeTemporada(temporadaId))}`;

  // Se puede escribir mientras se leen los documentos: al terminar se mira lo último escrito.
  const actual = useRef({ datos, materias, montado: true });
  useEffect(() => {
    actual.current = { ...actual.current, datos, materias };
  }, [datos, materias]);
  useEffect(() => {
    actual.current.montado = true;
    return () => {
      actual.current.montado = false;
    };
  }, []);

  useEffect(() => {
    let vigente = true;
    Promise.all([detalleTemporada(temporadaId), limiteMaterias()])
      .then(([t, l]) => {
        if (!vigente) return;
        setTemporada(t.temporada);
        setLimite(l.vigente?.valor);
      })
      .catch((e: unknown) => vigente && manejar(e));
    // Sin estas configuraciones se registra igual, sin documentos o sin lectura.
    configuracionAdjuntos()
      .then((c) => vigente && setAdjuntos(c))
      .catch(() => {});
    if (puedeLeer) {
      configuracionOcr()
        .then((c) => vigente && setOcr(c))
        .catch(() => {});
    }
    return () => {
      vigente = false;
    };
  }, [manejar, puedeLeer, temporadaId]);

  const migas = [
    { etiqueta: 'Temporadas', ruta: ruta() + busquedaGuardada(LISTA_TEMPORADAS) },
    ...(temporada
      ? [{ etiqueta: `${temporada.tipoTramite.nombre} ${temporada.periodo}`, ruta: ruta(volver) }]
      : []),
  ];

  if (incompleta) {
    return (
      <div className="seccion">
        <EncabezadoPagina
          titulo="Solicitud registrada con documentos pendientes"
          migas={migas}
          acciones={
            <Link className="boton boton--primario" to={ruta(`/${incompleta.id}`)}>
              Abrir la solicitud
            </Link>
          }
        />
        <div className="mensaje mensaje--aviso" role="alert">
          <p className="mensaje__titulo">
            La solicitud de {incompleta.nombre} quedó registrada. No se pudieron guardar:
          </p>
          <ul>
            {incompleta.fallos.map((f) => (
              <li key={f}>{f}</li>
            ))}
          </ul>
          <p>Puede adjuntarlos desde la solicitud. No hace falta registrarla otra vez.</p>
        </div>
      </div>
    );
  }
  if (!temporada || temporada.estado !== 'ABIERTA') {
    return (
      <div className="seccion" aria-busy={!temporada && !error}>
        <EncabezadoPagina titulo="Recibir documentos" migas={migas} />
        <MensajeError error={error} />
        {!temporada && !error && <p className="nota">Cargando…</p>}
        {temporada && (
          <p className="mensaje mensaje--aviso">
            Esta temporada no está abierta: recibe del {fecha(temporada.desde)} al{' '}
            {fecha(temporada.hasta)}. Para recibir más, Dirección o Coordinación debe ampliar el
            plazo.
          </p>
        )}
      </div>
    );
  }

  const tipo = temporada.tipoTramite;
  const conCarga = adjuntos?.cargaHabilitada === true;
  const lee = conCarga && ocr?.habilitado === true;
  const porLeer = archivos.filter(
    (a) =>
      ocr &&
      adjuntos &&
      admiteTexto(a, ocr) &&
      !problemaDeArchivo(a, adjuntos) &&
      lecturas.get(a)?.estado !== 'leido',
  );

  const quitarMarca = (clave: Dato) =>
    setLeidos((previos) => new Set([...previos].filter((dato) => dato !== clave)));
  /** El campo con su marca de «leído», que se quita al corregirlo. */
  const control = (clave: keyof typeof VACIO) => {
    const c = campo(clave);
    return {
      ...c,
      ...(leidos.has(clave) ? { 'aria-describedby': `${c.id}-ayuda` } : {}),
      onChange: (e: Parameters<typeof c.onChange>[0]) => {
        quitarMarca(clave);
        c.onChange(e);
      },
    };
  };
  const ayuda = (clave: Dato): ReactNode => (leidos.has(clave) ? <MarcaLeido /> : undefined);

  async function leer() {
    setError(undefined);
    setAvisos([]);
    setLeyendo(true);
    const estado = new Map(lecturas);
    const anotar = (archivo: File, lectura: Lectura) => {
      estado.set(archivo, lectura);
      setLecturas(new Map(estado));
    };
    for (const archivo of porLeer) {
      if (!actual.current.montado) return;
      anotar(archivo, { estado: 'leyendo' });
      try {
        anotar(archivo, { estado: 'leido', valor: await leerDocumento(archivo) });
      } catch (e) {
        if (e instanceof ErrorApi && e.esSesionTerminada) {
          onSesionTerminada(e);
          return;
        }
        anotar(archivo, { estado: 'fallo', motivo: motivoDe(e) });
      }
    }
    llenar(
      archivos.flatMap((a) => {
        const l = estado.get(a);
        return l?.estado === 'leido' ? [l.valor] : [];
      }),
    );
    setLeyendo(false);
  }

  /** Solo llena lo vacío: lo que la persona escribió no se reemplaza. */
  function llenar(valores: LecturaDocumento[]) {
    if (valores.length === 0) return;
    const escritos = actual.current;
    const union = unirLecturas(valores);
    const nuevos: Dato[] = [];
    const cambio: Partial<typeof VACIO> = {};
    for (const clave of ['estudianteNombre', 'estudianteRegistro', 'ppa', 'descripcion'] as const) {
      const valor = union[clave];
      if (valor === null || escritos.datos[clave].trim() !== '') continue;
      cambio[clave] = String(valor);
      nuevos.push(clave);
    }
    cambiar(cambio);
    if (
      tipo.casoEspecial &&
      union.materias.length > 0 &&
      materiasLlenas(escritos.materias).length === 0
    ) {
      setMaterias(union.materias.map((m) => ({ materia: m.materia, grupo: m.grupo ?? '' })));
      nuevos.push('materias');
    }
    setLeidos((previos) => new Set([...previos, ...nuevos]));
    const mensajes: string[] = [];
    if (union.registros.length > 1) {
      mensajes.push(
        `Los documentos muestran registros distintos (${union.registros.join(' y ')}): compruebe que sean del mismo estudiante.`,
      );
    }
    if (nuevos.length === 0) {
      mensajes.push('No se encontraron datos nuevos en los documentos. Escríbalos a mano.');
    }
    if (union.ppa === null && escritos.datos.ppa === '') {
      mensajes.push('Ningún documento indica el PPA: escríbalo si lo tiene.');
    }
    setAvisos(mensajes);
  }

  async function guardar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    if (!temporada) return;
    setError(undefined);
    setGuardando(true);
    try {
      const { ppa, procedencia, ...comunes } = datos;
      const guardada = await registrarSolicitud({
        ...comunes,
        tipoTramite: tipo.codigo,
        periodo: temporada.periodo,
        ...(ppa !== '' ? { ppa: Number(ppa) } : {}),
        ...(tipo.pideProcedencia ? { procedencia } : {}),
        ...(tipo.casoEspecial ? { materias: materiasLlenas(materias) } : {}),
      });
      const fallos = conCarga ? await subirDocumentos(guardada.id, archivos) : [];
      if (fallos.length > 0) {
        setIncompleta({ id: guardada.id, nombre: guardada.estudianteNombre, fallos });
        return;
      }
      liberar();
      notificar(`Solicitud de ${guardada.estudianteNombre} registrada.`);
      ir(volver, { reemplazar: true });
    } catch (e) {
      manejar(e);
    } finally {
      setGuardando(false);
    }
  }

  return (
    <div className="seccion">
      {avisoSalida}
      <EncabezadoPagina
        titulo="Recibir documentos"
        migas={migas}
        descripcion={`${tipo.nombre}, periodo ${temporada.periodo}. Se recibe hasta el ${fecha(temporada.hasta)}.`}
      />
      <form
        className="tarjeta formulario formulario--ancho"
        onSubmit={guardar}
        aria-label="Recibir documentos"
      >
        <h2>Documentos del estudiante</h2>
        {adjuntos && !conCarga && (
          <p className="nota">
            La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos.
            Puede registrar los datos igualmente.
          </p>
        )}
        {conCarga && (
          <>
            <div className="rejilla-campos">
              <CampoDocumentos
                id="sol-documentos"
                configuracion={adjuntos}
                archivos={archivos}
                onCambiar={setArchivos}
                opcional
                deshabilitado={leyendo || guardando}
                estado={(a) => <EstadoLectura lectura={lecturas.get(a)} />}
              />
            </div>
            {ocr && !lee && (
              <p className="nota">La lectura automática no está habilitada: escriba los datos.</p>
            )}
            {lee && archivos.length > 0 && (
              <div className="lectura-documentos">
                <button
                  type="button"
                  className="boton boton--secundario"
                  disabled={leyendo || guardando || porLeer.length === 0}
                  onClick={() => void leer()}
                >
                  {leyendo && <span className="indicador-carga" aria-hidden="true" />}
                  Leer datos de los documentos
                </button>
                <p className="nota nota--pequena">
                  {porLeer.length === 0 && !leyendo
                    ? 'No quedan documentos por leer (se leen PDF, fotos y escaneos).'
                    : 'Llena los campos vacíos con lo que encuentre. Puede tardar unos segundos por documento.'}
                </p>
              </div>
            )}
            {avisos.length > 0 && (
              <div role="status" className="mensaje mensaje--aviso">
                {avisos.map((a) => (
                  <p key={a}>{a}</p>
                ))}
              </div>
            )}
          </>
        )}

        <h2>Datos de la solicitud</h2>
        <div className="rejilla-campos">
          <Campo
            id="sol-estudianteNombre"
            etiqueta="Nombre del estudiante"
            ayuda={ayuda('estudianteNombre')}
          >
            <input required maxLength={300} {...control('estudianteNombre')} />
          </Campo>
          <Campo
            id="sol-estudianteRegistro"
            etiqueta="Registro universitario"
            opcional
            ayuda={ayuda('estudianteRegistro')}
          >
            <input maxLength={30} {...control('estudianteRegistro')} />
          </Campo>
          <Campo
            id="sol-ppa"
            etiqueta="PPA"
            opcional
            ayuda={leidos.has('ppa') ? <MarcaLeido detalle=" (P.P.A.C. si figura)" /> : undefined}
          >
            <input type="number" min={0} max={100} step="0.01" {...control('ppa')} />
          </Campo>
          <Campo id="sol-fechaRecepcion" etiqueta="Fecha de recepción">
            <input
              type="date"
              required
              min={temporada.desde}
              max={hoy()}
              {...campo('fechaRecepcion')}
            />
          </Campo>
          {tipo.pideProcedencia && (
            <Campo
              id="sol-procedencia"
              etiqueta="Lugar de procedencia"
              opcional
              ayuda="Ciudad o sede de origen, para la estadística."
            >
              <input
                maxLength={200}
                aria-describedby="sol-procedencia-ayuda"
                {...campo('procedencia')}
              />
            </Campo>
          )}
          <Campo
            id="sol-descripcion"
            etiqueta="Lo solicitado"
            opcional
            completo
            ayuda={ayuda('descripcion')}
          >
            <textarea maxLength={4000} rows={3} {...control('descripcion')} />
          </Campo>
          {tipo.casoEspecial && (
            <>
              <EditorMaterias
                prefijo="sol"
                materias={materias}
                onCambiar={(m) => {
                  quitarMarca('materias');
                  setMaterias(m);
                }}
                limite={limite}
              />
              {leidos.has('materias') && (
                <p className="campo__ayuda campo--completo">
                  <MarcaLeido />
                </p>
              )}
            </>
          )}
        </div>

        <MensajeError error={error} />
        <div className="formulario__acciones">
          <button
            type="submit"
            className="boton boton--primario"
            disabled={guardando || leyendo || (conCarga && !documentosValidos(archivos, adjuntos))}
          >
            {guardando && <span className="indicador-carga" aria-hidden="true" />}
            Registrar solicitud
          </button>
          <button type="button" className="boton boton--secundario" onClick={() => ir(volver)}>
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}

function MarcaLeido({ detalle = '' }: Readonly<{ detalle?: string }>) {
  return <span className="campo__leido">Leído del documento{detalle}: compruébelo.</span>;
}

function EstadoLectura({ lectura }: Readonly<{ lectura?: Lectura }>) {
  if (!lectura) return null;
  if (lectura.estado === 'leyendo') {
    return (
      <span className="nota nota--pequena" role="status">
        Leyendo…
      </span>
    );
  }
  if (lectura.estado === 'fallo') {
    return <span className="campo__aviso">No se pudo leer: {lectura.motivo}</span>;
  }
  return (
    <span className="nota nota--pequena">
      Leído como: {DOCUMENTO_LEIDO[lectura.valor.documento].toLowerCase()}
    </span>
  );
}
