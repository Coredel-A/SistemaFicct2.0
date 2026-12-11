import { useEffect, useState, type FormEvent, type ReactNode } from 'react';
import { Link, Route, Routes, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  ETIQUETA_ACTIVIDAD,
  listarGestiones,
  obtenerGestion,
  registrarAvance,
  registrarGestion,
  rutaDocumentoPoa,
  type Actividad,
  type DetalleGestion,
  type EstadoActividad,
  type ResumenGestion,
} from '../../api/poa.ts';
import { fecha, fechaHora, monto, porcentaje } from '../../formato.ts';
import Cajon from '../Cajon.tsx';
import CajonFormulario from '../CajonFormulario.tsx';
import {
  Campo,
  Datos,
  EstadoVacio,
  Etiqueta,
  Indicador,
  LineaDeTiempo,
  type Tono,
} from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useAvisoCambios, useNavegacionModulo } from '../navegacion.tsx';
import TablaDatos, { type Columna } from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';

interface Props {
  puedeRegistrar: boolean;
  /** Solo el Director ve presupuesto, montos ejecutados y el PDF. */
  puedeVerMontos: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const TONO_ACTIVIDAD: Record<EstadoActividad, Tono> = {
  PENDIENTE: 'neutra',
  EN_CURSO: 'info',
  CUMPLIDA: 'exito',
};

function EstadoActividadEtiqueta({ estado }: Readonly<{ estado: EstadoActividad }>) {
  return <Etiqueta tono={TONO_ACTIVIDAD[estado]}>{ETIQUETA_ACTIVIDAD[estado]}</Etiqueta>;
}

const SIN_MONTOS =
  'El presupuesto, los montos ejecutados y el PDF firmado solo los ve el Director.';

/**
 * POA de la carrera (Incremento 5, MOD-11; RF-22, CU-22; validación del 2026-12-11). El Director
 * carga a mano el POA firmado que entrega la contadora de la JAF, con su PDF, y registra el avance
 * de cada actividad. Coordinación y Secretaría consultan el avance sin montos. Direcciones: `/poa`,
 * `/poa/nuevo` y `/poa/:id`.
 */
export default function ModuloPoa(props: Readonly<Props>) {
  return (
    <Routes>
      <Route index element={<ListaGestiones {...props} />} />
      {props.puedeRegistrar && (
        <Route
          path="nuevo"
          element={<FormularioGestion onSesionTerminada={props.onSesionTerminada} />}
        />
      )}
      <Route path=":id" element={<GestionRuta {...props} />} />
    </Routes>
  );
}

function useMigas(): Miga[] {
  const { ruta } = useNavegacionModulo();
  return [{ etiqueta: 'POA', ruta: ruta() }];
}

function GestionRuta(props: Readonly<Props>) {
  const id = Number(useParams().id);
  return <DetalleGestionVista key={id} id={id} {...props} />;
}

function ListaGestiones({ puedeRegistrar, puedeVerMontos, onSesionTerminada }: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const [gestiones, setGestiones] = useState<ResumenGestion[]>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    listarGestiones()
      .then((g) => vigente && setGestiones(g))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  const columnas: Columna<ResumenGestion>[] = [
    { titulo: 'Gestión', celda: (g) => <Link to={ruta(`/${g.id}`)}>POA {g.anio}</Link> },
    { titulo: 'Actividades', celda: (g) => g.actividades, clase: 'tabla__numero' },
    { titulo: 'Cumplidas', celda: (g) => g.cumplidas, clase: 'tabla__numero' },
    { titulo: 'En curso', celda: (g) => g.enCurso, clase: 'tabla__numero' },
    { titulo: 'Pendientes', celda: (g) => g.pendientes, clase: 'tabla__numero' },
    {
      titulo: 'Avance físico',
      celda: (g) => porcentaje(g.avancePromedio),
      clase: 'tabla__numero',
    },
  ];
  if (puedeVerMontos) {
    columnas.push(
      { titulo: 'Presupuesto', celda: (g) => monto(g.presupuestoTotal), clase: 'tabla__numero' },
      { titulo: 'Asignado', celda: (g) => monto(g.presupuestoAsignado), clase: 'tabla__numero' },
      { titulo: 'Ejecutado', celda: (g) => monto(g.montoEjecutado), clase: 'tabla__numero' },
      {
        titulo: 'Ejecución',
        celda: (g) => porcentaje(g.porcentajeEjecucion),
        clase: 'tabla__numero',
      },
    );
  }

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="POA"
        descripcion="Plan Operativo Anual de la carrera, cargado a mano desde el POA firmado. Compare el avance de las actividades entre gestiones."
        acciones={
          puedeRegistrar && (
            <button type="button" className="boton boton--primario" onClick={() => ir('/nuevo')}>
              Registrar POA
            </button>
          )
        }
      />
      {!puedeVerMontos && <p className="nota">{SIN_MONTOS}</p>}
      <MensajeError error={error} />
      <TablaDatos
        titulo="Comparación por gestión"
        total={gestiones?.length}
        filas={gestiones}
        error={Boolean(error)}
        clave={(g) => g.id}
        vacio={
          <EstadoVacio titulo="Sin POA registrados" icono="documento">
            {puedeRegistrar
              ? 'Registre el POA firmado de una gestión para empezar.'
              : 'El Director aún no registró ningún POA.'}
          </EstadoVacio>
        }
        columnas={columnas}
      />
    </div>
  );
}

interface FilaActividad {
  clave: number;
  descripcion: string;
  meta: string;
  presupuesto: string;
}

function filaVacia(clave: number): FilaActividad {
  return { clave, descripcion: '', meta: '', presupuesto: '' };
}

function FormularioGestion({
  onSesionTerminada,
}: Readonly<{ onSesionTerminada: (error: ErrorApi) => void }>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  const [anio, setAnio] = useState('');
  const [presupuesto, setPresupuesto] = useState('');
  const [observacion, setObservacion] = useState('');
  const [documento, setDocumento] = useState<File>();
  const [filas, setFilas] = useState<FilaActividad[]>([filaVacia(1)]);
  const [siguiente, setSiguiente] = useState(2);
  const [enviando, setEnviando] = useState(false);
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const { aviso, liberar } = useAvisoCambios(
    [anio, presupuesto, observacion].some((v) => v !== '') ||
      documento !== undefined ||
      filas.some((f) => f.descripcion || f.meta || f.presupuesto),
  );

  const asignado = filas.reduce((s, f) => s + (Number(f.presupuesto) || 0), 0);
  const total = Number(presupuesto) || 0;

  function cambiar(clave: number, campo: keyof Omit<FilaActividad, 'clave'>, valor: string) {
    setFilas((fs) => fs.map((f) => (f.clave === clave ? { ...f, [campo]: valor } : f)));
  }

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (!documento) return;
    setEnviando(true);
    try {
      const g = await registrarGestion(
        {
          anio: Number(anio),
          presupuestoTotal: Number(presupuesto),
          observacion: observacion.trim() || null,
          actividades: filas.map((f) => ({
            descripcion: f.descripcion.trim(),
            meta: f.meta.trim(),
            presupuestoAsignado: Number(f.presupuesto),
          })),
        },
        documento,
      );
      liberar();
      ir(`/${g.gestion.id}`, { reemplazar: true });
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <div className="seccion">
      {aviso}
      <EncabezadoPagina
        titulo="Registrar POA"
        migas={migas}
        descripcion="Copie las metas y actividades del POA firmado y adjunte su PDF. Se registra un POA por gestión y no se modifica después; el avance se agrega por actividad."
      />
      <form className="tarjeta formulario" onSubmit={enviar} aria-label="Registrar POA">
        <Campo id="poa-anio" etiqueta="Gestión (año)">
          <input
            id="poa-anio"
            type="number"
            required
            min={2000}
            max={2100}
            value={anio}
            onChange={(e) => setAnio(e.target.value)}
          />
        </Campo>
        <Campo id="poa-presupuesto" etiqueta="Presupuesto total (Bs)">
          <input
            id="poa-presupuesto"
            type="number"
            required
            min={0}
            step="0.01"
            value={presupuesto}
            onChange={(e) => setPresupuesto(e.target.value)}
          />
        </Campo>
        <Campo id="poa-documento" etiqueta="POA firmado (PDF)" completo>
          <input
            id="poa-documento"
            type="file"
            accept=".pdf,application/pdf"
            onChange={(e) => setDocumento(e.target.files?.[0])}
          />
        </Campo>
        <Campo id="poa-observacion" etiqueta="Observación" opcional completo>
          <textarea
            id="poa-observacion"
            rows={2}
            maxLength={1000}
            value={observacion}
            onChange={(e) => setObservacion(e.target.value)}
          />
        </Campo>

        <fieldset className="campo--completo grupo-campos">
          <legend>Actividades ({filas.length})</legend>
          {filas.map((f, i) => (
            <div key={f.clave} className="formulario grupo-campos__fila">
              <Campo id={`actividad-${f.clave}-descripcion`} etiqueta={`Actividad ${i + 1}`}>
                <input
                  id={`actividad-${f.clave}-descripcion`}
                  required
                  maxLength={500}
                  value={f.descripcion}
                  onChange={(e) => cambiar(f.clave, 'descripcion', e.target.value)}
                />
              </Campo>
              <Campo id={`actividad-${f.clave}-meta`} etiqueta="Meta">
                <input
                  id={`actividad-${f.clave}-meta`}
                  required
                  maxLength={500}
                  value={f.meta}
                  onChange={(e) => cambiar(f.clave, 'meta', e.target.value)}
                />
              </Campo>
              <Campo id={`actividad-${f.clave}-presupuesto`} etiqueta="Presupuesto asignado (Bs)">
                <input
                  id={`actividad-${f.clave}-presupuesto`}
                  type="number"
                  required
                  min={0}
                  step="0.01"
                  value={f.presupuesto}
                  onChange={(e) => cambiar(f.clave, 'presupuesto', e.target.value)}
                />
              </Campo>
              {filas.length > 1 && (
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  onClick={() => setFilas((fs) => fs.filter((x) => x.clave !== f.clave))}
                >
                  Quitar <span className="solo-lector">actividad {i + 1}</span>
                </button>
              )}
            </div>
          ))}
          <button
            type="button"
            className="boton boton--secundario"
            onClick={() => {
              setFilas((fs) => [...fs, filaVacia(siguiente)]);
              setSiguiente((n) => n + 1);
            }}
          >
            Agregar actividad
          </button>
          <p className="nota" role="status">
            Asignado a actividades: {monto(asignado)} de {monto(total)}.
            {total > 0 &&
              asignado > total &&
              ' Supera el presupuesto total; revise el POA firmado.'}
          </p>
        </fieldset>

        <MensajeError error={error} />
        <div className="formulario__acciones">
          <button type="submit" className="boton boton--primario" disabled={enviando || !documento}>
            {enviando ? 'Registrando…' : 'Registrar POA'}
          </button>
          <button type="button" className="boton boton--secundario" onClick={() => ir('')}>
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}

function DetalleGestionVista({
  id,
  puedeRegistrar,
  onSesionTerminada,
}: Readonly<Props & { id: number }>) {
  const migas = useMigas();
  const notificar = useNotificar();
  const [detalle, setDetalle] = useState<DetalleGestion>();
  const [avanzando, setAvanzando] = useState<Actividad>();
  const [viendo, setViendo] = useState<Actividad>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerGestion(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const g = detalle?.gestion;
  const montos = detalle?.conMontos ?? false;
  const columnas: Columna<Actividad>[] = [
    { titulo: 'N.º', celda: (a) => a.orden, clase: 'tabla__numero' },
    {
      titulo: 'Actividad',
      celda: (a) => (
        <>
          <span className="celda-principal">{a.descripcion}</span>
          <span className="celda-secundaria">Meta: {a.meta}</span>
        </>
      ),
    },
    {
      titulo: 'Estado',
      celda: (a) => <EstadoActividadEtiqueta estado={a.avance?.estado ?? 'PENDIENTE'} />,
    },
    {
      titulo: 'Avance',
      celda: (a) => (
        <>
          <span className="celda-principal">{porcentaje(a.avance?.porcentajeAvance ?? 0)}</span>
          {a.avance && <span className="celda-secundaria">al {fecha(a.avance.fechaCorte)}</span>}
        </>
      ),
      clase: 'tabla__numero',
    },
  ];
  if (montos) {
    columnas.push(
      { titulo: 'Asignado', celda: (a) => monto(a.presupuestoAsignado), clase: 'tabla__numero' },
      {
        titulo: 'Ejecutado',
        celda: (a) => monto(a.avance?.montoEjecutado ?? 0),
        clase: 'tabla__numero',
      },
    );
  }
  columnas.push({
    titulo: <span className="solo-lector">Acciones</span>,
    clase: 'tabla__acciones',
    celda: (a) => (
      <>
        {a.historial.length > 0 && (
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            onClick={() => setViendo(a)}
          >
            Historial ({a.historial.length}){' '}
            <span className="solo-lector">de la actividad {a.orden}</span>
          </button>
        )}
        {puedeRegistrar && (
          <button
            type="button"
            className="boton boton--primario boton--pequeno"
            onClick={() => setAvanzando(a)}
          >
            Registrar avance <span className="solo-lector">de la actividad {a.orden}</span>
          </button>
        )}
      </>
    ),
  });

  return (
    <div className="seccion">
      <EncabezadoPagina titulo={g ? `POA ${g.anio}` : 'POA'} migas={migas} />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && g && (
        <>
          <p className="mensaje mensaje--info">{detalle.aviso}</p>
          <ul className="indicadores" aria-label="Resumen de la gestión">
            <Indicador icono="documento" valor={g.actividades} titulo="actividades" />
            <Indicador
              icono="correcto"
              valor={g.cumplidas}
              titulo="cumplidas"
              detalle={`${g.enCurso} en curso · ${g.pendientes} pendientes`}
              tono={g.actividades > 0 && g.cumplidas === g.actividades ? 'bien' : undefined}
            />
            <Indicador
              icono="cambios"
              valor={porcentaje(g.avancePromedio)}
              titulo="avance físico"
            />
            {montos && (
              <Indicador
                icono="horario"
                valor={porcentaje(g.porcentajeEjecucion)}
                titulo="ejecución"
                detalle={`${monto(g.montoEjecutado)} de ${monto(g.presupuestoAsignado)}`}
              />
            )}
          </ul>
          {!montos && <p className="nota">{SIN_MONTOS}</p>}
          <div className="detalle__rejilla">
            <div className="detalle__principal">
              <TablaDatos
                titulo="Actividades"
                total={detalle.actividades.length}
                filas={detalle.actividades}
                clave={(a) => a.id}
                vacio="El POA no tiene actividades."
                columnas={columnas}
              />
            </div>
            <aside className="detalle__lateral" aria-label="Datos del POA">
              <section className="tarjeta" aria-labelledby="titulo-datos-poa">
                <h2 id="titulo-datos-poa">Datos</h2>
                <Datos
                  filas={[
                    ...(montos
                      ? ([['Presupuesto total', monto(g.presupuestoTotal)]] as [string, string][])
                      : []),
                    ['Observación', detalle.observacion],
                    [
                      'Registrado por',
                      `${g.registradoPor.nombreCompleto} · ${fechaHora(g.registradoEn)}`,
                    ],
                    ...(detalle.documento
                      ? ([
                          [
                            'POA firmado',
                            <a
                              key="pdf"
                              className="enlace"
                              href={rutaDocumentoPoa(g.id, detalle.documento.id)}
                              download
                            >
                              {detalle.documento.nombre}
                            </a>,
                          ],
                        ] as [string, ReactNode][])
                      : []),
                  ]}
                />
              </section>
            </aside>
          </div>
          {avanzando && (
            <FormularioAvance
              actividad={avanzando}
              conMontos={montos}
              onCerrar={() => setAvanzando(undefined)}
              onRegistrado={(d) => {
                setDetalle(d);
                setAvanzando(undefined);
                notificar(`Avance de la actividad ${avanzando.orden} registrado.`);
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
          {viendo && (
            <Cajon
              titulo={`Historial de la actividad ${viendo.orden}`}
              subtitulo={viendo.descripcion}
              onCerrar={() => setViendo(undefined)}
            >
              <LineaDeTiempo
                hitos={viendo.historial.map((h) => ({
                  id: h.id,
                  titulo: `${ETIQUETA_ACTIVIDAD[h.estado]} · ${porcentaje(h.porcentajeAvance)} al ${fecha(h.fechaCorte)}`,
                  meta: `${h.registradoPor.nombreCompleto} · ${fechaHora(h.registradoEn)}`,
                  tono: h.estado === 'CUMPLIDA' ? 'exito' : undefined,
                  children: (
                    <>
                      {montos && <p>Ejecutado acumulado: {monto(h.montoEjecutado)}</p>}
                      {h.observacion && <p className="texto-largo">{h.observacion}</p>}
                      {h.documento && (
                        <a
                          className="enlace"
                          href={rutaDocumentoPoa(g.id, h.documento.id)}
                          download
                        >
                          {h.documento.nombre}
                        </a>
                      )}
                    </>
                  ),
                }))}
              />
            </Cajon>
          )}
        </>
      )}
    </div>
  );
}

function FormularioAvance({
  actividad,
  conMontos,
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  actividad: Actividad;
  conMontos: boolean;
  onCerrar: () => void;
  onRegistrado: (d: DetalleGestion) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const anterior = actividad.avance;
  const [fechaCorte, setFechaCorte] = useState('');
  const [avance, setAvance] = useState('');
  const [ejecutado, setEjecutado] = useState('');
  const [estado, setEstado] = useState<EstadoActividad>(anterior?.estado ?? 'EN_CURSO');
  const [observacion, setObservacion] = useState('');
  const [documento, setDocumento] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(
        await registrarAvance(
          actividad.id,
          {
            fechaCorte,
            porcentajeAvance: Number(avance),
            montoEjecutado: Number(ejecutado),
            estado,
            observacion: observacion.trim() || null,
          },
          documento,
        ),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo={`Registrar avance de la actividad ${actividad.orden}`}
      subtitulo={actividad.descripcion}
      sucio={[fechaCorte, avance, ejecutado, observacion].some((v) => v !== '') || !!documento}
      ocupado={enviando}
      error={error}
      textoEnviar="Registrar avance"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo
        id="avance-fecha"
        etiqueta="Fecha de corte"
        ayuda={anterior && `Último corte: ${fecha(anterior.fechaCorte)}.`}
      >
        <input
          id="avance-fecha"
          type="date"
          required
          min={anterior?.fechaCorte}
          value={fechaCorte}
          onChange={(e) => setFechaCorte(e.target.value)}
        />
      </Campo>
      <Campo id="avance-porcentaje" etiqueta="Avance físico (%)">
        <input
          id="avance-porcentaje"
          type="number"
          required
          min={0}
          max={100}
          step="0.01"
          value={avance}
          onChange={(e) => setAvance(e.target.value)}
        />
      </Campo>
      <Campo
        id="avance-ejecutado"
        etiqueta="Monto ejecutado acumulado (Bs)"
        ayuda={conMontos ? `Asignado: ${monto(actividad.presupuestoAsignado)}.` : undefined}
      >
        <input
          id="avance-ejecutado"
          type="number"
          required
          min={0}
          step="0.01"
          value={ejecutado}
          onChange={(e) => setEjecutado(e.target.value)}
        />
      </Campo>
      <Campo id="avance-estado" etiqueta="Estado de la actividad">
        <select
          id="avance-estado"
          value={estado}
          onChange={(e) => setEstado(e.target.value as EstadoActividad)}
        >
          {(Object.keys(ETIQUETA_ACTIVIDAD) as EstadoActividad[]).map((e) => (
            <option key={e} value={e}>
              {ETIQUETA_ACTIVIDAD[e]}
            </option>
          ))}
        </select>
      </Campo>
      <Campo id="avance-observacion" etiqueta="Observación" opcional completo>
        <textarea
          id="avance-observacion"
          rows={2}
          maxLength={1000}
          value={observacion}
          onChange={(e) => setObservacion(e.target.value)}
        />
      </Campo>
      <Campo id="avance-documento" etiqueta="Respaldo (PDF)" opcional>
        <input
          id="avance-documento"
          type="file"
          accept=".pdf,application/pdf"
          onChange={(e) => setDocumento(e.target.files?.[0])}
        />
      </Campo>
    </CajonFormulario>
  );
}
