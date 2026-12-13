import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import type { Pagina } from '../../api/paginacion.ts';
import {
  cambiarFechas,
  detalleSolicitud,
  detalleTemporada,
  registrarDeterminacion,
  revisarTemporada,
  rutaDocumentoTemporada,
  solicitudesDeTemporada,
  type DetalleSolicitud,
  type DetalleTemporada as Detalle,
  type FilaTemporada,
  type SituacionSolicitud,
} from '../../api/solicitudes.ts';
import { fecha, fechaHora } from '../../formato.ts';
import {
  BarraFiltros,
  Campo,
  EstadoVacio,
  Etiqueta,
  LineaDeTiempo,
  type FiltroAplicado,
} from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { busquedaGuardada, useFiltrosUrl, useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos, { type Columna } from '../TablaDatos.tsx';
import useConfirmacion from '../useConfirmacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import { FormularioDeterminacion, type DatosDeterminacion } from './AccionesSolicitud.tsx';
import { FormularioFechas } from './FormulariosTemporada.tsx';
import {
  CLASE_FECHAS,
  ESTADO_TEMPORADA,
  LISTA_TEMPORADAS,
  listaDeTemporada,
  listaMaterias,
  SITUACION,
} from './textos.ts';

interface Props {
  id: number;
  puedeRegistrar: boolean;
  puedeAdministrar: boolean;
  puedeRevisar: boolean;
  puedeDeterminar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const ORDEN: Record<string, string> = {
  PPA_DESCENDENTE: 'PPA más alto',
  PPA_ASCENDENTE: 'PPA más bajo',
  FECHA_RECEPCION: 'Fecha de recepción',
};
const REQUISITOS: Record<string, string> = {
  COMPLETOS: 'Completos',
  INCOMPLETOS: 'Con faltantes o sin verificar',
};
const INICIAL = {
  texto: '',
  situacion: '',
  requisitos: '',
  orden: 'PPA_DESCENDENTE',
  pagina: '0',
};
type Filtro = typeof INICIAL;

/**
 * Una temporada (CU-09, CU-11, CU-13, CU-34; patrón P1): sus fechas y la lista de solicitudes
 * recibidas. El orden por PPA es una ayuda para la revisión; resuelven las autoridades.
 */
export default function DetalleTemporada({
  id,
  puedeRegistrar,
  puedeAdministrar,
  puedeRevisar,
  puedeDeterminar,
  onSesionTerminada,
}: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const notificar = useNotificar();
  const { confirmar, elemento: confirmacion } = useConfirmacion();
  const [filtro, actualizar] = useFiltrosUrl(listaDeTemporada(id), INICIAL);
  const [escrito, setEscrito] = useState<{ clave: string; valores: Filtro }>();
  const [detalle, setDetalle] = useState<Detalle>();
  const [cargado, setCargado] = useState<{ clave: string; valor: Pagina<FilaTemporada> }>();
  const [cambiandoFechas, setCambiandoFechas] = useState(false);
  const [porResolver, setPorResolver] = useState<DetalleSolicitud>();
  const [recordado, setRecordado] = useState<Pick<DatosDeterminacion, 'fecha' | 'autoridades'>>();
  const [ocupado, setOcupado] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const clave = JSON.stringify(filtro);
  const resultado = cargado?.clave === clave ? cargado.valor : undefined;
  const borrador = escrito?.clave === clave ? escrito.valores : filtro;
  const escribir = (cambio: Partial<Filtro>) =>
    setEscrito({ clave, valores: { ...borrador, ...cambio } });
  const aplicar = (cambios: Partial<Filtro>) => actualizar({ ...cambios, pagina: '0' });

  const cargar = useCallback(async () => {
    const f = JSON.parse(clave) as Filtro;
    const [temporada, valor] = await Promise.all([
      detalleTemporada(id),
      solicitudesDeTemporada(id, { ...f, pagina: Number(f.pagina) || 0 }),
    ]);
    return { temporada, lista: { clave, valor } };
  }, [clave, id]);

  useEffect(() => {
    let vigente = true;
    cargar()
      .then((r) => {
        if (!vigente) return;
        setError(undefined);
        setDetalle(r.temporada);
        setCargado(r.lista);
      })
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [cargar, manejar, setError]);

  async function intentar(operacion: () => Promise<void>) {
    setError(undefined);
    setOcupado(true);
    try {
      await operacion();
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(false);
    }
  }

  /** Guarda, vuelve a leer la temporada y cierra el panel. */
  const guardar = (operacion: () => Promise<unknown>, mensaje: string) =>
    intentar(async () => {
      await operacion();
      const r = await cargar();
      setDetalle(r.temporada);
      setCargado(r.lista);
      setCambiandoFechas(false);
      setPorResolver(undefined);
      notificar(mensaje);
    });

  const cerrar = () => {
    setError(undefined);
    setCambiandoFechas(false);
    setPorResolver(undefined);
  };

  const migas = [{ etiqueta: 'Temporadas', ruta: ruta() + busquedaGuardada(LISTA_TEMPORADAS) }];
  if (!detalle) {
    return (
      <div className="seccion" aria-busy={!error}>
        <EncabezadoPagina titulo="Temporada" migas={migas} />
        {error ? <MensajeError error={error} /> : <p className="nota">Cargando…</p>}
      </div>
    );
  }

  const { temporada, fechas } = detalle;
  const { solicitudes: n, estado, tipoTramite } = temporada;
  const abierta = estado === 'ABIERTA';
  const conPanel = cambiandoFechas || porResolver !== undefined;

  async function pasarTodas() {
    const si = await confirmar({
      titulo: '¿Pasar las recibidas a revisión?',
      texto:
        (n.recibidas === 1
          ? '1 solicitud recibida pasará a «En revisión».'
          : `${n.recibidas} solicitudes recibidas pasarán a «En revisión».`) +
        (abierta ? ' La temporada sigue abierta y puede recibir más.' : ''),
      confirmar: 'Pasar a revisión',
    });
    if (si) await guardar(() => revisarTemporada(id), 'Solicitudes en revisión.');
  }

  const nombres: [Exclude<keyof Filtro, 'pagina' | 'orden'>, string][] = [
    ['texto', `«${filtro.texto}»`],
    ['situacion', SITUACION[filtro.situacion as SituacionSolicitud]?.texto ?? filtro.situacion],
    ['requisitos', `Requisitos: ${(REQUISITOS[filtro.requisitos] ?? '').toLowerCase()}`],
  ];
  const aplicados: FiltroAplicado[] = nombres
    .filter(([k]) => filtro[k])
    .map(([k, texto]) => ({ clave: k, texto, quitar: () => aplicar({ [k]: '' }) }));

  const conteos: [string, number][] = [
    ['Recibidas', n.recibidas],
    ['En revisión', n.enRevision],
    ['Observadas', n.observadas],
    ['Aprobadas', n.aprobadas],
    ['Rechazadas', n.rechazadas],
    ['Finalizadas', n.finalizadas],
  ];
  const resumen = conteos
    .filter(([, cantidad]) => cantidad > 0)
    .map(([texto, cantidad]) => `${texto}: ${cantidad}`)
    .join(' · ');

  const columnas: Columna<FilaTemporada>[] = [
    {
      titulo: 'PPA',
      clase: 'tabla__numero',
      celda: (f) => (f.ppa === null ? <span className="nota">Sin PPA</span> : f.ppa),
    },
    {
      titulo: 'Estudiante',
      clase: 'tabla__estudiante',
      celda: (f) => (
        <>
          <Link className="celda-principal" to={ruta(`/${f.solicitudId}`)}>
            {f.estudianteNombre}
          </Link>
          <span className="celda-secundaria">
            {f.estudianteRegistro && `${f.estudianteRegistro} · `}
            {fecha(f.fechaRecepcion)}
          </span>
        </>
      ),
    },
  ];
  if (tipoTramite.casoEspecial) {
    columnas.push({
      titulo: 'Materias y grupo',
      celda: (f) => (
        <>
          <span className="celda-principal">{listaMaterias(f.materias)}</span>
          {f.superaLimite && <Etiqueta tono="aviso">Supera el límite</Etiqueta>}
        </>
      ),
    });
  }
  columnas.push(
    { titulo: 'Documentos', clase: 'tabla__numero', celda: (f) => f.documentos },
    { titulo: 'Requisitos', celda: (f) => <CeldaRequisitos fila={f} /> },
    {
      titulo: 'Situación',
      celda: (f) => (
        <Etiqueta tono={SITUACION[f.situacion].tono}>{SITUACION[f.situacion].texto}</Etiqueta>
      ),
    },
  );
  if (puedeDeterminar) {
    columnas.push({
      titulo: 'Acción',
      clase: 'tabla__acciones',
      celda: (f) =>
        f.situacion === 'ANULADA' || f.situacion === 'FINALIZADA' ? (
          '—'
        ) : (
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            disabled={ocupado}
            aria-label={`Registrar resultado de ${f.estudianteNombre}`}
            onClick={() =>
              void intentar(async () => setPorResolver(await detalleSolicitud(f.solicitudId)))
            }
          >
            Registrar resultado
          </button>
        ),
    });
  }

  return (
    <div className="seccion">
      {confirmacion}
      <EncabezadoPagina
        migas={migas}
        titulo={tipoTramite.nombre}
        sobretitulo={
          <>
            Temporada {temporada.periodo}{' '}
            <Etiqueta tono={ESTADO_TEMPORADA[estado].tono}>
              {ESTADO_TEMPORADA[estado].texto}
            </Etiqueta>
          </>
        }
        descripcion={`Recibe documentos del ${fecha(temporada.desde)} al ${fecha(temporada.hasta)}`}
        acciones={
          <>
            {puedeRegistrar && abierta && (
              <button
                type="button"
                className="boton boton--primario"
                onClick={() => ir(`/temporadas/${id}/recibir`)}
              >
                Recibir documentos
              </button>
            )}
            {puedeRevisar && n.recibidas > 0 && (
              <button
                type="button"
                className={`boton ${abierta ? 'boton--secundario' : 'boton--primario'}`}
                disabled={ocupado}
                onClick={() => void pasarTodas()}
              >
                Pasar a revisión
              </button>
            )}
            {puedeAdministrar && (
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => {
                  setError(undefined);
                  setCambiandoFechas(true);
                }}
              >
                Cambiar fechas
              </button>
            )}
          </>
        }
      />
      {!abierta && (
        <div className="detalle__avisos">
          <p className="mensaje mensaje--info">
            {estado === 'CERRADA'
              ? 'El plazo terminó: ya no se reciben documentos. Para recibir más hay que ampliarlo.'
              : `Todavía no empezó: se reciben documentos desde el ${fecha(temporada.desde)}.`}
          </p>
        </div>
      )}
      {!conPanel && <MensajeError error={error} />}

      <BarraFiltros
        etiqueta="Buscar en la temporada"
        onBuscar={() => aplicar({ ...borrador, orden: filtro.orden })}
        aplicados={aplicados}
        onLimpiar={() => actualizar({ ...INICIAL, orden: filtro.orden })}
        principales={
          <>
            <Campo id="fila-texto" etiqueta="Texto" completo>
              <input
                id="fila-texto"
                type="search"
                maxLength={200}
                placeholder="Estudiante, registro o materia…"
                value={borrador.texto}
                onChange={(e) => escribir({ texto: e.target.value })}
              />
            </Campo>
            <Campo id="fila-situacion" etiqueta="Situación">
              <select
                id="fila-situacion"
                value={borrador.situacion}
                onChange={(e) => escribir({ situacion: e.target.value })}
              >
                <option value="">Todas</option>
                {Object.entries(SITUACION).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v.texto}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo id="fila-requisitos" etiqueta="Requisitos">
              <select
                id="fila-requisitos"
                value={borrador.requisitos}
                onChange={(e) => escribir({ requisitos: e.target.value })}
              >
                <option value="">Todos</option>
                {Object.entries(REQUISITOS).map(([k, texto]) => (
                  <option key={k} value={k}>
                    {texto}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo id="fila-orden" etiqueta="Ordenar por">
              {/* El orden no es un filtro: se aplica al elegirlo. */}
              <select
                id="fila-orden"
                value={filtro.orden}
                onChange={(e) => aplicar({ orden: e.target.value })}
              >
                {Object.entries(ORDEN).map(([k, texto]) => (
                  <option key={k} value={k}>
                    {texto}
                  </option>
                ))}
              </select>
            </Campo>
          </>
        }
      />
      {resumen && <p className="nota resumen-temporada">{resumen}</p>}

      <TablaDatos
        titulo="Solicitudes recibidas"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error) && !conPanel}
        clave={(f) => f.solicitudId}
        vacio={
          aplicados.length > 0 ? (
            <EstadoVacio titulo="Sin resultados" icono="buscar">
              Ninguna solicitud coincide con los filtros aplicados.
            </EstadoVacio>
          ) : (
            <EstadoVacio titulo="Todavía no se recibieron solicitudes">
              {abierta && puedeRegistrar
                ? 'Use «Recibir documentos» con el primer estudiante.'
                : 'Aparecerán aquí cuando se reciban.'}
            </EstadoVacio>
          )
        }
        columnas={columnas}
        pie={
          <Paginacion
            resultado={resultado}
            cargando={resultado === undefined}
            onCambiar={(p) => actualizar({ pagina: String(p) })}
          />
        }
      />

      <section className="tarjeta" aria-labelledby="titulo-fechas">
        <div className="tarjeta__cabecera">
          <h2 id="titulo-fechas">Fechas registradas</h2>
        </div>
        <LineaDeTiempo
          hitos={fechas.map((f, i) => ({
            id: f.id,
            titulo: `${CLASE_FECHAS[f.clase]}: ${fecha(f.desde)} al ${fecha(f.hasta)}`,
            meta: `${fechaHora(f.registradoEn)} · ${f.registradoPor.nombreCompleto}`,
            tono: i === 0 ? undefined : 'neutra',
            children: (
              <>
                {f.archivo && (
                  <p>
                    <a href={rutaDocumentoTemporada(id, f.archivo.id)} download>
                      {f.archivo.nombre}
                    </a>
                  </p>
                )}
                {f.documento && <p>{[f.documento, f.autoridad].filter(Boolean).join(', ')}</p>}
                {f.observacion && <p className="nota">{f.observacion}</p>}
              </>
            ),
          }))}
        />
      </section>

      {cambiandoFechas && (
        <FormularioFechas
          temporada={temporada}
          ocupado={ocupado}
          error={error}
          onCerrar={cerrar}
          onEnviar={(d, documento) =>
            void guardar(() => cambiarFechas(id, d, documento), 'Fechas guardadas.')
          }
        />
      )}
      {porResolver && (
        <FormularioDeterminacion
          detalle={porResolver}
          recordado={recordado}
          ocupado={ocupado}
          error={error}
          onCerrar={cerrar}
          onEnviar={(d) =>
            void guardar(async () => {
              await registrarDeterminacion(porResolver.id, d);
              setRecordado({ fecha: d.fecha, autoridades: d.autoridades });
            }, `Resultado de ${porResolver.estudianteNombre} registrado.`)
          }
        />
      )}
    </div>
  );
}

function CeldaRequisitos({ fila }: Readonly<{ fila: FilaTemporada }>) {
  const { requisitosFaltantes: faltan, requisitosSinVerificar: sinVerificar } = fila;
  if (faltan === 0 && sinVerificar === 0) return <>Completos</>;
  return (
    <>
      {faltan > 0 && (
        <Etiqueta tono="aviso">{faltan === 1 ? 'Falta 1' : `Faltan ${faltan}`}</Etiqueta>
      )}
      {sinVerificar > 0 && <span className="celda-secundaria">{sinVerificar} sin verificar</span>}
    </>
  );
}
