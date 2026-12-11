import { useEffect, useState } from 'react';
import { Link, Route, Routes, useParams, useSearchParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  cambiarEstadoOferta,
  listarOfertas,
  obtenerOferta,
  rutaDocumentoOferta,
  type DetalleOferta,
  type ResumenOferta,
} from '../../api/oferta.ts';
import type { Pagina } from '../../api/paginacion.ts';
import { fechaHora } from '../../formato.ts';
import { Campo, Datos, EstadoVacio } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { busquedaGuardada, useFiltrosUrl, useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import EstadoDelPlan from '../planificacion/EstadoDelPlan.tsx';
import EtiquetaEstadoPlan from '../planificacion/EtiquetaEstadoPlan.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import CentroOferta from './CentroOferta.tsx';
import DocumentosOferta from './DocumentosOferta.tsx';
import ElegirReferencia from './ElegirReferencia.tsx';
import FormularioOferta from './FormularioOferta.tsx';
import { deConsulta } from './modelo.ts';

interface Props {
  puedeRegistrar: boolean;
  /** Director: corrige una oferta cuyo periodo está en curso, con el oficio al CPD. */
  puedeCorregirEnCurso?: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const LISTA = 'oferta';

/**
 * Oferta académica por periodo (Incremento 4, MOD-06; RF-17, RF-18; CU-17, CU-18). Versiones que
 * no se modifican, con grupos, docentes y sesiones, vista semanal y advertencias consultivas.
 * Direcciones: `/oferta`, `/oferta/referencia`, `/oferta/nueva?base=` y `/oferta/:id`.
 */
export default function ModuloOferta({
  puedeRegistrar,
  puedeCorregirEnCurso = false,
  onSesionTerminada,
}: Readonly<Props>) {
  const props = { puedeRegistrar, puedeCorregirEnCurso, onSesionTerminada };
  return (
    <Routes>
      <Route index element={<ListaOfertas {...props} />} />
      {puedeRegistrar && <Route path="referencia" element={<Referencia {...props} />} />}
      {puedeRegistrar && <Route path="nueva" element={<NuevaOferta {...props} />} />}
      <Route path=":id" element={<DetalleRuta {...props} />} />
    </Routes>
  );
}

function useMigas(): Miga[] {
  const { ruta } = useNavegacionModulo();
  return [{ etiqueta: 'Oferta académica', ruta: ruta() + busquedaGuardada(LISTA) }];
}

function Referencia({ onSesionTerminada }: Readonly<Props>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  return (
    <ElegirReferencia
      migas={migas}
      onElegida={(base) =>
        ir(base ? `/nueva?base=${base.oferta.id}` : '/nueva', { reemplazar: !base })
      }
      onCancelar={() => ir(busquedaGuardada(LISTA))}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function NuevaOferta({ puedeCorregirEnCurso, onSesionTerminada }: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const migas = useMigas();
  const [parametros] = useSearchParams();
  const baseId = Number(parametros.get('base')) || undefined;
  const [base, setBase] = useState<DetalleOferta>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    if (baseId === undefined) return;
    let vigente = true;
    obtenerOferta(baseId)
      .then((d) => vigente && setBase(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [baseId, manejar]);

  if (baseId !== undefined && base?.oferta.id !== baseId) {
    return (
      <div className="seccion">
        <EncabezadoPagina titulo="Registrar oferta" migas={migas} />
        {error ? <MensajeError error={error} /> : <p className="nota">Cargando…</p>}
      </div>
    );
  }
  return (
    <FormularioOferta
      key={baseId ?? 'nueva'}
      base={base}
      puedeCorregirEnCurso={puedeCorregirEnCurso}
      migas={
        base
          ? [
              ...migas,
              {
                etiqueta: `${base.oferta.periodo} · versión ${base.oferta.numero}`,
                ruta: ruta(`/${base.oferta.id}`),
              },
            ]
          : migas
      }
      onRegistrada={(d) => ir(`/${d.oferta.id}`, { reemplazar: true })}
      onCancelar={() => ir(busquedaGuardada(LISTA))}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function DetalleRuta(props: Readonly<Props>) {
  const id = Number(useParams().id);
  return <DetalleOfertaVista key={id} id={id} {...props} />;
}

// «consulta» marca que se buscó: al entrar no se consultan todas las ofertas.
const FILTRO_INICIAL = { periodo: '', consulta: '', pagina: '0' };

function ListaOfertas({ puedeRegistrar, onSesionTerminada }: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const [filtro, actualizar] = useFiltrosUrl(LISTA, FILTRO_INICIAL);
  const [periodo, setPeriodo] = useState(filtro.periodo);
  // Resultado con la consulta que lo produjo: si la consulta cambió, se está cargando.
  const [cargado, setCargado] = useState<{ clave: string; valor: Pagina<ResumenOferta> }>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const buscado = filtro.consulta === 'si';
  const pagina = Number(filtro.pagina) || 0;

  const claveCarga = `${filtro.periodo}|${pagina}`;
  const resultado = cargado?.clave === claveCarga ? cargado.valor : undefined;

  useEffect(() => {
    if (!buscado) return;
    let vigente = true;
    listarOfertas({ periodo: filtro.periodo || undefined, pagina })
      .then((r) => vigente && setCargado({ clave: claveCarga, valor: r }))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [claveCarga, buscado, filtro.periodo, pagina, manejar]);

  let vacio = (
    <EstadoVacio titulo="Busque una oferta" icono="buscar">
      Escriba un periodo (o déjelo vacío para ver todas) y pulse Buscar.
    </EstadoVacio>
  );
  if (buscado) {
    vacio = (
      <EstadoVacio titulo="Sin ofertas" icono="horario">
        {filtro.periodo
          ? `No hay ofertas del periodo ${filtro.periodo}.`
          : 'No hay ofertas registradas.'}
      </EstadoVacio>
    );
  }

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Oferta académica"
        descripcion="Oferta de cada periodo: materias de una versión de malla, grupos, docentes y sesiones de horario. Ninguna oferta se modifica: los cambios se registran como versión nueva, que puede partir de otra."
        acciones={
          puedeRegistrar && (
            <button
              type="button"
              className="boton boton--primario"
              onClick={() => ir('/referencia')}
            >
              Registrar oferta
            </button>
          )
        }
      />

      <form
        role="search"
        className="barra-filtros"
        aria-label="Filtrar ofertas"
        onSubmit={(e) => {
          e.preventDefault();
          actualizar({ periodo: periodo.trim(), consulta: 'si', pagina: '0' });
        }}
      >
        <div className="barra-filtros__fila">
          <Campo id="ofertas-periodo" etiqueta="Periodo">
            <input
              id="ofertas-periodo"
              maxLength={20}
              placeholder="p. ej. 1-2026"
              value={periodo}
              onChange={(e) => setPeriodo(e.target.value)}
            />
          </Campo>
          <div className="barra-filtros__acciones">
            <button type="submit" className="boton boton--secundario">
              Buscar
            </button>
          </div>
        </div>
      </form>

      <MensajeError error={error} />

      <TablaDatos
        titulo="Ofertas"
        total={resultado?.total}
        filas={buscado ? resultado?.elementos : []}
        error={Boolean(error)}
        clave={(o) => o.id}
        vacio={vacio}
        columnas={[
          {
            titulo: 'Periodo',
            celda: (o) => (
              <Link to={ruta(`/${o.id}`)}>
                {o.periodo}
                <span className="solo-lector"> versión {o.numero}</span>
              </Link>
            ),
          },
          {
            titulo: 'Carrera',
            celda: (o) => (
              <>
                <span className="celda-principal">{o.carreraNombre}</span>
                <span className="celda-secundaria">
                  {o.carreraCodigo} · malla v{o.mallaNumero}
                </span>
              </>
            ),
          },
          { titulo: 'Versión', celda: (o) => o.numero, clase: 'tabla__numero' },
          { titulo: 'Estado', celda: (o) => <EtiquetaEstadoPlan estado={o.estado} /> },
          { titulo: 'Contenido', celda: (o) => `${o.grupos} grupos · ${o.sesiones} sesiones` },
          {
            titulo: 'Registro',
            celda: (o) => (
              <>
                <span className="celda-principal">{o.registradoPor.nombreCompleto}</span>
                <span className="celda-secundaria">{fechaHora(o.registradoEn)}</span>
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

function DetalleOfertaVista({
  id,
  puedeRegistrar,
  puedeCorregirEnCurso = false,
  onSesionTerminada,
}: Readonly<Props & { id: number }>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  const [detalle, setDetalle] = useState<DetalleOferta>();
  const [otras, setOtras] = useState<ResumenOferta[]>([]);
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerOferta(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    // Para cambiar de periodo o versión sin volver a la lista; si falla, la lista sigue disponible.
    listarOfertas({})
      .then((r) => vigente && setOtras(r.elementos))
      .catch(() => undefined);
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const o = detalle?.oferta;
  const opciones = o && !otras.some((x) => x.id === o.id) ? [o, ...otras] : otras;
  return (
    <section aria-label="Detalle de la oferta" className="seccion">
      <EncabezadoPagina
        migas={migas}
        titulo={o ? `Oferta ${o.periodo} · ${o.carreraNombre} · versión ${o.numero}` : 'Oferta'}
        sobretitulo={
          o && (
            <>
              <EtiquetaEstadoPlan estado={o.estado} /> Malla {o.carreraCodigo} versión{' '}
              {o.mallaNumero}
              {o.basadaEnId !== null &&
                ` · basada en ${o.basadaEnPeriodo} versión ${o.basadaEnNumero}`}
            </>
          )
        }
        acciones={
          <>
            {detalle &&
              puedeRegistrar &&
              o?.estado !== 'CERRADO' &&
              (o?.estado !== 'EN_CURSO' || puedeCorregirEnCurso) && (
                <button
                  type="button"
                  className="boton boton--primario"
                  onClick={() => ir(`/nueva?base=${id}`)}
                >
                  {o?.estado === 'EN_CURSO'
                    ? 'Registrar corrección con oficio al CPD'
                    : 'Registrar oferta nueva a partir de esta'}
                </button>
              )}
            {opciones.length > 1 && (
              <select
                aria-label="Periodo y versión"
                className="oferta-periodo"
                value={id}
                onChange={(e) => ir(`/${e.target.value}`)}
              >
                {opciones.map((x) => (
                  <option key={x.id} value={x.id}>
                    {x.carreraCodigo} · {x.periodo} · versión {x.numero}
                  </option>
                ))}
              </select>
            )}
          </>
        }
      />
      <MensajeError error={error} />
      {!detalle && !error && (
        <p className="nota oferta-cargando" role="status">
          <span className="indicador-carga" aria-hidden="true" /> Cargando…
        </p>
      )}
      {detalle && o && (
        <>
          <p className="nota">{detalle.aviso}</p>
          <CentroOferta
            {...deConsulta(detalle)}
            extra={[
              {
                id: 'estado',
                titulo: 'Estado y documentos',
                icono: 'documento',
                contenido: () => (
                  <div className="seccion">
                    <div className="tarjeta">
                      <Datos
                        columnas
                        filas={[
                          ['Fuente', o.fuente],
                          ...(o.oficioCorreccion
                            ? [
                                [
                                  'Corrección autorizada por',
                                  `Oficio al CPD ${o.oficioCorreccion}`,
                                ] as [string, string],
                              ]
                            : []),
                          [
                            'Registrada por',
                            `${o.registradoPor.nombreCompleto} · ${fechaHora(o.registradoEn)}`,
                          ],
                        ]}
                      />
                    </div>
                    <EstadoDelPlan
                      estado={o.estado}
                      cambios={detalle.cambios}
                      rutaDocumento={(documentoId) => rutaDocumentoOferta(o.id, documentoId)}
                      puedeCambiar={puedeRegistrar}
                      conCiclo
                      onCambiar={async (datos, documento) =>
                        setDetalle(await cambiarEstadoOferta(o.id, datos, documento))
                      }
                      onSesionTerminada={onSesionTerminada}
                    />
                    <DocumentosOferta
                      detalle={detalle}
                      puedeAgregar={puedeRegistrar}
                      onAgregado={setDetalle}
                      onSesionTerminada={onSesionTerminada}
                    />
                  </div>
                ),
              },
            ]}
          />
        </>
      )}
    </section>
  );
}
