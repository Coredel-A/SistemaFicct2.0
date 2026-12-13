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
  type ReactNode,
} from 'react';
import Icono from '../Icono.tsx';
import {
  disenarMalla,
  MEDIDAS,
  relacionesUnicas,
  trazo,
  type DisenoMalla,
  type TarjetaDiseno,
} from './disenoMalla.ts';
import { claseArea, nombreDe, siglaDe, valoresDe, type Malla, type Nodo } from './modeloMalla.ts';

const ESCALA_MIN = 0.3;
const ESCALA_MAX = 1.6;
const ANCHO_INFO = 250;
const ESPERA_OCULTAR_MS = 250;
const ESCALA_INICIAL_MIN = 0.8;

/** Alto máximo de la ventana del diagrama. */
const altoMaximoVentana = () => Math.max(420, Math.min(window.innerHeight * 0.7, 820));

type EstadoLinea = 'normal' | 'atenuada' | 'entrante' | 'saliente';
const PRIORIDAD: Record<EstadoLinea, number> = { atenuada: 0, normal: 1, saliente: 2, entrante: 3 };

const limitar = (v: number) =>
  Math.min(ESCALA_MAX, Math.max(ESCALA_MIN, Math.round(v * 100) / 100));

const textoSemestre = (m: Nodo) =>
  m.semestre === null ? 'Sin semestre en la fuente' : `Semestre ${m.semestre}`;

const textoTipo = (m: Nodo) =>
  m.electiva ? `Electiva${m.grupoElectivo ? ` · ${m.grupoElectivo}` : ''}` : 'Obligatoria';

interface Props {
  malla: Malla;
  /** Materia seleccionada al abrir, por ejemplo desde la tabla. */
  inicial?: string;
  /** Acciones de la materia seleccionada, al pie de su panel. */
  acciones?: (m: Nodo) => ReactNode;
  /** Botón al final de la barra, por ejemplo «Agregar materia». */
  extra?: ReactNode;
}

/**
 * Diagrama interactivo de la malla (RF-20, CU-18, CU-20). Las conexiones son los prerrequisitos
 * según la fuente: se dibujan una vez por par, sin interpretarlas ni aplicarlas. Se usa con mouse,
 * toque o teclado; las pestañas Materias y Prerrequisitos ofrecen lo mismo en texto.
 */
export default function DiagramaMalla({ malla, inicial, acciones, extra }: Readonly<Props>) {
  const { materias, relaciones, semestres } = malla;
  const prefijo = useId().replace(/[^a-zA-Z0-9]/g, '');
  const raiz = useRef<HTMLDivElement>(null);
  const ventana = useRef<HTMLDivElement>(null);
  const botones = useRef(new Map<string, HTMLButtonElement>());
  const temporizador = useRef<number | undefined>(undefined);
  const ajusteInicial = useRef(false);
  /** Punto del lienzo que debe seguir en el centro al cambiar el zoom. */
  const centro = useRef<{ x: number; y: number } | undefined>(undefined);
  const arrastre = useRef<{ x: number; y: number; izq: number; arriba: number } | undefined>(
    undefined,
  );

  const [elegida, setSeleccion] = useState(inicial);
  const [sobre, setSobre] = useState<{ clave: string; limite: number }>();
  const [mostrarTodas, setMostrarTodas] = useState(true);
  const [verLeyenda, setVerLeyenda] = useState(true);
  const [filtro, setFiltro] = useState('todas');
  const [busqueda, setBusqueda] = useState('');
  const [escala, setEscala] = useState(1);
  const [arrastrando, setArrastrando] = useState(false);
  const [completa, setCompleta] = useState(false);
  const [vista, setVista] = useState({ x: 0, y: 0, ancho: 0, alto: 0 });

  const diseno = useMemo(
    () => disenarMalla(materias, relaciones, semestres),
    [materias, relaciones, semestres],
  );
  const unicas = useMemo(() => relacionesUnicas(materias, relaciones), [materias, relaciones]);
  const porClave = useMemo(() => new Map(materias.map((m) => [m.clave, m])), [materias]);
  // Una materia eliminada del borrador deja de estar seleccionada.
  const seleccion = elegida !== undefined && porClave.has(elegida) ? elegida : undefined;
  const areas = useMemo(() => valoresDe(materias, 'area'), [materias]);
  const menciones = useMemo(() => valoresDe(materias, 'mencion'), [materias]);
  const semestresConMaterias = useMemo(
    () =>
      [...new Set(materias.flatMap((m) => (m.semestre === null ? [] : [m.semestre])))].sort(
        (a, b) => a - b,
      ),
    [materias],
  );
  const hayElectivas = materias.some((m) => m.electiva);
  const hayPorComprobar = materias.some((m) => m.porComprobar);

  const prerrequisitosDe = useCallback(
    (clave: string) => unicas.filter((r) => r.destino === clave).map((r) => r.origen),
    [unicas],
  );
  const requeridaPor = useCallback(
    (clave: string) => unicas.filter((r) => r.origen === clave).map((r) => r.destino),
    [unicas],
  );

  const texto = busqueda.trim().toLocaleLowerCase('es');
  const filtroActivo = filtro !== 'todas' || texto !== '';
  const coincide = (m: Nodo) =>
    (filtro === 'todas' ||
      (filtro === 'electivas' && m.electiva) ||
      (filtro === 'comprobar' && m.porComprobar === true) ||
      filtro === `s${m.semestre ?? ''}` ||
      filtro === `a:${m.area?.trim() ?? ''}` ||
      filtro === `m:${m.mencion?.trim() ?? ''}`) &&
    (texto === '' ||
      m.sigla.toLocaleLowerCase('es').includes(texto) ||
      m.nombre.toLocaleLowerCase('es').includes(texto));
  const coincidencias = filtroActivo ? materias.filter(coincide).length : 0;

  const previos = new Set(seleccion ? prerrequisitosDe(seleccion) : []);
  const siguientes = new Set(seleccion ? requeridaPor(seleccion) : []);

  const medir = useCallback(() => {
    const v = ventana.current;
    if (v) {
      setVista({ x: v.scrollLeft, y: v.scrollTop, ancho: v.clientWidth, alto: v.clientHeight });
    }
  }, []);

  // Ajuste inicial al ancho disponible, una sola vez, sin reducir tanto que el texto no se lea.
  useLayoutEffect(() => {
    const ancho = ventana.current?.clientWidth ?? 0;
    if (ajusteInicial.current || ancho === 0) return;
    ajusteInicial.current = true;
    if (diseno.ancho > ancho) {
      setEscala(limitar(Math.max(ESCALA_INICIAL_MIN, ancho / diseno.ancho)));
    }
  }, [diseno.ancho]);

  useLayoutEffect(() => {
    const v = ventana.current;
    const c = centro.current;
    centro.current = undefined;
    if (v && c) {
      v.scrollLeft = c.x * escala - v.clientWidth / 2;
      v.scrollTop = c.y * escala - v.clientHeight / 2;
    }
    medir();
  }, [escala, completa, medir]);

  useEffect(() => {
    if (inicial) {
      botones.current.get(inicial)?.scrollIntoView?.({ block: 'nearest', inline: 'center' });
    }
  }, [inicial]);

  useEffect(() => {
    const v = ventana.current;
    const observador =
      v && typeof ResizeObserver !== 'undefined' ? new ResizeObserver(medir) : undefined;
    if (v) observador?.observe(v);
    const alCambiar = () => setCompleta(document.fullscreenElement === raiz.current);
    document.addEventListener('fullscreenchange', alCambiar);
    return () => {
      observador?.disconnect();
      document.removeEventListener('fullscreenchange', alCambiar);
      window.clearTimeout(temporizador.current);
    };
  }, [medir]);

  function cambiarEscala(nueva: number) {
    const v = ventana.current;
    if (v) {
      centro.current = {
        x: (v.scrollLeft + v.clientWidth / 2) / escala,
        y: (v.scrollTop + v.clientHeight / 2) / escala,
      };
    }
    setEscala(limitar(nueva));
  }

  function ajustar() {
    const v = ventana.current;
    if (!v || v.clientWidth === 0) return;
    const alto = completa ? v.clientHeight : altoMaximoVentana();
    const justa = Math.min(v.clientWidth / diseno.ancho, alto / diseno.alto, 1);
    setEscala(limitar(Math.floor(justa * 100) / 100));
  }

  /** Lleva al centro la materia seleccionada o, sin selección, el medio de la malla. */
  function centrar() {
    const t = seleccion ? diseno.tarjetas.get(seleccion) : undefined;
    if (t) irAPunto(t.x + t.ancho / 2, t.y + t.alto / 2);
    else irAPunto(diseno.ancho / 2, diseno.alto / 2);
  }

  /** Deja en el centro de la ventana un punto del lienzo. */
  function irAPunto(x: number, y: number) {
    const v = ventana.current;
    if (!v) return;
    v.scrollLeft = x * escala - v.clientWidth / 2;
    v.scrollTop = y * escala - v.clientHeight / 2;
  }

  function mostrarInfo(clave: string) {
    window.clearTimeout(temporizador.current);
    // La tarjeta informativa se abre hacia el lado donde queda a la vista.
    const v = ventana.current;
    const visible = v && v.clientWidth > 0 ? (v.scrollLeft + v.clientWidth) / escala : Infinity;
    setSobre((previo) =>
      previo?.clave === clave ? previo : { clave, limite: Math.min(diseno.ancho, visible) },
    );
  }
  function ocultarInfo() {
    window.clearTimeout(temporizador.current);
    temporizador.current = window.setTimeout(() => setSobre(undefined), ESPERA_OCULTAR_MS);
  }

  function irA(clave: string) {
    setSeleccion(clave);
    const boton = botones.current.get(clave);
    boton?.focus();
    boton?.scrollIntoView?.({ block: 'nearest', inline: 'nearest' });
  }

  function quitarSeleccion() {
    setSeleccion(undefined);
    ventana.current?.focus();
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
    const a = porClave.get(origen);
    const b = porClave.get(destino);
    return (a && coincide(a)) || (b && coincide(b)) ? 'normal' : 'atenuada';
  }

  const lineas = diseno.conexiones
    .map((c) => ({ c, estado: estadoLinea(c.origen, c.destino) }))
    .filter((l): l is { c: (typeof diseno.conexiones)[number]; estado: EstadoLinea } =>
      Boolean(l.estado),
    )
    .sort((p, q) => PRIORIDAD[p.estado] - PRIORIDAD[q.estado]);

  const seleccionada = seleccion ? porClave.get(seleccion) : undefined;
  // La seleccionada ya se detalla en el panel.
  const tarjetaSobre =
    sobre && sobre.clave !== seleccion ? diseno.tarjetas.get(sobre.clave) : undefined;
  const idInfo = `${prefijo}-info`;

  return (
    <div ref={raiz} className={`malla-diagrama${completa ? ' malla-diagrama--completa' : ''}`}>
      <div className="malla-barra" role="toolbar" aria-label="Controles del diagrama">
        <div className="malla-barra__grupo" role="group" aria-label="Zoom">
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            aria-label="Alejar"
            onClick={() => cambiarEscala(escala - 0.1)}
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
            onClick={() => cambiarEscala(escala + 0.1)}
            disabled={escala >= ESCALA_MAX}
          >
            +
          </button>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            onClick={ajustar}
          >
            Ajustar
          </button>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            onClick={() => cambiarEscala(1)}
          >
            Tamaño real
          </button>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            onClick={centrar}
          >
            Centrar
          </button>
          {document.fullscreenEnabled && (
            <button
              type="button"
              className="boton boton--secundario boton--pequeno"
              onClick={() =>
                void (completa ? document.exitFullscreen() : raiz.current?.requestFullscreen())
              }
            >
              {completa ? 'Salir de pantalla completa' : 'Pantalla completa'}
            </button>
          )}
        </div>

        <div className="malla-barra__grupo">
          <label className="malla-barra__campo">
            <span>Buscar</span>
            <input
              type="search"
              placeholder="Sigla o nombre"
              value={busqueda}
              onChange={(e) => setBusqueda(e.target.value)}
            />
          </label>
          <label className="malla-barra__campo">
            <span>Resaltar</span>
            <select value={filtro} onChange={(e) => setFiltro(e.target.value)}>
              <option value="todas">Todas las materias</option>
              {hayPorComprobar && <option value="comprobar">Por comprobar</option>}
              {hayElectivas && <option value="electivas">Electivas</option>}
              <Opciones titulo="Semestre">
                {semestresConMaterias.map((s) => (
                  <option key={s} value={`s${s}`}>
                    Semestre {s}
                  </option>
                ))}
              </Opciones>
              <Opciones titulo="Área">
                {areas.map((a) => (
                  <option key={a} value={`a:${a}`}>
                    {a}
                  </option>
                ))}
              </Opciones>
              <Opciones titulo="Mención">
                {menciones.map((a) => (
                  <option key={a} value={`m:${a}`}>
                    {a}
                  </option>
                ))}
              </Opciones>
            </select>
          </label>
          <label className="malla-barra__casilla">
            <input
              type="checkbox"
              checked={mostrarTodas}
              onChange={(e) => setMostrarTodas(e.target.checked)}
            />
            Conexiones
          </label>
          <label className="malla-barra__casilla">
            <input
              type="checkbox"
              checked={verLeyenda}
              onChange={(e) => setVerLeyenda(e.target.checked)}
            />
            Leyenda
          </label>
          {extra}
        </div>
      </div>
      {filtroActivo && (
        <p className="nota nota--pequena" role="status">
          {coincidencias === 1 ? '1 materia coincide' : `${coincidencias} materias coinciden`}; las
          demás se atenúan, no se ocultan.
        </p>
      )}

      <div
        className={`malla-explorador${seleccionada ? ' malla-explorador--panel' : ''}`}
        onKeyDown={alTeclear}
      >
        <div className="malla-marco">
          <div
            ref={ventana}
            className={`malla-ventana${arrastrando ? ' malla-ventana--arrastrando' : ''}`}
            role="group"
            aria-label="Diagrama de la malla por semestre"
            tabIndex={-1}
            style={
              completa
                ? undefined
                : {
                    height: `min(${altoMaximoVentana()}px, ${Math.ceil(diseno.alto * escala) + 18}px)`,
                  }
            }
            onScroll={medir}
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
                    <h3
                      id={`${prefijo}-${col.clave}`}
                      className="malla-col__titulo"
                      style={{
                        top: MEDIDAS.margen,
                        height: MEDIDAS.altoTitulo,
                        lineHeight: `${MEDIDAS.altoTitulo}px`,
                      }}
                    >
                      {col.titulo}
                    </h3>
                    <ul className="malla-col__lista">
                      {col.materias.map((m) => {
                        const t = diseno.tarjetas.get(m.clave) as TarjetaDiseno;
                        const esSeleccion = seleccion === m.clave;
                        const esPrevia = previos.has(m.clave);
                        const esSiguiente = siguientes.has(m.clave);
                        const relacionada = esSeleccion || esPrevia || esSiguiente;
                        const atenuada = seleccion ? !relacionada : filtroActivo && !coincide(m);
                        return (
                          <li key={m.clave} style={{ top: t.y, height: t.alto }}>
                            <button
                              type="button"
                              ref={(el) => {
                                if (el) botones.current.set(m.clave, el);
                                else botones.current.delete(m.clave);
                              }}
                              className={[
                                `malla-tarjeta${claseArea(areas, m.area)}`,
                                m.electiva && 'malla-tarjeta--electiva',
                                esSeleccion && 'malla-tarjeta--seleccionada',
                                (esPrevia || esSiguiente) && 'malla-tarjeta--relacionada',
                                atenuada && 'malla-tarjeta--atenuada',
                              ]
                                .filter(Boolean)
                                .join(' ')}
                              aria-pressed={esSeleccion}
                              aria-describedby={sobre?.clave === m.clave ? idInfo : undefined}
                              onClick={() => setSeleccion(m.clave)}
                              onFocus={() => setSeleccion(m.clave)}
                              onPointerEnter={(e) => {
                                if (e.pointerType === 'mouse') mostrarInfo(m.clave);
                              }}
                              onPointerLeave={(e) => {
                                if (e.pointerType === 'mouse') ocultarInfo();
                              }}
                            >
                              <span className="malla-tarjeta__cabecera">
                                <span className="malla-tarjeta__sigla">{siglaDe(m)}</span>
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
                                {m.porComprobar && !relacionada && (
                                  <span className="malla-marca malla-marca--comprobar">
                                    Por comprobar
                                  </span>
                                )}
                              </span>
                              <span className="malla-tarjeta__nombre">{nombreDe(m)}</span>
                              {m.electiva && (
                                <span className="malla-tarjeta__electiva">{textoTipo(m)}</span>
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
                    previas={prerrequisitosDe(tarjetaSobre.materia.clave).length}
                    siguientes={requeridaPor(tarjetaSobre.materia.clave).length}
                    onEntrar={() => mostrarInfo(tarjetaSobre.materia.clave)}
                    onSalir={ocultarInfo}
                  />
                )}
              </div>
            </div>
          </div>
          <Minimapa diseno={diseno} escala={escala} vista={vista} onIr={irAPunto} />
        </div>

        {seleccionada && (
          <aside className="malla-panel" aria-labelledby={`${prefijo}-panel`}>
            <div className="malla-panel__cabecera">
              <h3 id={`${prefijo}-panel`} className="malla-panel__titulo">
                Detalle de la materia
              </h3>
              <button
                type="button"
                className="boton-icono"
                aria-label="Quitar selección"
                onClick={quitarSeleccion}
              >
                <Icono nombre="cerrar" />
              </button>
            </div>
            <p className="malla-panel__sigla">{siglaDe(seleccionada)}</p>
            <p className="malla-panel__nombre">{nombreDe(seleccionada)}</p>
            <dl className="malla-panel__datos">
              {[
                ['Semestre', seleccionada.semestre ?? 'Sin semestre en la fuente'],
                ['Tipo', textoTipo(seleccionada)],
                ['Área', seleccionada.area],
                ['Mención', seleccionada.mencion],
              ]
                .filter(([, valor]) => valor)
                .map(([etiqueta, valor]) => (
                  <div key={etiqueta}>
                    <dt>{etiqueta}</dt>
                    <dd>{valor}</dd>
                  </div>
                ))}
            </dl>
            <ListaRelacionadas
              titulo="Prerrequisitos"
              claves={[...previos]}
              porClave={porClave}
              onIr={irA}
            />
            <ListaRelacionadas
              titulo="Es prerrequisito de"
              claves={[...siguientes]}
              porClave={porClave}
              onIr={irA}
            />
            {acciones && <div className="malla-panel__acciones">{acciones(seleccionada)}</div>}
          </aside>
        )}
      </div>

      {verLeyenda && <Leyenda areas={areas} />}
      <p className="nota nota--pequena malla-ayuda">
        Elija una materia para ver su detalle y resaltar sus conexiones; Esc quita la selección.
        Cada flecha va del prerrequisito a la materia que lo exige. El sistema no los aplica a
        inscripciones ni a la oferta.
      </p>
    </div>
  );
}

/** Grupo de opciones; se omite si está vacío. */
function Opciones({ titulo, children }: Readonly<{ titulo: string; children: ReactNode[] }>) {
  return children.length > 0 ? <optgroup label={titulo}>{children}</optgroup> : null;
}

/**
 * Vista reducida para ubicarse y desplazarse cuando la malla no entra en la ventana. Es una ayuda
 * para el mouse: con teclado se recorre por materias.
 */
function Minimapa({
  diseno,
  escala,
  vista,
  onIr,
}: Readonly<{
  diseno: DisenoMalla;
  escala: number;
  vista: { x: number; y: number; ancho: number; alto: number };
  onIr: (x: number, y: number) => void;
}>) {
  const holgura = 20;
  const cabe =
    diseno.ancho * escala <= vista.ancho + holgura && diseno.alto * escala <= vista.alto + holgura;
  if (vista.ancho === 0 || cabe) return null;
  function mover(e: PointerEvent<SVGSVGElement>) {
    if (e.buttons !== 1) return;
    const r = e.currentTarget.getBoundingClientRect();
    onIr(
      ((e.clientX - r.left) / r.width) * diseno.ancho,
      ((e.clientY - r.top) / r.height) * diseno.alto,
    );
  }
  return (
    <svg
      className="malla-minimapa"
      viewBox={`0 0 ${diseno.ancho} ${diseno.alto}`}
      aria-hidden="true"
      onPointerDown={(e) => {
        e.currentTarget.setPointerCapture?.(e.pointerId);
        mover(e);
      }}
      onPointerMove={mover}
    >
      {[...diseno.tarjetas].map(([clave, t]) => (
        <rect key={clave} x={t.x} y={t.y} width={t.ancho} height={t.alto} rx="8" />
      ))}
      <rect
        className="malla-minimapa__vista"
        x={vista.x / escala}
        y={vista.y / escala}
        width={Math.min(vista.ancho / escala, diseno.ancho)}
        height={Math.min(vista.alto / escala, diseno.alto)}
      />
    </svg>
  );
}

function LineaLeyenda({ estado }: Readonly<{ estado: EstadoLinea }>) {
  return (
    <svg width="46" height="12" aria-hidden="true" className="malla-leyenda__linea">
      <line x1="2" y1="6" x2="44" y2="6" className={`malla-linea malla-linea--${estado}`} />
    </svg>
  );
}

function Leyenda({ areas }: Readonly<{ areas: string[] }>) {
  return (
    <ul className="malla-leyenda" aria-label="Leyenda">
      <li>
        <span className="malla-leyenda__caja" aria-hidden="true" /> Obligatoria
      </li>
      <li>
        <span className="malla-leyenda__caja malla-leyenda__caja--electiva" aria-hidden="true" />{' '}
        Electiva
      </li>
      <li>
        <span
          className="malla-leyenda__caja malla-leyenda__caja--seleccionada"
          aria-hidden="true"
        />{' '}
        Seleccionada
      </li>
      <li>
        <LineaLeyenda estado="normal" /> Prerrequisito
      </li>
      <li>
        <LineaLeyenda estado="entrante" /> Prerrequisito de la seleccionada
      </li>
      <li>
        <LineaLeyenda estado="saliente" /> La seleccionada es prerrequisito
      </li>
      {areas.map((a) => (
        <li key={a}>
          <span
            className={`malla-leyenda__caja malla-leyenda__caja--area${claseArea(areas, a)}`}
            aria-hidden="true"
          />{' '}
          {a}
        </li>
      ))}
    </ul>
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
      <p className="malla-info__sigla">{siglaDe(m)}</p>
      <p className="malla-info__nombre">{nombreDe(m)}</p>
      <p className="malla-info__dato">
        {[textoSemestre(m), textoTipo(m), m.area, m.mencion].filter(Boolean).join(' · ')}
      </p>
      <p className="malla-info__dato">
        Prerrequisitos: {previas} · Es prerrequisito de: {siguientes}
      </p>
    </div>
  );
}

function ListaRelacionadas({
  titulo,
  claves,
  porClave,
  onIr,
}: Readonly<{
  titulo: string;
  claves: string[];
  porClave: Map<string, Nodo>;
  onIr: (clave: string) => void;
}>) {
  return (
    <div className="malla-panel__grupo">
      <h4 className="malla-panel__subtitulo">
        {titulo} ({claves.length})
      </h4>
      {claves.length === 0 ? (
        <p className="nota nota--pequena">Ninguna.</p>
      ) : (
        <ul className="malla-panel__lista" aria-label={titulo}>
          {claves.map((c) => {
            const m = porClave.get(c) as Nodo;
            return (
              <li key={c}>
                <button type="button" className="enlace" onClick={() => onIr(c)}>
                  <strong>{siglaDe(m)}</strong> · {nombreDe(m)}
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}
