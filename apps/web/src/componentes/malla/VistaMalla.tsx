import {
  useCallback,
  useEffect,
  useId,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  type KeyboardEvent,
  type PointerEvent,
} from 'react';
import type { DetalleMalla, MateriaMalla } from '../../api/malla.ts';
import { TAMANO_PAGINA, type Pagina } from '../../api/paginacion.ts';
import { Paginacion } from '../Paginacion.tsx';
import {
  disenarMalla,
  MEDIDAS,
  prerrequisitosPorMateria,
  relacionesUnicas,
  trazo,
  unirConY,
  type FilaPrerrequisito,
  type TarjetaDiseno,
} from './disenoMalla.ts';

const ESCALA_MIN = 0.3;
const ESCALA_MAX = 1.6;
const ANCHO_INFO = 250;
const ESPERA_OCULTAR_MS = 250;
const ESCALA_INICIAL_MIN = 0.8;

/** Alto máximo de la ventana del diagrama: el mismo criterio que la hoja de estilos. */
const altoMaximoVentana = () => Math.max(420, Math.min(window.innerHeight * 0.7, 820));

type EstadoLinea = 'normal' | 'atenuada' | 'entrante' | 'saliente';
const PRIORIDAD: Record<EstadoLinea, number> = { atenuada: 0, normal: 1, saliente: 2, entrante: 3 };

const limitar = (v: number) =>
  Math.min(ESCALA_MAX, Math.max(ESCALA_MIN, Math.round(v * 100) / 100));

function textoSemestre(m: MateriaMalla) {
  return m.semestre === null ? 'Sin semestre en la fuente' : `Semestre ${m.semestre}`;
}

/**
 * Vista interactiva de la malla (RF-20, CU-18, CU-20). Las conexiones representan los
 * prerrequisitos registrados según la fuente: se dibujan una vez por par, sin interpretarlas ni
 * aplicarlas. El detalle de cada materia está disponible con clic, toque o teclado; la tabla final
 * ofrece la misma información en texto.
 */
interface Props {
  detalle: Pick<DetalleMalla, 'materias' | 'relaciones'>;
  /** Cantidad de semestres declarada: los semestres sin materias se muestran como columnas vacías. */
  semestres?: number | null;
  /**
   * Vista previa dentro del formulario de registro: sin panel de detalle, filtros ni tabla. Las
   * conexiones y la tarjeta informativa funcionan igual.
   */
  compacta?: boolean;
}

export default function VistaMalla({ detalle, semestres, compacta = false }: Readonly<Props>) {
  const prefijo = useId().replace(/[^a-zA-Z0-9]/g, '');
  const ventana = useRef<HTMLDivElement>(null);
  const botones = useRef(new Map<string, HTMLButtonElement>());
  const temporizador = useRef<number | undefined>(undefined);
  const ajusteInicial = useRef(false);
  const arrastre = useRef<{ x: number; y: number; izq: number; arriba: number } | undefined>(
    undefined,
  );

  const [seleccion, setSeleccion] = useState<string>();
  const [sobre, setSobre] = useState<{ sigla: string; limite: number }>();
  const [mostrarTodas, setMostrarTodas] = useState(true);
  const [filtro, setFiltro] = useState('todas');
  const [busqueda, setBusqueda] = useState('');
  const [escala, setEscala] = useState(1);
  const [arrastrando, setArrastrando] = useState(false);

  const diseno = useMemo(
    () => disenarMalla(detalle.materias, detalle.relaciones, semestres),
    [detalle.materias, detalle.relaciones, semestres],
  );
  const unicas = useMemo(
    () => relacionesUnicas(detalle.materias, detalle.relaciones),
    [detalle.materias, detalle.relaciones],
  );
  const porSigla = useMemo(
    () => new Map(detalle.materias.map((m) => [m.sigla, m])),
    [detalle.materias],
  );
  const filasRequisitos = useMemo(
    () => prerrequisitosPorMateria(detalle.materias, detalle.relaciones),
    [detalle.materias, detalle.relaciones],
  );
  const [paginaPedida, setPaginaRequisitos] = useState(0);
  const ultimaPagina = Math.max(0, Math.ceil(filasRequisitos.length / TAMANO_PAGINA) - 1);
  const paginaActual = Math.min(paginaPedida, ultimaPagina);
  const paginaRequisitos: Pagina<FilaPrerrequisito> = {
    elementos: filasRequisitos.slice(
      paginaActual * TAMANO_PAGINA,
      (paginaActual + 1) * TAMANO_PAGINA,
    ),
    pagina: paginaActual,
    tamano: TAMANO_PAGINA,
    total: filasRequisitos.length,
  };
  const semestresConMaterias = useMemo(
    () =>
      [...new Set(detalle.materias.flatMap((m) => (m.semestre === null ? [] : [m.semestre])))].sort(
        (a, b) => a - b,
      ),
    [detalle.materias],
  );
  const hayElectivas = detalle.materias.some((m) => m.electiva);

  const prerrequisitosDe = useCallback(
    (sigla: string) => unicas.filter((r) => r.destino === sigla).map((r) => r.origen),
    [unicas],
  );
  const requeridaPor = useCallback(
    (sigla: string) => unicas.filter((r) => r.origen === sigla).map((r) => r.destino),
    [unicas],
  );

  const texto = busqueda.trim().toLocaleLowerCase('es');
  const filtroActivo = filtro !== 'todas' || texto !== '';
  const coincide = useCallback(
    (m: MateriaMalla) => {
      const porFiltro =
        filtro === 'todas' ||
        (filtro === 'electivas' ? m.electiva : `s${m.semestre ?? ''}` === filtro);
      const porTexto =
        texto === '' ||
        m.sigla.toLocaleLowerCase('es').includes(texto) ||
        m.nombre.toLocaleLowerCase('es').includes(texto);
      return porFiltro && porTexto;
    },
    [filtro, texto],
  );
  const coincidencias = filtroActivo ? detalle.materias.filter(coincide).length : 0;

  const previos = useMemo(
    () => new Set(seleccion ? prerrequisitosDe(seleccion) : []),
    [seleccion, prerrequisitosDe],
  );
  const siguientes = useMemo(
    () => new Set(seleccion ? requeridaPor(seleccion) : []),
    [seleccion, requeridaPor],
  );

  // Ajuste inicial al ancho disponible, una sola vez (en la vista previa la malla crece mientras se
  // escribe y no debe cambiar el zoom elegido), sin reducir tanto que el texto deje de leerse.
  useLayoutEffect(() => {
    const ancho = ventana.current?.clientWidth ?? 0;
    if (ajusteInicial.current || ancho === 0) return;
    ajusteInicial.current = true;
    if (diseno.ancho > ancho) {
      setEscala(limitar(Math.max(ESCALA_INICIAL_MIN, ancho / diseno.ancho)));
    }
  }, [diseno.ancho]);

  useEffect(() => () => window.clearTimeout(temporizador.current), []);

  function ajustar() {
    const v = ventana.current;
    if (!v || v.clientWidth === 0) return;
    setEscala(
      limitar(Math.min(v.clientWidth / diseno.ancho, altoMaximoVentana() / diseno.alto, 1)),
    );
  }

  function mostrarInfo(sigla: string) {
    window.clearTimeout(temporizador.current);
    // Borde derecho visible, en coordenadas del lienzo: la tarjeta informativa se abre hacia el
    // lado donde queda a la vista.
    const v = ventana.current;
    const visible = v && v.clientWidth > 0 ? (v.scrollLeft + v.clientWidth) / escala : Infinity;
    setSobre((previo) =>
      previo?.sigla === sigla ? previo : { sigla, limite: Math.min(diseno.ancho, visible) },
    );
  }
  function ocultarInfo() {
    window.clearTimeout(temporizador.current);
    temporizador.current = window.setTimeout(() => setSobre(undefined), ESPERA_OCULTAR_MS);
  }

  function irA(sigla: string) {
    setSeleccion(sigla);
    const boton = botones.current.get(sigla);
    boton?.focus();
    boton?.scrollIntoView?.({ block: 'nearest', inline: 'nearest' });
  }

  function alTeclear(e: KeyboardEvent) {
    if (e.key === 'Escape') {
      setSeleccion(undefined);
      setSobre(undefined);
    }
  }

  function iniciarArrastre(e: PointerEvent<HTMLDivElement>) {
    const v = ventana.current;
    if (!v || e.pointerType !== 'mouse' || e.button !== 0) return;
    if ((e.target as HTMLElement).closest('button, .malla-info')) return;
    arrastre.current = { x: e.clientX, y: e.clientY, izq: v.scrollLeft, arriba: v.scrollTop };
    v.setPointerCapture?.(e.pointerId);
    setArrastrando(true);
  }
  function moverArrastre(e: PointerEvent<HTMLDivElement>) {
    const v = ventana.current;
    const a = arrastre.current;
    if (!v || !a) return;
    v.scrollLeft = a.izq - (e.clientX - a.x);
    v.scrollTop = a.arriba - (e.clientY - a.y);
  }
  function terminarArrastre() {
    arrastre.current = undefined;
    setArrastrando(false);
  }

  function estadoLinea(origen: string, destino: string): EstadoLinea | undefined {
    if (seleccion) {
      if (destino === seleccion) return 'entrante';
      if (origen === seleccion) return 'saliente';
      return mostrarTodas ? 'atenuada' : undefined;
    }
    if (!mostrarTodas) return undefined;
    if (!filtroActivo) return 'normal';
    const a = porSigla.get(origen);
    const b = porSigla.get(destino);
    return (a && coincide(a)) || (b && coincide(b)) ? 'normal' : 'atenuada';
  }

  const lineas = diseno.conexiones
    .map((c) => ({ c, estado: estadoLinea(c.origen, c.destino) }))
    .filter((l): l is { c: (typeof diseno.conexiones)[number]; estado: EstadoLinea } =>
      Boolean(l.estado),
    )
    .sort((p, q) => PRIORIDAD[p.estado] - PRIORIDAD[q.estado]);

  const materiaSeleccionada = seleccion ? porSigla.get(seleccion) : undefined;
  const tarjetaSobre = sobre ? diseno.tarjetas.get(sobre.sigla) : undefined;
  const idInfo = `${prefijo}-info`;

  return (
    <section className="seccion" aria-labelledby="titulo-vista-malla">
      <h3 id="titulo-vista-malla" className="subtitulo">
        {compacta ? 'Vista previa de la malla' : 'Vista por semestre'}
      </h3>

      <div className="malla-barra" role="toolbar" aria-label="Controles del diagrama">
        <div className="malla-barra__grupo" role="group" aria-label="Zoom">
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            aria-label="Alejar"
            onClick={() => setEscala((e) => limitar(e - 0.1))}
            disabled={escala <= ESCALA_MIN}
          >
            −
          </button>
          <output className="malla-barra__zoom" aria-label="Nivel de zoom">
            {Math.round(escala * 100)}%
          </output>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            aria-label="Acercar"
            onClick={() => setEscala((e) => limitar(e + 0.1))}
            disabled={escala >= ESCALA_MAX}
          >
            +
          </button>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            onClick={ajustar}
          >
            Ajustar a la pantalla
          </button>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            onClick={() => setEscala(1)}
          >
            Tamaño real
          </button>
        </div>

        <div className="malla-barra__grupo">
          {!compacta && (
            <>
              <label className="malla-barra__campo">
                <span>Resaltar</span>
                <select value={filtro} onChange={(e) => setFiltro(e.target.value)}>
                  <option value="todas">Todas las materias</option>
                  {semestresConMaterias.map((s) => (
                    <option key={s} value={`s${s}`}>
                      Semestre {s}
                    </option>
                  ))}
                  {hayElectivas && <option value="electivas">Electivas</option>}
                </select>
              </label>
              <label className="malla-barra__campo">
                <span>Buscar</span>
                <input
                  type="search"
                  placeholder="Sigla o nombre"
                  value={busqueda}
                  onChange={(e) => setBusqueda(e.target.value)}
                />
              </label>
            </>
          )}
          <label className="malla-barra__casilla">
            <input
              type="checkbox"
              checked={mostrarTodas}
              onChange={(e) => setMostrarTodas(e.target.checked)}
            />
            Mostrar todas las conexiones
          </label>
        </div>
      </div>
      {filtroActivo && (
        <p className="nota nota--pequena" role="status">
          {coincidencias === 1 ? '1 materia coincide' : `${coincidencias} materias coinciden`}; las
          demás se atenúan, no se ocultan.
        </p>
      )}

      <div
        className={`malla-explorador${compacta ? ' malla-explorador--compacta' : ''}`}
        onKeyDown={alTeclear}
      >
        <div
          ref={ventana}
          className={`malla-ventana${arrastrando ? ' malla-ventana--arrastrando' : ''}`}
          role="group"
          aria-label="Diagrama de la malla por semestre"
          style={{
            height: `min(${altoMaximoVentana()}px, ${Math.ceil(diseno.alto * escala) + 18}px)`,
          }}
          onPointerDown={iniciarArrastre}
          onPointerMove={moverArrastre}
          onPointerUp={terminarArrastre}
          onPointerCancel={terminarArrastre}
        >
          <div
            className="malla-ventana__tamano"
            style={{ width: diseno.ancho * escala, height: diseno.alto * escala }}
          >
            <div
              className="malla-lienzo"
              style={{
                width: diseno.ancho,
                height: diseno.alto,
                transform: `scale(${escala})`,
              }}
            >
              <svg
                className="malla-lienzo__lineas"
                width={diseno.ancho}
                height={diseno.alto}
                aria-hidden="true"
              >
                <defs>
                  {(['normal', 'atenuada', 'entrante', 'saliente'] as const).map((estado) => (
                    <marker
                      key={estado}
                      id={`${prefijo}-punta-${estado}`}
                      className={`malla-punta malla-punta--${estado}`}
                      viewBox="0 0 10 10"
                      refX="9"
                      refY="5"
                      markerWidth="6"
                      markerHeight="6"
                      orient="auto"
                    >
                      <path d="M 0 0 L 10 5 L 0 10 z" />
                    </marker>
                  ))}
                </defs>
                {lineas.map(({ c, estado }) => (
                  <path
                    key={c.clave}
                    d={trazo(c.puntos)}
                    data-relacion={c.clave}
                    data-estado={estado}
                    className={`malla-linea malla-linea--${estado}`}
                    markerEnd={`url(#${prefijo}-punta-${estado})`}
                  />
                ))}
              </svg>

              {diseno.columnas.map((col) => (
                <section
                  key={col.clave}
                  className="malla-col"
                  style={{ left: col.x, width: MEDIDAS.anchoTarjeta }}
                  aria-labelledby={`${prefijo}-${col.clave}`}
                >
                  <h4
                    id={`${prefijo}-${col.clave}`}
                    className="malla-col__titulo"
                    style={{
                      top: MEDIDAS.margen,
                      height: MEDIDAS.altoTitulo,
                      lineHeight: `${MEDIDAS.altoTitulo}px`,
                    }}
                  >
                    {col.titulo}
                  </h4>
                  <ul className="malla-col__lista">
                    {col.materias.map((m) => {
                      const t = diseno.tarjetas.get(m.sigla) as TarjetaDiseno;
                      const esSeleccion = seleccion === m.sigla;
                      const esPrevia = previos.has(m.sigla);
                      const esSiguiente = siguientes.has(m.sigla);
                      const atenuada = seleccion
                        ? !esSeleccion && !esPrevia && !esSiguiente
                        : filtroActivo && !coincide(m);
                      return (
                        <li key={m.id} style={{ top: t.y, height: t.alto }}>
                          <button
                            type="button"
                            ref={(el) => {
                              if (el) botones.current.set(m.sigla, el);
                              else botones.current.delete(m.sigla);
                            }}
                            className={[
                              'malla-tarjeta',
                              m.electiva ? 'malla-tarjeta--electiva' : '',
                              esSeleccion ? 'malla-tarjeta--seleccionada' : '',
                              esPrevia || esSiguiente ? 'malla-tarjeta--relacionada' : '',
                              atenuada ? 'malla-tarjeta--atenuada' : '',
                            ]
                              .filter(Boolean)
                              .join(' ')}
                            aria-pressed={esSeleccion}
                            aria-describedby={sobre?.sigla === m.sigla ? idInfo : undefined}
                            onClick={() => setSeleccion(m.sigla)}
                            onFocus={() => setSeleccion(m.sigla)}
                            onPointerEnter={(e) => {
                              if (e.pointerType === 'mouse') mostrarInfo(m.sigla);
                            }}
                            onPointerLeave={(e) => {
                              if (e.pointerType === 'mouse') ocultarInfo();
                            }}
                          >
                            <span className="malla-tarjeta__cabecera">
                              <span className="malla-tarjeta__sigla">{m.sigla}</span>
                              {esSeleccion && <span className="malla-marca">Seleccionada</span>}
                              {esPrevia && (
                                <span className="malla-marca malla-marca--previa">
                                  Prerrequisito
                                </span>
                              )}
                              {esSiguiente && (
                                <span className="malla-marca malla-marca--siguiente">
                                  La requiere
                                </span>
                              )}
                            </span>
                            <span className="malla-tarjeta__nombre">{m.nombre}</span>
                            {m.electiva && (
                              <span className="malla-tarjeta__electiva">
                                Electiva{m.grupoElectivo ? ` · ${m.grupoElectivo}` : ''}
                              </span>
                            )}
                          </button>
                        </li>
                      );
                    })}
                  </ul>
                </section>
              ))}

              {tarjetaSobre && (
                <InfoMateria
                  id={idInfo}
                  tarjeta={tarjetaSobre}
                  limiteDerecho={sobre?.limite ?? diseno.ancho}
                  escala={escala}
                  previas={prerrequisitosDe(tarjetaSobre.materia.sigla).length}
                  siguientes={requeridaPor(tarjetaSobre.materia.sigla).length}
                  onEntrar={() => mostrarInfo(tarjetaSobre.materia.sigla)}
                  onSalir={ocultarInfo}
                />
              )}
            </div>
          </div>
        </div>

        {!compacta && (
          <aside className="malla-panel" aria-labelledby={`${prefijo}-panel`}>
            <h4 id={`${prefijo}-panel`} className="malla-panel__titulo">
              Detalle de la materia
            </h4>
            {materiaSeleccionada ? (
              <>
                <p className="malla-panel__sigla">{materiaSeleccionada.sigla}</p>
                <p className="malla-panel__nombre">{materiaSeleccionada.nombre}</p>
                <dl className="malla-panel__datos">
                  <div>
                    <dt>Semestre</dt>
                    <dd>{materiaSeleccionada.semestre ?? 'Sin semestre en la fuente'}</dd>
                  </div>
                  <div>
                    <dt>Electiva</dt>
                    <dd>
                      {materiaSeleccionada.electiva
                        ? `Sí${materiaSeleccionada.grupoElectivo ? ` · ${materiaSeleccionada.grupoElectivo}` : ''}`
                        : 'No'}
                    </dd>
                  </div>
                </dl>
                <ListaRelacionadas
                  titulo="Prerrequisitos registrados"
                  siglas={[...previos]}
                  porSigla={porSigla}
                  onIr={irA}
                />
                <ListaRelacionadas
                  titulo="Figura como prerrequisito de"
                  siglas={[...siguientes]}
                  porSigla={porSigla}
                  onIr={irA}
                />
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  onClick={() => setSeleccion(undefined)}
                >
                  Quitar selección
                </button>
              </>
            ) : (
              <p className="nota nota--pequena">
                Seleccione una materia con clic, toque o la tecla Tab para ver su detalle y resaltar
                sus conexiones. Esc quita la selección.
              </p>
            )}
          </aside>
        )}
      </div>

      <ul className="malla-leyenda" aria-label="Leyenda">
        <li>
          <span className="malla-leyenda__caja" aria-hidden="true" /> Materia
        </li>
        <li>
          <span className="malla-leyenda__caja malla-leyenda__caja--electiva" aria-hidden="true" />{' '}
          Electiva (borde discontinuo y rótulo «Electiva»)
        </li>
        <li>
          <span
            className="malla-leyenda__caja malla-leyenda__caja--seleccionada"
            aria-hidden="true"
          />{' '}
          Seleccionada (borde grueso y rótulo «Seleccionada»)
        </li>
        <li>
          <svg width="46" height="12" aria-hidden="true" className="malla-leyenda__linea">
            <line x1="2" y1="6" x2="44" y2="6" className="malla-linea malla-linea--normal" />
          </svg>{' '}
          Prerrequisito según la fuente (la flecha llega a la materia que lo requiere)
        </li>
        <li>
          <svg width="46" height="12" aria-hidden="true" className="malla-leyenda__linea">
            <line x1="2" y1="6" x2="44" y2="6" className="malla-linea malla-linea--entrante" />
          </svg>{' '}
          Continua gruesa: prerrequisito de la seleccionada
        </li>
        <li>
          <svg width="46" height="12" aria-hidden="true" className="malla-leyenda__linea">
            <line x1="2" y1="6" x2="44" y2="6" className="malla-linea malla-linea--saliente" />
          </svg>{' '}
          Discontinua gruesa: la seleccionada figura como prerrequisito
        </li>
      </ul>
      {!compacta && (
        <>
          <p className="nota nota--pequena">
            Cada conexión es un prerrequisito: la materia de origen debe estar aprobada para cursar
            la de destino. No hay correquisitos ni reglas especiales de electivas. El sistema no
            aplica los prerrequisitos a inscripciones ni a la oferta.
          </p>

          <div className="tarjeta tarjeta--tabla">
            <section
              className="tabla-desplazable"
              aria-labelledby="titulo-prerrequisitos"
              tabIndex={0}
            >
              <table>
                <caption id="titulo-prerrequisitos">
                  Prerrequisitos registrados ({filasRequisitos.length}{' '}
                  {filasRequisitos.length === 1 ? 'materia' : 'materias'})
                </caption>
                <thead>
                  <tr>
                    <th scope="col">Materia</th>
                    <th scope="col">Es prerrequisito de</th>
                  </tr>
                </thead>
                <tbody>
                  {filasRequisitos.length === 0 && (
                    <tr>
                      <td colSpan={2} className="tabla__vacia">
                        La versión no tiene prerrequisitos registrados.
                      </td>
                    </tr>
                  )}
                  {paginaRequisitos.elementos.map((f) => (
                    <tr key={f.materia}>
                      <th scope="row" className="celda-materia">
                        {porSigla.get(f.materia)?.nombre ?? f.materia}
                        <span className="celda-secundaria">{f.materia}</span>
                      </th>
                      <td>{unirConY(f.requeridaPor.map((s) => porSigla.get(s)?.nombre ?? s))}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </section>
            <Paginacion resultado={paginaRequisitos} onCambiar={setPaginaRequisitos} />
          </div>
        </>
      )}
    </section>
  );
}

/** Tarjeta informativa al pasar el mouse: junto a la materia, sin taparla, y se puede alcanzar. */
function InfoMateria({
  id,
  tarjeta,
  limiteDerecho,
  escala,
  previas,
  siguientes,
  onEntrar,
  onSalir,
}: Readonly<{
  id: string;
  tarjeta: TarjetaDiseno;
  limiteDerecho: number;
  escala: number;
  previas: number;
  siguientes: number;
  onEntrar: () => void;
  onSalir: () => void;
}>) {
  const m = tarjeta.materia;
  // Se compensa el zoom para que el texto conserve siempre un tamaño legible.
  const ancho = ANCHO_INFO / escala;
  const derecha = tarjeta.x + tarjeta.ancho + 8 / escala;
  const left =
    derecha + ancho <= limiteDerecho || tarjeta.x - 8 / escala - ancho < 0
      ? derecha
      : tarjeta.x - 8 / escala - ancho;
  return (
    <div
      id={id}
      role="tooltip"
      className="malla-info"
      style={{ left, top: tarjeta.y, width: ANCHO_INFO, transform: `scale(${1 / escala})` }}
      onPointerEnter={onEntrar}
      onPointerLeave={onSalir}
    >
      <p className="malla-info__sigla">{m.sigla}</p>
      <p className="malla-info__nombre">{m.nombre}</p>
      <p className="malla-info__dato">
        {textoSemestre(m)}
        {m.electiva ? ` · Electiva${m.grupoElectivo ? ` (${m.grupoElectivo})` : ''}` : ''}
      </p>
      <p className="malla-info__dato">
        Prerrequisitos registrados: {previas} · Figura como prerrequisito de: {siguientes}
      </p>
      <p className="malla-info__ayuda">Haga clic para fijar el detalle.</p>
    </div>
  );
}

function ListaRelacionadas({
  titulo,
  siglas,
  porSigla,
  onIr,
}: Readonly<{
  titulo: string;
  siglas: string[];
  porSigla: Map<string, MateriaMalla>;
  onIr: (sigla: string) => void;
}>) {
  return (
    <div className="malla-panel__grupo">
      <h5 className="malla-panel__subtitulo">
        {titulo} ({siglas.length})
      </h5>
      {siglas.length === 0 ? (
        <p className="nota nota--pequena">Ninguna registrada.</p>
      ) : (
        <ul className="malla-panel__lista" aria-label={titulo}>
          {siglas.map((s) => (
            <li key={s}>
              <button type="button" className="enlace" onClick={() => onIr(s)}>
                <strong>{s}</strong> · {porSigla.get(s)?.nombre}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
