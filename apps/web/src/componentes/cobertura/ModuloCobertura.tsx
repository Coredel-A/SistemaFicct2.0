import { useEffect, useState, type FormEvent } from 'react';
import { Link, Route, Routes, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  cambiarEstadoCobertura,
  ETIQUETA_ESTADO_COBERTURA,
  ETIQUETA_TIPO_COBERTURA,
  listarCoberturas,
  obtenerCobertura,
  registrarCobertura,
  rutaDocumentoCobertura,
  type Cobertura,
  type DetalleCobertura,
  type EstadoCobertura,
  type TipoCobertura,
} from '../../api/cobertura.ts';
import { listarOfertas, obtenerOferta, type GrupoOferta } from '../../api/oferta.ts';
import type { ResumenOferta } from '../../api/oferta.ts';
import type { Pagina } from '../../api/paginacion.ts';
import { fecha, fechaHora } from '../../formato.ts';
import BuscadorDocentes, { type OpcionDocente } from '../BuscadorDocentes.tsx';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, Datos, EstadoVacio, Etiqueta, LineaDeTiempo, type Tono } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import {
  busquedaGuardada,
  useAvisoCambios,
  useFiltrosUrl,
  useNavegacionModulo,
} from '../navegacion.tsx';
import { useNotificar } from '../useNotificar.ts';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  puedeRegistrar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const LISTA = 'cobertura';

const TONO: Record<EstadoCobertura, Tono> = {
  POR_CUBRIR: 'aviso',
  PROPUESTO: 'info',
  DESIGNADO: 'exito',
  FINALIZADO: 'neutra',
};

function EtiquetaEstado({ estado }: Readonly<{ estado: EstadoCobertura }>) {
  return <Etiqueta tono={TONO[estado]}>{ETIQUETA_ESTADO_COBERTURA[estado]}</Etiqueta>;
}

/** "Del 01/02/2027 al 30/06/2027" o "Desde el 01/02/2027". */
function fechas(c: Cobertura): string {
  return c.hasta ? `Del ${fecha(c.desde)} al ${fecha(c.hasta)}` : `Desde el ${fecha(c.desde)}`;
}

/**
 * Cobertura docente (Incremento 4, MOD-09; DEC-F-018 provisional): interinatos, suplencias y años
 * sabáticos sobre un grupo de una oferta. Solo registra y advierte: no designa ni cambia la oferta.
 * Direcciones: `/cobertura`, `/cobertura/nueva` y `/cobertura/:id`.
 */
export default function ModuloCobertura({ puedeRegistrar, onSesionTerminada }: Readonly<Props>) {
  return (
    <Routes>
      <Route
        index
        element={
          <ListaCoberturas puedeRegistrar={puedeRegistrar} onSesionTerminada={onSesionTerminada} />
        }
      />
      {puedeRegistrar && (
        <Route
          path="nueva"
          element={<FormularioCobertura onSesionTerminada={onSesionTerminada} />}
        />
      )}
      <Route
        path=":id"
        element={
          <DetalleRuta puedeRegistrar={puedeRegistrar} onSesionTerminada={onSesionTerminada} />
        }
      />
    </Routes>
  );
}

function DetalleRuta(props: Readonly<Props>) {
  const id = Number(useParams().id);
  return <DetalleCoberturaVista key={id} id={id} {...props} />;
}

function useMigas(): Miga[] {
  const { ruta } = useNavegacionModulo();
  return [{ etiqueta: 'Cobertura docente', ruta: ruta() + busquedaGuardada(LISTA) }];
}

const FILTRO_INICIAL = { estado: '', pagina: '0' };

function ListaCoberturas({ puedeRegistrar, onSesionTerminada }: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const [filtro, actualizar] = useFiltrosUrl(LISTA, FILTRO_INICIAL);
  // Resultado con la consulta que lo produjo: si la consulta cambió, se está cargando.
  const [cargado, setCargado] = useState<{ clave: string; valor: Pagina<Cobertura> }>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const estado = filtro.estado as EstadoCobertura | '';
  const pagina = Number(filtro.pagina) || 0;

  const claveCarga = `${estado}|${pagina}`;
  const resultado = cargado?.clave === claveCarga ? cargado.valor : undefined;

  useEffect(() => {
    let vigente = true;
    listarCoberturas(estado || undefined, pagina)
      .then((r) => vigente && setCargado({ clave: claveCarga, valor: r }))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [claveCarga, estado, pagina, manejar]);

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Cobertura docente"
        descripcion="Interinatos, suplencias por licencia y años sabáticos. El sistema advierte, pero no designa a nadie ni cambia la oferta."
        acciones={
          puedeRegistrar && (
            <button type="button" className="boton boton--primario" onClick={() => ir('/nueva')}>
              Registrar caso
            </button>
          )
        }
      />

      <div className="barra-filtros" role="group" aria-label="Filtrar casos">
        <div className="barra-filtros__fila">
          <Campo id="coberturas-estado" etiqueta="Estado">
            <select
              id="coberturas-estado"
              value={estado}
              onChange={(e) => actualizar({ estado: e.target.value, pagina: '0' })}
            >
              <option value="">Todos</option>
              {Object.entries(ETIQUETA_ESTADO_COBERTURA).map(([valor, nombre]) => (
                <option key={valor} value={valor}>
                  {nombre}
                </option>
              ))}
            </select>
          </Campo>
        </div>
      </div>

      <MensajeError error={error} />

      <TablaDatos
        titulo="Casos"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(c) => c.id}
        vacio={
          <EstadoVacio titulo="Sin casos" icono="docente">
            {estado ? 'No hay casos en ese estado.' : 'No hay casos registrados.'}
          </EstadoVacio>
        }
        columnas={[
          {
            titulo: 'Grupo',
            celda: (c) => (
              <>
                <Link className="celda-principal" to={ruta(`/${c.id}`)}>
                  {c.grupo.materiaSigla} · grupo {c.grupo.codigo}
                </Link>
                <span className="celda-secundaria">
                  {c.grupo.materiaNombre} · {c.grupo.periodo}
                </span>
              </>
            ),
          },
          {
            titulo: 'Caso',
            celda: (c) => (
              <>
                <span className="celda-principal">{ETIQUETA_TIPO_COBERTURA[c.tipo]}</span>
                <span className="celda-secundaria">{fechas(c)}</span>
              </>
            ),
          },
          {
            titulo: 'Docentes',
            celda: (c) => (
              <>
                <span className="celda-principal">
                  Reemplazo: {c.reemplazo?.nombreCompleto ?? '—'}
                </span>
                <span className="celda-secundaria">
                  Ausente: {c.docenteAusente?.nombreCompleto ?? '—'}
                </span>
              </>
            ),
          },
          {
            titulo: 'Estado y advertencias',
            celda: (c) => (
              <>
                <EtiquetaEstado estado={c.estado} />
                {c.advertencias.map((a) => (
                  <span key={a.tipo} className="celda-secundaria">
                    {a.mensaje}
                  </span>
                ))}
              </>
            ),
          },
        ]}
        pie={
          <Paginacion resultado={resultado} onCambiar={(p) => actualizar({ pagina: String(p) })} />
        }
      />
    </div>
  );
}

function FormularioCobertura({
  onSesionTerminada,
}: Readonly<{ onSesionTerminada: (error: ErrorApi) => void }>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  const [tipo, setTipo] = useState<TipoCobertura>('INTERINATO');
  const [periodo, setPeriodo] = useState('');
  const [ofertas, setOfertas] = useState<ResumenOferta[]>();
  const [grupos, setGrupos] = useState<GrupoOferta[]>([]);
  const [grupoId, setGrupoId] = useState('');
  const [ausente, setAusente] = useState<OpcionDocente | null>(null);
  const [desde, setDesde] = useState('');
  const [hasta, setHasta] = useState('');
  const [nota, setNota] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const { aviso, liberar } = useAvisoCambios(
    [periodo, grupoId, desde, hasta, nota].some((v) => v !== '') || ausente !== null,
  );

  async function buscarOfertas() {
    setError(undefined);
    setGrupos([]);
    setGrupoId('');
    try {
      setOfertas((await listarOfertas({ periodo: periodo.trim() || undefined })).elementos);
    } catch (e) {
      manejar(e);
    }
  }

  async function elegirOferta(id: string) {
    setGrupos([]);
    setGrupoId('');
    if (!id) return;
    try {
      setGrupos((await obtenerOferta(Number(id))).grupos);
    } catch (e) {
      manejar(e);
    }
  }

  function elegirGrupo(id: string) {
    setGrupoId(id);
    // Propone como ausente al docente del grupo; se puede cambiar.
    setAusente(grupos.find((g) => String(g.id) === id)?.docente ?? null);
  }

  async function enviar(e: FormEvent) {
    e.preventDefault();
    const detalles: string[] = [];
    if (!grupoId) detalles.push('Busque la oferta y elija el grupo.');
    if (!ausente && tipo !== 'INTERINATO') detalles.push('Indique el docente ausente.');
    if (hasta && hasta < desde) detalles.push('La fecha final no puede ser anterior a la inicial.');
    if (detalles.length > 0) {
      setError({ mensaje: 'Revise los datos antes de registrar.', detalles });
      return;
    }
    setEnviando(true);
    setError(undefined);
    try {
      const d = await registrarCobertura({
        tipo,
        grupoId: Number(grupoId),
        docenteAusenteId: ausente?.id ?? null,
        desde,
        hasta: hasta || null,
        nota: nota.trim() || null,
      });
      liberar();
      ir(`/${d.cobertura.id}`, { reemplazar: true });
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <div className="seccion">
      {aviso}
      <EncabezadoPagina titulo="Registrar caso de cobertura" migas={migas} />
      <form
        className="tarjeta formulario formulario--ancho"
        onSubmit={enviar}
        aria-label="Registrar caso de cobertura"
      >
        <div className="rejilla-campos">
          <div className="campo">
            <label htmlFor="cob-tipo">Tipo de caso</label>
            <select
              id="cob-tipo"
              value={tipo}
              onChange={(e) => setTipo(e.target.value as TipoCobertura)}
            >
              {Object.entries(ETIQUETA_TIPO_COBERTURA).map(([valor, nombre]) => (
                <option key={valor} value={valor}>
                  {nombre}
                </option>
              ))}
            </select>
          </div>
          <div className="campo">
            <label htmlFor="cob-periodo">Periodo de la oferta</label>
            <div className="control-con-accion">
              <input
                id="cob-periodo"
                maxLength={20}
                placeholder="p. ej. 1-2027"
                value={periodo}
                onChange={(e) => setPeriodo(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    e.preventDefault();
                    void buscarOfertas();
                  }
                }}
              />
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => void buscarOfertas()}
              >
                Buscar ofertas
              </button>
            </div>
          </div>
          {ofertas && (
            <div className="campo">
              <label htmlFor="cob-oferta">Oferta</label>
              <select
                id="cob-oferta"
                defaultValue=""
                key={ofertas.map((o) => o.id).join()}
                onChange={(e) => void elegirOferta(e.target.value)}
              >
                <option value="">
                  {ofertas.length === 0 ? 'No hay ofertas de ese periodo' : 'Elija una oferta'}
                </option>
                {ofertas.map((o) => (
                  <option key={o.id} value={o.id}>
                    {o.periodo} · {o.carreraCodigo} · versión {o.numero}
                  </option>
                ))}
              </select>
            </div>
          )}
          {grupos.length > 0 && (
            <div className="campo">
              <label htmlFor="cob-grupo">Materia y grupo</label>
              <select id="cob-grupo" value={grupoId} onChange={(e) => elegirGrupo(e.target.value)}>
                <option value="">Elija un grupo</option>
                {grupos.map((g) => (
                  <option key={g.id} value={g.id}>
                    {g.materiaSigla} · grupo {g.codigo} · {g.materiaNombre}
                  </option>
                ))}
              </select>
            </div>
          )}
          <div className="campo campo--completo">
            <span className="mesa-sesion__etiqueta">
              Docente ausente{tipo === 'INTERINATO' ? ' (si lo hay)' : ''}
            </span>
            <BuscadorDocentes
              elegidos={ausente ? [ausente] : []}
              maximo={1}
              etiqueta="Docente ausente"
              onCambiar={(elegidos) => setAusente(elegidos[0] ?? null)}
            />
          </div>
          <div className="campo">
            <label htmlFor="cob-desde">Desde</label>
            <input
              id="cob-desde"
              type="date"
              required
              value={desde}
              onChange={(e) => setDesde(e.target.value)}
            />
          </div>
          <div className="campo">
            <label htmlFor="cob-hasta">Hasta (opcional)</label>
            <input
              id="cob-hasta"
              type="date"
              value={hasta}
              onChange={(e) => setHasta(e.target.value)}
            />
          </div>
          <div className="campo campo--completo">
            <label htmlFor="cob-nota">Nota (opcional)</label>
            <textarea
              id="cob-nota"
              rows={2}
              maxLength={1000}
              value={nota}
              onChange={(e) => setNota(e.target.value)}
            />
          </div>
        </div>
        <p className="nota nota--pequena">
          Referencia orientativa, por confirmar en la UAGRM: las licencias de hasta 5 días las
          concede Dirección; hasta 10, Decanato; hasta 30, Rectorado; y las mayores, el Consejo
          Universitario. Un interinato suele durar un periodo académico.
        </p>
        <MensajeError error={error} />
        <div className="formulario__acciones">
          <button type="submit" className="boton boton--primario" disabled={enviando}>
            {enviando ? 'Registrando…' : 'Registrar'}
          </button>
          <button
            type="button"
            className="boton boton--secundario"
            onClick={() => ir(busquedaGuardada(LISTA))}
          >
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}

/** Cambios que admite cada estado, en el orden en que se ofrecen. */
const CAMBIOS: Record<EstadoCobertura, { estado: EstadoCobertura; texto: string }[]> = {
  POR_CUBRIR: [
    { estado: 'PROPUESTO', texto: 'Proponer un reemplazo' },
    { estado: 'FINALIZADO', texto: 'Cerrar sin designación' },
  ],
  PROPUESTO: [
    { estado: 'DESIGNADO', texto: 'Registrar la designación' },
    { estado: 'POR_CUBRIR', texto: 'Retirar la propuesta' },
    { estado: 'FINALIZADO', texto: 'Cerrar sin designación' },
  ],
  DESIGNADO: [{ estado: 'FINALIZADO', texto: 'Finalizar la cobertura' }],
  FINALIZADO: [],
};

function DetalleCoberturaVista({
  id,
  puedeRegistrar,
  onSesionTerminada,
}: Readonly<Props & { id: number }>) {
  const migas = useMigas();
  const notificar = useNotificar();
  const [detalle, setDetalle] = useState<DetalleCobertura>();
  const [cambiando, setCambiando] = useState(false);
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerCobertura(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const c = detalle?.cobertura;
  return (
    <div className="seccion">
      <EncabezadoPagina
        migas={migas}
        sobretitulo={c && <EtiquetaEstado estado={c.estado} />}
        titulo={
          c
            ? `${ETIQUETA_TIPO_COBERTURA[c.tipo]} · ${c.grupo.materiaSigla} grupo ${c.grupo.codigo}`
            : 'Cobertura docente'
        }
        descripcion={c && fechas(c)}
        acciones={
          puedeRegistrar &&
          c &&
          CAMBIOS[c.estado].length > 0 && (
            <button
              type="button"
              className="boton boton--primario"
              onClick={() => setCambiando(true)}
            >
              Cambiar el estado
            </button>
          )
        }
      />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && c && (
        <>
          <div className="detalle__avisos">
            <p className="mensaje mensaje--info">{detalle.aviso}</p>
            {c.advertencias.map((a) => (
              <p key={a.tipo} className="mensaje mensaje--aviso">
                {a.mensaje}
              </p>
            ))}
          </div>
          <div className="detalle__rejilla">
            <section className="tarjeta detalle__principal" aria-labelledby="titulo-cambios-cob">
              <h2 id="titulo-cambios-cob">Historial</h2>
              {detalle.cambios.length === 0 ? (
                <p className="nota">Sin cambios de estado desde su registro.</p>
              ) : (
                <LineaDeTiempo
                  hitos={detalle.cambios.map((x, i) => ({
                    id: i,
                    titulo: ETIQUETA_ESTADO_COBERTURA[x.estado],
                    meta: `${fechaHora(x.registradoEn)} · ${x.registradoPor.nombreCompleto}`,
                    tono: x.estado === 'DESIGNADO' ? 'exito' : undefined,
                    children: (
                      <>
                        {x.reemplazo && <p>Reemplazo: {x.reemplazo.nombreCompleto}</p>}
                        {x.observacion && <p>{x.observacion}</p>}
                        {x.documento && (
                          <p>
                            <a href={rutaDocumentoCobertura(c.id, x.documento.id)} download>
                              {x.documento.nombre}
                            </a>
                          </p>
                        )}
                      </>
                    ),
                  }))}
                />
              )}
            </section>
            <aside className="detalle__lateral" aria-label="Datos del caso">
              <section className="tarjeta" aria-labelledby="titulo-datos-cob">
                <h2 id="titulo-datos-cob">Datos del caso</h2>
                <Datos
                  filas={[
                    [
                      'Grupo',
                      `${c.grupo.materiaSigla} · ${c.grupo.materiaNombre} · grupo ${c.grupo.codigo} (${c.grupo.periodo}, ${c.grupo.carreraCodigo}, oferta versión ${c.grupo.ofertaNumero})`,
                    ],
                    ['Fechas', fechas(c)],
                    ['Docente ausente', c.docenteAusente?.nombreCompleto],
                    ['Reemplazo', c.reemplazo?.nombreCompleto],
                    ...(c.nota ? [['Nota', c.nota] as [string, string]] : []),
                    [
                      'Registrado por',
                      `${c.registradoPor.nombreCompleto} · ${fechaHora(c.registradoEn)}`,
                    ],
                  ]}
                />
              </section>
            </aside>
          </div>
          {cambiando && (
            <FormularioCambio
              cobertura={c}
              onCerrar={() => setCambiando(false)}
              onCambiada={(d) => {
                setDetalle(d);
                setCambiando(false);
                notificar(`Estado: ${ETIQUETA_ESTADO_COBERTURA[d.cobertura.estado]}.`);
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
        </>
      )}
    </div>
  );
}

function FormularioCambio({
  cobertura,
  onCambiada,
  onCerrar,
  onSesionTerminada,
}: Readonly<{
  cobertura: Cobertura;
  onCambiada: (d: DetalleCobertura) => void;
  onCerrar: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const opciones = CAMBIOS[cobertura.estado];
  const [estado, setEstado] = useState<EstadoCobertura>(opciones[0]!.estado);
  const [reemplazo, setReemplazo] = useState<OpcionDocente | null>(null);
  const [observacion, setObservacion] = useState('');
  const [documento, setDocumento] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const pideMotivo = estado === 'FINALIZADO' && cobertura.estado !== 'DESIGNADO';

  async function enviar() {
    let problema: string | undefined;
    if (estado === 'PROPUESTO' && !reemplazo) problema = 'Elija el docente propuesto.';
    if (estado === 'DESIGNADO' && !documento) problema = 'Adjunte la resolución en PDF.';
    if (pideMotivo && !observacion.trim()) problema = 'Indique por qué se cierra.';
    if (problema) {
      setError({ mensaje: problema, detalles: [] });
      return;
    }
    setEnviando(true);
    setError(undefined);
    try {
      onCambiada(
        await cambiarEstadoCobertura(
          cobertura.id,
          {
            estado,
            reemplazoId: estado === 'PROPUESTO' ? (reemplazo?.id ?? null) : null,
            observacion: observacion.trim() || null,
          },
          estado === 'DESIGNADO' ? documento : undefined,
        ),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Cambiar el estado"
      subtitulo="El cambio queda en el historial del caso. El sistema no designa: registra lo resuelto."
      sucio={reemplazo !== null || observacion !== '' || documento !== undefined}
      ocupado={enviando}
      error={error}
      textoEnviar="Guardar"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <div className="campo">
        <label htmlFor="cob-cambio">Siguiente paso</label>
        <select
          id="cob-cambio"
          value={estado}
          onChange={(e) => setEstado(e.target.value as EstadoCobertura)}
        >
          {opciones.map((o) => (
            <option key={o.estado} value={o.estado}>
              {o.texto}
            </option>
          ))}
        </select>
      </div>
      {estado === 'PROPUESTO' && (
        <div className="campo">
          <span className="mesa-sesion__etiqueta">Docente propuesto</span>
          <BuscadorDocentes
            elegidos={reemplazo ? [reemplazo] : []}
            maximo={1}
            etiqueta="Docente propuesto"
            onCambiar={(elegidos) => setReemplazo(elegidos[0] ?? null)}
          />
        </div>
      )}
      {estado === 'DESIGNADO' && (
        <div className="campo">
          <label htmlFor="cob-documento">Resolución en PDF</label>
          <input
            id="cob-documento"
            type="file"
            accept=".pdf"
            onChange={(e) => setDocumento(e.target.files?.[0])}
          />
        </div>
      )}
      <div className="campo">
        <label htmlFor="cob-observacion">{pideMotivo ? 'Motivo' : 'Observación (opcional)'}</label>
        <textarea
          id="cob-observacion"
          rows={2}
          maxLength={1000}
          value={observacion}
          onChange={(e) => setObservacion(e.target.value)}
        />
      </div>
    </CajonFormulario>
  );
}
