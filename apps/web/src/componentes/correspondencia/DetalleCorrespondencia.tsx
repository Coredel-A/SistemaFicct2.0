import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  actualizarSeguimiento,
  anularCorrespondencia,
  CAMPOS_MINIMOS,
  corregirCorrespondencia,
  ETIQUETA_CAMPO,
  configuracionAdjuntos,
  detalleCorrespondencia,
  registrarActuacion,
  registrarRespuesta,
  relacionarCorrespondencia,
  urlContenidoAdjunto,
  type Actuacion,
  type CampoCorregible,
  type ConfiguracionAdjuntos,
  type DetalleCorrespondencia as Detalle,
} from '../../api/correspondencia.ts';
import { solicitarOcr, type ConfiguracionOcr } from '../../api/ocr.ts';
import { ETIQUETA_TIPO, fecha, fechaHora, tamano } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, Datos, Etiqueta, LineaDeTiempo, type Hito } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { busquedaGuardada, useNavegacionModulo } from '../navegacion.tsx';
import { useNotificar } from '../useNotificar.ts';
import { useManejoErrores, type ErrorMostrado } from '../useManejoErrores.ts';
import CampoDocumento from './CampoDocumento.tsx';
import { adjuntarDocumento, admiteTexto, problemaDeArchivo } from './documento.ts';
import TextoDocumento from './TextoDocumento.tsx';
import { useTextosDocumentos } from './useTextosDocumentos.ts';

interface Props {
  id: number;
  puedeRegistrar: boolean;
  /** Corregir metadatos con historial (matriz: "modificar"). */
  puedeCorregir: boolean;
  /** Anular conservando el registro. Ningún perfil lo tiene en la matriz vigente. */
  puedeAnular: boolean;
  /** Extraer el texto de los documentos y ver su estado (CU-24). */
  puedeExtraerTexto: boolean;
  /** Usuario en sesión, para identificar los avisos asignados a esa persona. */
  usuarioId: number;
  onSesionTerminada: (error: ErrorApi) => void;
}

type Accion =
  'actuacion' | 'respuesta' | 'corregir' | 'anular' | 'seguimiento' | 'adjunto' | 'relacion';

/**
 * Expediente de un oficio (CU-06, CU-07; patrón P2): el historial al centro, los datos y anexos al
 * costado, y cada acción en un panel lateral, una a la vez.
 */
export default function DetalleCorrespondencia({
  id,
  puedeRegistrar,
  puedeCorregir,
  puedeAnular,
  puedeExtraerTexto,
  usuarioId,
  onSesionTerminada,
}: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const notificar = useNotificar();
  const [detalle, setDetalle] = useState<Detalle>();
  const [configuracion, setConfiguracion] = useState<ConfiguracionAdjuntos>();
  const [ocupado, setOcupado] = useState(false);
  const [accion, setAccion] = useState<Accion>();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const { state } = useLocation() as { state: { problema?: string } | null };
  // Lo que falló con un documento después de guardar lo demás (p. ej., al registrar el oficio).
  const [problema, setProblema] = useState(state?.problema);
  const textos = useTextosDocumentos(id, puedeExtraerTexto);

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

  const abrir = (a: Accion) => {
    setError(undefined);
    setAccion(a);
  };
  const cerrar = () => {
    setError(undefined);
    setAccion(undefined);
  };

  /** Ejecuta una operación que devuelve el detalle actualizado; si sale bien, cierra el panel. */
  const operar = useCallback(
    async (accion: () => Promise<Detalle | void>, mensajeExito: string): Promise<boolean> => {
      setError(undefined);
      setOcupado(true);
      try {
        const resultado = await accion();
        setDetalle(resultado ?? (await detalleCorrespondencia(id)));
        setAccion(undefined);
        notificar(mensajeExito);
        return true;
      } catch (e) {
        manejar(e);
        return false;
      } finally {
        setOcupado(false);
      }
    },
    [id, manejar, notificar, setError],
  );

  const migas = [
    { etiqueta: 'Correspondencia', ruta: ruta() + busquedaGuardada('correspondencia') },
  ];

  if (detalle?.id !== id) {
    return (
      <div className="seccion" aria-busy={!error}>
        <EncabezadoPagina titulo={`Oficio N.º ${id}`} migas={migas} />
        {error ? <MensajeError error={error} /> : <p className="nota">Cargando…</p>}
      </div>
    );
  }

  const textoPorAdjunto = new Map(textos.adjuntos.map((a) => [a.adjuntoId, a]));
  const adjuntoPorId = new Map(detalle.adjuntos.map((a) => [a.id, a]));
  const anulado = detalle.anulacion !== null;
  // Un registro anulado se conserva para consulta y no admite más cambios.
  const editable = puedeRegistrar && !anulado;
  const comun = { ocupado, error, onCerrar: cerrar };

  return (
    <div className="seccion">
      <EncabezadoPagina
        migas={migas}
        sobretitulo={
          <>
            N.º interno {detalle.id} ·{' '}
            <Etiqueta tono="info">{ETIQUETA_TIPO[detalle.tipo]}</Etiqueta>
            {anulado && <Etiqueta tono="apagada">Anulado</Etiqueta>}
          </>
        }
        titulo={detalle.asunto ?? 'Sin asunto'}
        descripcion={`Registrado el ${fechaHora(detalle.creadoEn)} por ${detalle.creadoPor.nombreCompleto}`}
        acciones={
          <>
            {editable && (
              <button
                type="button"
                className="boton boton--primario"
                onClick={() => abrir('actuacion')}
              >
                Registrar actuación
              </button>
            )}
            {editable && (
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => abrir('respuesta')}
              >
                Registrar respuesta externa
              </button>
            )}
            {puedeCorregir && !anulado && (
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => abrir('corregir')}
              >
                Corregir datos
              </button>
            )}
            {editable && (
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => ir(`/${detalle.id}/reiterativa`)}
              >
                Registrar reiterativa
              </button>
            )}
            {puedeAnular && !anulado && (
              <button
                type="button"
                className="boton boton--peligro"
                onClick={() => abrir('anular')}
              >
                Anular registro
              </button>
            )}
          </>
        }
      />

      <div className="detalle__avisos">
        {detalle.anulacion && (
          <div className="mensaje mensaje--anulado" role="note">
            <p className="mensaje__titulo">Registro anulado</p>
            <p>
              El {fechaHora(detalle.anulacion.anuladaEn)} por{' '}
              {detalle.anulacion.anuladaPor.nombreCompleto}. Motivo: {detalle.anulacion.motivo}
            </p>
            <p className="nota nota--pequena">
              Se conserva con su historial y sus documentos; no admite más cambios.
            </p>
          </div>
        )}
        {detalle.alertaSeguimiento && (
          <p className="mensaje mensaje--aviso">
            La fecha de seguimiento ({fecha(detalle.fechaSeguimiento)}) se alcanzó y no hay una
            respuesta registrada.
          </p>
        )}
        {detalle.camposMinimosFaltantes.length > 0 && (
          <p className="mensaje mensaje--aviso">
            Datos mínimos incompletos:{' '}
            {detalle.camposMinimosFaltantes
              .map((c) => ETIQUETA_CAMPO[c as CampoCorregible] ?? c)
              .join(', ')}
            . Se pueden completar con una corrección.
          </p>
        )}
        {problema && (
          <p className="mensaje mensaje--aviso" role="alert">
            {problema}
          </p>
        )}
        {!accion && <MensajeError error={error} />}
      </div>

      <div className="detalle__rejilla">
        <section className="tarjeta detalle__principal" aria-labelledby="titulo-historial">
          <h2 id="titulo-historial">Historial</h2>
          <p className="nota nota--pequena">
            Cada actuación, respuesta y corrección queda con quién y cuándo la registró.
          </p>
          <LineaDeTiempo
            hitos={detalle.historial.map((h) =>
              hito(h, adjuntoPorId, detalle.id, (otro) => ruta(`/${otro}`)),
            )}
          />
        </section>

        <aside className="detalle__lateral" aria-label="Datos del oficio">
          <section className="tarjeta" aria-labelledby="titulo-datos">
            <h2 id="titulo-datos">Datos del documento</h2>
            <Datos
              filas={[
                ['Referencia', detalle.referenciaExterna],
                ['Fecha de registro', fechaHora(detalle.creadoEn)],
                ['Fecha del documento', fecha(detalle.fechaDocumento)],
                detalle.tipo === 'RECIBIDA'
                  ? ['Fecha de recepción', fecha(detalle.fechaRecepcion)]
                  : ['Fecha de emisión', fecha(detalle.fechaEmision)],
                ['Origen o remitente', detalle.remitente],
                ['Destino o destinatario', detalle.destinatario],
                ['Unidad relacionada', detalle.unidadRelacionada],
              ]}
            />
            {detalle.resumen && (
              <>
                <h3 className="subtitulo">Resumen</h3>
                <p className="texto-largo">{detalle.resumen}</p>
              </>
            )}
          </section>

          <section className="tarjeta" aria-labelledby="titulo-seguimiento">
            <div className="tarjeta__cabecera">
              <h2 id="titulo-seguimiento">Seguimiento</h2>
              {editable && (
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  onClick={() => abrir('seguimiento')}
                >
                  Cambiar fecha
                </button>
              )}
            </div>
            <Datos
              filas={[
                ['Fecha de seguimiento', fecha(detalle.fechaSeguimiento)],
                [
                  'Respuesta',
                  detalle.respuestaRegistradaEn
                    ? `Registrada el ${fechaHora(detalle.respuestaRegistradaEn)}`
                    : 'Sin respuesta registrada',
                ],
                [
                  'Responsable',
                  detalle.responsable &&
                    (detalle.responsable.id === usuarioId
                      ? 'Usted'
                      : detalle.responsable.nombreCompleto),
                ],
              ]}
            />
          </section>

          <section className="tarjeta" aria-labelledby="titulo-adjuntos">
            <div className="tarjeta__cabecera">
              <h2 id="titulo-adjuntos">Documentos</h2>
              {editable && configuracion?.cargaHabilitada && (
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  onClick={() => abrir('adjunto')}
                >
                  Adjuntar documento
                </button>
              )}
            </div>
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
                    {textoPorAdjunto.has(a.id) && (
                      <TextoDocumento
                        adjunto={textoPorAdjunto.get(a.id)!}
                        puedeExtraer={editable && textos.configuracion?.habilitado === true}
                        ocupado={ocupado}
                        onExtraer={() =>
                          void operar(async () => {
                            await solicitarOcr(detalle.id, a.id);
                            textos.recargar();
                          }, 'Documento enviado a procesar. Puede seguir trabajando mientras termina.')
                        }
                      />
                    )}
                  </li>
                ))}
              </ul>
            )}
            {textos.fallo && detalle.adjuntos.length > 0 && (
              <p className="nota nota--pequena">
                No se pudo consultar el texto de los documentos. Los originales siguen disponibles.
              </p>
            )}
            {editable && configuracion && !configuracion.cargaHabilitada && (
              <p className="nota nota--pequena">
                La carga de documentos está deshabilitada hasta aprobar la retención y los
                respaldos.
              </p>
            )}
          </section>

          <section className="tarjeta" aria-labelledby="titulo-relaciones">
            <div className="tarjeta__cabecera">
              <h2 id="titulo-relaciones">Registros relacionados</h2>
              {editable && (
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  onClick={() => abrir('relacion')}
                >
                  Relacionar
                </button>
              )}
            </div>
            {detalle.relaciones.length === 0 ? (
              <p className="nota">Sin registros relacionados.</p>
            ) : (
              <ul className="relaciones">
                {detalle.relaciones.map((r) => (
                  <li key={r.id}>
                    <span className="nota nota--pequena">{textoRelacion(r.tipo, r.sentido)}</span>
                    <Link to={ruta(`/${r.correspondenciaId}`)}>
                      N.º {r.correspondenciaId} ·{' '}
                      {r.correspondenciaAsunto ?? r.correspondenciaReferencia ?? 'Sin asunto'}
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </aside>
      </div>

      {accion === 'actuacion' && (
        <FormularioActuacion
          {...comun}
          onRegistrar={(descripcion, fechaActuacion) =>
            operar(
              () => registrarActuacion(detalle.id, descripcion, fechaActuacion),
              'Actuación registrada.',
            )
          }
        />
      )}
      {accion === 'respuesta' && (
        <FormularioRespuesta
          {...comun}
          detalle={detalle}
          onRegistrar={(datos) =>
            operar(() => registrarRespuesta(detalle.id, datos), 'Respuesta externa registrada.')
          }
        />
      )}
      {accion === 'corregir' && (
        <FormularioCorreccion
          {...comun}
          detalle={detalle}
          onCorregir={(motivo, cambios) =>
            operar(
              () => corregirCorrespondencia(detalle.id, detalle.version, motivo, cambios),
              'Corrección registrada.',
            )
          }
        />
      )}
      {accion === 'anular' && (
        <FormularioAnulacion
          {...comun}
          onAnular={(motivo) =>
            operar(
              () => anularCorrespondencia(detalle.id, detalle.version, motivo),
              'Registro anulado.',
            )
          }
        />
      )}
      {accion === 'seguimiento' && (
        <FormularioSeguimiento
          {...comun}
          actual={detalle.fechaSeguimiento}
          onGuardar={(nueva) =>
            operar(
              () => actualizarSeguimiento(detalle.id, nueva),
              nueva ? 'Fecha de seguimiento actualizada.' : 'Fecha de seguimiento quitada.',
            )
          }
        />
      )}
      {accion === 'adjunto' && configuracion && (
        <FormularioAdjunto
          {...comun}
          configuracion={configuracion}
          ocr={textos.configuracion}
          onCargar={(archivo, extraer) =>
            operar(async () => {
              setProblema(await adjuntarDocumento(detalle.id, archivo, extraer));
              textos.recargar();
            }, `Documento "${archivo.name}" adjuntado.`)
          }
        />
      )}
      {accion === 'relacion' && (
        <FormularioRelacion
          {...comun}
          onRelacionar={(otroId) =>
            operar(
              () => relacionarCorrespondencia(detalle.id, otroId),
              `Relacionado con el registro N.º ${otroId}.`,
            )
          }
        />
      )}
    </div>
  );
}

const TONO_HITO: Partial<Record<string, Hito['tono']>> = {
  RESPUESTA_EXTERNA: 'exito',
  REITERATIVA_REGISTRADA: 'aviso',
  CORRECCION: 'aviso',
  ANULACION: 'error',
};

function hito(
  h: Actuacion,
  adjuntoPorId: Map<number, { nombreOriginal: string }>,
  detalleId: number,
  rutaOficio: (id: number) => string,
): Hito {
  return {
    id: h.id,
    titulo: h.tipoEtiqueta,
    meta: `${fechaHora(h.registradoEn)} · ${h.registradoPor.nombreCompleto}`,
    tono: TONO_HITO[h.tipo],
    children: (
      <>
        {h.fechaActuacion && (
          <p className="nota nota--pequena">Fecha indicada: {fecha(h.fechaActuacion)}</p>
        )}
        {h.origenExterno && <p>Origen externo: {h.origenExterno}</p>}
        {h.descripcion && (
          <p className="texto-largo">
            {h.tipo === 'CORRECCION' || h.tipo === 'ANULACION' ? 'Motivo: ' : ''}
            {h.descripcion}
          </p>
        )}
        {h.cambios.length > 0 && (
          <ul className="cambios">
            {h.cambios.map((c) => (
              <li key={c.campo}>
                <strong>{c.etiqueta}:</strong> <del>{valorCambio(c.valorAnterior)}</del> →{' '}
                <ins>{valorCambio(c.valorNuevo)}</ins>
              </li>
            ))}
          </ul>
        )}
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
            <a href={urlContenidoAdjunto(detalleId, h.adjuntoId)}>
              {adjuntoPorId.get(h.adjuntoId)?.nombreOriginal ?? `adjunto ${h.adjuntoId}`}
            </a>
          </p>
        )}
        {h.correspondenciaRelacionadaId !== null && (
          <p>
            Registro relacionado:{' '}
            <Link to={rutaOficio(h.correspondenciaRelacionadaId)}>
              N.º {h.correspondenciaRelacionadaId}
            </Link>
          </p>
        )}
      </>
    ),
  };
}

/** Valor de un cambio: fechas ISO en formato local; vacío como "(vacío)". */
function valorCambio(valor: string | null): string {
  if (!valor) return '(vacío)';
  return /^\d{4}-\d{2}-\d{2}$/.test(valor) ? fecha(valor) : valor;
}

function textoRelacion(tipo: string, sentido: string): string {
  if (tipo === 'REITERATIVA_DE') {
    return sentido === 'SALIENTE' ? 'Es reiterativa de' : 'Reiterativa registrada';
  }
  return 'Relacionado con';
}

interface Comun {
  ocupado: boolean;
  error?: ErrorMostrado;
  onCerrar: () => void;
}

const CAMPOS_FECHA: CampoCorregible[] = ['fechaDocumento', 'fechaRecepcion', 'fechaEmision'];

/**
 * Corrección de metadatos con motivo. Solo envía los campos que cambian; no permite vaciar un
 * campo mínimo que tenía valor (la API también lo impide).
 */
function FormularioCorreccion({
  detalle,
  onCorregir,
  ...comun
}: Readonly<
  Comun & {
    detalle: Detalle;
    onCorregir: (
      motivo: string,
      cambios: Partial<Record<CampoCorregible, string | null>>,
    ) => Promise<boolean>;
  }
>) {
  const campos: CampoCorregible[] = [
    'referenciaExterna',
    'asunto',
    'resumen',
    ...(detalle.tipo === 'RECIBIDA' ? (['remitente'] as const) : []),
    'destinatario',
    'unidadRelacionada',
    'fechaDocumento',
    detalle.tipo === 'RECIBIDA' ? 'fechaRecepcion' : 'fechaEmision',
  ];
  const [originales] = useState(
    () =>
      Object.fromEntries(campos.map((c) => [c, (detalle[c] as string | null) ?? ''])) as Record<
        CampoCorregible,
        string
      >,
  );
  const [valores, setValores] = useState(originales);
  const [motivo, setMotivo] = useState('');
  const minimos = CAMPOS_MINIMOS[detalle.tipo];

  const cambios = Object.fromEntries(
    campos
      .filter((c) => valores[c].trim() !== originales[c].trim())
      .map((c) => [c, valores[c].trim() || null]),
  ) as Partial<Record<CampoCorregible, string | null>>;
  const hayCambios = Object.keys(cambios).length > 0;

  return (
    <CajonFormulario
      {...comun}
      titulo="Corregir datos"
      subtitulo="Solo se guardan los campos que cambie. El tipo y la fecha de registro no se corrigen; el valor anterior queda en el historial."
      sucio={hayCambios || motivo !== ''}
      textoEnviar="Guardar corrección"
      habilitado={hayCambios && motivo.trim() !== ''}
      onEnviar={() => void onCorregir(motivo, cambios)}
    >
      {campos.map((c) => (
        <Campo key={c} id={`corr-${c}`} etiqueta={ETIQUETA_CAMPO[c]}>
          {c === 'resumen' ? (
            <textarea
              id={`corr-${c}`}
              rows={3}
              maxLength={4000}
              value={valores[c]}
              onChange={(e) => setValores({ ...valores, [c]: e.target.value })}
            />
          ) : (
            <input
              id={`corr-${c}`}
              type={CAMPOS_FECHA.includes(c) ? 'date' : 'text'}
              maxLength={c === 'asunto' ? 500 : c === 'referenciaExterna' ? 200 : 300}
              // Un campo mínimo que ya tenía valor no puede quedar vacío.
              required={minimos.includes(c) && originales[c] !== ''}
              value={valores[c]}
              onChange={(e) => setValores({ ...valores, [c]: e.target.value })}
            />
          )}
        </Campo>
      ))}
      <Campo id="corr-motivo" etiqueta="Motivo de la corrección">
        <textarea
          id="corr-motivo"
          rows={2}
          maxLength={1000}
          required
          value={motivo}
          onChange={(e) => setMotivo(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function FormularioAnulacion({
  onAnular,
  ...comun
}: Readonly<Comun & { onAnular: (motivo: string) => Promise<boolean> }>) {
  const [motivo, setMotivo] = useState('');
  return (
    <CajonFormulario
      {...comun}
      titulo="Anular registro"
      subtitulo="La anulación conserva el registro, su historial y sus documentos. No se puede revertir."
      sucio={motivo !== ''}
      peligro
      textoEnviar="Anular registro"
      habilitado={motivo.trim() !== ''}
      onEnviar={() => void onAnular(motivo)}
    >
      <Campo id="anular-motivo" etiqueta="Motivo de la anulación">
        <textarea
          id="anular-motivo"
          rows={3}
          maxLength={1000}
          required
          value={motivo}
          onChange={(e) => setMotivo(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function FormularioSeguimiento({
  actual,
  onGuardar,
  ...comun
}: Readonly<
  Comun & { actual: string | null; onGuardar: (fecha: string | null) => Promise<boolean> }
>) {
  const [valor, setValor] = useState(actual ?? '');
  return (
    <CajonFormulario
      {...comun}
      titulo="Fecha de seguimiento"
      subtitulo={`Fecha actual: ${fecha(actual)}. No hay plazo por defecto; si llega la fecha sin respuesta registrada se muestra un aviso interno.`}
      sucio={valor !== (actual ?? '')}
      textoEnviar="Guardar fecha"
      habilitado={valor !== (actual ?? '')}
      onEnviar={() => void onGuardar(valor || null)}
    >
      <Campo id="seguimiento-fecha" etiqueta="Nueva fecha">
        <input
          id="seguimiento-fecha"
          type="date"
          value={valor}
          onChange={(e) => setValor(e.target.value)}
        />
      </Campo>
      {actual && (
        <button
          type="button"
          className="boton boton--secundario boton--pequeno"
          disabled={comun.ocupado}
          onClick={() => void onGuardar(null)}
        >
          Quitar fecha
        </button>
      )}
    </CajonFormulario>
  );
}

function FormularioAdjunto({
  configuracion,
  ocr,
  onCargar,
  ...comun
}: Readonly<
  Comun & {
    configuracion: ConfiguracionAdjuntos;
    ocr?: ConfiguracionOcr;
    onCargar: (archivo: File, extraerTexto: boolean) => Promise<boolean>;
  }
>) {
  const [archivo, setArchivo] = useState<File>();
  const [extraer, setExtraer] = useState(false);
  const conTexto =
    extraer && archivo !== undefined && ocr?.habilitado === true && admiteTexto(archivo, ocr);

  return (
    <CajonFormulario
      {...comun}
      titulo="Adjuntar documento"
      etiqueta="Carga de documento"
      sucio={archivo !== undefined}
      textoEnviar="Subir documento"
      habilitado={archivo !== undefined && !problemaDeArchivo(archivo, configuracion)}
      onEnviar={() => archivo && void onCargar(archivo, conTexto)}
    >
      <CampoDocumento
        id="adjunto-archivo"
        configuracion={configuracion}
        ocr={ocr}
        archivo={archivo}
        onArchivo={setArchivo}
        extraer={extraer}
        onExtraer={setExtraer}
      />
    </CajonFormulario>
  );
}

function FormularioRelacion({
  onRelacionar,
  ...comun
}: Readonly<Comun & { onRelacionar: (id: number) => Promise<boolean> }>) {
  const [valor, setValor] = useState('');
  return (
    <CajonFormulario
      {...comun}
      titulo="Relacionar registro"
      sucio={valor !== ''}
      textoEnviar="Relacionar"
      onEnviar={() => void onRelacionar(Number(valor))}
    >
      <Campo id="relacion-id" etiqueta="Relacionar con el N.º interno">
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
      </Campo>
    </CajonFormulario>
  );
}

function FormularioActuacion({
  onRegistrar,
  ...comun
}: Readonly<Comun & { onRegistrar: (descripcion: string, fecha?: string) => Promise<boolean> }>) {
  const [descripcion, setDescripcion] = useState('');
  const [fechaIndicada, setFechaIndicada] = useState('');
  return (
    <CajonFormulario
      {...comun}
      titulo="Registrar actuación"
      etiqueta="Nueva actuación"
      sucio={descripcion !== '' || fechaIndicada !== ''}
      textoEnviar="Registrar actuación"
      onEnviar={() => void onRegistrar(descripcion, fechaIndicada || undefined)}
    >
      <Campo id="actuacion-descripcion" etiqueta="Descripción">
        <textarea
          id="actuacion-descripcion"
          rows={4}
          maxLength={4000}
          required
          value={descripcion}
          onChange={(e) => setDescripcion(e.target.value)}
        />
      </Campo>
      <Campo id="actuacion-fecha" etiqueta="Fecha de la actuación" opcional>
        <input
          id="actuacion-fecha"
          type="date"
          value={fechaIndicada}
          onChange={(e) => setFechaIndicada(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function FormularioRespuesta({
  detalle,
  onRegistrar,
  ...comun
}: Readonly<
  Comun & {
    detalle: Detalle;
    onRegistrar: (datos: {
      origenExterno: string;
      descripcion?: string;
      fechaRespuesta?: string;
      adjuntoEvidenciaId?: number;
      correspondenciaRespuestaId?: number;
    }) => Promise<boolean>;
  }
>) {
  const [origen, setOrigen] = useState('');
  const [descripcion, setDescripcion] = useState('');
  const [fechaIndicada, setFechaIndicada] = useState('');
  const [evidencia, setEvidencia] = useState('');
  const [respuestaId, setRespuestaId] = useState('');
  const sucio = [origen, descripcion, fechaIndicada, evidencia, respuestaId].some((v) => v !== '');

  return (
    <CajonFormulario
      {...comun}
      titulo="Registrar respuesta externa"
      etiqueta="Nueva respuesta externa"
      subtitulo="La respuesta de otra unidad es un dato externo; no equivale a una decisión interna."
      sucio={sucio}
      textoEnviar="Registrar respuesta"
      onEnviar={() =>
        void onRegistrar({
          origenExterno: origen,
          descripcion: descripcion || undefined,
          fechaRespuesta: fechaIndicada || undefined,
          adjuntoEvidenciaId: evidencia ? Number(evidencia) : undefined,
          correspondenciaRespuestaId: respuestaId ? Number(respuestaId) : undefined,
        })
      }
    >
      <Campo id="respuesta-origen" etiqueta="Origen (unidad que responde)">
        <input
          id="respuesta-origen"
          required
          maxLength={300}
          value={origen}
          onChange={(e) => setOrigen(e.target.value)}
        />
      </Campo>
      <Campo id="actuacion-descripcion" etiqueta="Descripción" opcional>
        <textarea
          id="actuacion-descripcion"
          rows={3}
          maxLength={4000}
          value={descripcion}
          onChange={(e) => setDescripcion(e.target.value)}
        />
      </Campo>
      <Campo id="actuacion-fecha" etiqueta="Fecha de la respuesta" opcional>
        <input
          id="actuacion-fecha"
          type="date"
          value={fechaIndicada}
          onChange={(e) => setFechaIndicada(e.target.value)}
        />
      </Campo>
      {detalle.adjuntos.length === 0 ? (
        <p className="nota nota--pequena">
          Evidencia: el oficio no tiene documentos adjuntos. Adjunte primero el documento si quiere
          usarlo como evidencia.
        </p>
      ) : (
        <Campo id="respuesta-evidencia" etiqueta="Evidencia (adjunto)" opcional>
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
        </Campo>
      )}
      <Campo id="respuesta-registro" etiqueta="N.º interno de la respuesta recibida" opcional>
        <input
          id="respuesta-registro"
          type="number"
          min={1}
          step={1}
          inputMode="numeric"
          value={respuestaId}
          onChange={(e) => setRespuestaId(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}
