import { useEffect, useState } from 'react';
import {
  ETIQUETA_ESTADO_TRABAJO,
  ETIQUETA_TIPO_TRABAJO,
  cambiarEstadoTrabajo,
  listarTrabajos,
  obtenerTrabajo,
  registrarTrabajo,
  type DetalleTrabajo,
  type EstadoTrabajo,
  type TipoTrabajo,
  type Trabajo,
} from '../../api/memoria.ts';
import { fecha, fechaHora } from '../../formato.ts';
import BuscadorDocentes, { type OpcionDocente } from '../BuscadorDocentes.tsx';
import Cajon from '../Cajon.tsx';
import CajonFormulario from '../CajonFormulario.tsx';
import {
  BarraFiltros,
  Campo,
  EstadoVacio,
  Etiqueta,
  LineaDeTiempo,
  type FiltroAplicado,
  type Tono,
} from '../comunes.tsx';
import MensajeError from '../MensajeError.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import { CabeceraArea, CeldaEstudiante } from './comun.tsx';
import { useListado, type PropsArea } from './useListado.ts';

const TONO: Record<EstadoTrabajo, Tono> = {
  EN_CURSO: 'info',
  CONCLUIDO: 'exito',
  CANCELADO: 'apagada',
};

interface Filtro {
  texto?: string;
  tipo?: TipoTrabajo;
}

/** Tesis, proyectos de grado e investigaciones docentes, con su tutor y su estado. */
export default function Trabajos({ puedeRegistrar, onSesionTerminada }: Readonly<PropsArea>) {
  const notificar = useNotificar();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const [filtro, setFiltro] = useState<Filtro>({});
  const [texto, setTexto] = useState('');
  const { resultado, setPagina, recargar } = useListado(listarTrabajos, filtro, manejar);
  const [registrando, setRegistrando] = useState(false);
  const [cambiando, setCambiando] = useState<Trabajo>();

  const aplicados: FiltroAplicado[] = [];
  if (filtro.texto)
    aplicados.push({
      clave: 'texto',
      texto: `«${filtro.texto}»`,
      quitar: () => setFiltro((f) => ({ ...f, texto: undefined })),
    });

  return (
    <>
      <CabeceraArea
        titulo="Trabajos de grado e investigaciones"
        descripcion="Tesis, proyectos de grado e investigaciones docentes con su tutor y su línea de investigación."
        accion={
          puedeRegistrar && (
            <button
              type="button"
              className="boton boton--primario"
              onClick={() => setRegistrando(true)}
            >
              Registrar trabajo
            </button>
          )
        }
      />
      <BarraFiltros
        etiqueta="Buscar trabajos"
        onBuscar={() => {
          setPagina(0);
          setFiltro((f) => ({ ...f, texto: texto.trim() || undefined }));
        }}
        aplicados={aplicados}
        principales={
          <>
            <Campo id="trabajos-texto" etiqueta="Título, estudiante o línea" completo>
              <input
                id="trabajos-texto"
                type="search"
                maxLength={200}
                value={texto}
                onChange={(e) => setTexto(e.target.value)}
              />
            </Campo>
            <Campo id="trabajos-tipo" etiqueta="Tipo">
              <select
                id="trabajos-tipo"
                value={filtro.tipo ?? ''}
                onChange={(e) => {
                  setPagina(0);
                  setFiltro((f) => ({
                    ...f,
                    tipo: (e.target.value || undefined) as TipoTrabajo | undefined,
                  }));
                }}
              >
                <option value="">Todos</option>
                {(Object.keys(ETIQUETA_TIPO_TRABAJO) as TipoTrabajo[]).map((t) => (
                  <option key={t} value={t}>
                    {ETIQUETA_TIPO_TRABAJO[t]}
                  </option>
                ))}
              </select>
            </Campo>
          </>
        }
      />
      <MensajeError error={error} />
      <TablaDatos
        titulo="Trabajos"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(t) => t.id}
        vacio={
          <EstadoVacio titulo="Sin trabajos" icono="documento">
            No hay trabajos con ese filtro.
          </EstadoVacio>
        }
        columnas={[
          {
            titulo: 'Título',
            celda: (t) => (
              <>
                <span className="celda-principal">{t.titulo}</span>
                <span className="celda-secundaria">{t.lineaInvestigacion}</span>
              </>
            ),
          },
          { titulo: 'Tipo', celda: (t) => ETIQUETA_TIPO_TRABAJO[t.tipo] },
          {
            titulo: 'Estudiante',
            celda: (t) => (
              <CeldaEstudiante nombre={t.estudianteNombre} registro={t.estudianteRegistro} />
            ),
          },
          { titulo: 'Tutor', celda: (t) => t.tutor.nombreCompleto },
          { titulo: 'Registro', celda: (t) => fecha(t.fechaRegistro) },
          {
            titulo: 'Estado',
            celda: (t) => (
              <Etiqueta tono={TONO[t.estado]}>{ETIQUETA_ESTADO_TRABAJO[t.estado]}</Etiqueta>
            ),
          },
          {
            titulo: <span className="solo-lector">Acciones</span>,
            clase: 'tabla__acciones',
            celda: (t) => (
              <button
                type="button"
                className="boton boton--secundario boton--pequeno"
                onClick={() => setCambiando(t)}
              >
                {puedeRegistrar && t.estado === 'EN_CURSO' ? 'Registrar estado' : 'Historial'}{' '}
                <span className="solo-lector">de {t.titulo}</span>
              </button>
            ),
          },
        ]}
        pie={<Paginacion resultado={resultado} onCambiar={setPagina} />}
      />
      {registrando && (
        <FormularioTrabajo
          onCerrar={() => setRegistrando(false)}
          onRegistrado={(d) => {
            setRegistrando(false);
            recargar();
            notificar(`Trabajo «${d.trabajo.titulo}» registrado.`);
          }}
          onSesionTerminada={onSesionTerminada}
        />
      )}
      {cambiando && (
        <FormularioEstado
          trabajo={cambiando}
          puedeRegistrar={puedeRegistrar}
          onCerrar={() => setCambiando(undefined)}
          onRegistrado={(d) => {
            setCambiando(undefined);
            recargar();
            notificar(`Trabajo ${ETIQUETA_ESTADO_TRABAJO[d.trabajo.estado].toLowerCase()}.`);
          }}
          onSesionTerminada={onSesionTerminada}
        />
      )}
    </>
  );
}

function FormularioTrabajo({
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  onCerrar: () => void;
  onRegistrado: (d: DetalleTrabajo) => void;
  onSesionTerminada: PropsArea['onSesionTerminada'];
}>) {
  const [titulo, setTitulo] = useState('');
  const [tipo, setTipo] = useState<TipoTrabajo | ''>('');
  const [nombre, setNombre] = useState('');
  const [registro, setRegistro] = useState('');
  const [tutor, setTutor] = useState<OpcionDocente | null>(null);
  const [linea, setLinea] = useState('');
  const [fechaRegistro, setFechaRegistro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const conEstudiante = tipo !== 'INVESTIGACION_DOCENTE';

  async function enviar() {
    if (!tutor || tipo === '') return;
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(
        await registrarTrabajo({
          titulo: titulo.trim(),
          tipo,
          estudianteNombre: conEstudiante ? nombre.trim() || null : null,
          estudianteRegistro: conEstudiante ? registro.trim() || null : null,
          docenteTutorId: tutor.id,
          lineaInvestigacion: linea.trim(),
          fechaRegistro,
        }),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar trabajo"
      subtitulo="Tesis y proyectos de grado llevan al estudiante; una investigación docente, solo al tutor."
      sucio={
        [titulo, tipo, nombre, registro, linea, fechaRegistro].some((v) => v !== '') || !!tutor
      }
      ocupado={enviando}
      habilitado={tutor !== null}
      error={error}
      textoEnviar="Registrar trabajo"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="trabajo-titulo" etiqueta="Título" completo>
        <input
          id="trabajo-titulo"
          required
          maxLength={300}
          value={titulo}
          onChange={(e) => setTitulo(e.target.value)}
        />
      </Campo>
      <Campo id="trabajo-tipo" etiqueta="Tipo">
        <select
          id="trabajo-tipo"
          required
          value={tipo}
          onChange={(e) => setTipo(e.target.value as TipoTrabajo)}
        >
          <option value="">Elija…</option>
          {(Object.keys(ETIQUETA_TIPO_TRABAJO) as TipoTrabajo[]).map((t) => (
            <option key={t} value={t}>
              {ETIQUETA_TIPO_TRABAJO[t]}
            </option>
          ))}
        </select>
      </Campo>
      {conEstudiante && (
        <>
          <Campo id="trabajo-estudiante" etiqueta="Nombre del estudiante">
            <input
              id="trabajo-estudiante"
              required
              maxLength={200}
              value={nombre}
              onChange={(e) => setNombre(e.target.value)}
            />
          </Campo>
          <Campo id="trabajo-registro" etiqueta="Registro universitario">
            <input
              id="trabajo-registro"
              required
              maxLength={20}
              value={registro}
              onChange={(e) => setRegistro(e.target.value)}
            />
          </Campo>
        </>
      )}
      <div className="campo campo--completo">
        <span className="mesa-sesion__etiqueta">Tutor</span>
        <BuscadorDocentes
          elegidos={tutor ? [tutor] : []}
          maximo={1}
          etiqueta="Tutor"
          onCambiar={(elegidos) => setTutor(elegidos[0] ?? null)}
        />
      </div>
      <Campo id="trabajo-linea" etiqueta="Línea de investigación">
        <input
          id="trabajo-linea"
          required
          maxLength={200}
          value={linea}
          onChange={(e) => setLinea(e.target.value)}
        />
      </Campo>
      <Campo id="trabajo-fecha" etiqueta="Fecha de registro">
        <input
          id="trabajo-fecha"
          type="date"
          required
          value={fechaRegistro}
          onChange={(e) => setFechaRegistro(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function FormularioEstado({
  trabajo,
  puedeRegistrar,
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  trabajo: Trabajo;
  puedeRegistrar: boolean;
  onCerrar: () => void;
  onRegistrado: (d: DetalleTrabajo) => void;
  onSesionTerminada: PropsArea['onSesionTerminada'];
}>) {
  const [detalle, setDetalle] = useState<DetalleTrabajo>();
  const [estado, setEstado] = useState<EstadoTrabajo | ''>('');
  const [observacion, setObservacion] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const editable = puedeRegistrar && trabajo.estado === 'EN_CURSO';

  useEffect(() => {
    let vigente = true;
    obtenerTrabajo(trabajo.id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [trabajo.id, manejar]);

  const historial = detalle ? (
    <LineaDeTiempo
      hitos={detalle.historial.map((h, i) => ({
        id: i,
        titulo: ETIQUETA_ESTADO_TRABAJO[h.estado as EstadoTrabajo] ?? h.estado,
        meta: `${h.registradoPor.nombreCompleto} · ${fechaHora(h.registradoEn)}`,
        children: h.observacion && <p className="texto-largo">{h.observacion}</p>,
      }))}
    />
  ) : (
    <p className="nota">Cargando…</p>
  );

  if (!editable) {
    return (
      <Cajon titulo="Historial del trabajo" subtitulo={trabajo.titulo} onCerrar={onCerrar}>
        {historial}
      </Cajon>
    );
  }

  async function enviar() {
    if (estado === '') return;
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(await cambiarEstadoTrabajo(trabajo.id, estado, observacion.trim() || null));
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar estado"
      subtitulo={trabajo.titulo}
      sucio={estado !== '' || observacion !== ''}
      ocupado={enviando}
      error={error}
      textoEnviar="Registrar estado"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="trabajo-estado" etiqueta="Nuevo estado">
        <select
          id="trabajo-estado"
          required
          value={estado}
          onChange={(e) => setEstado(e.target.value as EstadoTrabajo)}
        >
          <option value="">Elija…</option>
          <option value="CONCLUIDO">{ETIQUETA_ESTADO_TRABAJO.CONCLUIDO}</option>
          <option value="CANCELADO">{ETIQUETA_ESTADO_TRABAJO.CANCELADO}</option>
        </select>
      </Campo>
      <Campo id="trabajo-observacion" etiqueta="Observación" opcional completo>
        <textarea
          id="trabajo-observacion"
          rows={2}
          maxLength={1000}
          value={observacion}
          onChange={(e) => setObservacion(e.target.value)}
        />
      </Campo>
      <h3>Historial</h3>
      {historial}
    </CajonFormulario>
  );
}
