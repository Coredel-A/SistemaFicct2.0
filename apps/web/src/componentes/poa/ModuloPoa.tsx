import { useEffect, useState } from 'react';
import { Route, Routes, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  agregarDocumento,
  ETIQUETA_ACTIVIDAD,
  ETIQUETA_DOCUMENTO,
  obtenerGestion,
  registrarAvance,
  rutaDocumentoPoa,
  type Actividad,
  type DetalleGestion,
  type EstadoActividad,
  type TipoDocumento,
} from '../../api/poa.ts';
import { fecha, fechaHora, monto, porcentaje, tamano } from '../../formato.ts';
import Cajon from '../Cajon.tsx';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, Etiqueta, Indicador, LineaDeTiempo, type Tono } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useNavegacionModulo } from '../navegacion.tsx';
import Pestanas, { type Pestana } from '../Pestanas.tsx';
import TablaDatos, { type Columna } from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import { GraficoBarras, TarjetaGrafico, type Serie } from './graficos.tsx';
import RegistroPoa from './RegistroPoa.tsx';
import ResumenPoa from './ResumenPoa.tsx';
import { SIN_MONTOS } from './textos.ts';
import VisorPdf from './VisorPdf.tsx';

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

/**
 * POA de la carrera (Incremento 5, MOD-11; RF-22, CU-22). Otra unidad lo elabora; el Director lo
 * recibe, guarda el documento firmado o el digital, comprueba los datos que el sistema lee de él y
 * ve cómo cambian entre gestiones. Coordinación y Secretaría consultan sin montos. Direcciones:
 * `/poa`, `/poa/nuevo` y `/poa/:id`.
 */
export default function ModuloPoa(props: Readonly<Props>) {
  return (
    <Routes>
      <Route index element={<ResumenPoa {...props} />} />
      {props.puedeRegistrar && (
        <Route
          path="nuevo"
          element={<RegistroRuta onSesionTerminada={props.onSesionTerminada} />}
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

function RegistroRuta(props: Readonly<Pick<Props, 'onSesionTerminada'>>) {
  return <RegistroPoa migas={useMigas()} {...props} />;
}

function GestionRuta(props: Readonly<Props>) {
  const id = Number(useParams().id);
  return <DetalleGestionVista key={id} id={id} {...props} />;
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
  const [pestana, setPestana] = useState('actividades');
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
    { titulo: 'N.º', celda: (a) => a.codigo ?? a.orden },
    {
      titulo: 'Actividad',
      celda: (a) => (
        <>
          <span className="celda-principal">{a.descripcion}</span>
          <span className="celda-secundaria">
            {[
              a.meta && `Meta: ${a.meta}`,
              a.indicador && `Indicador: ${a.indicador}`,
              a.responsable,
            ]
              .filter(Boolean)
              .join(' · ') || 'Sin meta'}
          </span>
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

  const pestanas: Pestana[] = [
    {
      id: 'actividades',
      titulo: 'Actividades',
      icono: 'materia',
      cantidad: detalle?.actividades.length,
    },
    ...(montos
      ? ([
          { id: 'distribucion', titulo: 'Distribución', icono: 'cambios' },
          { id: 'documentos', titulo: 'Documentos', icono: 'documento' },
        ] satisfies Pestana[])
      : []),
  ];

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo={g ? `POA ${g.anio}` : 'POA'}
        migas={migas}
        descripcion={
          g &&
          `Registrado por ${g.registradoPor.nombreCompleto} el ${fechaHora(g.registradoEn)}. ${detalle.aviso}`
        }
      />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && g && (
        <>
          <ul className="indicadores poa-indicadores" aria-label="Resumen de la gestión">
            {montos && (
              <Indicador
                icono="documento"
                valor={monto(g.presupuestoTotal)}
                titulo="presupuesto total"
                detalle={
                  g.presupuestoAsignado !== g.presupuestoTotal &&
                  `${monto(g.presupuestoAsignado)} en actividades`
                }
              />
            )}
            {g.conAvance > 0 ? (
              <>
                <Indicador
                  icono="correcto"
                  valor={g.cumplidas}
                  titulo="cumplidas"
                  detalle={`${g.enCurso} en curso · ${g.pendientes} ${g.pendientes === 1 ? 'pendiente' : 'pendientes'}`}
                  tono={g.actividades > 0 && g.cumplidas === g.actividades ? 'bien' : undefined}
                />
                <Indicador
                  icono="cambios"
                  valor={porcentaje(g.avancePromedio)}
                  titulo="avance físico"
                />
              </>
            ) : (
              <Indicador icono="materia" valor={g.actividades} titulo="actividades, sin avance" />
            )}
            {montos && g.conAvance > 0 && (
              <Indicador
                icono="horario"
                valor={porcentaje(g.porcentajeEjecucion)}
                titulo="ejecución"
                detalle={`${monto(g.montoEjecutado)} ejecutados`}
              />
            )}
          </ul>
          {!montos && <p className="nota">{SIN_MONTOS}</p>}
          {detalle.observacion && (
            <p className="nota texto-largo">Observación: {detalle.observacion}</p>
          )}
          <Pestanas
            etiqueta="Contenido del POA"
            pestanas={pestanas}
            activa={pestana}
            onCambiar={setPestana}
          >
            {pestana === 'actividades' && (
              <TablaDatos
                titulo="Actividades"
                total={detalle.actividades.length}
                filas={detalle.actividades}
                clave={(a) => a.id}
                vacio="El POA no tiene actividades."
                columnas={columnas}
              />
            )}
            {pestana === 'distribucion' && <Distribucion detalle={detalle} />}
            {pestana === 'documentos' && (
              <Documentos
                detalle={detalle}
                puedeRegistrar={puedeRegistrar}
                onCambio={setDetalle}
                onSesionTerminada={onSesionTerminada}
              />
            )}
          </Pestanas>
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

/** Cómo se reparte el presupuesto de la gestión entre actividades y partidas. */
function Distribucion({ detalle }: Readonly<{ detalle: DetalleGestion }>) {
  const g = detalle.gestion;
  const asignado: Serie = { nombre: 'Asignado', color: 'uno' };
  const ejecutado: Serie = { nombre: 'Ejecutado', color: 'dos' };
  const conAvance = g.conAvance > 0;
  const parte = (valor: number | null, total: number) =>
    total > 0 ? porcentaje(Math.round(((valor ?? 0) / total) * 1000) / 10) : '—';
  const totalPartidas = detalle.partidas.reduce((s, p) => s + p.monto, 0);
  return (
    <div className="poa-graficos">
      <TarjetaGrafico
        titulo="Por actividad"
        descripcion={`Presupuesto asignado en ${g.anio}${conAvance ? ' y ejecutado según el último avance' : ''}, de mayor a menor.`}
        series={conAvance ? [asignado, ejecutado] : [asignado]}
      >
        <GraficoBarras
          etiqueta="Presupuesto por actividad"
          formato={monto}
          series={conAvance ? [asignado, ejecutado] : [asignado]}
          filas={[...detalle.actividades]
            .sort((a, b) => (b.presupuestoAsignado ?? 0) - (a.presupuestoAsignado ?? 0))
            .map((a) => ({
              clave: String(a.id),
              nombre: a.descripcion,
              valores: [a.presupuestoAsignado, a.avance?.montoEjecutado ?? null],
              nota: `${monto(a.presupuestoAsignado)} · ${parte(a.presupuestoAsignado, g.presupuestoAsignado ?? 0)}`,
            }))}
        />
      </TarjetaGrafico>
      {detalle.partidas.length > 0 ? (
        <TarjetaGrafico
          titulo="Por partida de gasto"
          descripcion={`Según el documento de ${g.anio}.`}
          series={[asignado]}
        >
          <GraficoBarras
            etiqueta="Presupuesto por partida"
            formato={monto}
            series={[asignado]}
            filas={detalle.partidas.map((p, i) => ({
              clave: String(i),
              nombre: p.codigo ? `${p.codigo} · ${p.descripcion}` : p.descripcion,
              valores: [p.monto],
              nota: `${monto(p.monto)} · ${parte(p.monto, totalPartidas)}`,
            }))}
          />
        </TarjetaGrafico>
      ) : (
        <p className="nota">Este POA se registró sin presupuesto por partida de gasto.</p>
      )}
    </div>
  );
}

const TIPOS: TipoDocumento[] = ['FIRMADO', 'DIGITAL'];

/** El POA firmado y el digital, para verlos en la página, descargarlos o agregar el que falta. */
function Documentos({
  detalle,
  puedeRegistrar,
  onCambio,
  onSesionTerminada,
}: Readonly<{
  detalle: DetalleGestion;
  puedeRegistrar: boolean;
  onCambio: (d: DetalleGestion) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const notificar = useNotificar();
  const { documentos, gestion } = detalle;
  const [elegido, setElegido] = useState<number>();
  const [agregando, setAgregando] = useState<TipoDocumento>();
  const [archivo, setArchivo] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const vigentes = TIPOS.map((t) => documentos.find((d) => d.tipo === t)).filter((d) => !!d);
  const visto = documentos.find((d) => d.id === elegido) ?? vigentes[0];

  async function enviar() {
    if (!agregando) return;
    if (!archivo) {
      setError({ mensaje: 'Elija el PDF.', detalles: [] });
      return;
    }
    setEnviando(true);
    setError(undefined);
    try {
      const d = await agregarDocumento(gestion.id, agregando, archivo);
      onCambio(d);
      setElegido(d.documentos[0]?.id);
      notificar(`${ETIQUETA_DOCUMENTO[agregando]} agregado.`);
      setAgregando(undefined);
      setArchivo(undefined);
    } catch (e) {
      manejar(e);
    } finally {
      setEnviando(false);
    }
  }

  return (
    <div className="poa-documentos">
      <section className="tarjeta" aria-labelledby="titulo-docs">
        <h2 id="titulo-docs">Documentos</h2>
        <ul className="poa-documentos__lista">
          {documentos.map((d) => (
            <li key={d.id}>
              <button
                type="button"
                className="poa-documentos__opcion"
                aria-pressed={d.id === visto?.id}
                onClick={() => setElegido(d.id)}
              >
                <strong>
                  {ETIQUETA_DOCUMENTO[d.tipo]}
                  {!vigentes.includes(d) && ' (anterior)'}
                </strong>
                <span>{d.nombre}</span>
                <span className="nota nota--pequena">
                  {tamano(d.tamanoBytes)} · {fechaHora(d.registradoEn)}
                </span>
              </button>
              <a className="enlace" href={rutaDocumentoPoa(gestion.id, d.id)} download>
                Descargar <span className="solo-lector">{d.nombre}</span>
              </a>
            </li>
          ))}
        </ul>
        {puedeRegistrar && (
          <div className="formulario__acciones">
            {TIPOS.map((t) => {
              const falta = !documentos.some((d) => d.tipo === t);
              return (
                <button
                  key={t}
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  onClick={() => setAgregando(t)}
                >
                  {falta ? 'Agregar' : 'Subir otro'} {t === 'FIRMADO' ? 'firmado' : 'digital'}
                </button>
              );
            })}
          </div>
        )}
      </section>
      {visto && (
        <section className="tarjeta" aria-label={ETIQUETA_DOCUMENTO[visto.tipo]}>
          <VisorPdf
            fuente={rutaDocumentoPoa(gestion.id, visto.id)}
            titulo={`${ETIQUETA_DOCUMENTO[visto.tipo]}: ${visto.nombre}`}
          />
        </section>
      )}
      {agregando && (
        <CajonFormulario
          titulo={`${ETIQUETA_DOCUMENTO[agregando]} de ${gestion.anio}`}
          subtitulo="Los datos registrados no cambian y los documentos anteriores se conservan."
          sucio={!!archivo}
          ocupado={enviando}
          error={error}
          textoEnviar="Agregar documento"
          onEnviar={() => void enviar()}
          onCerrar={() => {
            setAgregando(undefined);
            setArchivo(undefined);
            setError(undefined);
          }}
        >
          <Campo id="poa-otro-documento" etiqueta="Documento (PDF)" completo>
            <input
              id="poa-otro-documento"
              type="file"
              accept=".pdf,application/pdf"
              aria-required="true"
              onChange={(e) => setArchivo(e.target.files?.[0])}
            />
          </Campo>
        </CajonFormulario>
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
