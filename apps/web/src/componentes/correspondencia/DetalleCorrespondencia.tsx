import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  actualizarSeguimiento,
  cargarAdjunto,
  configuracionAdjuntos,
  detalleCorrespondencia,
  registrarActuacion,
  registrarRespuesta,
  relacionarCorrespondencia,
  urlContenidoAdjunto,
  type ConfiguracionAdjuntos,
  type DetalleCorrespondencia as Detalle,
} from '../../api/correspondencia.ts';
import { ETIQUETA_TIPO, fecha, fechaHora, tamano } from '../../formato.ts';
import MensajeError from '../MensajeError.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  id: number;
  puedeRegistrar: boolean;
  onVolver: () => void;
  onAbrir: (id: number) => void;
  onReiterativa: (id: number) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

/** Detalle, adjuntos, seguimiento, historial y relaciones de un oficio (CU-06, CU-07). */
export default function DetalleCorrespondencia({
  id,
  puedeRegistrar,
  onVolver,
  onAbrir,
  onReiterativa,
  onSesionTerminada,
}: Readonly<Props>) {
  const [detalle, setDetalle] = useState<Detalle>();
  const [configuracion, setConfiguracion] = useState<ConfiguracionAdjuntos>();
  const [confirmacion, setConfirmacion] = useState<string>();
  const [ocupado, setOcupado] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const mensajes = useRef<HTMLDivElement>(null);

  useEffect(() => {
    let vigente = true;
    Promise.all([detalleCorrespondencia(id), configuracionAdjuntos()])
      .then(([d, c]) => {
        if (vigente) {
          setDetalle(d);
          setConfiguracion(c);
        }
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  useEffect(() => {
    if (error || confirmacion) mensajes.current?.scrollIntoView?.({ block: 'nearest' });
  }, [error, confirmacion]);

  /** Ejecuta una operación que devuelve el detalle actualizado. */
  const operar = useCallback(
    async (accion: () => Promise<Detalle | void>, mensajeExito: string): Promise<boolean> => {
      setError(undefined);
      setConfirmacion(undefined);
      setOcupado(true);
      try {
        const resultado = await accion();
        setDetalle(resultado ?? (await detalleCorrespondencia(id)));
        setConfirmacion(mensajeExito);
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

  if (detalle?.id !== id) {
    return (
      <section className="seccion" aria-busy={!error}>
        <button type="button" className="enlace" onClick={onVolver}>
          ← Volver a la lista
        </button>
        {error ? <MensajeError error={error} /> : <p className="nota">Cargando…</p>}
      </section>
    );
  }

  const adjuntoPorId = new Map(detalle.adjuntos.map((a) => [a.id, a]));

  return (
    <section aria-labelledby="titulo-detalle" className="seccion">
      <button type="button" className="enlace" onClick={onVolver}>
        ← Volver a la lista
      </button>

      <div className="seccion__encabezado seccion__encabezado--acciones">
        <div>
          <p className="sobretitulo">
            N.º interno {detalle.id} ·{' '}
            <span className={`etiqueta etiqueta--${detalle.tipo.toLowerCase()}`}>
              {ETIQUETA_TIPO[detalle.tipo]}
            </span>
          </p>
          <h2 id="titulo-detalle">{detalle.asunto ?? 'Sin asunto'}</h2>
          <p className="nota">
            Registrado el {fechaHora(detalle.creadoEn)} por {detalle.creadoPor.nombreCompleto}
          </p>
        </div>
        {puedeRegistrar && (
          <button
            type="button"
            className="boton boton--secundario"
            onClick={() => onReiterativa(detalle.id)}
          >
            Registrar reiterativa
          </button>
        )}
      </div>

      <div ref={mensajes} className="cuentas__mensajes">
        {detalle.alertaSeguimiento && (
          <p className="mensaje mensaje--aviso">
            La fecha de seguimiento ({fecha(detalle.fechaSeguimiento)}) se alcanzó y no hay una
            respuesta registrada.
          </p>
        )}
        {confirmacion && (
          <p role="status" className="mensaje mensaje--exito">
            {confirmacion}
          </p>
        )}
        <MensajeError error={error} />
      </div>

      <div className="detalle__rejilla">
        <div className="detalle__principal">
          <section className="tarjeta" aria-labelledby="titulo-datos">
            <h3 id="titulo-datos">Datos del documento</h3>
            <dl className="datos">
              <Dato etiqueta="Referencia" valor={detalle.referenciaExterna} />
              <Dato etiqueta="Fecha del documento" valor={fecha(detalle.fechaDocumento)} />
              {detalle.tipo === 'RECIBIDA' ? (
                <Dato etiqueta="Fecha de recepción" valor={fecha(detalle.fechaRecepcion)} />
              ) : (
                <Dato etiqueta="Fecha de emisión" valor={fecha(detalle.fechaEmision)} />
              )}
              <Dato etiqueta="Remitente" valor={detalle.remitente} />
              <Dato etiqueta="Destinatario" valor={detalle.destinatario} />
              <Dato etiqueta="Unidad relacionada" valor={detalle.unidadRelacionada} />
              <Dato
                etiqueta="Respuesta"
                valor={
                  detalle.respuestaRegistradaEn
                    ? `Registrada el ${fechaHora(detalle.respuestaRegistradaEn)}`
                    : 'Sin respuesta registrada'
                }
              />
            </dl>
            {detalle.resumen && (
              <>
                <h4 className="subtitulo">Resumen</h4>
                <p className="texto-largo">{detalle.resumen}</p>
              </>
            )}
            <p className="nota nota--pequena">
              Los datos registrados no se editan: las reglas de corrección están pendientes de
              validación.
            </p>
          </section>

          <section className="tarjeta" aria-labelledby="titulo-historial">
            <h3 id="titulo-historial">Historial</h3>
            <ol className="historial">
              {detalle.historial.map((h) => (
                <li
                  key={h.id}
                  className={`historial__item historial__item--${h.tipo.toLowerCase()}`}
                >
                  <p className="historial__cabecera">
                    <strong>{h.tipoEtiqueta}</strong>
                    <span className="nota nota--pequena">
                      {fechaHora(h.registradoEn)} · {h.registradoPor.nombreCompleto}
                    </span>
                  </p>
                  {h.fechaActuacion && (
                    <p className="nota nota--pequena">Fecha indicada: {fecha(h.fechaActuacion)}</p>
                  )}
                  {h.origenExterno && <p>Origen externo: {h.origenExterno}</p>}
                  {h.descripcion && <p className="texto-largo">{h.descripcion}</p>}
                  {h.tipo === 'SEGUIMIENTO_ACTUALIZADO' && (
                    <p>
                      Seguimiento: {fecha(h.valorAnterior)} → {fecha(h.valorNuevo)}
                    </p>
                  )}
                  {h.tipo === 'REGISTRO' && h.valorNuevo && (
                    <p>Fecha de seguimiento: {fecha(h.valorNuevo)}</p>
                  )}
                  {h.adjuntoId !== null && (
                    <p>
                      Documento:{' '}
                      <a href={urlContenidoAdjunto(detalle.id, h.adjuntoId)}>
                        {adjuntoPorId.get(h.adjuntoId)?.nombreOriginal ?? `adjunto ${h.adjuntoId}`}
                      </a>
                    </p>
                  )}
                  {h.correspondenciaRelacionadaId !== null && (
                    <p>
                      Registro relacionado:{' '}
                      <button
                        type="button"
                        className="enlace"
                        onClick={() => onAbrir(h.correspondenciaRelacionadaId as number)}
                      >
                        N.º {h.correspondenciaRelacionadaId}
                      </button>
                    </p>
                  )}
                </li>
              ))}
            </ol>
          </section>

          {puedeRegistrar && (
            <FormularioActuaciones
              detalle={detalle}
              ocupado={ocupado}
              onActuacion={(descripcion, fechaActuacion) =>
                operar(
                  () => registrarActuacion(detalle.id, descripcion, fechaActuacion),
                  'Actuación registrada.',
                )
              }
              onRespuesta={(datos) =>
                operar(() => registrarRespuesta(detalle.id, datos), 'Respuesta externa registrada.')
              }
            />
          )}
        </div>

        <aside className="detalle__lateral">
          <section className="tarjeta" aria-labelledby="titulo-seguimiento">
            <h3 id="titulo-seguimiento">Seguimiento</h3>
            <p className="nota">
              Fecha actual: <strong>{fecha(detalle.fechaSeguimiento)}</strong>
            </p>
            {puedeRegistrar && (
              <FormularioSeguimiento
                actual={detalle.fechaSeguimiento}
                ocupado={ocupado}
                onGuardar={(nueva) =>
                  operar(
                    () => actualizarSeguimiento(detalle.id, nueva),
                    nueva ? 'Fecha de seguimiento actualizada.' : 'Fecha de seguimiento quitada.',
                  )
                }
              />
            )}
          </section>

          <section className="tarjeta" aria-labelledby="titulo-adjuntos">
            <h3 id="titulo-adjuntos">Documentos adjuntos</h3>
            {detalle.adjuntos.length === 0 ? (
              <p className="nota">Sin documentos adjuntos.</p>
            ) : (
              <ul className="adjuntos">
                {detalle.adjuntos.map((a) => (
                  <li key={a.id}>
                    <a href={urlContenidoAdjunto(detalle.id, a.id)}>{a.nombreOriginal}</a>
                    <span className="nota nota--pequena">
                      {a.formato} · {tamano(a.tamanoBytes)} · {fechaHora(a.cargadoEn)} ·{' '}
                      {a.cargadoPor.nombreCompleto}
                    </span>
                  </li>
                ))}
              </ul>
            )}
            {puedeRegistrar && configuracion && (
              <FormularioAdjunto
                configuracion={configuracion}
                ocupado={ocupado}
                onCargar={(archivo) =>
                  operar(async () => {
                    await cargarAdjunto(detalle.id, archivo);
                  }, `Documento "${archivo.name}" adjuntado.`)
                }
              />
            )}
          </section>

          <section className="tarjeta" aria-labelledby="titulo-relaciones">
            <h3 id="titulo-relaciones">Registros relacionados</h3>
            {detalle.relaciones.length === 0 ? (
              <p className="nota">Sin registros relacionados.</p>
            ) : (
              <ul className="relaciones">
                {detalle.relaciones.map((r) => (
                  <li key={r.id}>
                    <span className="nota nota--pequena">{textoRelacion(r.tipo, r.sentido)}</span>
                    <button
                      type="button"
                      className="enlace"
                      onClick={() => onAbrir(r.correspondenciaId)}
                    >
                      N.º {r.correspondenciaId} ·{' '}
                      {r.correspondenciaAsunto ?? r.correspondenciaReferencia ?? 'Sin asunto'}
                    </button>
                  </li>
                ))}
              </ul>
            )}
            {puedeRegistrar && (
              <FormularioRelacion
                ocupado={ocupado}
                onRelacionar={(otroId) =>
                  operar(
                    () => relacionarCorrespondencia(detalle.id, otroId),
                    `Relacionado con el registro N.º ${otroId}.`,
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
      <dd>{valor && valor !== '—' ? valor : '—'}</dd>
    </div>
  );
}

function textoRelacion(tipo: string, sentido: string): string {
  if (tipo === 'REITERATIVA_DE') {
    return sentido === 'SALIENTE' ? 'Es reiterativa de' : 'Reiterativa registrada';
  }
  return 'Relacionado con';
}

function FormularioSeguimiento({
  actual,
  ocupado,
  onGuardar,
}: Readonly<{
  actual: string | null;
  ocupado: boolean;
  onGuardar: (fecha: string | null) => Promise<boolean>;
}>) {
  const [valor, setValor] = useState(actual ?? '');
  return (
    <form
      className="formulario formulario--compacto"
      aria-label="Fecha de seguimiento"
      onSubmit={(e) => {
        e.preventDefault();
        void onGuardar(valor || null);
      }}
    >
      <div className="campo">
        <label htmlFor="seguimiento-fecha">Nueva fecha</label>
        <input
          id="seguimiento-fecha"
          type="date"
          value={valor}
          onChange={(e) => setValor(e.target.value)}
        />
      </div>
      <div className="formulario__acciones">
        {actual && (
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            disabled={ocupado}
            onClick={() => {
              setValor('');
              void onGuardar(null);
            }}
          >
            Quitar fecha
          </button>
        )}
        <button
          type="submit"
          className="boton boton--primario boton--pequeno"
          disabled={ocupado || valor === (actual ?? '')}
        >
          Guardar fecha
        </button>
      </div>
    </form>
  );
}

function FormularioAdjunto({
  configuracion,
  ocupado,
  onCargar,
}: Readonly<{
  configuracion: ConfiguracionAdjuntos;
  ocupado: boolean;
  onCargar: (archivo: File) => Promise<boolean>;
}>) {
  const [archivo, setArchivo] = useState<File>();
  const [aviso, setAviso] = useState<string>();
  const entrada = useRef<HTMLInputElement>(null);

  if (!configuracion.cargaHabilitada) {
    return (
      <p className="mensaje mensaje--aviso">
        La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos.
      </p>
    );
  }

  const aceptados = configuracion.extensiones.map((e) => `.${e}`).join(',');

  function elegir(seleccionado: File | undefined) {
    setAviso(undefined);
    setArchivo(seleccionado);
    if (!seleccionado) return;
    // Comprobación previa para avisar antes de subir; la validación real la hace la API.
    const extension = seleccionado.name.split('.').pop()?.toLowerCase() ?? '';
    if (!configuracion.extensiones.includes(extension)) {
      setAviso('Formato no admitido. La API también lo rechazará.');
    } else if (seleccionado.size > configuracion.tamanoMaximoBytes) {
      setAviso(`Supera el máximo de ${tamano(configuracion.tamanoMaximoBytes)} por archivo.`);
    }
  }

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    if (!archivo) return;
    if (await onCargar(archivo)) {
      setArchivo(undefined);
      setAviso(undefined);
      if (entrada.current) entrada.current.value = '';
    }
  }

  return (
    <form
      className="formulario formulario--compacto"
      aria-label="Carga de documento"
      onSubmit={enviar}
    >
      <div className="campo">
        <label htmlFor="adjunto-archivo">Adjuntar documento</label>
        <input
          ref={entrada}
          id="adjunto-archivo"
          type="file"
          accept={aceptados}
          aria-describedby="ayuda-adjunto"
          onChange={(e) => elegir(e.target.files?.[0])}
        />
        <p id="ayuda-adjunto" className="campo__ayuda">
          {configuracion.extensiones.join(', ').toUpperCase()}. Máximo{' '}
          {tamano(configuracion.tamanoMaximoBytes)} por archivo y{' '}
          {tamano(configuracion.totalMaximoPorRegistroBytes)} por registro (valores iniciales
          revisables).
        </p>
        {aviso && <p className="campo__aviso">{aviso}</p>}
      </div>
      <button
        type="submit"
        className="boton boton--primario boton--pequeno"
        disabled={!archivo || ocupado}
      >
        Subir documento
      </button>
    </form>
  );
}

function FormularioRelacion({
  ocupado,
  onRelacionar,
}: Readonly<{ ocupado: boolean; onRelacionar: (id: number) => Promise<boolean> }>) {
  const [valor, setValor] = useState('');
  return (
    <form
      className="formulario formulario--compacto"
      aria-label="Relacionar registro"
      onSubmit={async (e) => {
        e.preventDefault();
        if (await onRelacionar(Number(valor))) setValor('');
      }}
    >
      <div className="campo">
        <label htmlFor="relacion-id">Relacionar con el N.º interno</label>
        <input
          id="relacion-id"
          type="number"
          min={1}
          step={1}
          required
          inputMode="numeric"
          value={valor}
          onChange={(e) => setValor(e.target.value)}
        />
      </div>
      <button type="submit" className="boton boton--secundario boton--pequeno" disabled={ocupado}>
        Relacionar
      </button>
    </form>
  );
}

type Modo = 'actuacion' | 'respuesta';

function FormularioActuaciones({
  detalle,
  ocupado,
  onActuacion,
  onRespuesta,
}: Readonly<{
  detalle: Detalle;
  ocupado: boolean;
  onActuacion: (descripcion: string, fecha?: string) => Promise<boolean>;
  onRespuesta: (datos: {
    origenExterno: string;
    descripcion?: string;
    fechaRespuesta?: string;
    adjuntoEvidenciaId?: number;
    correspondenciaRespuestaId?: number;
  }) => Promise<boolean>;
}>) {
  const [modo, setModo] = useState<Modo>('actuacion');
  const [descripcion, setDescripcion] = useState('');
  const [fechaIndicada, setFechaIndicada] = useState('');
  const [origen, setOrigen] = useState('');
  const [evidencia, setEvidencia] = useState('');
  const [respuestaId, setRespuestaId] = useState('');

  function reiniciar() {
    setDescripcion('');
    setFechaIndicada('');
    setOrigen('');
    setEvidencia('');
    setRespuestaId('');
  }

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    const ok =
      modo === 'actuacion'
        ? await onActuacion(descripcion, fechaIndicada || undefined)
        : await onRespuesta({
            origenExterno: origen,
            descripcion: descripcion || undefined,
            fechaRespuesta: fechaIndicada || undefined,
            adjuntoEvidenciaId: evidencia ? Number(evidencia) : undefined,
            correspondenciaRespuestaId: respuestaId ? Number(respuestaId) : undefined,
          });
    if (ok) reiniciar();
  }

  return (
    <section className="tarjeta" aria-labelledby="titulo-nueva-actuacion">
      <h3 id="titulo-nueva-actuacion">Registrar en el historial</h3>
      <div className="pestanas" role="radiogroup" aria-label="Tipo de registro">
        {(
          [
            ['actuacion', 'Actuación'],
            ['respuesta', 'Respuesta externa'],
          ] as const
        ).map(([valor, etiqueta]) => (
          <label key={valor} className={`pestana${modo === valor ? ' pestana--activa' : ''}`}>
            <input
              type="radio"
              name="modo-actuacion"
              value={valor}
              checked={modo === valor}
              onChange={() => setModo(valor)}
            />
            {etiqueta}
          </label>
        ))}
      </div>
      <form
        className="formulario"
        aria-label={modo === 'actuacion' ? 'Nueva actuación' : 'Nueva respuesta externa'}
        onSubmit={enviar}
      >
        {modo === 'respuesta' && (
          <>
            <p className="nota nota--pequena">
              La respuesta de otra unidad es un dato externo; no equivale a una decisión interna.
            </p>
            <div className="campo">
              <label htmlFor="respuesta-origen">Origen (unidad que responde)</label>
              <input
                id="respuesta-origen"
                required
                maxLength={300}
                value={origen}
                onChange={(e) => setOrigen(e.target.value)}
              />
            </div>
          </>
        )}
        <div className="campo">
          <label htmlFor="actuacion-descripcion">Descripción</label>
          <textarea
            id="actuacion-descripcion"
            rows={3}
            maxLength={4000}
            required={modo === 'actuacion'}
            value={descripcion}
            onChange={(e) => setDescripcion(e.target.value)}
          />
        </div>
        <div className="rejilla-campos">
          <div className="campo">
            <label htmlFor="actuacion-fecha">
              {modo === 'actuacion' ? 'Fecha de la actuación' : 'Fecha de la respuesta'}
            </label>
            <input
              id="actuacion-fecha"
              type="date"
              value={fechaIndicada}
              onChange={(e) => setFechaIndicada(e.target.value)}
            />
          </div>
          {modo === 'respuesta' && (
            <>
              <div className="campo">
                <label htmlFor="respuesta-evidencia">Evidencia (adjunto)</label>
                <select
                  id="respuesta-evidencia"
                  value={evidencia}
                  onChange={(e) => setEvidencia(e.target.value)}
                >
                  <option value="">Sin adjunto</option>
                  {detalle.adjuntos.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.nombreOriginal}
                    </option>
                  ))}
                </select>
              </div>
              <div className="campo">
                <label htmlFor="respuesta-registro">N.º interno de la respuesta recibida</label>
                <input
                  id="respuesta-registro"
                  type="number"
                  min={1}
                  step={1}
                  inputMode="numeric"
                  value={respuestaId}
                  onChange={(e) => setRespuestaId(e.target.value)}
                />
              </div>
            </>
          )}
        </div>
        <div className="formulario__acciones">
          <button type="submit" className="boton boton--primario" disabled={ocupado}>
            {modo === 'actuacion' ? 'Registrar actuación' : 'Registrar respuesta'}
          </button>
        </div>
      </form>
    </section>
  );
}
