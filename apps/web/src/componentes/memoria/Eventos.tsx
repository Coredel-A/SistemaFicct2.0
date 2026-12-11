import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import {
  ETIQUETA_DOCUMENTO_EVENTO,
  agregarDocumentoEvento,
  listarEventos,
  listarParticipantes,
  listarTiposEvento,
  metaEventos,
  obtenerEvento,
  registrarEvento,
  registrarParticipante,
  rutaDocumentoEvento,
  type DetalleEvento,
  type MetaEventos,
  type Participante,
} from '../../api/memoria.ts';
import { fecha, fechaHora } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import {
  BarraFiltros,
  Campo,
  Datos,
  EstadoVacio,
  Indicador,
  type FiltroAplicado,
} from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import { CabeceraArea } from './comun.tsx';
import { useListado, type PropsArea } from './useListado.ts';

const MESES = [
  'enero',
  'febrero',
  'marzo',
  'abril',
  'mayo',
  'junio',
  'julio',
  'agosto',
  'septiembre',
  'octubre',
  'noviembre',
  'diciembre',
];

function fechas(inicio: string, fin: string): string {
  return inicio === fin ? fecha(inicio) : `${fecha(inicio)} – ${fecha(fin)}`;
}

/** Eventos académicos frente a la meta mensual de referencia, con su asistencia y documentos. */
export default function Eventos({ puedeRegistrar, onSesionTerminada }: Readonly<PropsArea>) {
  const { ir, ruta } = useNavegacionModulo();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const hoy = new Date();
  const anioActual = hoy.getFullYear();
  const [filtro, setFiltro] = useState<{ texto?: string; anio?: number }>({});
  const [texto, setTexto] = useState('');
  const [anio, setAnio] = useState('');
  const { resultado, setPagina } = useListado(listarEventos, filtro, manejar);
  const [meta, setMeta] = useState<MetaEventos>();
  const [registrando, setRegistrando] = useState(false);

  useEffect(() => {
    let vigente = true;
    metaEventos(anioActual)
      .then((m) => vigente && setMeta(m))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [anioActual, manejar]);

  const aplicados: FiltroAplicado[] = [];
  if (filtro.texto)
    aplicados.push({
      clave: 'texto',
      texto: `«${filtro.texto}»`,
      quitar: () => setFiltro((f) => ({ ...f, texto: undefined })),
    });
  if (filtro.anio)
    aplicados.push({
      clave: 'anio',
      texto: `Año ${filtro.anio}`,
      quitar: () => setFiltro((f) => ({ ...f, anio: undefined })),
    });

  return (
    <>
      <CabeceraArea
        titulo="Eventos"
        descripcion="Seminarios, talleres y demás eventos académicos, con su asistencia y sus certificados en PDF. El sistema no envía certificados."
        accion={
          puedeRegistrar && (
            <button
              type="button"
              className="boton boton--primario"
              onClick={() => setRegistrando(true)}
            >
              Registrar evento
            </button>
          )
        }
      />
      {meta && <ResumenMeta meta={meta} mesActual={hoy.getMonth() + 1} />}
      <BarraFiltros
        etiqueta="Buscar eventos"
        onBuscar={() => {
          setPagina(0);
          setFiltro({ texto: texto.trim() || undefined, anio: Number(anio) || undefined });
        }}
        aplicados={aplicados}
        principales={
          <>
            <Campo id="eventos-texto" etiqueta="Nombre, tipo o expositor" completo>
              <input
                id="eventos-texto"
                type="search"
                maxLength={200}
                value={texto}
                onChange={(e) => setTexto(e.target.value)}
              />
            </Campo>
            <Campo id="eventos-anio" etiqueta="Año">
              <input
                id="eventos-anio"
                type="number"
                min={2000}
                max={2100}
                value={anio}
                onChange={(e) => setAnio(e.target.value)}
              />
            </Campo>
          </>
        }
      />
      <MensajeError error={error} />
      <TablaDatos
        titulo="Eventos"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(e) => e.id}
        vacio={
          <EstadoVacio titulo="Sin eventos" icono="horario">
            No hay eventos con ese filtro.
          </EstadoVacio>
        }
        columnas={[
          {
            titulo: 'Evento',
            celda: (e) => (
              <>
                <Link to={ruta(`/eventos/${e.id}`)}>{e.nombre}</Link>
                <span className="celda-secundaria">{e.tipo}</span>
              </>
            ),
          },
          { titulo: 'Fechas', celda: (e) => fechas(e.fechaInicio, e.fechaFin) },
          { titulo: 'Expositor', celda: (e) => e.expositor },
          {
            titulo: 'Asistentes',
            clase: 'tabla__numero',
            celda: (e) =>
              e.participantesEstimados
                ? `${e.asistentes} de ${e.participantesEstimados}`
                : e.asistentes,
          },
        ]}
        pie={<Paginacion resultado={resultado} onCambiar={setPagina} />}
      />
      {registrando && (
        <FormularioEvento
          onCerrar={() => setRegistrando(false)}
          onRegistrado={(d) => ir(`/eventos/${d.evento.id}`)}
          onSesionTerminada={onSesionTerminada}
        />
      )}
    </>
  );
}

/** Mes actual frente a la meta y meses del año que la alcanzaron (referencia, no obligación). */
function ResumenMeta({ meta, mesActual }: Readonly<{ meta: MetaEventos; mesActual: number }>) {
  const actual = meta.meses.find((m) => m.mes === mesActual)?.eventos ?? 0;
  const transcurridos = meta.meses.filter((m) => m.mes < mesActual);
  const alcanzados = transcurridos.filter((m) => m.eventos >= meta.meta).length;
  const total = meta.meses.reduce((s, m) => s + m.eventos, 0);
  return (
    <ul className="indicadores" aria-label={`Meta de eventos ${meta.anio}`}>
      <Indicador
        icono="horario"
        valor={`${actual} de ${meta.meta}`}
        titulo={`eventos en ${MESES[mesActual - 1] ?? ''}`}
        detalle={`Meta de referencia: ${meta.meta} por mes`}
        tono={actual >= meta.meta ? 'bien' : 'aviso'}
      />
      <Indicador
        icono="correcto"
        valor={`${alcanzados} de ${transcurridos.length}`}
        titulo="meses anteriores con la meta"
        detalle={`${total} eventos en ${meta.anio}`}
      />
    </ul>
  );
}

function FormularioEvento({
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  onCerrar: () => void;
  onRegistrado: (d: DetalleEvento) => void;
  onSesionTerminada: PropsArea['onSesionTerminada'];
}>) {
  const [nombre, setNombre] = useState('');
  const [tipo, setTipo] = useState('');
  const [inicio, setInicio] = useState('');
  const [fin, setFin] = useState('');
  const [lugar, setLugar] = useState('');
  const [expositor, setExpositor] = useState('');
  const [estimados, setEstimados] = useState('');
  const [tipos, setTipos] = useState<string[]>([]);
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    listarTiposEvento()
      .then((t) => vigente && setTipos(t))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(
        await registrarEvento({
          nombre: nombre.trim(),
          tipo: tipo.trim(),
          fechaInicio: inicio,
          fechaFin: fin,
          lugarOEnlace: lugar.trim(),
          expositor: expositor.trim(),
          participantesEstimados: Number(estimados) || null,
        }),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar evento"
      sucio={[nombre, tipo, inicio, fin, lugar, expositor, estimados].some((v) => v !== '')}
      ocupado={enviando}
      error={error}
      textoEnviar="Registrar evento"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="evento-nombre" etiqueta="Nombre" completo>
        <input
          id="evento-nombre"
          required
          maxLength={200}
          value={nombre}
          onChange={(e) => setNombre(e.target.value)}
        />
      </Campo>
      <Campo id="evento-tipo" etiqueta="Tipo" ayuda="Elija uno ya usado o escriba otro.">
        <input
          id="evento-tipo"
          required
          maxLength={60}
          list="evento-tipos"
          value={tipo}
          onChange={(e) => setTipo(e.target.value)}
        />
        <datalist id="evento-tipos">
          {tipos.map((t) => (
            <option key={t} value={t} />
          ))}
        </datalist>
      </Campo>
      <Campo id="evento-inicio" etiqueta="Fecha de inicio">
        <input
          id="evento-inicio"
          type="date"
          required
          value={inicio}
          onChange={(e) => setInicio(e.target.value)}
        />
      </Campo>
      <Campo id="evento-fin" etiqueta="Fecha de fin">
        <input
          id="evento-fin"
          type="date"
          required
          min={inicio || undefined}
          value={fin}
          onChange={(e) => setFin(e.target.value)}
        />
      </Campo>
      <Campo id="evento-lugar" etiqueta="Lugar o enlace" completo>
        <input
          id="evento-lugar"
          required
          maxLength={300}
          value={lugar}
          onChange={(e) => setLugar(e.target.value)}
        />
      </Campo>
      <Campo id="evento-expositor" etiqueta="Expositor">
        <input
          id="evento-expositor"
          required
          maxLength={200}
          value={expositor}
          onChange={(e) => setExpositor(e.target.value)}
        />
      </Campo>
      <Campo id="evento-estimados" etiqueta="Participantes estimados" opcional>
        <input
          id="evento-estimados"
          type="number"
          min={1}
          value={estimados}
          onChange={(e) => setEstimados(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function listarDelEvento(filtro: { eventoId: number; texto?: string }, pagina: number) {
  return listarParticipantes(filtro.eventoId, { texto: filtro.texto }, pagina);
}

/** Detalle del evento: datos, asistentes paginados y documentos (lista y certificados). */
export function DetalleEventoVista({
  id,
  puedeRegistrar,
  onSesionTerminada,
}: Readonly<PropsArea & { id: number }>) {
  const { ruta } = useNavegacionModulo();
  const notificar = useNotificar();
  const [detalle, setDetalle] = useState<DetalleEvento>();
  const [texto, setTexto] = useState('');
  const [filtro, setFiltro] = useState<{ eventoId: number; texto?: string }>({ eventoId: id });
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const asistentes = useListado(listarDelEvento, filtro, manejar);
  const [accion, setAccion] = useState<
    { tipo: 'asistente' } | { tipo: 'lista' } | { tipo: 'certificado'; participante: Participante }
  >();

  useEffect(() => {
    let vigente = true;
    obtenerEvento(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const e = detalle?.evento;
  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo={e ? e.nombre : 'Evento'}
        migas={[{ etiqueta: 'Eventos', ruta: ruta('/eventos') }]}
        sobretitulo={e && `${e.tipo} · ${fechas(e.fechaInicio, e.fechaFin)}`}
        acciones={
          puedeRegistrar &&
          e && (
            <>
              <button
                type="button"
                className="boton boton--primario"
                onClick={() => setAccion({ tipo: 'asistente' })}
              >
                Registrar asistente
              </button>
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => setAccion({ tipo: 'lista' })}
              >
                Adjuntar lista de asistencia
              </button>
            </>
          )
        }
      />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && e && (
        <>
          <p className="mensaje mensaje--info">{detalle.aviso}</p>
          <div className="detalle__rejilla">
            <div className="detalle__principal">
              <BarraFiltros
                etiqueta="Buscar asistentes"
                onBuscar={() => {
                  asistentes.setPagina(0);
                  setFiltro({ eventoId: id, texto: texto.trim() || undefined });
                }}
                principales={
                  <Campo id="asistentes-texto" etiqueta="Nombre, registro o correo" completo>
                    <input
                      id="asistentes-texto"
                      type="search"
                      maxLength={200}
                      value={texto}
                      onChange={(ev) => setTexto(ev.target.value)}
                    />
                  </Campo>
                }
              />
              <TablaDatos
                titulo="Asistentes"
                total={asistentes.resultado?.total}
                filas={asistentes.resultado?.elementos}
                error={Boolean(error)}
                clave={(p) => p.id}
                vacio={
                  <EstadoVacio titulo="Sin asistentes" icono="grupo">
                    {filtro.texto
                      ? 'Ningún asistente coincide con la búsqueda.'
                      : 'Registre a los asistentes a partir de la lista firmada.'}
                  </EstadoVacio>
                }
                columnas={[
                  {
                    titulo: 'Nombre',
                    celda: (p) => (
                      <>
                        <span className="celda-principal">{p.nombreCompleto}</span>
                        {p.registroUniversitario && (
                          <span className="celda-secundaria">
                            Registro {p.registroUniversitario}
                          </span>
                        )}
                      </>
                    ),
                  },
                  {
                    titulo: 'Contacto',
                    celda: (p) => (
                      <>
                        <span className="celda-principal">{p.correo}</span>
                        {p.celular && <span className="celda-secundaria">{p.celular}</span>}
                      </>
                    ),
                  },
                  {
                    titulo: 'Certificado',
                    celda: (p) =>
                      p.certificados > 0 ? (
                        'Adjunto'
                      ) : puedeRegistrar ? (
                        <button
                          type="button"
                          className="boton boton--secundario boton--pequeno"
                          onClick={() => setAccion({ tipo: 'certificado', participante: p })}
                        >
                          Adjuntar{' '}
                          <span className="solo-lector">certificado de {p.nombreCompleto}</span>
                        </button>
                      ) : (
                        'Sin certificado'
                      ),
                  },
                ]}
                pie={
                  <Paginacion resultado={asistentes.resultado} onCambiar={asistentes.setPagina} />
                }
              />
              <TablaDatos
                titulo="Documentos"
                total={detalle.documentos.length}
                filas={detalle.documentos}
                clave={(d) => d.id}
                vacio="Sin lista de asistencia ni certificados adjuntos."
                columnas={[
                  {
                    titulo: 'Documento',
                    celda: (d) => (
                      <a
                        className="enlace"
                        href={rutaDocumentoEvento(e.id, d.documento.id)}
                        download
                      >
                        {d.documento.nombre}
                      </a>
                    ),
                  },
                  {
                    titulo: 'Tipo',
                    celda: (d) =>
                      d.participanteNombre
                        ? `${ETIQUETA_DOCUMENTO_EVENTO[d.tipo]} de ${d.participanteNombre}`
                        : ETIQUETA_DOCUMENTO_EVENTO[d.tipo],
                  },
                  {
                    titulo: 'Adjuntado',
                    celda: (d) => (
                      <>
                        <span className="celda-principal">{d.registradoPor.nombreCompleto}</span>
                        <span className="celda-secundaria">{fechaHora(d.registradoEn)}</span>
                      </>
                    ),
                  },
                ]}
              />
            </div>
            <aside className="detalle__lateral" aria-label="Datos del evento">
              <section className="tarjeta" aria-labelledby="titulo-datos-evento">
                <h2 id="titulo-datos-evento">Datos</h2>
                <Datos
                  filas={[
                    ['Lugar o enlace', e.lugarOEnlace],
                    ['Expositor', e.expositor],
                    ['Asistentes', e.asistentes],
                    ['Participantes estimados', e.participantesEstimados],
                    [
                      'Registrado por',
                      `${e.registradoPor.nombreCompleto} · ${fechaHora(e.registradoEn)}`,
                    ],
                  ]}
                />
              </section>
            </aside>
          </div>
          {accion?.tipo === 'asistente' && (
            <FormularioAsistente
              eventoId={e.id}
              onCerrar={() => setAccion(undefined)}
              onRegistrado={(p) => {
                setAccion(undefined);
                asistentes.recargar();
                setDetalle((d) =>
                  d ? { ...d, evento: { ...d.evento, asistentes: d.evento.asistentes + 1 } } : d,
                );
                notificar(`Asistente ${p.nombreCompleto} registrado.`);
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
          {(accion?.tipo === 'lista' || accion?.tipo === 'certificado') && (
            <FormularioDocumento
              eventoId={e.id}
              participante={accion.tipo === 'certificado' ? accion.participante : undefined}
              onCerrar={() => setAccion(undefined)}
              onRegistrado={(d) => {
                setAccion(undefined);
                setDetalle(d);
                asistentes.recargar();
                notificar('Documento adjuntado.');
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
        </>
      )}
    </div>
  );
}

function FormularioAsistente({
  eventoId,
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  eventoId: number;
  onCerrar: () => void;
  onRegistrado: (p: Participante) => void;
  onSesionTerminada: PropsArea['onSesionTerminada'];
}>) {
  const [nombre, setNombre] = useState('');
  const [registro, setRegistro] = useState('');
  const [correo, setCorreo] = useState('');
  const [celular, setCelular] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(
        await registrarParticipante(eventoId, {
          nombreCompleto: nombre.trim(),
          registroUniversitario: registro.trim() || null,
          correo: correo.trim(),
          celular: celular.trim() || null,
        }),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar asistente"
      subtitulo="Solo los datos necesarios para la asistencia y el certificado (Ley 164). Un correo por evento."
      sucio={[nombre, registro, correo, celular].some((v) => v !== '')}
      ocupado={enviando}
      error={error}
      textoEnviar="Registrar asistente"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="asistente-nombre" etiqueta="Nombre completo" completo>
        <input
          id="asistente-nombre"
          required
          maxLength={200}
          value={nombre}
          onChange={(e) => setNombre(e.target.value)}
        />
      </Campo>
      <Campo id="asistente-correo" etiqueta="Correo">
        <input
          id="asistente-correo"
          type="email"
          required
          maxLength={200}
          value={correo}
          onChange={(e) => setCorreo(e.target.value)}
        />
      </Campo>
      <Campo id="asistente-registro" etiqueta="Registro universitario" opcional>
        <input
          id="asistente-registro"
          maxLength={20}
          value={registro}
          onChange={(e) => setRegistro(e.target.value)}
        />
      </Campo>
      <Campo id="asistente-celular" etiqueta="Celular" opcional>
        <input
          id="asistente-celular"
          type="tel"
          maxLength={30}
          value={celular}
          onChange={(e) => setCelular(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function FormularioDocumento({
  eventoId,
  participante,
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  eventoId: number;
  /** Con participante, es su certificado; sin él, la lista de asistencia. */
  participante?: Participante;
  onCerrar: () => void;
  onRegistrado: (d: DetalleEvento) => void;
  onSesionTerminada: PropsArea['onSesionTerminada'];
}>) {
  const [documento, setDocumento] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const titulo = participante ? 'Adjuntar certificado' : 'Adjuntar lista de asistencia';

  async function enviar() {
    if (!documento) return;
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(
        await agregarDocumentoEvento(
          eventoId,
          participante ? 'CERTIFICADO' : 'LISTA_ASISTENCIA',
          participante?.id ?? null,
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
      titulo={titulo}
      subtitulo={
        participante
          ? `Certificado de ${participante.nombreCompleto}. Se guarda vinculado al evento; el sistema no lo envía.`
          : 'Lista de asistencia firmada, escaneada en PDF.'
      }
      sucio={documento !== undefined}
      ocupado={enviando}
      habilitado={documento !== undefined}
      error={error}
      textoEnviar={titulo}
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="evento-documento" etiqueta="Documento (PDF)">
        <input
          id="evento-documento"
          type="file"
          accept=".pdf,application/pdf"
          onChange={(ev) => setDocumento(ev.target.files?.[0])}
        />
      </Campo>
    </CajonFormulario>
  );
}
