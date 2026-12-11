import { useCallback, useEffect, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  cargarAdjuntoSolicitud,
  detalleSolicitud,
  registrarDerivacion,
  registrarNota,
  registrarRespuestaExterna,
  urlAdjuntoSolicitud,
  type DetalleSolicitud as Detalle,
} from '../../api/solicitudes.ts';
import { fecha, fechaHora, tamano } from '../../formato.ts';
import MensajeError from '../MensajeError.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  id: number;
  puedeRegistrar: boolean;
  onVolver: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

type Accion = 'nota' | 'derivacion' | 'respuesta';

/**
 * Detalle y seguimiento de una solicitud (CU-12, CU-34). El historial solo crece; las derivaciones
 * y respuestas de unidades externas se muestran separadas de lo registrado internamente. No hay
 * estados ni decisiones automáticas.
 */
export default function DetalleSolicitud({
  id,
  puedeRegistrar,
  onVolver,
  onSesionTerminada,
}: Readonly<Props>) {
  const [detalle, setDetalle] = useState<Detalle>();
  const [accion, setAccion] = useState<Accion>();
  const [ocupado, setOcupado] = useState(false);
  const [confirmacion, setConfirmacion] = useState<string>();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    detalleSolicitud(id).then(setDetalle).catch(manejar);
  }, [id, manejar]);

  const operar = useCallback(
    async (operacion: () => Promise<Detalle | unknown>, mensaje: string) => {
      setError(undefined);
      setConfirmacion(undefined);
      setOcupado(true);
      try {
        await operacion();
        setDetalle(await detalleSolicitud(id));
        setConfirmacion(mensaje);
        setAccion(undefined);
        return true;
      } catch (e) {
        manejar(e);
        return false;
      } finally {
        setOcupado(false);
      }
    },
    [id, manejar, setError],
  );

  if (!detalle) {
    return (
      <section className="seccion" aria-busy={!error}>
        <MensajeError error={error} />
        {!error && <p className="nota">Cargando solicitud…</p>}
        <button type="button" className="boton boton--secundario" onClick={onVolver}>
          Volver
        </button>
      </section>
    );
  }

  const derivaciones = detalle.historial.filter((h) => h.tipo === 'DERIVACION_EXTERNA');

  return (
    <section className="seccion" aria-labelledby="titulo-solicitud">
      <div className="seccion__encabezado seccion__encabezado--acciones">
        <h2 id="titulo-solicitud">
          Solicitud N.º {detalle.id} · {detalle.tipoTramite.nombre}
        </h2>
        <button type="button" className="boton boton--secundario" onClick={onVolver}>
          Volver a la lista
        </button>
      </div>
      {confirmacion && (
        <p role="status" className="mensaje mensaje--exito">
          {confirmacion}
        </p>
      )}
      <MensajeError error={error} />

      <div className="detalle__rejilla">
        <div className="detalle__principal">
          <section className="tarjeta" aria-labelledby="titulo-datos-sol">
            <h3 id="titulo-datos-sol">Datos de la solicitud</h3>
            <dl className="datos">
              <Dato etiqueta="Estudiante" valor={detalle.estudianteNombre} />
              <Dato etiqueta="Registro universitario" valor={detalle.estudianteRegistro} />
              <Dato etiqueta="Periodo" valor={detalle.periodo} />
              <Dato etiqueta="Fecha de recepción" valor={fecha(detalle.fechaRecepcion)} />
              <Dato
                etiqueta="Registrada"
                valor={`${fechaHora(detalle.creadoEn)} · ${detalle.creadoPor.nombreCompleto}`}
              />
              {detalle.tipoTramite.casoEspecial && (
                <Dato
                  etiqueta="PPA (referencia)"
                  valor={detalle.ppa === null ? 'No registrado' : String(detalle.ppa)}
                />
              )}
            </dl>
            {detalle.descripcion && <p className="texto-largo">{detalle.descripcion}</p>}
            {detalle.tipoTramite.casoEspecial && (
              <>
                <h4 className="subtitulo">Materias solicitadas</h4>
                {detalle.materias.length === 0 ? (
                  <p className="nota">Sin materias registradas.</p>
                ) : (
                  <ul>
                    {detalle.materias.map((m, i) => (
                      <li key={i}>
                        {m.materia}
                        {m.grupo ? ` · grupo ${m.grupo}` : ''}
                      </li>
                    ))}
                  </ul>
                )}
                {detalle.limiteMaterias?.supera && (
                  <p className="mensaje mensaje--aviso">
                    Advertencia: {detalle.limiteMaterias.materiasSolicitadas} materias superan el
                    límite provisional de {detalle.limiteMaterias.valor} vigente al registrar. No es
                    un rechazo; lo analizan las autoridades.
                  </p>
                )}
              </>
            )}
          </section>

          <section className="tarjeta" aria-labelledby="titulo-historial-sol">
            <h3 id="titulo-historial-sol">Historial</h3>
            <ol className="historial">
              {detalle.historial.map((h) => (
                <li
                  key={h.id}
                  className={`historial__item historial__item--${h.tipo.toLowerCase()}`}
                >
                  <p className="historial__cabecera">
                    <strong>{h.tipoEtiqueta}</strong>
                    {h.ambito === 'EXTERNO' && (
                      <span className="etiqueta etiqueta--neutra">Unidad externa</span>
                    )}
                    <span className="nota nota--pequena">
                      Registrado {fechaHora(h.registradoEn)} · {h.registradoPor.nombreCompleto}
                    </span>
                  </p>
                  {h.fechaEvento && (
                    <p className="nota nota--pequena">Fecha del hecho: {fecha(h.fechaEvento)}</p>
                  )}
                  {h.tipo === 'DERIVACION_EXTERNA' && <p>Remitida a: {h.unidadExterna}</p>}
                  {h.tipo === 'RESPUESTA_EXTERNA' && (
                    <>
                      <p>Respuesta de: {h.unidadExterna}</p>
                      {h.resultadoComunicado && (
                        <p>
                          Resultado comunicado por esa unidad: «{h.resultadoComunicado}»
                          <span className="nota nota--pequena">
                            {' '}
                            (dato externo; no es una decisión de la Dirección)
                          </span>
                        </p>
                      )}
                      {h.derivacionId && (
                        <p className="nota nota--pequena">
                          Responde a la derivación registrada N.º {h.derivacionId}.
                        </p>
                      )}
                    </>
                  )}
                  {h.descripcion && <p className="texto-largo">{h.descripcion}</p>}
                  {h.adjuntoId && (
                    <p className="nota nota--pequena">Evidencia: documento N.º {h.adjuntoId}</p>
                  )}
                  {h.correspondenciaId && (
                    <p className="nota nota--pequena">
                      Evidencia: oficio N.º {h.correspondenciaId}
                    </p>
                  )}
                </li>
              ))}
            </ol>
            {puedeRegistrar && (
              <div className="acciones-detalle">
                <button
                  type="button"
                  className="boton boton--secundario"
                  onClick={() => setAccion('nota')}
                >
                  Registrar observación o actuación
                </button>
                <button
                  type="button"
                  className="boton boton--secundario"
                  onClick={() => setAccion('derivacion')}
                >
                  Registrar derivación
                </button>
                <button
                  type="button"
                  className="boton boton--secundario"
                  onClick={() => setAccion('respuesta')}
                >
                  Registrar respuesta externa
                </button>
              </div>
            )}
            {accion === 'nota' && (
              <FormularioNota
                ocupado={ocupado}
                onCancelar={() => setAccion(undefined)}
                onGuardar={(tipo, descripcion, fechaEvento) =>
                  operar(
                    () => registrarNota(detalle.id, tipo, descripcion, fechaEvento),
                    tipo === 'OBSERVACION' ? 'Observación registrada.' : 'Actuación registrada.',
                  )
                }
              />
            )}
            {accion === 'derivacion' && (
              <FormularioDerivacion
                ocupado={ocupado}
                onCancelar={() => setAccion(undefined)}
                onGuardar={(datos) =>
                  operar(() => registrarDerivacion(detalle.id, datos), 'Derivación registrada.')
                }
              />
            )}
            {accion === 'respuesta' && (
              <FormularioRespuesta
                ocupado={ocupado}
                derivaciones={derivaciones.map((d) => ({
                  id: d.id,
                  texto: `N.º ${d.id} · ${d.unidadExterna ?? ''} · ${fecha(d.fechaEvento)}`,
                }))}
                onCancelar={() => setAccion(undefined)}
                onGuardar={(datos) =>
                  operar(
                    () => registrarRespuestaExterna(detalle.id, datos),
                    'Respuesta externa registrada.',
                  )
                }
              />
            )}
          </section>
        </div>

        <aside className="detalle__lateral">
          <section className="tarjeta" aria-labelledby="titulo-requisitos">
            <h3 id="titulo-requisitos">Requisitos aplicables</h3>
            {detalle.requisitos ? (
              <>
                <p className="nota nota--pequena">
                  Versión {detalle.requisitos.numero} · vigente desde{' '}
                  {fecha(detalle.requisitos.vigenteDesde)} · fuente: {detalle.requisitos.fuente}
                </p>
                <ul>
                  {detalle.requisitos.requisitos.map((r) => (
                    <li key={r.orden}>
                      {r.descripcion}{' '}
                      <span className="etiqueta etiqueta--neutra">
                        {r.origen === 'BASE' ? 'Base universitario' : 'Local'}
                      </span>
                    </li>
                  ))}
                </ul>
              </>
            ) : (
              <p className="nota">
                No había un catálogo de requisitos registrado para este trámite a la fecha de
                recepción.
              </p>
            )}
          </section>

          <section className="tarjeta" aria-labelledby="titulo-docs-sol">
            <h3 id="titulo-docs-sol">Documentos</h3>
            {detalle.adjuntos.length === 0 ? (
              <p className="nota">Sin documentos.</p>
            ) : (
              <ul className="adjuntos">
                {detalle.adjuntos.map((a) => (
                  <li key={a.id}>
                    <a href={urlAdjuntoSolicitud(detalle.id, a.id)}>{a.nombreOriginal}</a>
                    <span className="nota nota--pequena">
                      N.º {a.id} · {a.formato} · {tamano(a.tamanoBytes)} · {fechaHora(a.cargadoEn)}
                    </span>
                  </li>
                ))}
              </ul>
            )}
            {puedeRegistrar && (
              <FormularioDocumento
                ocupado={ocupado}
                onCargar={(archivo) =>
                  operar(
                    () => cargarAdjuntoSolicitud(detalle.id, archivo),
                    `Documento "${archivo.name}" adjuntado.`,
                  )
                }
              />
            )}
          </section>
        </aside>
      </div>
    </section>
  );
}

function Dato({ etiqueta, valor }: Readonly<{ etiqueta: string; valor: string | null }>) {
  return (
    <div className="datos__fila">
      <dt>{etiqueta}</dt>
      <dd>{valor ?? '—'}</dd>
    </div>
  );
}

function FormularioNota({
  ocupado,
  onCancelar,
  onGuardar,
}: Readonly<{
  ocupado: boolean;
  onCancelar: () => void;
  onGuardar: (tipo: 'OBSERVACION' | 'ACTUACION', descripcion: string, fecha: string) => void;
}>) {
  const [tipo, setTipo] = useState<'OBSERVACION' | 'ACTUACION'>('OBSERVACION');
  const [descripcion, setDescripcion] = useState('');
  const [fechaEvento, setFechaEvento] = useState('');
  return (
    <form
      className="formulario formulario--compacto"
      aria-label="Registrar observación o actuación"
      onSubmit={(e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        onGuardar(tipo, descripcion, fechaEvento);
      }}
    >
      <div className="campo">
        <label htmlFor="nota-tipo">Tipo</label>
        <select
          id="nota-tipo"
          value={tipo}
          onChange={(e) => setTipo(e.target.value as 'OBSERVACION' | 'ACTUACION')}
        >
          <option value="OBSERVACION">Observación</option>
          <option value="ACTUACION">Actuación</option>
        </select>
      </div>
      <div className="campo">
        <label htmlFor="nota-descripcion">Descripción</label>
        <textarea
          id="nota-descripcion"
          required
          maxLength={4000}
          rows={3}
          value={descripcion}
          onChange={(e) => setDescripcion(e.target.value)}
        />
      </div>
      <div className="campo">
        <label htmlFor="nota-fecha">Fecha del hecho (opcional)</label>
        <input
          id="nota-fecha"
          type="date"
          value={fechaEvento}
          onChange={(e) => setFechaEvento(e.target.value)}
        />
      </div>
      <div className="formulario__acciones">
        <button type="submit" className="boton boton--primario" disabled={ocupado}>
          Guardar
        </button>
        <button type="button" className="boton boton--secundario" onClick={onCancelar}>
          Cancelar
        </button>
      </div>
    </form>
  );
}

function FormularioDerivacion({
  ocupado,
  onCancelar,
  onGuardar,
}: Readonly<{
  ocupado: boolean;
  onCancelar: () => void;
  onGuardar: (datos: {
    unidadDestino: string;
    fechaDerivacion: string;
    descripcion: string;
  }) => void;
}>) {
  const [datos, setDatos] = useState({ unidadDestino: '', fechaDerivacion: '', descripcion: '' });
  return (
    <form
      className="formulario formulario--compacto"
      aria-label="Registrar derivación"
      onSubmit={(e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        onGuardar(datos);
      }}
    >
      <div className="campo">
        <label htmlFor="der-unidad">Unidad de destino</label>
        <input
          id="der-unidad"
          required
          maxLength={300}
          value={datos.unidadDestino}
          onChange={(e) => setDatos({ ...datos, unidadDestino: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="der-fecha">Fecha de derivación</label>
        <input
          id="der-fecha"
          type="date"
          required
          value={datos.fechaDerivacion}
          onChange={(e) => setDatos({ ...datos, fechaDerivacion: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="der-descripcion">Descripción (opcional)</label>
        <textarea
          id="der-descripcion"
          maxLength={4000}
          rows={2}
          value={datos.descripcion}
          onChange={(e) => setDatos({ ...datos, descripcion: e.target.value })}
        />
      </div>
      <div className="formulario__acciones">
        <button type="submit" className="boton boton--primario" disabled={ocupado}>
          Guardar derivación
        </button>
        <button type="button" className="boton boton--secundario" onClick={onCancelar}>
          Cancelar
        </button>
      </div>
    </form>
  );
}

function FormularioRespuesta({
  ocupado,
  derivaciones,
  onCancelar,
  onGuardar,
}: Readonly<{
  ocupado: boolean;
  derivaciones: { id: number; texto: string }[];
  onCancelar: () => void;
  onGuardar: (datos: {
    unidadOrigen: string;
    fechaRespuesta: string;
    resultadoComunicado: string;
    descripcion: string;
    derivacionId?: number;
  }) => void;
}>) {
  const [datos, setDatos] = useState({
    unidadOrigen: '',
    fechaRespuesta: '',
    resultadoComunicado: '',
    descripcion: '',
    derivacionId: '',
  });
  return (
    <form
      className="formulario formulario--compacto"
      aria-label="Registrar respuesta externa"
      onSubmit={(e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        onGuardar({
          ...datos,
          derivacionId: datos.derivacionId ? Number(datos.derivacionId) : undefined,
        });
      }}
    >
      <p className="nota nota--pequena">
        Registre lo que comunicó la otra unidad. No es una decisión de la Dirección ni del sistema.
      </p>
      <div className="campo">
        <label htmlFor="res-unidad">Unidad que responde</label>
        <input
          id="res-unidad"
          required
          maxLength={300}
          value={datos.unidadOrigen}
          onChange={(e) => setDatos({ ...datos, unidadOrigen: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="res-fecha">Fecha de la respuesta</label>
        <input
          id="res-fecha"
          type="date"
          required
          value={datos.fechaRespuesta}
          onChange={(e) => setDatos({ ...datos, fechaRespuesta: e.target.value })}
        />
      </div>
      <div className="campo">
        <label htmlFor="res-resultado">Resultado comunicado (texto literal, opcional)</label>
        <input
          id="res-resultado"
          maxLength={1000}
          value={datos.resultadoComunicado}
          onChange={(e) => setDatos({ ...datos, resultadoComunicado: e.target.value })}
        />
      </div>
      {derivaciones.length > 0 && (
        <div className="campo">
          <label htmlFor="res-derivacion">Responde a la derivación (opcional)</label>
          <select
            id="res-derivacion"
            value={datos.derivacionId}
            onChange={(e) => setDatos({ ...datos, derivacionId: e.target.value })}
          >
            <option value="">Ninguna</option>
            {derivaciones.map((d) => (
              <option key={d.id} value={d.id}>
                {d.texto}
              </option>
            ))}
          </select>
        </div>
      )}
      <div className="campo">
        <label htmlFor="res-descripcion">Descripción (opcional)</label>
        <textarea
          id="res-descripcion"
          maxLength={4000}
          rows={2}
          value={datos.descripcion}
          onChange={(e) => setDatos({ ...datos, descripcion: e.target.value })}
        />
      </div>
      <div className="formulario__acciones">
        <button type="submit" className="boton boton--primario" disabled={ocupado}>
          Guardar respuesta
        </button>
        <button type="button" className="boton boton--secundario" onClick={onCancelar}>
          Cancelar
        </button>
      </div>
    </form>
  );
}

function FormularioDocumento({
  ocupado,
  onCargar,
}: Readonly<{ ocupado: boolean; onCargar: (archivo: File) => Promise<boolean> }>) {
  const [archivo, setArchivo] = useState<File | null>(null);
  return (
    <form
      className="formulario formulario--compacto"
      aria-label="Adjuntar documento a la solicitud"
      onSubmit={async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        if (archivo && (await onCargar(archivo))) {
          setArchivo(null);
          e.currentTarget?.reset();
        }
      }}
    >
      <div className="campo">
        <label htmlFor="sol-archivo">Documento</label>
        <input
          id="sol-archivo"
          type="file"
          required
          onChange={(e) => setArchivo(e.target.files?.[0] ?? null)}
        />
        <p className="campo__ayuda">
          Formatos y tamaños según la política provisional de archivos (DEC-T-002).
        </p>
      </div>
      <button type="submit" className="boton boton--secundario" disabled={ocupado || !archivo}>
        Adjuntar
      </button>
    </form>
  );
}
