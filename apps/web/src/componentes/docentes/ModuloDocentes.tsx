import { useEffect, useState, type FormEvent, type ReactNode } from 'react';
import { Link, Route, Routes, useParams, useSearchParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  CATEGORIAS,
  listarDocentes,
  obtenerDocente,
  registrarDatosDocente,
  registrarDocente,
  registrarVigencia,
  textoCategoria,
  type CategoriaDocente,
  type DetalleDocente,
  type EstadoDocente,
  type ResumenDocente,
} from '../../api/docentes.ts';
import type { Pagina } from '../../api/paginacion.ts';
import { fecha, fechaHora } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import {
  BarraFiltros,
  Campo,
  Datos,
  EstadoVacio,
  Etiqueta,
  type FiltroAplicado,
} from '../comunes.tsx';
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
  puedeAdministrar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const ETIQUETA_ESTADO: Record<EstadoDocente, string> = {
  ACTIVO: 'Activo',
  INACTIVO: 'Inactivo',
};

const LISTA = 'docentes';

/**
 * Directorio de docentes (Incremento 4, MOD-09; DEC-F-024). Datos mínimos validados el
 * 2026-12-11: código, nombre, correo institucional, categoría y vigencia. Separado de postulantes y
 * CV (MOD-10). Estado y datos son historiales con su fuente. Direcciones: `/docentes`,
 * `/docentes/nuevo` y `/docentes/:id`.
 */
export default function ModuloDocentes({ puedeAdministrar, onSesionTerminada }: Readonly<Props>) {
  return (
    <Routes>
      <Route
        index
        element={
          <ListaDocentes
            puedeAdministrar={puedeAdministrar}
            onSesionTerminada={onSesionTerminada}
          />
        }
      />
      {puedeAdministrar && (
        <Route path="nuevo" element={<FormularioDocente onSesionTerminada={onSesionTerminada} />} />
      )}
      <Route
        path=":id"
        element={
          <DetalleRuta puedeAdministrar={puedeAdministrar} onSesionTerminada={onSesionTerminada} />
        }
      />
    </Routes>
  );
}

function useMigas(): Miga[] {
  const { ruta } = useNavegacionModulo();
  return [{ etiqueta: 'Docentes', ruta: ruta() + busquedaGuardada(LISTA) }];
}

function DetalleRuta(props: Readonly<Props>) {
  const id = Number(useParams().id);
  return <DetalleDocenteVista key={id} id={id} {...props} />;
}

const FILTRO_INICIAL = { estado: 'ACTIVO', texto: '', pagina: '0' };

function ListaDocentes({ puedeAdministrar, onSesionTerminada }: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const [filtro, actualizar] = useFiltrosUrl(LISTA, FILTRO_INICIAL);
  // Lo escrito en los filtros, hasta buscar; si la dirección cambia («atrás», un enlace), se descarta.
  const [escrito, setEscrito] = useState<{ clave: string; valores: typeof FILTRO_INICIAL }>();
  // Resultado con la consulta que lo produjo: si la consulta cambió, se está cargando.
  const [cargado, setCargado] = useState<{ clave: string; valor: Pagina<ResumenDocente> }>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const clave = JSON.stringify(filtro);
  const resultado = cargado?.clave === clave ? cargado.valor : undefined;
  const borrador = escrito?.clave === clave ? escrito.valores : filtro;
  const setBorrador = (valores: typeof FILTRO_INICIAL) => setEscrito({ clave, valores });

  useEffect(() => {
    let vigente = true;
    const f = JSON.parse(clave) as typeof FILTRO_INICIAL;
    listarDocentes({
      estado: f.estado === 'TODOS' ? undefined : (f.estado as EstadoDocente),
      texto: f.texto.trim() || undefined,
      pagina: Number(f.pagina) || 0,
    })
      .then((p) => vigente && setCargado({ clave: clave, valor: p }))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [clave, manejar]);

  const aplicados: FiltroAplicado[] = [];
  if (filtro.texto)
    aplicados.push({
      clave: 'texto',
      texto: `«${filtro.texto}»`,
      quitar: () => actualizar({ texto: '', pagina: '0' }),
    });

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Docentes"
        descripcion="Plantel docente de la carrera que puede asignarse a grupos. Cada alta y cada cambio de estado, correo o categoría se registra con su fuente institucional y queda en el historial. Los postulantes y sus CV no forman parte de este directorio."
        acciones={
          puedeAdministrar && (
            <button type="button" className="boton boton--primario" onClick={() => ir('/nuevo')}>
              Registrar docente
            </button>
          )
        }
      />

      <BarraFiltros
        etiqueta="Filtrar docentes"
        onBuscar={() => actualizar({ ...borrador, pagina: '0' })}
        aplicados={aplicados}
        principales={
          <>
            <Campo id="docentes-texto" etiqueta="Nombre o código" completo>
              <input
                id="docentes-texto"
                type="search"
                maxLength={200}
                value={borrador.texto}
                onChange={(e) => setBorrador({ ...borrador, texto: e.target.value })}
              />
            </Campo>
            <Campo id="docentes-estado" etiqueta="Estado">
              <select
                id="docentes-estado"
                value={borrador.estado}
                onChange={(e) => {
                  setBorrador({ ...borrador, estado: e.target.value });
                  actualizar({ estado: e.target.value, pagina: '0' });
                }}
              >
                <option value="ACTIVO">Activos</option>
                <option value="INACTIVO">Inactivos</option>
                <option value="TODOS">Todos</option>
              </select>
            </Campo>
          </>
        }
      />

      <MensajeError error={error} />

      <TablaDatos
        titulo="Docentes"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(d) => d.id}
        vacio={
          <EstadoVacio titulo="Sin docentes" icono="docente">
            No hay docentes con ese filtro.
          </EstadoVacio>
        }
        columnas={[
          {
            titulo: 'Nombre',
            celda: (d) => <Link to={ruta(`/${d.id}`)}>{d.nombreCompleto}</Link>,
          },
          { titulo: 'Código', celda: (d) => d.identificador ?? '—' },
          { titulo: 'Categoría', celda: (d) => textoCategoria(d.categoria) },
          {
            titulo: 'Estado',
            celda: (d) => (
              <>
                <EtiquetaEstado estado={d.estado} /> desde {fecha(d.estadoDesde)}
              </>
            ),
          },
        ]}
        pie={
          <Paginacion
            resultado={resultado}
            onCambiar={(pagina) => actualizar({ pagina: String(pagina) })}
          />
        }
      />
    </div>
  );
}

function EtiquetaEstado({ estado }: Readonly<{ estado: EstadoDocente }>) {
  return (
    <Etiqueta tono={estado === 'ACTIVO' ? 'exito' : 'neutra'}>{ETIQUETA_ESTADO[estado]}</Etiqueta>
  );
}

function FormularioDocente({
  onSesionTerminada,
}: Readonly<{ onSesionTerminada: (error: ErrorApi) => void }>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  // Desde el detalle de una postulación (Director): `?postulacion=&nombre=`.
  const [parametros] = useSearchParams();
  const postulacion = Number(parametros.get('postulacion')) || null;
  const [nombre, setNombre] = useState(() => (postulacion && parametros.get('nombre')) || '');
  const [identificador, setIdentificador] = useState('');
  const [correo, setCorreo] = useState('');
  const [categoria, setCategoria] = useState<CategoriaDocente | ''>('');
  const [desde, setDesde] = useState('');
  const [fuente, setFuente] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const { aviso, liberar } = useAvisoCambios(
    [identificador, correo, categoria, desde, fuente].some((v) => v !== '') ||
      nombre !== ((postulacion && parametros.get('nombre')) || ''),
  );

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setEnviando(true);
    try {
      const d = await registrarDocente({
        nombreCompleto: nombre.trim(),
        identificador: identificador.trim(),
        correoInstitucional: correo.trim(),
        categoria: categoria as CategoriaDocente,
        activoDesde: desde,
        fuente: fuente.trim(),
        postulacionOrigenId: postulacion,
      });
      liberar();
      ir(`/${d.docente.id}`, { reemplazar: true });
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <div className="seccion">
      {aviso}
      <EncabezadoPagina
        titulo="Registrar docente"
        migas={migas}
        descripcion="Registre solo docentes del plantel oficial de la carrera, con su fuente institucional (resolución, memorándum u otra referencia verificable). Una asignación en una oferta o una postulación no basta."
      />
      {postulacion && (
        <p className="mensaje mensaje--info">
          El docente quedará vinculado a su postulación. El CV no se copia: sigue en la postulación.
        </p>
      )}
      <form className="tarjeta formulario" onSubmit={enviar} aria-label="Registrar docente">
        <Campo id="docente-nombre" etiqueta="Nombre completo">
          <input
            id="docente-nombre"
            required
            maxLength={200}
            value={nombre}
            onChange={(e) => setNombre(e.target.value)}
          />
        </Campo>
        <Campo id="docente-identificador" etiqueta="Código de docente">
          <input
            id="docente-identificador"
            required
            maxLength={40}
            value={identificador}
            onChange={(e) => setIdentificador(e.target.value)}
          />
        </Campo>
        <CamposDatos
          correo={correo}
          categoria={categoria}
          onCorreo={setCorreo}
          onCategoria={setCategoria}
          prefijo="docente"
        />
        <Campo id="docente-desde" etiqueta="Activo desde">
          <input
            id="docente-desde"
            type="date"
            required
            value={desde}
            onChange={(e) => setDesde(e.target.value)}
          />
        </Campo>
        <Campo id="docente-fuente" etiqueta="Fuente institucional">
          <input
            id="docente-fuente"
            required
            maxLength={500}
            value={fuente}
            onChange={(e) => setFuente(e.target.value)}
          />
        </Campo>
        <MensajeError error={error} />
        <div className="formulario__acciones">
          <button type="submit" className="boton boton--primario" disabled={enviando}>
            {enviando ? 'Registrando…' : 'Registrar docente'}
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

function DetalleDocenteVista({
  id,
  puedeAdministrar,
  onSesionTerminada,
}: Readonly<Props & { id: number }>) {
  const migas = useMigas();
  const notificar = useNotificar();
  const [detalle, setDetalle] = useState<DetalleDocente>();
  const [cambiando, setCambiando] = useState(false);
  const [editandoDatos, setEditandoDatos] = useState(false);
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    obtenerDocente(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);

  const d = detalle?.docente;
  const accion = d?.estado === 'ACTIVO' ? 'Registrar baja' : 'Registrar reactivación';

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo={d ? d.nombreCompleto : 'Docente'}
        migas={migas}
        sobretitulo={d && <EtiquetaEstado estado={d.estado} />}
        acciones={
          puedeAdministrar &&
          d && (
            <>
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => setEditandoDatos(true)}
              >
                Actualizar correo o categoría
              </button>
              <button
                type="button"
                className={`boton ${d.estado === 'ACTIVO' ? 'boton--secundario' : 'boton--primario'}`}
                onClick={() => setCambiando(true)}
              >
                {accion}
              </button>
            </>
          )
        }
      />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && d && (
        <>
          <p className="mensaje mensaje--info">{detalle.aviso}</p>
          <div className="detalle__rejilla">
            <div className="detalle__principal">
              <TablaDatos
                titulo="Grupos en ofertas registradas"
                total={detalle.asignaciones.length}
                filas={detalle.asignaciones}
                clave={(a) => `${a.ofertaId}-${a.materiaSigla}-${a.grupoCodigo}`}
                vacio={
                  <EstadoVacio titulo="Sin grupos asignados" icono="grupo">
                    No figura en ninguna oferta registrada.
                  </EstadoVacio>
                }
                columnas={[
                  { titulo: 'Periodo', celda: (a) => a.periodo },
                  {
                    titulo: 'Oferta',
                    celda: (a) => `${a.carreraCodigo} · versión ${a.ofertaNumero}`,
                  },
                  {
                    titulo: 'Materia',
                    celda: (a) => (
                      <>
                        <span className="celda-principal">{a.materiaSigla}</span>
                        <span className="celda-secundaria">{a.materiaNombre}</span>
                      </>
                    ),
                  },
                  { titulo: 'Grupo', celda: (a) => a.grupoCodigo },
                ]}
              />
              <TablaDatos
                titulo="Historial de vigencias"
                filas={detalle.historial}
                clave={(v) => v.id}
                vacio="Sin cambios de estado."
                columnas={[
                  { titulo: 'Estado', celda: (v) => ETIQUETA_ESTADO[v.estado] },
                  { titulo: 'Desde', celda: (v) => fecha(v.desde) },
                  { titulo: 'Fuente', celda: (v) => v.fuente },
                  {
                    titulo: 'Registro',
                    celda: (v) => (
                      <>
                        <span className="celda-principal">{v.registradoPor.nombreCompleto}</span>
                        <span className="celda-secundaria">{fechaHora(v.registradoEn)}</span>
                      </>
                    ),
                  },
                ]}
              />
              <TablaDatos
                titulo="Historial de correo y categoría"
                filas={detalle.historialDatos}
                clave={(x) => x.id}
                vacio="Sin datos registrados."
                columnas={[
                  { titulo: 'Categoría', celda: (x) => textoCategoria(x.categoria) },
                  { titulo: 'Correo institucional', celda: (x) => x.correoInstitucional },
                  { titulo: 'Fuente', celda: (x) => x.fuente },
                  {
                    titulo: 'Registro',
                    celda: (x) => (
                      <>
                        <span className="celda-principal">{x.registradoPor.nombreCompleto}</span>
                        <span className="celda-secundaria">{fechaHora(x.registradoEn)}</span>
                      </>
                    ),
                  },
                ]}
              />
            </div>
            <aside className="detalle__lateral" aria-label="Datos del docente">
              <section className="tarjeta" aria-labelledby="titulo-datos-docente">
                <h2 id="titulo-datos-docente">Datos</h2>
                <Datos
                  filas={[
                    ['Código', d.identificador],
                    ['Correo institucional', d.correoInstitucional ?? 'Sin registrar'],
                    ['Categoría', textoCategoria(d.categoria)],
                    ...(detalle.origen
                      ? [
                          [
                            'Proviene de',
                            <Link
                              key="origen"
                              to={`/postulantes/${detalle.origen.convocatoriaId}/postulaciones/${detalle.origen.postulacionId}`}
                            >
                              Su postulación
                            </Link>,
                          ] as [string, ReactNode],
                        ]
                      : []),
                    [
                      'Estado',
                      <>
                        {ETIQUETA_ESTADO[d.estado]} desde {fecha(d.estadoDesde)}
                      </>,
                    ],
                    [
                      'Registrado por',
                      `${d.registradoPor.nombreCompleto} · ${fechaHora(d.registradoEn)}`,
                    ],
                  ]}
                />
              </section>
            </aside>
          </div>
          {editandoDatos && (
            <FormularioDatos
              detalle={detalle}
              onCerrar={() => setEditandoDatos(false)}
              onRegistrado={(nuevo) => {
                setDetalle(nuevo);
                setEditandoDatos(false);
                notificar('Correo y categoría registrados en el historial.');
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
          {cambiando && (
            <FormularioVigencia
              detalle={detalle}
              titulo={accion}
              onCerrar={() => setCambiando(false)}
              onRegistrada={(nuevo) => {
                setDetalle(nuevo);
                setCambiando(false);
                notificar(`${accion}: registrado en el historial.`);
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
        </>
      )}
    </div>
  );
}

function FormularioVigencia({
  detalle,
  titulo,
  onCerrar,
  onRegistrada,
  onSesionTerminada,
}: Readonly<{
  detalle: DetalleDocente;
  titulo: string;
  onCerrar: () => void;
  onRegistrada: (d: DetalleDocente) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const nuevoEstado: EstadoDocente = detalle.docente.estado === 'ACTIVO' ? 'INACTIVO' : 'ACTIVO';
  const [desde, setDesde] = useState('');
  const [fuente, setFuente] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrada(
        await registrarVigencia(detalle.docente.id, {
          estado: nuevoEstado,
          desde,
          fuente: fuente.trim(),
        }),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo={titulo}
      subtitulo="El cambio se agrega al historial con su fuente; los registros anteriores no se modifican."
      sucio={desde !== '' || fuente !== ''}
      ocupado={enviando}
      error={error}
      peligro={nuevoEstado === 'INACTIVO'}
      textoEnviar={titulo}
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo
        id="vigencia-desde"
        etiqueta={nuevoEstado === 'INACTIVO' ? 'Inactivo desde' : 'Activo desde'}
      >
        <input
          id="vigencia-desde"
          type="date"
          required
          min={detalle.docente.estadoDesde}
          value={desde}
          onChange={(e) => setDesde(e.target.value)}
        />
      </Campo>
      <Campo id="vigencia-fuente" etiqueta="Fuente institucional">
        <input
          id="vigencia-fuente"
          required
          maxLength={500}
          value={fuente}
          onChange={(e) => setFuente(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}

function CamposDatos({
  correo,
  categoria,
  onCorreo,
  onCategoria,
  prefijo,
}: Readonly<{
  correo: string;
  categoria: CategoriaDocente | '';
  onCorreo: (v: string) => void;
  onCategoria: (v: CategoriaDocente | '') => void;
  prefijo: string;
}>) {
  return (
    <>
      <Campo id={`${prefijo}-correo`} etiqueta="Correo institucional">
        <input
          id={`${prefijo}-correo`}
          type="email"
          required
          maxLength={200}
          autoComplete="off"
          value={correo}
          onChange={(e) => onCorreo(e.target.value)}
        />
      </Campo>
      <Campo id={`${prefijo}-categoria`} etiqueta="Categoría">
        <select
          id={`${prefijo}-categoria`}
          required
          value={categoria}
          onChange={(e) => onCategoria(e.target.value as CategoriaDocente | '')}
        >
          <option value="">Elija una categoría</option>
          {CATEGORIAS.map((c) => (
            <option key={c.valor} value={c.valor}>
              {c.texto}
            </option>
          ))}
        </select>
      </Campo>
    </>
  );
}

function FormularioDatos({
  detalle,
  onCerrar,
  onRegistrado,
  onSesionTerminada,
}: Readonly<{
  detalle: DetalleDocente;
  onCerrar: () => void;
  onRegistrado: (d: DetalleDocente) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const inicialCorreo = detalle.docente.correoInstitucional ?? '';
  const inicialCategoria = detalle.docente.categoria ?? '';
  const [correo, setCorreo] = useState(inicialCorreo);
  const [categoria, setCategoria] = useState<CategoriaDocente | ''>(inicialCategoria);
  const [fuente, setFuente] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrado(
        await registrarDatosDocente(detalle.docente.id, {
          correoInstitucional: correo.trim(),
          categoria: categoria as CategoriaDocente,
          fuente: fuente.trim(),
        }),
      );
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  return (
    <CajonFormulario
      titulo="Actualizar correo o categoría"
      subtitulo="Los datos nuevos se agregan al historial con su fuente; los anteriores se conservan."
      sucio={correo !== inicialCorreo || categoria !== inicialCategoria || fuente !== ''}
      ocupado={enviando}
      error={error}
      textoEnviar="Registrar datos"
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <CamposDatos
        correo={correo}
        categoria={categoria}
        onCorreo={setCorreo}
        onCategoria={setCategoria}
        prefijo="datos"
      />
      <Campo id="datos-fuente" etiqueta="Fuente institucional">
        <input
          id="datos-fuente"
          required
          maxLength={500}
          value={fuente}
          onChange={(e) => setFuente(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}
