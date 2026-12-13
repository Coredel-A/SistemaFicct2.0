import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  corregirTexto,
  detalleOcr,
  enProceso,
  ETIQUETA_ESTADO_OCR,
  solicitarOcr,
  TONO_ESTADO_OCR,
  validarTexto,
  type DetalleOcr,
} from '../../api/ocr.ts';
import { fechaHora } from '../../formato.ts';
import { Campo, Datos, Etiqueta, LineaDeTiempo } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { busquedaGuardada, useAvisoCambios, useNavegacionModulo } from '../navegacion.tsx';
import useConfirmacion from '../useConfirmacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import VisorOriginal from './VisorOriginal.tsx';

/** Cada cuánto se consulta un documento en proceso (sin bloquear la pantalla, RNF-15). */
const INTERVALO_MS = 3000;

const CONFIANZA = new Intl.NumberFormat('es-BO', { maximumFractionDigits: 2 });

/**
 * Revisión asistida (patrón P6, CU-25): original y texto lado a lado, segmentos con menor
 * confianza informada por el motor (sin umbral aprobado), corrección como versión nueva y
 * validación humana con confirmación.
 */
export default function RevisionTexto({
  id,
  puedeRevisar,
  onSesionTerminada,
}: Readonly<{
  id: number;
  puedeRevisar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const { ruta, ir } = useNavegacionModulo();
  const notificar = useNotificar();
  const { confirmar, elemento: confirmacion } = useConfirmacion();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const [detalle, setDetalle] = useState<DetalleOcr>();
  const [borrador, setBorrador] = useState('');
  const [ocupado, setOcupado] = useState<'corregir' | 'validar' | 'reprocesar'>();

  const aplicar = useCallback((d: DetalleOcr) => {
    setDetalle(d);
    setBorrador(d.texto ?? '');
  }, []);

  useEffect(() => {
    let vigente = true;
    detalleOcr(id)
      .then((d) => vigente && aplicar(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, aplicar, manejar]);

  // En proceso: se consulta periódicamente; se puede salir de la pantalla en cualquier momento.
  const procesando = detalle !== undefined && enProceso(detalle.resumen.estado);
  useEffect(() => {
    if (!procesando) return;
    const temporizador = window.setTimeout(() => {
      detalleOcr(id).then(aplicar).catch(manejar);
    }, INTERVALO_MS);
    return () => window.clearTimeout(temporizador);
  }, [procesando, detalle, id, aplicar, manejar]);

  const editable = puedeRevisar && detalle?.resumen.estado === 'EXTRAIDO';
  const sucio = editable && detalle !== undefined && borrador !== (detalle.texto ?? '');
  const { aviso, liberar } = useAvisoCambios(sucio);

  const migas = [
    { etiqueta: 'Correspondencia', ruta: ruta() + busquedaGuardada('correspondencia') },
    { etiqueta: 'Textos de documentos', ruta: ruta('/textos') + busquedaGuardada('ocr') },
  ];

  if (!detalle) {
    return (
      <div className="seccion">
        <EncabezadoPagina titulo="Texto del documento" migas={migas} />
        <MensajeError error={error} />
        {!error && (
          <p className="cargando" role="status">
            <span className="indicador-carga" aria-hidden="true" /> Cargando…
          </p>
        )}
      </div>
    );
  }

  const { resumen } = detalle;
  const versionActual = detalle.versionActual ?? 0;

  async function corregir() {
    setOcupado('corregir');
    setError(undefined);
    try {
      aplicar(await corregirTexto(id, versionActual, borrador));
      notificar(`Corrección registrada como versión ${versionActual + 1}.`);
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(undefined);
    }
  }

  async function validar() {
    const si = await confirmar({
      titulo: 'Validar el texto',
      texto: (
        <>
          Confirma que la versión {versionActual} corresponde al documento original. Después de
          validarla, el texto aparecerá en la búsqueda de Correspondencia y ya no se podrá corregir.
        </>
      ),
      confirmar: 'Validar texto',
    });
    if (!si) return;
    setOcupado('validar');
    setError(undefined);
    try {
      aplicar(await validarTexto(id, versionActual));
      notificar('Texto validado. Ya se puede encontrar al buscar en Correspondencia.');
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(undefined);
    }
  }

  async function reprocesar() {
    setOcupado('reprocesar');
    setError(undefined);
    try {
      const nuevo = await solicitarOcr(resumen.correspondenciaId, resumen.adjuntoId);
      notificar('Documento enviado a procesar nuevamente.');
      liberar();
      ir(`/textos/${nuevo.id}`);
    } catch (e) {
      manejar(e);
      setOcupado(undefined);
    }
  }

  const acciones = (
    <>
      {editable && (
        <button
          type="button"
          className="boton boton--primario"
          disabled={sucio || ocupado !== undefined}
          aria-describedby={sucio ? 'razon-validar' : undefined}
          onClick={() => void validar()}
        >
          {ocupado === 'validar' && <span className="indicador-carga" aria-hidden="true" />}
          Validar texto
        </button>
      )}
      {detalle.puedeReprocesar && (
        <button
          type="button"
          className="boton boton--primario"
          disabled={ocupado !== undefined}
          onClick={() => void reprocesar()}
        >
          {ocupado === 'reprocesar' && <span className="indicador-carga" aria-hidden="true" />}
          Volver a procesar
        </button>
      )}
    </>
  );

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo={resumen.documento}
        migas={migas}
        sobretitulo={
          <Etiqueta tono={TONO_ESTADO_OCR[resumen.estado]}>
            {ETIQUETA_ESTADO_OCR[resumen.estado]}
          </Etiqueta>
        }
        descripcion={
          <>
            Adjunto del oficio{' '}
            <Link to={ruta(`/${resumen.correspondenciaId}`)}>
              {resumen.correspondenciaAsunto ??
                resumen.correspondenciaReferencia ??
                `Oficio ${resumen.correspondenciaId}`}
            </Link>
          </>
        }
        acciones={acciones}
      />

      {resumen.estado !== 'VALIDADO' && (
        <p className="nota">
          Resultado automático de OCR: no es información confirmada hasta que una persona lo valida.
        </p>
      )}
      {sucio && (
        <p id="razon-validar" className="mensaje mensaje--aviso">
          Hay cambios sin registrar. Registre la corrección o deshaga los cambios antes de validar.
        </p>
      )}
      <MensajeError error={error} />

      {procesando && (
        <div className="mensaje mensaje--info" role="status">
          <p className="cargando">
            <span className="indicador-carga" aria-hidden="true" />
            <span>
              El documento se está procesando. Puede salir de esta pantalla; el resultado quedará en
              el oficio.
            </span>
          </p>
        </div>
      )}
      {resumen.estado === 'FALLIDO' && (
        <div className="mensaje mensaje--error" role="alert">
          <p className="mensaje__titulo">No se pudo extraer el texto</p>
          <p>{detalle.mensajeError}</p>
          <p>
            El oficio y su documento original siguen disponibles para la gestión manual.
            {!detalle.puedeReprocesar && ' Este documento ya tiene un procesamiento más reciente.'}
          </p>
        </div>
      )}
      {resumen.estado === 'VALIDADO' && (
        <div className="mensaje mensaje--exito">
          <p>
            Validado por {detalle.validadoPor?.nombreCompleto} el {fechaHora(detalle.validadoEn)}.
            El texto se puede encontrar al buscar en <Link to={ruta()}>Correspondencia</Link>.
          </p>
        </div>
      )}

      <div className="revision-ocr">
        <VisorOriginal
          correspondenciaId={resumen.correspondenciaId}
          adjuntoId={resumen.adjuntoId}
          nombre={resumen.documento}
          formato={resumen.formato}
        />

        <section className="tarjeta" aria-labelledby="titulo-texto">
          <div className="tarjeta__cabecera">
            <h2 id="titulo-texto">Texto extraído</h2>
            {detalle.versionActual !== null && (
              <span className="nota nota--pequena">Versión {detalle.versionActual}</span>
            )}
          </div>
          {detalle.texto === null ? (
            <p className="nota">
              {procesando ? 'El texto aparecerá al terminar el procesamiento.' : 'Sin texto.'}
            </p>
          ) : editable ? (
            <form
              className="formulario"
              aria-label="Corregir el texto"
              onSubmit={(e) => {
                e.preventDefault();
                void corregir();
              }}
            >
              <Campo
                id="ocr-texto"
                etiqueta="Texto"
                ayuda="Compare con el original y corrija lo necesario. Cada corrección se guarda como una versión nueva."
                completo
              >
                <textarea
                  id="ocr-texto"
                  className="revision-ocr__texto"
                  value={borrador}
                  aria-describedby="ocr-texto-ayuda"
                  onChange={(e) => setBorrador(e.target.value)}
                />
              </Campo>
              <div className="formulario__acciones">
                <button
                  type="submit"
                  className="boton boton--secundario"
                  disabled={!sucio || ocupado !== undefined}
                >
                  {ocupado === 'corregir' && (
                    <span className="indicador-carga" aria-hidden="true" />
                  )}
                  Registrar corrección
                </button>
                {sucio && (
                  <button
                    type="button"
                    className="boton boton--claro-fondo"
                    onClick={() => setBorrador(detalle.texto ?? '')}
                  >
                    Deshacer cambios
                  </button>
                )}
              </div>
            </form>
          ) : (
            <p className="texto-largo revision-ocr__lectura" tabIndex={0}>
              {detalle.texto}
            </p>
          )}
        </section>
      </div>

      <div className="detalle__rejilla">
        {detalle.versionActual !== null && (
          <section className="tarjeta" aria-labelledby="titulo-segmentos">
            <div className="tarjeta__cabecera">
              <h2 id="titulo-segmentos">Líneas con menor confianza</h2>
            </div>
            <p className="nota">
              Confianza tal como la informa el motor (0 a 100), de menor a mayor. No hay un umbral
              aprobado: úsela solo como orientación para revisar.
              {detalle.totalSegmentos > detalle.segmentosMenorConfianza.length &&
                ` Se muestran ${detalle.segmentosMenorConfianza.length} de ${detalle.totalSegmentos} líneas.`}
            </p>
            {detalle.segmentosMenorConfianza.length === 0 ? (
              <p className="nota">Sin líneas informadas por el motor.</p>
            ) : (
              <div className="tabla-desplazable" tabIndex={0} role="region" aria-label="Líneas">
                <table className="tabla-compacta">
                  <thead>
                    <tr>
                      <th scope="col" className="tabla__numero">
                        Página
                      </th>
                      <th scope="col">Línea reconocida</th>
                      <th scope="col" className="tabla__numero">
                        Confianza
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {detalle.segmentosMenorConfianza.map((s) => (
                      <tr key={`${s.pagina}-${s.orden}`}>
                        <td className="tabla__numero" data-etiqueta="Página">
                          {s.pagina}
                        </td>
                        <td data-etiqueta="Línea reconocida">{s.texto}</td>
                        <td className="tabla__numero" data-etiqueta="Confianza">
                          {s.confianza === null ? 'Sin dato' : CONFIANZA.format(s.confianza)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        )}

        <aside className="detalle__lateral">
          <section className="tarjeta" aria-labelledby="titulo-procesamiento">
            <h2 id="titulo-procesamiento">Procesamiento</h2>
            <Datos
              filas={[
                [
                  'Solicitado',
                  `${fechaHora(resumen.solicitadoEn)} · ${resumen.solicitadoPor.nombreCompleto}`,
                ],
                ['Terminado', fechaHora(detalle.finalizadoEn)],
                ['Páginas', detalle.paginas],
                ['Motor', detalle.motor],
              ]}
            />
          </section>
          {detalle.versiones.length > 0 && (
            <section className="tarjeta" aria-labelledby="titulo-versiones">
              <h2 id="titulo-versiones">Versiones del texto</h2>
              <LineaDeTiempo
                hitos={[...detalle.versiones].reverse().map((v) => ({
                  id: v.numero,
                  titulo:
                    v.origen === 'MOTOR'
                      ? `Versión ${v.numero}: extracción automática`
                      : `Versión ${v.numero}: corrección`,
                  meta: `${fechaHora(v.registradoEn)} · ${v.registradoPor?.nombreCompleto ?? 'Proceso automático'}`,
                  tono: v.origen === 'MOTOR' ? 'neutra' : undefined,
                }))}
              />
            </section>
          )}
        </aside>
      </div>
      {confirmacion}
      {aviso}
    </div>
  );
}
