import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import {
  ETIQUETA_ESTADO_PASANTIA,
  ETIQUETA_TIPO_PASANTIA,
  SIGUIENTES_PASANTIA,
  cambiarEstadoPasantia,
  listarPasantias,
  obtenerPasantia,
  registrarPasantia,
  rutaDocumentoPasantia,
  type DetallePasantia,
  type EstadoPasantia,
  type TipoPasantia,
} from '../../api/memoria.ts';
import { fecha, fechaHora } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import {
  BarraFiltros,
  Campo,
  Datos,
  EstadoVacio,
  Etiqueta,
  LineaDeTiempo,
  type FiltroAplicado,
  type Tono,
} from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import { CabeceraArea, CeldaEstudiante } from './comun.tsx';
import { useListado, type PropsArea } from './useListado.ts';

const TONO: Record<EstadoPasantia, Tono> = {
  SOLICITADA: 'neutra',
  CARTA_ENVIADA: 'info',
  ACEPTADA_POR_EMPRESA: 'aviso',
  RECHAZADA_POR_EMPRESA: 'apagada',
  CON_VISTO_BUENO: 'exito',
};

/** Texto de la acción que lleva a cada estado. */
const ACCION: Partial<Record<EstadoPasantia, string>> = {
  CARTA_ENVIADA: 'Registrar carta enviada',
  ACEPTADA_POR_EMPRESA: 'Registrar aceptación',
  RECHAZADA_POR_EMPRESA: 'Registrar rechazo',
  CON_VISTO_BUENO: 'Dar visto bueno',
};

function EtiquetaPasantia({ estado }: Readonly<{ estado: EstadoPasantia }>) {
  return <Etiqueta tono={TONO[estado]}>{ETIQUETA_ESTADO_PASANTIA[estado]}</Etiqueta>;
}

/** Pasantías y trabajos dirigidos: carta del estudiante, carta del Director, respuesta y visto bueno. */
export default function Pasantias({ puedeRegistrar, onSesionTerminada }: Readonly<PropsArea>) {
  const { ir, ruta } = useNavegacionModulo();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const [filtro, setFiltro] = useState<{ texto?: string }>({});
  const [texto, setTexto] = useState('');
  const { resultado, setPagina } = useListado(listarPasantias, filtro, manejar);
  const [registrando, setRegistrando] = useState(false);

  const aplicados: FiltroAplicado[] = filtro.texto
    ? [{ clave: 'texto', texto: `«${filtro.texto}»`, quitar: () => setFiltro({}) }]
    : [];

  return (
    <>
      <CabeceraArea
        titulo="Pasantías y trabajo dirigido"
        descripcion="Desde la carta del estudiante hasta el visto bueno del Director, con cada carta en PDF."
        accion={
          puedeRegistrar && (
            <button
              type="button"
              className="boton boton--primario"
              onClick={() => setRegistrando(true)}
            >
              Registrar solicitud
            </button>
          )
        }
      />
      <BarraFiltros
        etiqueta="Buscar pasantías"
        onBuscar={() => {
          setPagina(0);
          setFiltro({ texto: texto.trim() || undefined });
        }}
        aplicados={aplicados}
        principales={
          <Campo id="pasantias-texto" etiqueta="Estudiante, registro o empresa" completo>
            <input
              id="pasantias-texto"
              type="search"
              maxLength={200}
              value={texto}
              onChange={(e) => setTexto(e.target.value)}
            />
          </Campo>
        }
      />
      <MensajeError error={error} />
      <TablaDatos
        titulo="Pasantías"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(p) => p.id}
        vacio={
          <EstadoVacio titulo="Sin pasantías" icono="grupo">
            No hay solicitudes con ese filtro.
          </EstadoVacio>
        }
        columnas={[
          {
            titulo: 'Estudiante',
            celda: (p) => (
              <Link to={ruta(`/pasantias/${p.id}`)}>
                <CeldaEstudiante nombre={p.estudianteNombre} registro={p.estudianteRegistro} />
              </Link>
            ),
          },
          { titulo: 'Tipo', celda: (p) => ETIQUETA_TIPO_PASANTIA[p.tipo] },
          { titulo: 'Empresa', celda: (p) => p.empresaDestino },
          { titulo: 'Solicitud', celda: (p) => fecha(p.fechaSolicitud) },
          { titulo: 'Estado', celda: (p) => <EtiquetaPasantia estado={p.estado} /> },
        ]}
        pie={<Paginacion resultado={resultado} onCambiar={setPagina} />}
      />
      {registrando && (
        <FormularioPasantia
          onCerrar={() => setRegistrando(false)}
          onRegistrada={(d) => ir(`/pasantias/${d.pasantia.id}`)}
          onSesionTerminada={onSesionTerminada}
        />
      )}
    </>
  );
}

function FormularioPasantia({
  onCerrar,
  onRegistrada,
  onSesionTerminada,
}: Readonly<{
  onCerrar: () => void;
  onRegistrada: (d: DetallePasantia) => void;
  onSesionTerminada: PropsArea['onSesionTerminada'];
}>) {
  const [tipo, setTipo] = useState<TipoPasantia>('PASANTIA');
  const [nombre, setNombre] = useState('');
  const [registro, setRegistro] = useState('');
  const [empresa, setEmpresa] = useState('');
  const [solicitud, setSolicitud] = useState('');
  const [carta, setCarta] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    if (!carta) return;
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrada(
        await registrarPasantia(
          {
            tipo,
            estudianteNombre: nombre.trim(),
            estudianteRegistro: registro.trim(),
            empresaDestino: empresa.trim(),
            fechaSolicitud: solicitud,
          },
          carta,
        ),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Registrar solicitud"
      subtitulo="Con la carta de solicitud del estudiante en PDF."
      sucio={[nombre, registro, empresa, solicitud].some((v) => v !== '') || !!carta}
      ocupado={enviando}
      habilitado={carta !== undefined}
      error={error}
      textoEnviar="Registrar solicitud"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="pasantia-tipo" etiqueta="Tipo">
        <select
          id="pasantia-tipo"
          value={tipo}
          onChange={(e) => setTipo(e.target.value as TipoPasantia)}
        >
          {(Object.keys(ETIQUETA_TIPO_PASANTIA) as TipoPasantia[]).map((t) => (
            <option key={t} value={t}>
              {ETIQUETA_TIPO_PASANTIA[t]}
            </option>
          ))}
        </select>
      </Campo>
      <Campo id="pasantia-nombre" etiqueta="Nombre del estudiante">
        <input
          id="pasantia-nombre"
          required
          maxLength={200}
          value={nombre}
          onChange={(e) => setNombre(e.target.value)}
        />
      </Campo>
      <Campo id="pasantia-registro" etiqueta="Registro universitario">
        <input
          id="pasantia-registro"
          required
          maxLength={20}
          value={registro}
          onChange={(e) => setRegistro(e.target.value)}
        />
      </Campo>
      <Campo id="pasantia-empresa" etiqueta="Empresa o institución">
        <input
          id="pasantia-empresa"
          required
          maxLength={200}
          value={empresa}
          onChange={(e) => setEmpresa(e.target.value)}
        />
      </Campo>
      <Campo id="pasantia-fecha" etiqueta="Fecha de solicitud">
        <input
          id="pasantia-fecha"
          type="date"
          required
          value={solicitud}
          onChange={(e) => setSolicitud(e.target.value)}
        />
      </Campo>
      <Campo id="pasantia-carta" etiqueta="Carta del estudiante (PDF)">
        <input
          id="pasantia-carta"
          type="file"
          accept=".pdf,application/pdf"
          onChange={(e) => setCarta(e.target.files?.[0])}
        />
      </Campo>
    </CajonFormulario>
  );
}

/** Detalle de una pasantía: historial con sus documentos y el paso siguiente. */
export function DetallePasantiaVista({
  id,
  puedeRegistrar,
  puedeDarVistoBueno,
  onSesionTerminada,
}: Readonly<PropsArea & { id: number }>) {
  const { ruta } = useNavegacionModulo();
  const notificar = useNotificar();
  const [detalle, setDetalle] = useState<DetallePasantia>();
  const [paso, setPaso] = useState<EstadoPasantia>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerPasantia(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const p = detalle?.pasantia;
  const siguientes = p ? SIGUIENTES_PASANTIA[p.estado] : [];
  const disponibles = puedeRegistrar
    ? siguientes.filter((s) => s !== 'CON_VISTO_BUENO' || puedeDarVistoBueno)
    : [];
  const esperaVistoBueno = p?.estado === 'ACEPTADA_POR_EMPRESA' && !puedeDarVistoBueno;

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo={p ? p.estudianteNombre : 'Pasantía'}
        migas={[{ etiqueta: 'Pasantías', ruta: ruta('/pasantias') }]}
        sobretitulo={
          p && (
            <>
              {ETIQUETA_TIPO_PASANTIA[p.tipo]} · <EtiquetaPasantia estado={p.estado} />
            </>
          )
        }
        acciones={disponibles.map((s, i) => (
          <button
            key={s}
            type="button"
            className={`boton ${i === 0 ? 'boton--primario' : 'boton--secundario'}`}
            onClick={() => setPaso(s)}
          >
            {ACCION[s]}
          </button>
        ))}
      />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && p && (
        <>
          {esperaVistoBueno && (
            <p className="mensaje mensaje--aviso">
              La empresa aceptó: falta la entrevista y el visto bueno, que registra el Director.
            </p>
          )}
          <div className="detalle__rejilla">
            <div className="detalle__principal">
              <section className="tarjeta" aria-labelledby="titulo-historial-pasantia">
                <h2 id="titulo-historial-pasantia">Historial</h2>
                <LineaDeTiempo
                  hitos={detalle.historial.map((h, i) => ({
                    id: i,
                    titulo: ETIQUETA_ESTADO_PASANTIA[h.estado as EstadoPasantia] ?? h.estado,
                    meta: `${h.registradoPor.nombreCompleto} · ${fechaHora(h.registradoEn)}`,
                    tono: h.estado === 'CON_VISTO_BUENO' ? 'exito' : undefined,
                    children: (
                      <>
                        {h.observacion && <p className="texto-largo">{h.observacion}</p>}
                        {h.documento && (
                          <a
                            className="enlace"
                            href={rutaDocumentoPasantia(p.id, h.documento.id)}
                            download
                          >
                            {h.documento.nombre}
                          </a>
                        )}
                      </>
                    ),
                  }))}
                />
              </section>
            </div>
            <aside className="detalle__lateral" aria-label="Datos de la pasantía">
              <section className="tarjeta" aria-labelledby="titulo-datos-pasantia">
                <h2 id="titulo-datos-pasantia">Datos</h2>
                <Datos
                  filas={[
                    ['Registro', p.estudianteRegistro],
                    ['Empresa', p.empresaDestino],
                    ['Solicitud', fecha(p.fechaSolicitud)],
                    [
                      'Carta del estudiante',
                      <a
                        key="carta"
                        className="enlace"
                        href={rutaDocumentoPasantia(p.id, detalle.carta.id)}
                        download
                      >
                        {detalle.carta.nombre}
                      </a>,
                    ],
                    [
                      'Registrada por',
                      `${p.registradoPor.nombreCompleto} · ${fechaHora(p.registradoEn)}`,
                    ],
                  ]}
                />
              </section>
            </aside>
          </div>
          {paso && (
            <FormularioPaso
              pasantiaId={p.id}
              estado={paso}
              onCerrar={() => setPaso(undefined)}
              onRegistrado={(d) => {
                setDetalle(d);
                setPaso(undefined);
                notificar(`Pasantía: ${ETIQUETA_ESTADO_PASANTIA[d.pasantia.estado]}.`);
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
        </>
      )}
    </div>
  );
}

function FormularioPaso({
  pasantiaId,
  estado,
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  pasantiaId: number;
  estado: EstadoPasantia;
  onCerrar: () => void;
  onRegistrado: (d: DetallePasantia) => void;
  onSesionTerminada: PropsArea['onSesionTerminada'];
}>) {
  const [observacion, setObservacion] = useState('');
  const [documento, setDocumento] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const exigeCarta = estado === 'CARTA_ENVIADA';
  const titulo = ACCION[estado] ?? 'Registrar paso';

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(
        await cambiarEstadoPasantia(pasantiaId, estado, observacion.trim() || null, documento),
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
        exigeCarta
          ? 'Adjunte la carta que el Director envió a la empresa.'
          : estado === 'CON_VISTO_BUENO'
            ? 'Después de la entrevista con el estudiante.'
            : 'Puede adjuntar la respuesta de la empresa.'
      }
      sucio={observacion !== '' || !!documento}
      ocupado={enviando}
      habilitado={!exigeCarta || documento !== undefined}
      error={error}
      textoEnviar={titulo}
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo
        id="paso-documento"
        etiqueta={exigeCarta ? 'Carta del Director (PDF)' : 'Documento (PDF)'}
        opcional={!exigeCarta}
      >
        <input
          id="paso-documento"
          type="file"
          accept=".pdf,application/pdf"
          onChange={(e) => setDocumento(e.target.files?.[0])}
        />
      </Campo>
      <Campo id="paso-observacion" etiqueta="Observación" opcional completo>
        <textarea
          id="paso-observacion"
          rows={3}
          maxLength={1000}
          value={observacion}
          onChange={(e) => setObservacion(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}
