import { useEffect, useState, type FormEvent } from 'react';
import { Link, Route, Routes, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import type { Pagina } from '../../api/paginacion.ts';
import {
  listarConvocatorias,
  listarPostulaciones,
  obtenerConfiguracionCurriculum,
  obtenerConvocatoria,
  obtenerPostulacion,
  registrarConvocatoria,
  registrarPostulacion,
  rutaCurriculum,
  type ConfiguracionCurriculum,
  type DetalleConvocatoria,
  type DetallePostulacion,
  type ResumenConvocatoria,
  type ResumenPostulacion,
} from '../../api/postulantes.ts';
import { fecha, fechaHora, tamano } from '../../formato.ts';
import MensajeError from '../MensajeError.tsx';
import { Paginacion } from '../Paginacion.tsx';
import { useNavegacionModulo } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  puedeRegistrar: boolean;
  puedeGestionarCv: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Convocatorias de postulantes docentes (Incremento 5, MOD-10; DEC-F-014). Solo Dirección. Las
 * postulaciones y sus CV se registran a mano desde lo recibido por correo; están separados del
 * directorio de docentes activos y el sistema no evalúa ni selecciona.
 * Direcciones: `/postulantes`, `/postulantes/nueva`, `/postulantes/:id` y
 * `/postulantes/:id/postulaciones/:pid`.
 */
export default function ModuloPostulantes({
  puedeRegistrar,
  puedeGestionarCv,
  onSesionTerminada,
}: Readonly<Props>) {
  const { ir } = useNavegacionModulo();
  return (
    <Routes>
      <Route
        index
        element={
          <ListaConvocatorias
            puedeRegistrar={puedeRegistrar}
            onAbrir={(id) => ir(`/${id}`)}
            onNueva={() => ir('/nueva')}
            onSesionTerminada={onSesionTerminada}
          />
        }
      />
      {puedeRegistrar && (
        <Route
          path="nueva"
          element={
            <FormularioConvocatoria
              onRegistrada={(c) => ir(`/${c.convocatoria.id}`, { reemplazar: true })}
              onCancelar={() => ir('')}
              onSesionTerminada={onSesionTerminada}
            />
          }
        />
      )}
      <Route
        path=":id"
        element={
          <ConvocatoriaRuta
            puedeRegistrar={puedeRegistrar}
            puedeGestionarCv={puedeGestionarCv}
            onSesionTerminada={onSesionTerminada}
          />
        }
      />
      {puedeGestionarCv && (
        <Route
          path=":id/postulaciones/:pid"
          element={<PostulacionRuta onSesionTerminada={onSesionTerminada} />}
        />
      )}
    </Routes>
  );
}

function ConvocatoriaRuta({
  puedeRegistrar,
  puedeGestionarCv,
  onSesionTerminada,
}: Readonly<Props>) {
  const id = Number(useParams().id);
  const { ir } = useNavegacionModulo();
  return (
    <DetalleConvocatoriaVista
      key={id}
      id={id}
      puedeRegistrar={puedeRegistrar}
      puedeAbrir={puedeGestionarCv}
      onAbrir={(pid) => ir(`/${id}/postulaciones/${pid}`)}
      onVolver={() => ir('')}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function PostulacionRuta({
  onSesionTerminada,
}: Readonly<{ onSesionTerminada: (error: ErrorApi) => void }>) {
  const { id, pid } = useParams();
  const { ir } = useNavegacionModulo();
  return (
    <DetallePostulacionVista
      key={pid}
      id={Number(pid)}
      onVolver={() => ir(`/${id}`)}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function ListaConvocatorias({
  puedeRegistrar,
  onAbrir,
  onNueva,
  onSesionTerminada,
}: Readonly<{
  puedeRegistrar: boolean;
  onAbrir: (id: number) => void;
  onNueva: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [pagina, setPagina] = useState(0);
  const [resultado, setResultado] = useState<Pagina<ResumenConvocatoria>>();
  const convocatorias = resultado?.elementos;
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    listarConvocatorias(pagina)
      .then((r) => {
        if (vigente) setResultado(r);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [pagina, manejar]);

  return (
    <section aria-labelledby="titulo-postulantes" className="seccion">
      <div className="seccion__encabezado seccion__encabezado--acciones">
        <h1 id="titulo-postulantes">Postulantes docentes</h1>
        {puedeRegistrar && (
          <button type="button" className="boton boton--primario" onClick={onNueva}>
            Registrar convocatoria
          </button>
        )}
      </div>
      <p className="nota">
        Convocatorias y postulaciones recibidas por el correo oficial, registradas a mano. Acceso
        restringido a Dirección. Un postulante no forma parte del directorio de docentes activos y
        el sistema no evalúa ni selecciona.
      </p>
      <MensajeError error={error} />
      <div className="tarjeta tarjeta--tabla">
        <section
          className="tabla-desplazable"
          aria-labelledby="titulo-lista-convocatorias"
          tabIndex={0}
        >
          <table>
            <caption id="titulo-lista-convocatorias">
              Convocatorias{resultado ? ` (${resultado.total})` : ''}
            </caption>
            <thead>
              <tr>
                <th scope="col">Título</th>
                <th scope="col">Fechas</th>
                <th scope="col">Postulaciones</th>
                <th scope="col">
                  <span className="solo-lector">Abrir</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {(convocatorias === undefined || convocatorias.length === 0) && !error && (
                <tr>
                  <td colSpan={4} className="tabla__vacia">
                    {convocatorias === undefined
                      ? 'Cargando…'
                      : 'No hay convocatorias registradas.'}
                  </td>
                </tr>
              )}
              {convocatorias?.map((c) => (
                <tr key={c.id}>
                  <td>{c.titulo}</td>
                  <td>
                    {fecha(c.fechaInicio)} – {fecha(c.fechaCierre)}
                  </td>
                  <td>{c.postulaciones}</td>
                  <td className="tabla__acciones">
                    <button
                      type="button"
                      className="boton boton--secundario boton--pequeno"
                      onClick={() => onAbrir(c.id)}
                    >
                      Ver <span className="solo-lector">{c.titulo}</span>
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
        <Paginacion resultado={resultado} onCambiar={setPagina} />
      </div>
    </section>
  );
}

function FormularioConvocatoria({
  onRegistrada,
  onCancelar,
  onSesionTerminada,
}: Readonly<{
  onRegistrada: (c: DetalleConvocatoria) => void;
  onCancelar: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [titulo, setTitulo] = useState('');
  const [inicio, setInicio] = useState('');
  const [cierre, setCierre] = useState('');
  const [criterios, setCriterios] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setEnviando(true);
    try {
      onRegistrada(
        await registrarConvocatoria({
          titulo: titulo.trim(),
          fechaInicio: inicio,
          fechaCierre: cierre,
          criterios: criterios.trim(),
        }),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <section aria-labelledby="titulo-nueva-convocatoria" className="seccion">
      <div className="seccion__encabezado">
        <h1 id="titulo-nueva-convocatoria">Registrar convocatoria</h1>
      </div>
      <p className="nota">
        Copie los criterios tal como se publicaron para esta convocatoria. Quedan guardados con ella
        y no se aplican a otras convocatorias ni se evalúan automáticamente.
      </p>
      <form className="tarjeta formulario" onSubmit={enviar}>
        <div className="campo">
          <label htmlFor="convocatoria-titulo">Título</label>
          <input
            id="convocatoria-titulo"
            required
            maxLength={200}
            value={titulo}
            onChange={(e) => setTitulo(e.target.value)}
          />
        </div>
        <div className="campo">
          <label htmlFor="convocatoria-inicio">Fecha de inicio</label>
          <input
            id="convocatoria-inicio"
            type="date"
            required
            value={inicio}
            onChange={(e) => setInicio(e.target.value)}
          />
        </div>
        <div className="campo">
          <label htmlFor="convocatoria-cierre">Fecha de cierre</label>
          <input
            id="convocatoria-cierre"
            type="date"
            required
            min={inicio || undefined}
            value={cierre}
            onChange={(e) => setCierre(e.target.value)}
          />
        </div>
        <div className="campo">
          <label htmlFor="convocatoria-criterios">Criterios publicados</label>
          <textarea
            id="convocatoria-criterios"
            required
            rows={6}
            maxLength={10000}
            value={criterios}
            onChange={(e) => setCriterios(e.target.value)}
          />
        </div>
        <MensajeError error={error} />
        <div className="formulario__acciones">
          <button type="submit" className="boton boton--primario" disabled={enviando}>
            {enviando ? 'Registrando…' : 'Registrar convocatoria'}
          </button>
          <button type="button" className="boton boton--secundario" onClick={onCancelar}>
            Cancelar
          </button>
        </div>
      </form>
    </section>
  );
}

function DetalleConvocatoriaVista({
  id,
  puedeRegistrar,
  puedeAbrir,
  onAbrir,
  onVolver,
  onSesionTerminada,
}: Readonly<{
  id: number;
  puedeRegistrar: boolean;
  puedeAbrir: boolean;
  onAbrir: (id: number) => void;
  onVolver: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [detalle, setDetalle] = useState<DetalleConvocatoria>();
  const [pagina, setPagina] = useState(0);
  const [recarga, setRecarga] = useState(0);
  const [resultado, setResultado] = useState<Pagina<ResumenPostulacion>>();
  const postulaciones = resultado?.elementos;
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerConvocatoria(id)
      .then((d) => {
        if (vigente) setDetalle(d);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  useEffect(() => {
    let vigente = true;
    listarPostulaciones(id, pagina)
      .then((r) => {
        if (vigente) setResultado(r);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [id, pagina, recarga, manejar]);

  const c = detalle?.convocatoria;
  return (
    <section aria-labelledby="titulo-detalle-convocatoria" className="seccion">
      <div className="seccion__encabezado seccion__encabezado--acciones">
        <h1 id="titulo-detalle-convocatoria">{c ? c.titulo : 'Convocatoria'}</h1>
        <button type="button" className="boton boton--secundario" onClick={onVolver}>
          Volver a la lista
        </button>
      </div>
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && c && (
        <>
          <p className="mensaje mensaje--info">{detalle.aviso}</p>
          <div className="tarjeta">
            <dl className="datos">
              <div className="datos__fila">
                <dt>Fechas</dt>
                <dd>
                  {fecha(c.fechaInicio)} – {fecha(c.fechaCierre)}
                </dd>
              </div>
              <div className="datos__fila">
                <dt>Registrada por</dt>
                <dd>
                  {c.registradoPor.nombreCompleto} · {fechaHora(c.registradoEn)}
                </dd>
              </div>
            </dl>
            <h2>Criterios publicados</h2>
            <p className="texto-largo">{detalle.criterios}</p>
          </div>

          {puedeRegistrar && (
            <FormularioPostulacion
              convocatoriaId={id}
              onRegistrada={() => {
                setPagina(0);
                setRecarga((n) => n + 1);
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}

          <div className="tarjeta tarjeta--tabla">
            <section
              className="tabla-desplazable"
              aria-labelledby="titulo-lista-postulaciones"
              tabIndex={0}
            >
              <table>
                <caption id="titulo-lista-postulaciones">
                  Postulaciones{resultado ? ` (${resultado.total})` : ''}
                </caption>
                <thead>
                  <tr>
                    <th scope="col">Postulante</th>
                    <th scope="col">Recibida</th>
                    <th scope="col">CV</th>
                    <th scope="col">
                      <span className="solo-lector">Abrir</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {(postulaciones === undefined || postulaciones.length === 0) && !error && (
                    <tr>
                      <td colSpan={4} className="tabla__vacia">
                        {postulaciones === undefined
                          ? 'Cargando…'
                          : 'No hay postulaciones registradas.'}
                      </td>
                    </tr>
                  )}
                  {postulaciones?.map((p) => (
                    <tr key={p.id}>
                      <td>{p.nombrePostulante}</td>
                      <td>
                        {fecha(p.fechaRecepcion)}
                        {p.recibidaFueraDeFechas && (
                          <span className="celda-secundaria">
                            Fuera de las fechas de la convocatoria
                          </span>
                        )}
                      </td>
                      <td>{p.curriculums === 0 ? 'Sin CV' : `${p.curriculums} cargado(s)`}</td>
                      <td className="tabla__acciones">
                        {puedeAbrir && (
                          <button
                            type="button"
                            className="boton boton--secundario boton--pequeno"
                            onClick={() => onAbrir(p.id)}
                          >
                            Ver <span className="solo-lector">{p.nombrePostulante}</span>
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>
            <Paginacion resultado={resultado} onCambiar={setPagina} />
          </div>
        </>
      )}
    </section>
  );
}

function FormularioPostulacion({
  convocatoriaId,
  onRegistrada,
  onSesionTerminada,
}: Readonly<{
  convocatoriaId: number;
  onRegistrada: (p: DetallePostulacion) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [nombre, setNombre] = useState('');
  const [recepcion, setRecepcion] = useState('');
  const [observacion, setObservacion] = useState('');
  const [curriculum, setCurriculum] = useState<File>();
  const [entrada, setEntrada] = useState(0);
  const [configuracion, setConfiguracion] = useState<ConfiguracionCurriculum>();
  const [enviando, setEnviando] = useState(false);
  const [registrada, setRegistrada] = useState<string>();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerConfiguracionCurriculum()
      .then((c) => {
        if (vigente) setConfiguracion(c);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [manejar]);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (!curriculum) return;
    setEnviando(true);
    setError(undefined);
    setRegistrada(undefined);
    try {
      const p = await registrarPostulacion(
        convocatoriaId,
        {
          nombrePostulante: nombre.trim(),
          fechaRecepcion: recepcion,
          observacion: observacion.trim() || null,
        },
        curriculum,
      );
      setNombre('');
      setRecepcion('');
      setObservacion('');
      setCurriculum(undefined);
      setEntrada((n) => n + 1);
      setRegistrada(p.postulacion.nombrePostulante);
      onRegistrada(p);
    } catch (err) {
      manejar(err);
    } finally {
      setEnviando(false);
    }
  }

  const deshabilitada = configuracion !== undefined && !configuracion.cargaHabilitada;
  return (
    <form className="tarjeta formulario" onSubmit={enviar} aria-labelledby="titulo-postulacion">
      <h2 id="titulo-postulacion">Registrar postulación recibida</h2>
      <p className="nota">
        Registre el nombre, la fecha en que llegó la postulación y adjunte su CV en PDF tal como se
        recibió.
      </p>
      {deshabilitada && (
        <p className="mensaje mensaje--aviso">
          La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos; sin
          el CV no se puede registrar la postulación.
        </p>
      )}
      <div className="campo">
        <label htmlFor="postulacion-nombre">Nombre del postulante</label>
        <input
          id="postulacion-nombre"
          required
          maxLength={200}
          value={nombre}
          onChange={(e) => setNombre(e.target.value)}
        />
      </div>
      <div className="campo">
        <label htmlFor="postulacion-recepcion">Fecha de recepción</label>
        <input
          id="postulacion-recepcion"
          type="date"
          required
          value={recepcion}
          onChange={(e) => setRecepcion(e.target.value)}
        />
      </div>
      <div className="campo">
        <label htmlFor="postulacion-cv">Currículum (PDF)</label>
        <input
          key={entrada}
          id="postulacion-cv"
          type="file"
          accept=".pdf,application/pdf"
          disabled={deshabilitada}
          onChange={(e) => setCurriculum(e.target.files?.[0])}
        />
        {configuracion && (
          <span className="campo__ayuda">
            Solo PDF; máximo {tamano(configuracion.tamanoMaximoBytes)}.
          </span>
        )}
      </div>
      <div className="campo">
        <label htmlFor="postulacion-observacion">Observación (opcional)</label>
        <textarea
          id="postulacion-observacion"
          rows={2}
          maxLength={1000}
          value={observacion}
          onChange={(e) => setObservacion(e.target.value)}
        />
      </div>
      <MensajeError error={error} />
      {registrada && (
        <p className="mensaje mensaje--exito" role="status">
          Postulación de {registrada} registrada con su CV.
        </p>
      )}
      <div className="formulario__acciones">
        <button
          type="submit"
          className="boton boton--primario"
          disabled={enviando || deshabilitada || !curriculum}
        >
          {enviando ? 'Registrando…' : 'Registrar postulación'}
        </button>
      </div>
    </form>
  );
}

function DetallePostulacionVista({
  id,
  onVolver,
  onSesionTerminada,
}: Readonly<{
  id: number;
  onVolver: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const [detalle, setDetalle] = useState<DetallePostulacion>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerPostulacion(id)
      .then((d) => {
        if (vigente) setDetalle(d);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const p = detalle?.postulacion;
  return (
    <section aria-labelledby="titulo-detalle-postulacion" className="seccion">
      <div className="seccion__encabezado seccion__encabezado--acciones">
        <h1 id="titulo-detalle-postulacion">{p ? p.nombrePostulante : 'Postulación'}</h1>
        <div className="barra__acciones">
          {p && (
            <Link
              className="boton boton--primario"
              to={`/docentes/nuevo?${new URLSearchParams({ postulacion: String(p.id), nombre: p.nombrePostulante }).toString()}`}
            >
              Registrar como docente
            </Link>
          )}
          <button type="button" className="boton boton--secundario" onClick={onVolver}>
            Volver a la convocatoria
          </button>
        </div>
      </div>
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && p && (
        <>
          <p className="mensaje mensaje--info">{detalle.aviso}</p>
          <div className="tarjeta">
            <dl className="datos">
              <div className="datos__fila">
                <dt>Convocatoria</dt>
                <dd>{detalle.convocatoriaTitulo}</dd>
              </div>
              <div className="datos__fila">
                <dt>Recibida</dt>
                <dd>
                  {fecha(p.fechaRecepcion)}
                  {p.recibidaFueraDeFechas && ' (fuera de las fechas de la convocatoria)'}
                </dd>
              </div>
              <div className="datos__fila">
                <dt>Observación</dt>
                <dd>{detalle.observacion ?? '—'}</dd>
              </div>
              <div className="datos__fila">
                <dt>Registrada por</dt>
                <dd>
                  {p.registradoPor.nombreCompleto} · {fechaHora(p.registradoEn)}
                </dd>
              </div>
            </dl>
          </div>

          <div className="tarjeta tarjeta--tabla">
            <section
              className="tabla-desplazable"
              aria-labelledby="titulo-curriculums"
              tabIndex={0}
            >
              <table>
                <caption id="titulo-curriculums">
                  CV cargados ({detalle.curriculums.length})
                </caption>
                <thead>
                  <tr>
                    <th scope="col">Archivo</th>
                    <th scope="col">Tamaño</th>
                    <th scope="col">Cargado</th>
                    <th scope="col">
                      <span className="solo-lector">Descargar</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {detalle.curriculums.length === 0 && (
                    <tr>
                      <td colSpan={4} className="tabla__vacia">
                        Todavía no se cargó ningún CV.
                      </td>
                    </tr>
                  )}
                  {detalle.curriculums.map((cv) => (
                    <tr key={cv.id}>
                      <td>{cv.nombre}</td>
                      <td>{tamano(cv.tamanoBytes)}</td>
                      <td>
                        <span className="celda-principal">{cv.registradoPor.nombreCompleto}</span>
                        <span className="celda-secundaria">{fechaHora(cv.registradoEn)}</span>
                      </td>
                      <td className="tabla__acciones">
                        <a className="enlace" href={rutaCurriculum(id, cv.id)} download>
                          Descargar <span className="solo-lector">{cv.nombre}</span>
                        </a>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>
          </div>
        </>
      )}
    </section>
  );
}
