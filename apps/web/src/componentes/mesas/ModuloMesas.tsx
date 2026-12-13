import { useEffect, useState, type ReactNode } from 'react';
import {
  Link,
  NavLink,
  Route,
  Routes,
  useLocation,
  useParams,
  useSearchParams,
} from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  cambiarEstadoMesa,
  datosTipo,
  ETIQUETA_APLICA_A,
  listarMesas,
  obtenerMesa,
  rutaDocumentoMesa,
  rutaRespuestaMesa,
  TIPOS,
  type DetalleMesaCurso,
  type ResumenMesaCurso,
  type TipoMesaCurso,
} from '../../api/mesas.ts';
import type { Pagina } from '../../api/paginacion.ts';
import { fecha, fechaHora, tamano } from '../../formato.ts';
import { Campo, Datos, EstadoVacio } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import { Paginacion } from '../Paginacion.tsx';
import MensajeError from '../MensajeError.tsx';
import { busquedaGuardada, useFiltrosUrl, useNavegacionModulo } from '../navegacion.tsx';
import { hora } from '../oferta/horario.ts';
import EstadoDelPlan from '../planificacion/EstadoDelPlan.tsx';
import EtiquetaEstadoPlan from '../planificacion/EtiquetaEstadoPlan.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import CartasEstudiantes from './CartasEstudiantes.tsx';
import { nombreDiaDe } from './fechas.ts';
import FormularioMesa from './FormularioMesa.tsx';
import { imprimiblesDe } from './imprimible.ts';
import OficiosCpd from './OficiosCpd.tsx';
import VistaImprimible from './VistaImprimible.tsx';

interface Props {
  puedeRegistrar: boolean;
  consultaCartas?: boolean;
  registraCartas?: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

/** Tramo de la dirección de cada proceso; el primero es la entrada del módulo. */
const TRAMO: Record<TipoMesaCurso, string> = {
  MESA_EXAMINADORA: '',
  MESA_EXTRAORDINARIA: '/extraordinaria',
  CURSO_VERANO: '/verano',
};

const lista = (flujo: TipoMesaCurso) => `mesas-${flujo}`;

/**
 * Mesas y cursos (Incremento 4, MOD-07; RF-19 y CU-19 parciales): mesa examinadora, mesa
 * extraordinaria y curso de verano como flujos distintos con el mismo formato de registro, historial
 * de versiones, estados de aprobación y vista imprimible; y cartas de mesa extraordinaria.
 * Direcciones: `/mesas` (examinadora), `/mesas/extraordinaria`, `/mesas/verano`, `…/nueva`,
 * `/mesas/registro/:id?version=`, `/mesas/registro/:id/version-nueva?desde=`,
 * `/mesas/registro/:id/imprimir?version=` y `/mesas/cartas`.
 */
export default function ModuloMesas({
  puedeRegistrar,
  consultaCartas = false,
  registraCartas = false,
  onSesionTerminada,
}: Readonly<Props>) {
  const { ruta } = useNavegacionModulo();
  const { pathname } = useLocation();
  const comun = { puedeRegistrar, onSesionTerminada };
  return (
    <>
      <nav className="pestanas no-imprimir" aria-label="Procesos">
        {TIPOS.map((t) => (
          <NavLink
            key={t.tipo}
            to={ruta(TRAMO[t.tipo])}
            // La examinadora es la raíz del módulo: solo se marca en su lista y en su registro.
            end={t.tipo === 'MESA_EXAMINADORA' && pathname !== ruta('/nueva')}
            className="pestanas__boton"
          >
            {t.nombre}
          </NavLink>
        ))}
        {consultaCartas && (
          <NavLink to={ruta('/cartas')} className="pestanas__boton">
            Cartas de estudiantes
          </NavLink>
        )}
      </nav>
      <Routes>
        {TIPOS.map((t) => {
          const tramo = TRAMO[t.tipo].slice(1);
          return tramo ? (
            <Route
              key={t.tipo}
              path={tramo}
              element={<ListaMesas key={t.tipo} flujo={t.tipo} {...comun} />}
            />
          ) : (
            <Route
              key={t.tipo}
              index
              element={<ListaMesas key={t.tipo} flujo={t.tipo} {...comun} />}
            />
          );
        })}
        {puedeRegistrar &&
          TIPOS.map((t) => (
            <Route
              key={`nueva-${t.tipo}`}
              path={`${TRAMO[t.tipo].slice(1)}${TRAMO[t.tipo] ? '/' : ''}nueva`}
              element={<NuevaMesa key={t.tipo} flujo={t.tipo} {...comun} />}
            />
          ))}
        <Route path="registro/:id" element={<DetalleRuta {...comun} />} />
        {puedeRegistrar && (
          <Route path="registro/:id/version-nueva" element={<VersionNueva {...comun} />} />
        )}
        <Route path="registro/:id/imprimir" element={<Imprimible {...comun} />} />
        {consultaCartas && (
          <Route
            path="cartas"
            element={
              <CartasEstudiantes
                puedeRegistrar={registraCartas}
                onSesionTerminada={onSesionTerminada}
              />
            }
          />
        )}
      </Routes>
    </>
  );
}

type Comun = Pick<Props, 'puedeRegistrar' | 'onSesionTerminada'>;

function useMigas(flujo: TipoMesaCurso): Miga[] {
  const { ruta } = useNavegacionModulo();
  return [
    {
      etiqueta: datosTipo(flujo).nombre,
      ruta: ruta(TRAMO[flujo]) + busquedaGuardada(lista(flujo)),
    },
  ];
}

function useVersion(): number | undefined {
  const [parametros] = useSearchParams();
  const v = Number(parametros.get('version'));
  return v > 0 ? v : undefined;
}

/** Carga un registro (y versión) para las pantallas que parten de él. */
function useRegistro(id: number, version: number | undefined, comun: Comun) {
  const [detalle, setDetalle] = useState<DetalleMesaCurso>();
  const { error, manejar } = useManejoErrores(comun.onSesionTerminada);
  useEffect(() => {
    let vigente = true;
    obtenerMesa(id, version)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, version, manejar]);
  return { detalle, setDetalle, error };
}

function NuevaMesa({ flujo, onSesionTerminada }: Readonly<Comun & { flujo: TipoMesaCurso }>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas(flujo);
  return (
    <FormularioMesa
      tipo={flujo}
      migas={migas}
      onRegistrada={(d) => ir(`/registro/${d.registro.id}`, { reemplazar: true })}
      onCancelar={() => ir(TRAMO[flujo] + busquedaGuardada(lista(flujo)))}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function VersionNueva(comun: Readonly<Comun>) {
  const id = Number(useParams().id);
  const [parametros] = useSearchParams();
  const desde = Number(parametros.get('desde')) || undefined;
  const { ir, ruta } = useNavegacionModulo();
  const { detalle, error } = useRegistro(id, desde, comun);
  const volver = `/registro/${id}${desde ? `?version=${desde}` : ''}`;
  if (!detalle) {
    return (
      <div className="seccion">
        <EncabezadoPagina titulo="Registrar versión nueva" />
        {error ? <MensajeError error={error} /> : <p className="nota">Cargando…</p>}
      </div>
    );
  }
  return (
    <VersionNuevaFormulario
      detalle={detalle}
      migas={[
        ...migasDe(detalle, ruta),
        {
          etiqueta: `${detalle.registro.periodo} · versión ${detalle.seleccionada.version.numero}`,
          ruta: ruta(volver),
        },
      ]}
      onRegistrada={(d) => ir(`/registro/${d.registro.id}`, { reemplazar: true })}
      onCancelar={() => ir(volver)}
      onSesionTerminada={comun.onSesionTerminada}
    />
  );
}

function VersionNuevaFormulario({
  detalle,
  ...props
}: Readonly<{
  detalle: DetalleMesaCurso;
  migas: Miga[];
  onRegistrada: (d: DetalleMesaCurso) => void;
  onCancelar: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  return <FormularioMesa tipo={detalle.registro.tipo} base={detalle} {...props} />;
}

function migasDe(d: DetalleMesaCurso, ruta: (destino?: string) => string): Miga[] {
  const flujo = d.registro.tipo;
  return [
    {
      etiqueta: datosTipo(flujo).nombre,
      ruta: ruta(TRAMO[flujo]) + busquedaGuardada(lista(flujo)),
    },
  ];
}

function Imprimible(comun: Readonly<Comun>) {
  const id = Number(useParams().id);
  const version = useVersion();
  const { ruta } = useNavegacionModulo();
  const { detalle: d, error } = useRegistro(id, version, comun);
  const volver = ruta(`/registro/${id}${version ? `?version=${version}` : ''}`);
  return (
    <section aria-label="Vista previa imprimible" className="seccion">
      <div className="no-imprimir">
        <EncabezadoPagina
          titulo="Vista previa imprimible"
          migas={
            d && [
              ...migasDe(d, ruta),
              {
                etiqueta: `${d.registro.periodo} · versión ${d.seleccionada.version.numero}`,
                ruta: volver,
              },
            ]
          }
          descripcion="Para revisión humana. Imprimir no publica ni envía la lista."
          acciones={
            <>
              <button
                type="button"
                className="boton boton--primario"
                disabled={!d}
                onClick={() => window.print()}
              >
                Imprimir
              </button>
              <Link className="boton boton--secundario" to={volver}>
                Volver al detalle
              </Link>
            </>
          }
        />
      </div>
      <MensajeError error={error} />
      {!d && !error && <p className="nota">Cargando…</p>}
      {d && (
        <div className="tarjeta">
          <VistaImprimible datos={imprimiblesDe(d)} />
        </div>
      )}
    </section>
  );
}

function DetalleRuta(comun: Readonly<Comun>) {
  const id = Number(useParams().id);
  const version = useVersion();
  return (
    <DetalleMesaVista key={`${id}-${version ?? 'ultima'}`} id={id} version={version} {...comun} />
  );
}

const DESCRIPCION: Record<TipoMesaCurso, string> = {
  MESA_EXAMINADORA:
    'Materias y sesiones habilitadas para inscripción en la mesa examinadora. La inscripción se realiza en CPD.',
  MESA_EXTRAORDINARIA:
    'Materias y sesiones de la mesa extraordinaria, con el documento que la autoriza. La inscripción se realiza en CPD.',
  CURSO_VERANO:
    'Materias que se proponen para el curso de verano. El horario y los docentes pueden quedar por definir hasta que respondan las autoridades.',
};

const FILTRO_INICIAL = { periodo: '', pagina: '0' };

function ListaMesas({
  flujo,
  puedeRegistrar,
  onSesionTerminada,
}: Readonly<Comun & { flujo: TipoMesaCurso }>) {
  const { ir, ruta } = useNavegacionModulo();
  const nombre = datosTipo(flujo).nombre;
  const [filtro, actualizar] = useFiltrosUrl(lista(flujo), FILTRO_INICIAL);
  const [periodo, setPeriodo] = useState(filtro.periodo);
  // Resultado con la consulta que lo produjo: si la consulta cambió, se está cargando.
  const [cargado, setCargado] = useState<{ clave: string; valor: Pagina<ResumenMesaCurso> }>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const pagina = Number(filtro.pagina) || 0;

  const claveCarga = `${flujo}|${filtro.periodo}|${pagina}`;
  const resultado = cargado?.clave === claveCarga ? cargado.valor : undefined;

  useEffect(() => {
    let vigente = true;
    listarMesas({ tipo: flujo, periodo: filtro.periodo || undefined, pagina })
      .then((r) => vigente && setCargado({ clave: claveCarga, valor: r }))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [claveCarga, flujo, filtro.periodo, pagina, manejar]);

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo={nombre}
        descripcion={`${DESCRIPCION[flujo]} Cada cambio se registra como versión nueva y las anteriores se conservan. Nada se publica ni se envía desde el sistema.`}
        acciones={
          puedeRegistrar && (
            <button
              type="button"
              className="boton boton--primario"
              onClick={() => ir(`${TRAMO[flujo]}/nueva`)}
            >
              Registrar {nombre.toLowerCase()}
            </button>
          )
        }
      />

      <form
        role="search"
        className="barra-filtros"
        aria-label="Filtrar por periodo"
        onSubmit={(e) => {
          e.preventDefault();
          actualizar({ periodo: periodo.trim(), pagina: '0' });
        }}
      >
        <div className="barra-filtros__fila">
          <Campo id="mesas-periodo" etiqueta="Periodo">
            <input
              id="mesas-periodo"
              maxLength={20}
              placeholder="p. ej. 2-2026"
              value={periodo}
              onChange={(e) => setPeriodo(e.target.value)}
            />
          </Campo>
          <div className="barra-filtros__acciones">
            <button type="submit" className="boton boton--secundario">
              Filtrar
            </button>
          </div>
        </div>
      </form>

      <MensajeError error={error} />

      <TablaDatos
        titulo="Registros"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(r) => r.id}
        vacio={<EstadoVacio titulo="No hay registros." icono="horario" />}
        columnas={[
          {
            titulo: 'Periodo',
            celda: (r) => (
              <Link to={ruta(`/registro/${r.id}`)}>
                {r.periodo}
                <span className="solo-lector"> ({nombre.toLowerCase()})</span>
              </Link>
            ),
          },
          {
            titulo: 'Carrera',
            celda: (r) => (
              <>
                <span className="celda-principal">{r.carreraNombre}</span>
                <span className="celda-secundaria">malla v{r.mallaNumero}</span>
              </>
            ),
          },
          {
            titulo: 'Última versión',
            celda: (r) => (
              <>
                <span className="celda-principal">Versión {r.ultimaVersion}</span>
                <span className="celda-secundaria">{fechaHora(r.ultimaActualizacion)}</span>
              </>
            ),
          },
          { titulo: 'Estado', celda: (r) => <EtiquetaEstadoPlan estado={r.estado} /> },
          {
            titulo: 'Registrado',
            celda: (r) => (
              <>
                <span className="celda-principal">{r.registradoPor.nombreCompleto}</span>
                <span className="celda-secundaria">{fechaHora(r.registradoEn)}</span>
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

function DetalleMesaVista({
  id,
  version,
  puedeRegistrar,
  onSesionTerminada,
}: Readonly<Comun & { id: number; version?: number }>) {
  const { ir, ruta } = useNavegacionModulo();
  const { detalle, setDetalle, error } = useRegistro(id, version, {
    puedeRegistrar,
    onSesionTerminada,
  });

  const r = detalle?.registro;
  const v = detalle?.seleccionada.version;
  const esUltima = r && v ? v.numero === r.ultimaVersion : false;
  const conVersion = v && !esUltima ? `?version=${v.numero}` : '';
  return (
    <div className="seccion">
      <EncabezadoPagina
        migas={detalle && migasDe(detalle, ruta)}
        sobretitulo={r && <EtiquetaEstadoPlan estado={v?.estado ?? r.estado} />}
        titulo={
          r && v ? `${datosTipo(r.tipo).nombre} · ${r.periodo} · versión ${v.numero}` : 'Registro'
        }
        acciones={
          detalle &&
          r &&
          v && (
            <>
              {puedeRegistrar && r.estado !== 'EN_ESPERA' && r.estado !== 'RECHAZADO' && (
                <button
                  type="button"
                  className="boton boton--primario"
                  onClick={() => ir(`/registro/${r.id}/version-nueva?desde=${v.numero}`)}
                >
                  Registrar versión nueva a partir de esta
                </button>
              )}
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => ir(`/registro/${r.id}/imprimir${conVersion}`)}
              >
                Vista previa imprimible
              </button>
            </>
          )
        }
      />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && r && v && (
        <>
          <p className="mensaje mensaje--info">{detalle.aviso}</p>
          {!esUltima && (
            <p className="mensaje mensaje--aviso">
              Está viendo la versión {v.numero}; la más reciente es la {r.ultimaVersion}.
            </p>
          )}
          <EstadoDelPlan
            estado={v.estado}
            cambios={v.cambios}
            rutaDocumento={(documentoId) => rutaRespuestaMesa(r.id, documentoId)}
            puedeCambiar={puedeRegistrar && esUltima}
            onCambiar={async (datos, documento) =>
              setDetalle(await cambiarEstadoMesa(r.id, v.numero, datos, documento))
            }
            onSesionTerminada={onSesionTerminada}
          />
          {v.estado === 'ACEPTADO' && (
            <OficiosCpd
              detalle={detalle}
              puedeRegistrar={puedeRegistrar}
              onRegistrado={setDetalle}
              onSesionTerminada={onSesionTerminada}
            />
          )}
          <div className="tarjeta">
            <Datos
              columnas
              filas={[
                [
                  'Carrera y malla',
                  `${r.carreraNombre} · ${r.carreraCodigo} · versión ${r.mallaNumero}`,
                ],
                ...(v.documento
                  ? [
                      [
                        'Documento de autorización',
                        <>
                          <a href={rutaDocumentoMesa(r.id, v.documento.id)} download>
                            {v.documento.nombre}
                          </a>{' '}
                          <span className="nota nota--pequena">
                            ({v.documento.formato}, {tamano(v.documento.tamanoBytes)})
                          </span>
                        </>,
                      ] as [string, ReactNode],
                    ]
                  : []),
                ...(v.motivoCambio
                  ? [['Motivo del cambio', v.motivoCambio] as [string, string]]
                  : []),
                [
                  'Registrada por',
                  `${v.registradoPor.nombreCompleto} · ${fechaHora(v.registradoEn)}`,
                ],
              ]}
            />
          </div>

          <div className="tarjeta tarjeta--tabla">
            <section
              className="tabla-desplazable"
              aria-labelledby="titulo-sesiones-mesa"
              tabIndex={0}
            >
              <table>
                <caption id="titulo-sesiones-mesa">
                  Sesiones ({detalle.seleccionada.sesiones.length})
                </caption>
                <thead>
                  <tr>
                    <th scope="col">Materia</th>
                    <th scope="col">Docente(s)</th>
                    <th scope="col">Fecha y hora</th>
                    <th scope="col">Aula</th>
                    <th scope="col">Dirigida a</th>
                  </tr>
                </thead>
                <tbody>
                  {detalle.seleccionada.sesiones.map((s) => (
                    <tr key={s.id}>
                      <td>
                        <span className="celda-principal">{s.materiaSigla}</span>
                        <span className="celda-secundaria">{s.materiaNombre}</span>
                      </td>
                      <td>
                        {s.docentes.length === 0
                          ? '—'
                          : s.docentes.map((d) => (
                              <span key={d.id} className="celda-principal">
                                {d.nombreCompleto}
                              </span>
                            ))}
                      </td>
                      <td>
                        <span className="celda-principal">
                          {s.fecha ? `${nombreDiaDe(s.fecha)} ${fecha(s.fecha)}` : 'Por definir'}
                        </span>
                        <span className="celda-secundaria">
                          {s.horaInicio ? hora(s.horaInicio) : ''}
                          {s.horaFin ? `–${hora(s.horaFin)}` : ''}
                        </span>
                      </td>
                      <td>{s.aula ?? '—'}</td>
                      <td>{ETIQUETA_APLICA_A[s.aplicaA]}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>
          </div>

          <div className="tarjeta tarjeta--tabla">
            <section
              className="tabla-desplazable"
              aria-labelledby="titulo-historial-mesa"
              tabIndex={0}
            >
              <table>
                <caption id="titulo-historial-mesa">Historial de versiones</caption>
                <thead>
                  <tr>
                    <th scope="col">Versión</th>
                    <th scope="col">Contenido</th>
                    <th scope="col">Motivo del cambio</th>
                    <th scope="col">Registro</th>
                    <th scope="col">
                      <span className="solo-lector">Ver</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {detalle.historial.map((h) => (
                    <tr key={h.id} aria-current={h.numero === v.numero ? 'true' : undefined}>
                      <td>
                        <span className="celda-principal">{h.numero}</span>
                        <EtiquetaEstadoPlan estado={h.estado} />
                      </td>
                      <td>
                        <span className="celda-principal">{h.sesiones} sesiones</span>
                        {h.documento && (
                          <span className="celda-secundaria">{h.documento.nombre}</span>
                        )}
                      </td>
                      <td>{h.motivoCambio ?? '—'}</td>
                      <td>
                        <span className="celda-principal">{h.registradoPor.nombreCompleto}</span>
                        <span className="celda-secundaria">{fechaHora(h.registradoEn)}</span>
                      </td>
                      <td className="tabla__acciones">
                        {h.numero === v.numero ? (
                          <span className="nota nota--pequena">En pantalla</span>
                        ) : (
                          <Link
                            to={ruta(
                              `/registro/${r.id}${h.numero === r.ultimaVersion ? '' : `?version=${h.numero}`}`,
                            )}
                          >
                            Ver <span className="solo-lector">versión {h.numero}</span>
                          </Link>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>
          </div>
        </>
      )}
    </div>
  );
}
