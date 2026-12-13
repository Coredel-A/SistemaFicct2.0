import { useCallback, useEffect, useState, type ReactNode } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import { configuracionAdjuntos, type ConfiguracionAdjuntos } from '../../api/correspondencia.ts';
import {
  anularSolicitud,
  corregirSolicitud,
  detalleSolicitud,
  finalizarSolicitud,
  iniciarRevision,
  registrarDerivacion,
  registrarDeterminacion,
  registrarNota,
  registrarRespuestaExterna,
  urlAdjuntoSolicitud,
  verificarRequisitos,
  type DetalleSolicitud as Detalle,
} from '../../api/solicitudes.ts';
import { fecha, fechaHora, tamano } from '../../formato.ts';
import { Datos, Etiqueta, LineaDeTiempo } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { busquedaGuardada, useNavegacionModulo } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import {
  FormularioActuacion,
  FormularioAnulacion,
  FormularioCierre,
  FormularioDerivacion,
  FormularioDeterminacion,
  FormularioDocumentos,
  FormularioRequisitos,
  FormularioRespuesta,
} from './AccionesSolicitud.tsx';
import { subirDocumentos } from './documentos.ts';
import FormularioCorreccion from './FormularioCorreccion.tsx';
import { hitoDe } from './hitoDe.tsx';
import {
  AUTORIDAD,
  LISTA_SOLICITUDES,
  LISTA_TEMPORADAS,
  listaDeTemporada,
  listaMaterias,
  REQUISITO,
  SITUACION,
  textoFaltantes,
} from './textos.ts';

interface Props {
  id: number;
  puedeRegistrar: boolean;
  puedeCorregir: boolean;
  puedeAnular: boolean;
  puedeDeterminar: boolean;
  puedeRevisar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

type Accion =
  | 'actuacion'
  | 'derivacion'
  | 'respuesta'
  | 'requisitos'
  | 'determinacion'
  | 'corregir'
  | 'anular'
  | 'finalizar'
  | 'documentos';

/**
 * Expediente de una solicitud (CU-10, CU-11, CU-12, CU-34; patrón P2): requisitos e historial al
 * centro; lo resuelto, los datos y los documentos al costado. Cada acción, en un panel lateral.
 */
export default function DetalleSolicitud({
  id,
  puedeRegistrar,
  puedeCorregir,
  puedeAnular,
  puedeDeterminar,
  puedeRevisar,
  onSesionTerminada,
}: Readonly<Props>) {
  const { ruta } = useNavegacionModulo();
  const notificar = useNotificar();
  const [detalle, setDetalle] = useState<Detalle>();
  const [configuracion, setConfiguracion] = useState<ConfiguracionAdjuntos>();
  const [accion, setAccion] = useState<Accion>();
  const [ocupado, setOcupado] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    detalleSolicitud(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    // Sin esta configuración solo falta la carga de documentos.
    configuracionAdjuntos()
      .then((c) => vigente && setConfiguracion(c))
      .catch(() => {});
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const mostrar = (a?: Accion) => {
    setError(undefined);
    setAccion(a);
  };

  const operar = useCallback(
    async (operacion: () => Promise<Detalle | void>, mensaje: string) => {
      setError(undefined);
      setOcupado(true);
      try {
        const resultado = await operacion();
        setDetalle(resultado ?? (await detalleSolicitud(id)));
        setAccion(undefined);
        notificar(mensaje);
      } catch (e) {
        manejar(e);
      } finally {
        setOcupado(false);
      }
    },
    [id, manejar, notificar, setError],
  );

  async function adjuntar(archivos: File[]) {
    setError(undefined);
    setOcupado(true);
    try {
      const fallos = await subirDocumentos(id, archivos);
      setDetalle(await detalleSolicitud(id));
      setAccion(undefined);
      if (fallos.length > 0) {
        setError({ mensaje: 'No se pudieron guardar estos documentos:', detalles: fallos });
      } else {
        notificar(archivos.length === 1 ? 'Documento adjuntado.' : 'Documentos adjuntados.');
      }
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(false);
    }
  }

  // Vuelve a la temporada de la que vino; las anteriores a las temporadas, a la lista general.
  const temporadaId = detalle?.temporadaId;
  const migas = temporadaId
    ? [
        { etiqueta: 'Temporadas', ruta: ruta() + busquedaGuardada(LISTA_TEMPORADAS) },
        {
          etiqueta: `${detalle.tipoTramite.nombre} ${detalle.periodo}`,
          ruta:
            ruta(`/temporadas/${temporadaId}`) + busquedaGuardada(listaDeTemporada(temporadaId)),
        },
      ]
    : [
        {
          etiqueta: 'Todas las solicitudes',
          ruta: ruta('/todas') + busquedaGuardada(LISTA_SOLICITUDES),
        },
      ];
  if (!detalle) {
    return (
      <div className="seccion" aria-busy={!error}>
        <EncabezadoPagina titulo={`Solicitud N.º ${id}`} migas={migas} />
        {error ? <MensajeError error={error} /> : <p className="nota">Cargando…</p>}
      </div>
    );
  }

  const { tipoTramite, anulacion, limiteMaterias, requisitos, recepcion } = detalle;
  const registra = puedeRegistrar && !anulacion;
  const { situacion } = detalle;
  const finalizada = situacion === 'FINALIZADA';
  const determina = puedeDeterminar && !anulacion && !finalizada;
  const revisa = puedeRevisar && (situacion === 'RECIBIDA' || situacion === 'OBSERVADA');
  const finaliza = puedeRevisar && (situacion === 'APROBADA' || situacion === 'RECHAZADA');
  // La acción que toca según la situación es la principal.
  const principal = revisa
    ? 'revision'
    : finaliza
      ? 'finalizar'
      : determina
        ? 'determinacion'
        : 'actuacion';
  const estilo = (a: typeof principal) =>
    a === principal ? 'boton--primario' : 'boton--secundario';
  const verificado = new Map(detalle.verificaciones.map((v) => [v.requisitoId, v.situacion]));
  const faltantes = detalle.verificaciones.filter((v) => v.situacion === 'FALTA').length;
  const [determinacion, ...anteriores] = detalle.determinaciones;
  const comun = { ocupado, error, onCerrar: () => mostrar() };
  const boton = (a: Accion, texto: string, clase = 'boton--secundario') => (
    <button type="button" className={`boton ${clase}`} onClick={() => mostrar(a)}>
      {texto}
    </button>
  );
  const chico = 'boton--secundario boton--pequeno';
  const datos: [string, ReactNode][] = [
    ['Registro universitario', detalle.estudianteRegistro],
    ['PPA', detalle.ppa],
  ];
  if (tipoTramite.pideProcedencia) datos.push(['Procedencia', detalle.procedencia]);
  if (tipoTramite.casoEspecial) datos.push(['Materias', listaMaterias(detalle.materias)]);
  datos.push(
    ['Lo solicitado', detalle.descripcion],
    ['Registrada', `${fechaHora(detalle.creadoEn)} · ${detalle.creadoPor.nombreCompleto}`],
  );

  return (
    <div className="seccion">
      <EncabezadoPagina
        migas={migas}
        sobretitulo={
          <>
            Solicitud N.º {detalle.id} · {tipoTramite.nombre}{' '}
            <Etiqueta tono={SITUACION[detalle.situacion].tono}>
              {SITUACION[detalle.situacion].texto}
            </Etiqueta>
          </>
        }
        titulo={detalle.estudianteNombre}
        descripcion={`Recibida el ${fecha(detalle.fechaRecepcion)} para el periodo ${detalle.periodo}`}
        acciones={
          <>
            {revisa && (
              <button
                type="button"
                className={`boton ${estilo('revision')}`}
                disabled={ocupado}
                onClick={() => void operar(() => iniciarRevision(id), 'Solicitud en revisión.')}
              >
                Pasar a revisión
              </button>
            )}
            {finaliza && boton('finalizar', 'Finalizar trámite', estilo('finalizar'))}
            {determina && boton('determinacion', 'Registrar resultado', estilo('determinacion'))}
            {registra && boton('actuacion', 'Registrar actuación', estilo('actuacion'))}
            {registra && boton('derivacion', 'Registrar derivación')}
            {registra && boton('respuesta', 'Registrar respuesta externa')}
            {puedeAnular && !anulacion && boton('anular', 'Anular', 'boton--peligro')}
          </>
        }
      />

      <div className="detalle__avisos">
        {anulacion && (
          <div className="mensaje mensaje--anulado" role="note">
            <p className="mensaje__titulo">Solicitud anulada</p>
            <p>
              El {fechaHora(anulacion.anuladaEn)} por {anulacion.anuladaPor.nombreCompleto}. Motivo:{' '}
              {anulacion.motivo}
            </p>
          </div>
        )}
        {!anulacion && recepcion?.fueraDeFecha && (
          <p className="mensaje mensaje--aviso">
            Recibida fuera de fecha: la recepción va del {fecha(recepcion.desde)} al{' '}
            {fecha(recepcion.hasta)}.
          </p>
        )}
        {!anulacion && limiteMaterias?.supera && (
          <p className="mensaje mensaje--aviso">
            Pide {limiteMaterias.materiasSolicitadas} materias y el límite provisional era{' '}
            {limiteMaterias.valor}. No es un rechazo: lo resuelven las autoridades.
          </p>
        )}
        {!accion && <MensajeError error={error} />}
      </div>

      <div className="detalle__rejilla">
        <div className="detalle__principal">
          <section className="tarjeta" aria-labelledby="titulo-requisitos">
            <div className="tarjeta__cabecera">
              <h2 id="titulo-requisitos">Requisitos</h2>
              {registra && requisitos && boton('requisitos', 'Verificar requisitos', chico)}
            </div>
            {requisitos ? (
              <>
                <p className="nota nota--pequena">
                  {faltantes > 0 && `${textoFaltantes(faltantes)}. `}
                  Lista {requisitos.numero} del trámite, vigente desde el{' '}
                  {fecha(requisitos.vigenteDesde)}.
                </p>
                <ul className="requisitos">
                  {requisitos.requisitos.map((r) => {
                    const situacion = verificado.get(r.id);
                    return (
                      <li key={r.id}>
                        <span>{r.descripcion}</span>
                        <Etiqueta tono={situacion ? REQUISITO[situacion].tono : 'neutra'}>
                          {situacion ? REQUISITO[situacion].texto : 'Sin verificar'}
                        </Etiqueta>
                      </li>
                    );
                  })}
                </ul>
              </>
            ) : (
              <p className="nota">
                No había una lista de requisitos vigente cuando se recibió esta solicitud.
              </p>
            )}
          </section>

          <section className="tarjeta" aria-labelledby="titulo-historial">
            <div className="tarjeta__cabecera">
              <h2 id="titulo-historial">Historial</h2>
            </div>
            <LineaDeTiempo hitos={detalle.historial.map((h) => hitoDe(h, detalle))} />
          </section>
        </div>

        <aside className="detalle__lateral" aria-label="Datos de la solicitud">
          <section className="tarjeta" aria-labelledby="titulo-determinacion">
            <h2 id="titulo-determinacion">Resultado</h2>
            {determinacion ? (
              <>
                <Datos
                  filas={[
                    [
                      'Resultado',
                      <Etiqueta key="r" tono={SITUACION[determinacion.resultado].tono}>
                        {SITUACION[determinacion.resultado].texto}
                      </Etiqueta>,
                    ],
                    ['Fecha', fecha(determinacion.fecha)],
                    ['Autoridades', determinacion.autoridades.map((a) => AUTORIDAD[a]).join(', ')],
                    ['Motivo', determinacion.motivo],
                  ]}
                />
                {anteriores.length > 0 && (
                  <p className="nota nota--pequena">Las anteriores están en el historial.</p>
                )}
              </>
            ) : (
              <p className="nota">Las autoridades todavía no resolvieron esta solicitud.</p>
            )}
          </section>

          <section className="tarjeta" aria-labelledby="titulo-datos">
            <div className="tarjeta__cabecera">
              <h2 id="titulo-datos">Datos</h2>
              {puedeCorregir && !anulacion && boton('corregir', 'Corregir datos', chico)}
            </div>
            <Datos filas={datos} />
          </section>

          <section className="tarjeta" aria-labelledby="titulo-documentos">
            <div className="tarjeta__cabecera">
              <h2 id="titulo-documentos">Documentos</h2>
              {registra &&
                configuracion?.cargaHabilitada &&
                boton('documentos', 'Adjuntar documentos', chico)}
            </div>
            {detalle.adjuntos.length === 0 ? (
              <p className="nota">Sin documentos adjuntos.</p>
            ) : (
              <ul className="adjuntos">
                {detalle.adjuntos.map((a) => (
                  <li key={a.id}>
                    <a href={urlAdjuntoSolicitud(detalle.id, a.id)}>{a.nombreOriginal}</a>
                    <span className="nota nota--pequena">
                      {a.formato} · {tamano(a.tamanoBytes)} · {fechaHora(a.cargadoEn)} ·{' '}
                      {a.cargadoPor.nombreCompleto}
                    </span>
                  </li>
                ))}
              </ul>
            )}
            {registra && configuracion && !configuracion.cargaHabilitada && (
              <p className="nota nota--pequena">
                La carga de documentos está deshabilitada hasta aprobar la retención y los
                respaldos.
              </p>
            )}
          </section>
        </aside>
      </div>

      {accion === 'actuacion' && (
        <FormularioActuacion
          {...comun}
          onEnviar={(d) =>
            void operar(
              () => registrarNota(id, d.tipo, d.descripcion, d.fechaEvento),
              'Actuación registrada.',
            )
          }
        />
      )}
      {accion === 'derivacion' && (
        <FormularioDerivacion
          {...comun}
          detalle={detalle}
          onEnviar={(d) => void operar(() => registrarDerivacion(id, d), 'Derivación registrada.')}
        />
      )}
      {accion === 'respuesta' && (
        <FormularioRespuesta
          {...comun}
          detalle={detalle}
          onEnviar={(d) =>
            void operar(() => registrarRespuestaExterna(id, d), 'Respuesta externa registrada.')
          }
        />
      )}
      {accion === 'requisitos' && requisitos && (
        <FormularioRequisitos
          {...comun}
          detalle={detalle}
          requisitos={requisitos.requisitos}
          onEnviar={(r, observacion) =>
            void operar(() => verificarRequisitos(id, r, observacion), 'Requisitos guardados.')
          }
        />
      )}
      {accion === 'determinacion' && (
        <FormularioDeterminacion
          {...comun}
          detalle={detalle}
          onEnviar={(d) =>
            void operar(() => registrarDeterminacion(id, d), 'Resultado registrado.')
          }
        />
      )}
      {accion === 'corregir' && (
        <FormularioCorreccion
          {...comun}
          detalle={detalle}
          onEnviar={(d) => void operar(() => corregirSolicitud(id, d), 'Corrección registrada.')}
        />
      )}
      {accion === 'anular' && (
        <FormularioAnulacion
          {...comun}
          onEnviar={(motivo) =>
            void operar(() => anularSolicitud(id, detalle.version, motivo), 'Solicitud anulada.')
          }
        />
      )}
      {accion === 'finalizar' && (
        <FormularioCierre
          {...comun}
          onEnviar={(d) => void operar(() => finalizarSolicitud(id, d), 'Trámite finalizado.')}
        />
      )}
      {accion === 'documentos' && configuracion && (
        <FormularioDocumentos
          {...comun}
          configuracion={configuracion}
          onEnviar={(archivos) => void adjuntar(archivos)}
        />
      )}
    </div>
  );
}
