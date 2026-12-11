import { useEffect, useState, type FormEvent } from 'react';
import { Link, Route, Routes, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import type { Pagina } from '../../api/paginacion.ts';
import {
  ETIQUETA_CONVOCATORIA,
  ETIQUETA_POSTULACION,
  SIGUIENTE_CONVOCATORIA,
  SIGUIENTES_POSTULACION,
  cambiarEstadoConvocatoria,
  cambiarEstadoPostulacion,
  listarConvocatorias,
  listarPostulaciones,
  obtenerConfiguracionCurriculum,
  obtenerConvocatoria,
  obtenerPostulacion,
  recibe,
  reemplazarCurriculum,
  registrarConvocatoria,
  registrarPostulacion,
  registrarRecepcion,
  rutaCurriculum,
  type ConfiguracionCurriculum,
  type DetalleConvocatoria,
  type DetallePostulacion,
  type EstadoConvocatoria,
  type EstadoPostulacion,
  type NuevaPostulacion,
  type ResumenConvocatoria,
  type ResumenPostulacion,
} from '../../api/postulantes.ts';
import { fecha, fechaHora, tamano } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, Datos, EstadoVacio, Etiqueta, LineaDeTiempo, type Tono } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useAvisoCambios, useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import useConfirmacion from '../useConfirmacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';

interface Props {
  /** Director: convocatorias, estados y postulaciones. */
  puedeRegistrar: boolean;
  /** Director: datos de la postulación, CV y evaluación. */
  puedeGestionarCv: boolean;
  /** Secretaría: solo la recepción física, sin ver postulaciones ni CV. */
  puedeRecibir: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const TONO_CONVOCATORIA: Record<EstadoConvocatoria, Tono> = {
  BORRADOR: 'neutra',
  ABIERTA: 'exito',
  CERRADA: 'aviso',
  FINALIZADA: 'apagada',
};

const TONO_POSTULACION: Record<EstadoPostulacion, Tono> = {
  RECIBIDA: 'info',
  FUERA_DE_PLAZO: 'aviso',
  EN_EVALUACION: 'neutra',
  SELECCIONADA: 'exito',
  NO_SELECCIONADA: 'apagada',
};

function EstadoConvocatoriaEtiqueta({ estado }: Readonly<{ estado: EstadoConvocatoria }>) {
  return <Etiqueta tono={TONO_CONVOCATORIA[estado]}>{ETIQUETA_CONVOCATORIA[estado]}</Etiqueta>;
}

function EstadoPostulacionEtiqueta({ estado }: Readonly<{ estado: EstadoPostulacion }>) {
  return <Etiqueta tono={TONO_POSTULACION[estado]}>{ETIQUETA_POSTULACION[estado]}</Etiqueta>;
}

/**
 * Convocatorias de postulantes docentes (Incremento 5, MOD-10; validación del 2026-12-11).
 * Dirección registra, abre, cierra y finaliza convocatorias, registra postulaciones con sus datos
 * mínimos y CV, y evalúa. Secretaría solo registra recepciones físicas. El sistema no puntúa ni
 * selecciona. Direcciones: `/postulantes`, `/postulantes/nueva`, `/postulantes/:id` y
 * `/postulantes/:id/postulaciones/:pid`.
 */
export default function ModuloPostulantes(props: Readonly<Props>) {
  const { puedeRegistrar, puedeGestionarCv, onSesionTerminada } = props;
  return (
    <Routes>
      <Route index element={<ListaConvocatorias {...props} />} />
      {puedeRegistrar && (
        <Route
          path="nueva"
          element={<FormularioConvocatoria onSesionTerminada={onSesionTerminada} />}
        />
      )}
      <Route path=":id" element={<ConvocatoriaRuta {...props} />} />
      {puedeGestionarCv && (
        <Route
          path=":id/postulaciones/:pid"
          element={<PostulacionRuta onSesionTerminada={onSesionTerminada} />}
        />
      )}
    </Routes>
  );
}

function useMigas(): Miga[] {
  const { ruta } = useNavegacionModulo();
  return [{ etiqueta: 'Postulantes docentes', ruta: ruta() }];
}

function ConvocatoriaRuta(props: Readonly<Props>) {
  const id = Number(useParams().id);
  return <DetalleConvocatoriaVista key={id} id={id} {...props} />;
}

function PostulacionRuta({
  onSesionTerminada,
}: Readonly<{ onSesionTerminada: (error: ErrorApi) => void }>) {
  const { id, pid } = useParams();
  return (
    <DetallePostulacionVista
      key={pid}
      id={Number(pid)}
      convocatoriaId={Number(id)}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function ListaConvocatorias({ puedeRegistrar, puedeRecibir, onSesionTerminada }: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const [pagina, setPagina] = useState(0);
  const [resultado, setResultado] = useState<Pagina<ResumenConvocatoria>>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    listarConvocatorias(pagina)
      .then((r) => vigente && setResultado(r))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [pagina, manejar]);

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Postulantes docentes"
        descripcion={
          puedeRegistrar
            ? 'Convocatorias y postulaciones recibidas, registradas a mano. Las postulaciones se evalúan con la convocatoria cerrada; el sistema no puntúa ni selecciona. Un postulante no forma parte del directorio de docentes activos.'
            : 'Elija la convocatoria para registrar una postulación entregada en físico. Las postulaciones, los CV y la evaluación son de Dirección.'
        }
        acciones={
          puedeRegistrar && (
            <button type="button" className="boton boton--primario" onClick={() => ir('/nueva')}>
              Registrar convocatoria
            </button>
          )
        }
      />
      <MensajeError error={error} />
      <TablaDatos
        titulo="Convocatorias"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(c) => c.id}
        vacio={
          <EstadoVacio titulo="Sin convocatorias" icono="documento">
            {puedeRecibir && !puedeRegistrar
              ? 'Dirección aún no registró convocatorias.'
              : 'No hay convocatorias registradas.'}
          </EstadoVacio>
        }
        columnas={[
          { titulo: 'Título', celda: (c) => <Link to={ruta(`/${c.id}`)}>{c.titulo}</Link> },
          {
            titulo: 'Fechas',
            celda: (c) => `${fecha(c.fechaInicio)} – ${fecha(c.fechaCierre)}`,
          },
          { titulo: 'Estado', celda: (c) => <EstadoConvocatoriaEtiqueta estado={c.estado} /> },
          ...(puedeRegistrar
            ? [
                {
                  titulo: 'Postulaciones',
                  celda: (c: ResumenConvocatoria) => c.postulaciones,
                  clase: 'tabla__numero',
                },
              ]
            : []),
        ]}
        pie={<Paginacion resultado={resultado} onCambiar={setPagina} />}
      />
    </div>
  );
}

function FormularioConvocatoria({
  onSesionTerminada,
}: Readonly<{ onSesionTerminada: (error: ErrorApi) => void }>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  const [titulo, setTitulo] = useState('');
  const [inicio, setInicio] = useState('');
  const [cierre, setCierre] = useState('');
  const [criterios, setCriterios] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const { aviso, liberar } = useAvisoCambios(
    [titulo, inicio, cierre, criterios].some((v) => v !== ''),
  );

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setEnviando(true);
    try {
      const c = await registrarConvocatoria({
        titulo: titulo.trim(),
        fechaInicio: inicio,
        fechaCierre: cierre,
        criterios: criterios.trim(),
      });
      liberar();
      ir(`/${c.convocatoria.id}`, { reemplazar: true });
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <div className="seccion">
      {aviso}
      <EncabezadoPagina
        titulo="Registrar convocatoria"
        migas={migas}
        descripcion="Queda en borrador hasta que la abra. Copie los criterios tal como se publicaron: se guardan con esta convocatoria y no se evalúan automáticamente."
      />
      <form className="tarjeta formulario" onSubmit={enviar} aria-label="Registrar convocatoria">
        <Campo id="convocatoria-titulo" etiqueta="Título" completo>
          <input
            id="convocatoria-titulo"
            required
            maxLength={200}
            value={titulo}
            onChange={(e) => setTitulo(e.target.value)}
          />
        </Campo>
        <Campo id="convocatoria-inicio" etiqueta="Fecha de inicio">
          <input
            id="convocatoria-inicio"
            type="date"
            required
            value={inicio}
            onChange={(e) => setInicio(e.target.value)}
          />
        </Campo>
        <Campo id="convocatoria-cierre" etiqueta="Fecha de cierre">
          <input
            id="convocatoria-cierre"
            type="date"
            required
            min={inicio || undefined}
            value={cierre}
            onChange={(e) => setCierre(e.target.value)}
          />
        </Campo>
        <Campo id="convocatoria-criterios" etiqueta="Criterios publicados" completo>
          <textarea
            id="convocatoria-criterios"
            required
            rows={6}
            maxLength={10000}
            value={criterios}
            onChange={(e) => setCriterios(e.target.value)}
          />
        </Campo>
        <MensajeError error={error} />
        <div className="formulario__acciones">
          <button type="submit" className="boton boton--primario" disabled={enviando}>
            {enviando ? 'Registrando…' : 'Registrar convocatoria'}
          </button>
          <button type="button" className="boton boton--secundario" onClick={() => ir('')}>
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}

function DetalleConvocatoriaVista({
  id,
  puedeRegistrar,
  puedeGestionarCv,
  puedeRecibir,
  onSesionTerminada,
}: Readonly<Props & { id: number }>) {
  const migas = useMigas();
  const { ruta } = useNavegacionModulo();
  const notificar = useNotificar();
  const { confirmar, elemento: confirmacion } = useConfirmacion();
  const [detalle, setDetalle] = useState<DetalleConvocatoria>();
  const [pagina, setPagina] = useState(0);
  const [recarga, setRecarga] = useState(0);
  const [resultado, setResultado] = useState<Pagina<ResumenPostulacion>>();
  const [registrando, setRegistrando] = useState(false);
  const [cambiando, setCambiando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerConvocatoria(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  useEffect(() => {
    if (!puedeRegistrar) return;
    let vigente = true;
    listarPostulaciones(id, pagina)
      .then((r) => vigente && setResultado(r))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, pagina, recarga, puedeRegistrar, manejar]);

  const c = detalle?.convocatoria;
  const siguiente = c && puedeRegistrar ? SIGUIENTE_CONVOCATORIA[c.estado] : undefined;
  // Director con CV registra la postulación; Secretaría, la recepción física.
  const registra = puedeRegistrar && puedeGestionarCv;
  const puedeAnotar = c !== undefined && recibe(c.estado) && (registra || puedeRecibir);

  async function avanzar() {
    if (!c || !siguiente) return;
    const si = await confirmar({
      titulo: siguiente.accion,
      confirmar: siguiente.accion,
      texto:
        siguiente.estado === 'ABIERTA'
          ? 'La convocatoria empezará a recibir postulaciones.'
          : siguiente.estado === 'CERRADA'
            ? 'Ya no se reemplazan CV y empieza la evaluación. Las postulaciones que lleguen después quedan fuera de plazo.'
            : 'La convocatoria queda finalizada y no recibe más postulaciones. El cambio no se puede deshacer.',
    });
    if (!si) return;
    setCambiando(true);
    setError(undefined);
    try {
      setDetalle(await cambiarEstadoConvocatoria(c.id, siguiente.estado));
      notificar(`Convocatoria ${ETIQUETA_CONVOCATORIA[siguiente.estado].toLowerCase()}.`);
    } catch (err) {
      manejar(err);
    } finally {
      setCambiando(false);
    }
  }

  return (
    <div className="seccion">
      {confirmacion}
      <EncabezadoPagina
        titulo={c ? c.titulo : 'Convocatoria'}
        migas={migas}
        sobretitulo={c && <EstadoConvocatoriaEtiqueta estado={c.estado} />}
        acciones={
          c && (
            <>
              {puedeAnotar && (
                <button
                  type="button"
                  className="boton boton--primario"
                  onClick={() => setRegistrando(true)}
                >
                  {registra ? 'Registrar postulación' : 'Registrar recepción'}
                </button>
              )}
              {siguiente && (
                <button
                  type="button"
                  className={`boton ${puedeAnotar ? 'boton--secundario' : 'boton--primario'}`}
                  disabled={cambiando}
                  onClick={() => void avanzar()}
                >
                  {siguiente.accion}
                </button>
              )}
            </>
          )
        }
      />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && c && (
        <>
          <p className="mensaje mensaje--info">{detalle.aviso}</p>
          {!recibe(c.estado) && (registra || puedeRecibir) && (
            <p className="mensaje mensaje--aviso">
              {c.estado === 'BORRADOR'
                ? 'La convocatoria está en borrador: recibirá postulaciones cuando Dirección la abra.'
                : 'La convocatoria está finalizada: ya no recibe postulaciones.'}
            </p>
          )}
          <div className="detalle__rejilla">
            <div className="detalle__principal">
              {puedeRegistrar && (
                <TablaDatos
                  titulo="Postulaciones"
                  total={resultado?.total}
                  filas={resultado?.elementos}
                  error={Boolean(error)}
                  clave={(p) => p.id}
                  vacio={
                    <EstadoVacio titulo="Sin postulaciones" icono="docente">
                      No hay postulaciones registradas.
                    </EstadoVacio>
                  }
                  columnas={[
                    {
                      titulo: 'Postulante',
                      celda: (p) =>
                        puedeGestionarCv ? (
                          <Link to={ruta(`/${id}/postulaciones/${p.id}`)}>
                            {p.nombrePostulante}
                          </Link>
                        ) : (
                          p.nombrePostulante
                        ),
                    },
                    { titulo: 'Recibida', celda: (p) => fecha(p.fechaRecepcion) },
                    {
                      titulo: 'Estado',
                      celda: (p) => <EstadoPostulacionEtiqueta estado={p.estado} />,
                    },
                    {
                      titulo: 'CV',
                      celda: (p) => (p.curriculums === 0 ? 'Sin CV' : `${p.curriculums}`),
                      clase: 'tabla__numero',
                    },
                  ]}
                  pie={<Paginacion resultado={resultado} onCambiar={setPagina} />}
                />
              )}
              <section className="tarjeta" aria-labelledby="titulo-criterios">
                <h2 id="titulo-criterios">Criterios publicados</h2>
                <p className="texto-largo">{detalle.criterios}</p>
              </section>
            </div>
            <aside className="detalle__lateral" aria-label="Datos de la convocatoria">
              <section className="tarjeta" aria-labelledby="titulo-datos-convocatoria">
                <h2 id="titulo-datos-convocatoria">Datos</h2>
                <Datos
                  filas={[
                    ['Fechas', `${fecha(c.fechaInicio)} – ${fecha(c.fechaCierre)}`],
                    ['Estado', ETIQUETA_CONVOCATORIA[c.estado]],
                    [
                      'Registrada por',
                      `${c.registradoPor.nombreCompleto} · ${fechaHora(c.registradoEn)}`,
                    ],
                  ]}
                />
              </section>
              <section className="tarjeta" aria-labelledby="titulo-historial-convocatoria">
                <h2 id="titulo-historial-convocatoria">Historial</h2>
                {detalle.historial.length === 0 && (
                  <p className="nota">
                    Registrada antes de los estados (2026-12-11): se considera abierta.
                  </p>
                )}
                <LineaDeTiempo
                  hitos={detalle.historial.map((h, i) => ({
                    id: i,
                    titulo: ETIQUETA_CONVOCATORIA[h.estado],
                    meta: `${h.registradoPor.nombreCompleto} · ${fechaHora(h.registradoEn)}`,
                  }))}
                />
              </section>
            </aside>
          </div>
          {registrando && (
            <FormularioPostulacion
              convocatoria={c}
              recepcion={!registra}
              onCerrar={() => setRegistrando(false)}
              onRegistrada={(texto) => {
                setRegistrando(false);
                setPagina(0);
                setRecarga((n) => n + 1);
                notificar(texto);
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
        </>
      )}
    </div>
  );
}

const VACIA = {
  nombrePostulante: '',
  ci: '',
  correo: '',
  telefono: '',
  tieneDiplomado: '',
  tieneMaestria: '',
  areaInteres: '',
  fechaRecepcion: '',
  observacion: '',
};

/**
 * Registro de una postulación con sus datos mínimos y el CV en PDF. Para Secretaría
 * (`recepcion`) es la recepción física: la respuesta no devuelve datos personales.
 */
function FormularioPostulacion({
  convocatoria,
  recepcion,
  onCerrar,
  onRegistrada,
  onSesionTerminada,
}: Readonly<{
  convocatoria: ResumenConvocatoria;
  recepcion: boolean;
  onCerrar: () => void;
  onRegistrada: (aviso: string) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [datos, setDatos] = useState(VACIA);
  const [curriculum, setCurriculum] = useState<File>();
  const [configuracion, setConfiguracion] = useState<ConfiguracionCurriculum>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const poner = (campo: keyof typeof VACIA) => (valor: string) =>
    setDatos((d) => ({ ...d, [campo]: valor }));

  useEffect(() => {
    let vigente = true;
    obtenerConfiguracionCurriculum()
      .then((c) => vigente && setConfiguracion(c))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  const fuera =
    datos.fechaRecepcion !== '' &&
    (datos.fechaRecepcion < convocatoria.fechaInicio ||
      datos.fechaRecepcion > convocatoria.fechaCierre);
  const deshabilitada = configuracion !== undefined && !configuracion.cargaHabilitada;

  async function enviar() {
    if (!curriculum) return;
    setEnviando(true);
    setError(undefined);
    const nueva: NuevaPostulacion = {
      nombrePostulante: datos.nombrePostulante.trim(),
      ci: datos.ci.trim(),
      correo: datos.correo.trim(),
      telefono: datos.telefono.trim(),
      tieneDiplomado: datos.tieneDiplomado === 'SI',
      tieneMaestria: datos.tieneMaestria === 'SI',
      areaInteres: datos.areaInteres.trim(),
      fechaRecepcion: datos.fechaRecepcion,
      observacion: datos.observacion.trim() || null,
    };
    try {
      if (recepcion) {
        const r = await registrarRecepcion(convocatoria.id, nueva, curriculum);
        onRegistrada(`Recepción n.º ${r.id} registrada (${ETIQUETA_POSTULACION[r.estado]}).`);
      } else {
        const p = await registrarPostulacion(convocatoria.id, nueva, curriculum);
        onRegistrada(
          `Postulación de ${p.postulacion.nombrePostulante} registrada (${ETIQUETA_POSTULACION[p.postulacion.estado]}).`,
        );
      }
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  const titulo = recepcion ? 'Registrar recepción' : 'Registrar postulación';
  return (
    <CajonFormulario
      titulo={titulo}
      subtitulo={
        recepcion
          ? 'Postulación entregada en físico. Después de registrarla solo Dirección ve sus datos y el CV.'
          : 'Datos mínimos de la postulación y su CV en PDF tal como se recibió.'
      }
      sucio={Object.values(datos).some((v) => v !== '') || curriculum !== undefined}
      ocupado={enviando}
      habilitado={!deshabilitada && curriculum !== undefined}
      error={error}
      textoEnviar={titulo}
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      {deshabilitada && (
        <p className="mensaje mensaje--aviso">
          La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos; sin
          el CV no se puede registrar la postulación.
        </p>
      )}
      <Campo id="postulacion-nombre" etiqueta="Nombre completo">
        <input
          id="postulacion-nombre"
          required
          maxLength={200}
          value={datos.nombrePostulante}
          onChange={(e) => poner('nombrePostulante')(e.target.value)}
        />
      </Campo>
      <Campo id="postulacion-ci" etiqueta="CI">
        <input
          id="postulacion-ci"
          required
          maxLength={20}
          value={datos.ci}
          onChange={(e) => poner('ci')(e.target.value)}
        />
      </Campo>
      <Campo id="postulacion-correo" etiqueta="Correo">
        <input
          id="postulacion-correo"
          type="email"
          required
          maxLength={200}
          value={datos.correo}
          onChange={(e) => poner('correo')(e.target.value)}
        />
      </Campo>
      <Campo id="postulacion-telefono" etiqueta="Teléfono">
        <input
          id="postulacion-telefono"
          type="tel"
          required
          maxLength={30}
          value={datos.telefono}
          onChange={(e) => poner('telefono')(e.target.value)}
        />
      </Campo>
      <Campo id="postulacion-diplomado" etiqueta="¿Tiene diplomado?">
        <select
          id="postulacion-diplomado"
          required
          value={datos.tieneDiplomado}
          onChange={(e) => poner('tieneDiplomado')(e.target.value)}
        >
          <option value="">Elija…</option>
          <option value="SI">Sí</option>
          <option value="NO">No</option>
        </select>
      </Campo>
      <Campo id="postulacion-maestria" etiqueta="¿Tiene maestría?">
        <select
          id="postulacion-maestria"
          required
          value={datos.tieneMaestria}
          onChange={(e) => poner('tieneMaestria')(e.target.value)}
        >
          <option value="">Elija…</option>
          <option value="SI">Sí</option>
          <option value="NO">No</option>
        </select>
      </Campo>
      <Campo id="postulacion-area" etiqueta="Área de interés o materias" completo>
        <textarea
          id="postulacion-area"
          required
          rows={2}
          maxLength={500}
          value={datos.areaInteres}
          onChange={(e) => poner('areaInteres')(e.target.value)}
        />
      </Campo>
      <Campo
        id="postulacion-recepcion"
        etiqueta="Fecha de recepción"
        ayuda={
          fuera
            ? 'Está fuera de las fechas de la convocatoria: quedará fuera de plazo y no pasará a evaluación.'
            : `Convocatoria: ${fecha(convocatoria.fechaInicio)} – ${fecha(convocatoria.fechaCierre)}.`
        }
      >
        <input
          id="postulacion-recepcion"
          type="date"
          required
          value={datos.fechaRecepcion}
          onChange={(e) => poner('fechaRecepcion')(e.target.value)}
        />
      </Campo>
      <Campo
        id="postulacion-cv"
        etiqueta="Currículum (PDF)"
        ayuda={configuracion && `Solo PDF; máximo ${tamano(configuracion.tamanoMaximoBytes)}.`}
      >
        <input
          id="postulacion-cv"
          type="file"
          accept=".pdf,application/pdf"
          disabled={deshabilitada}
          onChange={(e) => setCurriculum(e.target.files?.[0])}
        />
      </Campo>
      <Campo id="postulacion-observacion" etiqueta="Observación" opcional completo>
        <textarea
          id="postulacion-observacion"
          rows={2}
          maxLength={1000}
          value={datos.observacion}
          onChange={(e) => poner('observacion')(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function siNo(valor: boolean | null): string | null {
  return valor === null ? null : valor ? 'Sí' : 'No';
}

function DetallePostulacionVista({
  id,
  convocatoriaId,
  onSesionTerminada,
}: Readonly<{
  id: number;
  convocatoriaId: number;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const { ruta } = useNavegacionModulo();
  const notificar = useNotificar();
  const [detalle, setDetalle] = useState<DetallePostulacion>();
  const [accion, setAccion] = useState<'evaluar' | 'reemplazar'>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerPostulacion(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const p = detalle?.postulacion;
  const migas: Miga[] = [
    { etiqueta: 'Postulantes docentes', ruta: ruta() },
    { etiqueta: detalle?.convocatoriaTitulo ?? 'Convocatoria', ruta: ruta(`/${convocatoriaId}`) },
  ];
  const evaluable =
    detalle?.convocatoriaEstado === 'CERRADA' && p && SIGUIENTES_POSTULACION[p.estado].length > 0;
  const reemplazable = detalle?.convocatoriaEstado === 'ABIERTA';
  const datos = detalle?.datos;

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo={p ? p.nombrePostulante : 'Postulación'}
        migas={migas}
        sobretitulo={p && <EstadoPostulacionEtiqueta estado={p.estado} />}
        acciones={
          p && (
            <>
              {evaluable && (
                <button
                  type="button"
                  className="boton boton--primario"
                  onClick={() => setAccion('evaluar')}
                >
                  Registrar evaluación
                </button>
              )}
              {reemplazable && (
                <button
                  type="button"
                  className="boton boton--secundario"
                  onClick={() => setAccion('reemplazar')}
                >
                  Reemplazar CV
                </button>
              )}
              <Link
                className="boton boton--secundario"
                to={`/docentes/nuevo?${new URLSearchParams({ postulacion: String(p.id), nombre: p.nombrePostulante }).toString()}`}
              >
                Registrar como docente
              </Link>
            </>
          )
        }
      />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && p && datos && (
        <>
          <p className="mensaje mensaje--info">{detalle.aviso}</p>
          {p.estado === 'FUERA_DE_PLAZO' && (
            <p className="mensaje mensaje--aviso">
              Recibida fuera de las fechas de la convocatoria: se conserva, pero no pasa a
              evaluación.
            </p>
          )}
          {(p.estado === 'RECIBIDA' || p.estado === 'EN_EVALUACION') &&
            detalle.convocatoriaEstado === 'ABIERTA' && (
              <p className="nota">La evaluación se registra cuando la convocatoria esté cerrada.</p>
            )}
          <div className="detalle__rejilla">
            <div className="detalle__principal">
              <TablaDatos
                titulo="CV cargados"
                total={detalle.curriculums.length}
                filas={detalle.curriculums}
                clave={(cv) => cv.id}
                vacio="Todavía no se cargó ningún CV."
                columnas={[
                  {
                    titulo: 'Archivo',
                    celda: (cv) => (
                      <>
                        <span className="celda-principal">{cv.nombre}</span>
                        {cv.id === detalle.curriculums.at(-1)?.id && (
                          <Etiqueta tono="exito">Vigente</Etiqueta>
                        )}
                      </>
                    ),
                  },
                  { titulo: 'Tamaño', celda: (cv) => tamano(cv.tamanoBytes) },
                  {
                    titulo: 'Cargado',
                    celda: (cv) => (
                      <>
                        <span className="celda-principal">{cv.registradoPor.nombreCompleto}</span>
                        <span className="celda-secundaria">{fechaHora(cv.registradoEn)}</span>
                      </>
                    ),
                  },
                  {
                    titulo: <span className="solo-lector">Descargar</span>,
                    clase: 'tabla__acciones',
                    celda: (cv) => (
                      <a className="enlace" href={rutaCurriculum(id, cv.id)} download>
                        Descargar <span className="solo-lector">{cv.nombre}</span>
                      </a>
                    ),
                  },
                ]}
              />
              <section className="tarjeta" aria-labelledby="titulo-historial-postulacion">
                <h2 id="titulo-historial-postulacion">Historial</h2>
                {detalle.historial.length === 0 && (
                  <p className="nota">
                    Registrada antes de los estados (2026-12-11): su estado se deduce de la fecha de
                    recepción.
                  </p>
                )}
                <LineaDeTiempo
                  hitos={detalle.historial.map((h, i) => ({
                    id: i,
                    titulo: ETIQUETA_POSTULACION[h.estado],
                    meta: `${h.registradoPor.nombreCompleto} · ${fechaHora(h.registradoEn)}`,
                    children: h.resultado && <p className="texto-largo">{h.resultado}</p>,
                  }))}
                />
              </section>
            </div>
            <aside className="detalle__lateral" aria-label="Datos del postulante">
              <section className="tarjeta" aria-labelledby="titulo-datos-postulante">
                <h2 id="titulo-datos-postulante">Datos</h2>
                <Datos
                  filas={[
                    ['CI', datos.ci],
                    ['Correo', datos.correo],
                    ['Teléfono', datos.telefono],
                    ['Diplomado', siNo(datos.tieneDiplomado)],
                    ['Maestría', siNo(datos.tieneMaestria)],
                    ['Área de interés', datos.areaInteres],
                    ['Recibida', fecha(p.fechaRecepcion)],
                    ['Observación', detalle.observacion],
                    [
                      'Registrada por',
                      `${p.registradoPor.nombreCompleto} · ${fechaHora(p.registradoEn)}`,
                    ],
                  ]}
                />
              </section>
            </aside>
          </div>
          {accion === 'evaluar' && (
            <FormularioEvaluacion
              detalle={detalle}
              onCerrar={() => setAccion(undefined)}
              onRegistrada={(d) => {
                setDetalle(d);
                setAccion(undefined);
                notificar(`Postulación: ${ETIQUETA_POSTULACION[d.postulacion.estado]}.`);
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
          {accion === 'reemplazar' && (
            <FormularioReemplazo
              postulacionId={p.id}
              onCerrar={() => setAccion(undefined)}
              onRegistrado={(d) => {
                setDetalle(d);
                setAccion(undefined);
                notificar('CV reemplazado; el anterior queda en el historial.');
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
        </>
      )}
    </div>
  );
}

function FormularioEvaluacion({
  detalle,
  onCerrar,
  onRegistrada,
  onSesionTerminada,
}: Readonly<{
  detalle: DetallePostulacion;
  onCerrar: () => void;
  onRegistrada: (d: DetallePostulacion) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const opciones = SIGUIENTES_POSTULACION[detalle.postulacion.estado];
  const [estado, setEstado] = useState<EstadoPostulacion | ''>(
    opciones.length === 1 ? (opciones[0] ?? '') : '',
  );
  const [resultado, setResultado] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const exigeResultado = estado === 'SELECCIONADA' || estado === 'NO_SELECCIONADA';

  async function enviar() {
    if (estado === '') return;
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrada(
        await cambiarEstadoPostulacion(detalle.postulacion.id, estado, resultado.trim() || null),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar evaluación"
      subtitulo="El cambio se agrega al historial. El sistema no puntúa ni selecciona: registre la decisión de Dirección."
      sucio={resultado !== ''}
      ocupado={enviando}
      error={error}
      textoEnviar="Registrar evaluación"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="evaluacion-estado" etiqueta="Nuevo estado">
        <select
          id="evaluacion-estado"
          required
          value={estado}
          onChange={(e) => setEstado(e.target.value as EstadoPostulacion)}
        >
          {opciones.length > 1 && <option value="">Elija…</option>}
          {opciones.map((o) => (
            <option key={o} value={o}>
              {ETIQUETA_POSTULACION[o]}
            </option>
          ))}
        </select>
      </Campo>
      <Campo
        id="evaluacion-resultado"
        etiqueta="Resultado comunicado"
        opcional={!exigeResultado}
        ayuda={exigeResultado ? 'Qué se comunicó al postulante y por qué medio.' : undefined}
        completo
      >
        <textarea
          id="evaluacion-resultado"
          rows={3}
          maxLength={1000}
          required={exigeResultado}
          value={resultado}
          onChange={(e) => setResultado(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function FormularioReemplazo({
  postulacionId,
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  postulacionId: number;
  onCerrar: () => void;
  onRegistrado: (d: DetallePostulacion) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [curriculum, setCurriculum] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    if (!curriculum) return;
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(await reemplazarCurriculum(postulacionId, curriculum));
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Reemplazar CV"
      subtitulo="El nuevo CV pasa a ser el vigente; el anterior se conserva en el historial. Solo mientras la convocatoria está abierta."
      sucio={curriculum !== undefined}
      ocupado={enviando}
      habilitado={curriculum !== undefined}
      error={error}
      textoEnviar="Reemplazar CV"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="reemplazo-cv" etiqueta="Nuevo currículum (PDF)">
        <input
          id="reemplazo-cv"
          type="file"
          accept=".pdf,application/pdf"
          onChange={(e) => setCurriculum(e.target.files?.[0])}
        />
      </Campo>
    </CajonFormulario>
  );
}
