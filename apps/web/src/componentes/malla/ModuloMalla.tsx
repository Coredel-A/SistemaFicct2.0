import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { Link, Route, Routes, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  crearBorrador,
  listarBorradores,
  listarMallas,
  marcarVigente,
  obtenerMalla,
  retirarVigencia,
  rutaDocumentoMalla,
  type DetalleMalla,
  type ResumenBorrador,
  type ResumenMalla,
} from '../../api/malla.ts';
import type { Pagina } from '../../api/paginacion.ts';
import { fechaHora } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, Datos, EstadoVacio, Etiqueta } from '../comunes.tsx';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { busquedaGuardada, useFiltrosUrl, useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import EditorBorrador from './EditorBorrador.tsx';
import EquivalenciasMalla from './EquivalenciasMalla.tsx';
import HojaMalla from './HojaMalla.tsx';
import { contenidoDesdeVersion, mallaDeVersion, resumenPlan } from './modeloMalla.ts';
import NuevaMalla from './NuevaMalla.tsx';
import VistaMalla from './VistaMalla.tsx';

interface Props {
  puedeAdministrar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const LISTA = 'malla';

/**
 * Malla curricular versionada (Incremento 4, MOD-08; RF-20, CU-18 y CU-20). Lista de versiones,
 * detalle con sus vistas, versión vigente de cada plan y equivalencias entre planes. Los
 * borradores, el registro, la vigencia y las equivalencias son solo de Dirección.
 * Direcciones: `/malla`, `/malla/nueva`, `/malla/borradores/:id` y `/malla/:id`.
 */
export default function ModuloMalla({ puedeAdministrar, onSesionTerminada }: Readonly<Props>) {
  const props = { puedeAdministrar, onSesionTerminada };
  return (
    <Routes>
      <Route index element={<ListaVersiones {...props} />} />
      {puedeAdministrar && (
        <>
          <Route path="nueva" element={<NuevaRuta {...props} />} />
          <Route path="borradores/:id" element={<BorradorRuta {...props} />} />
        </>
      )}
      <Route path=":id" element={<DetalleRuta {...props} />} />
    </Routes>
  );
}

function useMigas(): Miga[] {
  const { ruta } = useNavegacionModulo();
  return [{ etiqueta: 'Malla curricular', ruta: ruta() + busquedaGuardada(LISTA) }];
}

function useMalla(id: number, onSesionTerminada: (e: ErrorApi) => void) {
  const [detalle, setDetalle] = useState<DetalleMalla>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  useEffect(() => {
    let vigente = true;
    obtenerMalla(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);
  return { detalle, error, setDetalle, manejar };
}

function NuevaRuta({ onSesionTerminada }: Readonly<Props>) {
  return <NuevaMalla migas={useMigas()} onSesionTerminada={onSesionTerminada} />;
}

function BorradorRuta({ onSesionTerminada }: Readonly<Props>) {
  const id = Number(useParams().id);
  return (
    <EditorBorrador key={id} id={id} migas={useMigas()} onSesionTerminada={onSesionTerminada} />
  );
}

function DetalleRuta(props: Readonly<Props>) {
  const id = Number(useParams().id);
  return <DetalleVersion key={id} id={id} {...props} />;
}

const FILTRO_INICIAL = { carrera: '', pagina: '0' };

function ListaVersiones({ puedeAdministrar, onSesionTerminada }: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const [filtro, actualizar] = useFiltrosUrl(LISTA, FILTRO_INICIAL);
  const [carrera, setCarrera] = useState(filtro.carrera);
  // Resultado con la consulta que lo produjo: si la consulta cambió, se está cargando.
  const [cargado, setCargado] = useState<{ clave: string; valor: Pagina<ResumenMalla> }>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  const pagina = Number(filtro.pagina) || 0;

  const claveCarga = `${filtro.carrera}|${pagina}`;
  const resultado = cargado?.clave === claveCarga ? cargado.valor : undefined;

  useEffect(() => {
    let vigente = true;
    listarMallas(filtro.carrera || undefined, pagina)
      .then((r) => vigente && setCargado({ clave: claveCarga, valor: r }))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [claveCarga, filtro.carrera, pagina, manejar]);

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Malla curricular"
        descripcion="Versiones de la malla de cada plan. Una versión registrada no se modifica: los cambios se preparan en un borrador y se registran como versión nueva."
        acciones={
          puedeAdministrar && (
            <button type="button" className="boton boton--primario" onClick={() => ir('/nueva')}>
              Nueva malla
            </button>
          )
        }
      />

      {puedeAdministrar && <ListaBorradores onSesionTerminada={onSesionTerminada} />}

      <form
        role="search"
        className="barra-filtros"
        aria-label="Filtrar versiones de malla"
        onSubmit={(e) => {
          e.preventDefault();
          actualizar({ carrera: carrera.trim(), pagina: '0' });
        }}
      >
        <div className="barra-filtros__fila">
          <Campo id="malla-filtro-carrera" etiqueta="Código de carrera">
            <input
              id="malla-filtro-carrera"
              maxLength={20}
              value={carrera}
              onChange={(e) => setCarrera(e.target.value)}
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
        titulo="Versiones"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(v) => v.id}
        vacio={
          <EstadoVacio titulo="No hay versiones de malla registradas." icono="materia">
            {puedeAdministrar && 'Use «Nueva malla» para preparar la primera.'}
          </EstadoVacio>
        }
        columnas={[
          {
            titulo: 'Carrera',
            celda: (v) => (
              <>
                <Link className="celda-principal" to={ruta(`/${v.id}`)}>
                  {v.carreraNombre}
                  <span className="solo-lector">
                    {' '}
                    versión {v.numero} de {v.carreraCodigo}
                  </span>
                </Link>
                <span className="celda-secundaria">{v.carreraCodigo}</span>
              </>
            ),
          },
          { titulo: 'Plan', celda: (v) => v.planCodigo ?? '—' },
          {
            titulo: 'Versión',
            celda: (v) => (
              <>
                {v.numero} {v.vigente && <Etiqueta tono="exito">Vigente</Etiqueta>}
              </>
            ),
          },
          {
            titulo: 'Contenido',
            celda: (v) => `${v.materias} materias · ${v.relaciones} prerrequisitos`,
          },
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
        pie={
          <Paginacion resultado={resultado} onCambiar={(p) => actualizar({ pagina: String(p) })} />
        }
      />
    </div>
  );
}

/** Borradores abiertos del Director; sin ninguno, la lista empieza por las versiones. */
function ListaBorradores({ onSesionTerminada }: Readonly<Pick<Props, 'onSesionTerminada'>>) {
  const { ruta } = useNavegacionModulo();
  const [borradores, setBorradores] = useState<ResumenBorrador[]>([]);
  const { error, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    listarBorradores()
      .then((b) => vigente && setBorradores(b))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  if (error) return <MensajeError error={error} />;
  if (borradores.length === 0) return null;
  return (
    <TablaDatos
      titulo="Borradores"
      total={borradores.length}
      filas={borradores}
      clave={(b) => b.id}
      vacio=""
      columnas={[
        {
          titulo: 'Carrera',
          celda: (b) => (
            <>
              <Link className="celda-principal" to={ruta(`/borradores/${b.id}`)}>
                {b.carreraNombre ?? 'Malla sin carrera'}
                <span className="solo-lector"> (abrir borrador {b.id})</span>
              </Link>
              {b.basadaEnNumero !== null && (
                <span className="celda-secundaria">A partir de la versión {b.basadaEnNumero}</span>
              )}
            </>
          ),
        },
        { titulo: 'Plan', celda: (b) => b.planCodigo ?? '—' },
        { titulo: 'Materias', celda: (b) => b.materias },
        {
          titulo: 'Último cambio',
          celda: (b) => (
            <>
              <span className="celda-principal">{b.actualizadoPor.nombreCompleto}</span>
              <span className="celda-secundaria">{fechaHora(b.actualizadoEn)}</span>
            </>
          ),
        },
      ]}
    />
  );
}

function DetalleVersion({
  id,
  puedeAdministrar,
  onSesionTerminada,
}: Readonly<Props & { id: number }>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  const notificar = useNotificar();
  const { detalle, error, setDetalle, manejar } = useMalla(id, onSesionTerminada);
  const [vigencia, setVigencia] = useState(false);
  const [copiando, setCopiando] = useState(false);
  const [imprimiendo, setImprimiendo] = useState(false);
  const terminarImpresion = useCallback(() => setImprimiendo(false), []);
  const malla = useMemo(() => detalle && mallaDeVersion(detalle), [detalle]);
  const v = detalle?.version;

  async function copiar(base: DetalleMalla) {
    setCopiando(true);
    try {
      const b = await crearBorrador(contenidoDesdeVersion(base), base.version.id);
      ir(`/borradores/${b.resumen.id}`);
    } catch (e) {
      manejar(e);
      setCopiando(false);
    }
  }

  return (
    <div className="seccion">
      <EncabezadoPagina
        migas={migas}
        titulo={v ? `${v.carreraNombre} · versión ${v.numero}` : 'Versión de malla'}
        sobretitulo={
          v?.vigente && <Etiqueta tono="exito">Vigente del plan {v.planCodigo}</Etiqueta>
        }
        descripcion={v && resumenPlan(v, v.materias)}
        acciones={
          detalle &&
          v && (
            <>
              {puedeAdministrar && (
                <button
                  type="button"
                  className="boton boton--primario"
                  disabled={copiando}
                  onClick={() => void copiar(detalle)}
                >
                  Preparar versión nueva
                </button>
              )}
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => setImprimiendo(true)}
              >
                Exportar a PDF
              </button>
              {puedeAdministrar && v.planCodigo !== null && (
                <button
                  type="button"
                  className="boton boton--secundario"
                  onClick={() => setVigencia(true)}
                >
                  {v.vigente ? 'Retirar vigencia' : 'Marcar como vigente'}
                </button>
              )}
            </>
          )
        }
      />
      <MensajeError error={error} />
      {!detalle && !error && <p className="nota">Cargando…</p>}
      {detalle && v && malla && (
        <>
          <VistaMalla
            malla={malla}
            adicionales={[
              {
                id: 'equivalencias',
                titulo: 'Equivalencias',
                icono: 'cambios',
                contenido: (
                  <EquivalenciasMalla
                    detalle={detalle}
                    puedeAdministrar={puedeAdministrar}
                    onSesionTerminada={onSesionTerminada}
                  />
                ),
              },
              {
                id: 'datos',
                titulo: 'Datos y vigencia',
                icono: 'documento',
                contenido: <DatosVersion detalle={detalle} />,
              },
            ]}
          />
          {imprimiendo && (
            <HojaMalla
              malla={malla}
              titulo={v.carreraNombre}
              resumen={resumenPlan(v, v.materias)}
              marca={`Versión ${v.numero}${v.vigente ? ' (vigente)' : ''}`}
              onFin={terminarImpresion}
            />
          )}
          {vigencia && (
            <FormularioVigencia
              detalle={detalle}
              onCerrar={() => setVigencia(false)}
              onRegistrada={(d) => {
                setDetalle(d);
                setVigencia(false);
                notificar(
                  d.version.vigente
                    ? `La versión ${d.version.numero} es la vigente del plan ${d.version.planCodigo ?? ''}.`
                    : `El plan ${d.version.planCodigo ?? ''} quedó sin versión vigente.`,
                );
              }}
              onSesionTerminada={onSesionTerminada}
            />
          )}
        </>
      )}
    </div>
  );
}

function DatosVersion({ detalle }: Readonly<{ detalle: DetalleMalla }>) {
  const v = detalle.version;
  return (
    <>
      <p className="mensaje mensaje--info">{detalle.aviso}</p>
      <div className="tarjeta">
        <Datos
          columnas
          filas={[
            ['Carrera', `${v.carreraNombre} (${v.carreraCodigo})`],
            ['Plan', v.planCodigo ?? 'Sin código de plan'],
            [
              'Vigencia',
              v.vigente
                ? 'Versión vigente de su plan'
                : v.planCodigo === null
                  ? 'No se puede marcar como vigente: falta el código de plan'
                  : 'No es la versión vigente de su plan',
            ],
            ...(v.documento
              ? [
                  [
                    'Documento fuente',
                    <a key="doc" href={rutaDocumentoMalla(v.id)} download>
                      {v.documento.nombre}
                    </a>,
                  ] as [string, ReactNode],
                ]
              : []),
            ['Registrada por', `${v.registradoPor.nombreCompleto} · ${fechaHora(v.registradoEn)}`],
            [
              'Contenido',
              `${v.materias} materias (${v.electivas} electivas) · ${v.relaciones} prerrequisitos`,
            ],
          ]}
        />
      </div>
      {detalle.vigencias.length > 0 && (
        <TablaDatos
          titulo={`Historial de vigencia del plan ${v.planCodigo ?? ''}`}
          filas={detalle.vigencias}
          clave={(c) => c.id}
          vacio="Sin cambios de vigencia."
          columnas={[
            {
              titulo: 'Versión vigente',
              celda: (c) =>
                c.versionNumero === null
                  ? 'Ninguna (vigencia retirada)'
                  : `Versión ${c.versionNumero}`,
            },
            { titulo: 'Motivo', celda: (c) => c.motivo },
            {
              titulo: 'Registro',
              celda: (c) => (
                <>
                  <span className="celda-principal">{c.registradoPor.nombreCompleto}</span>
                  <span className="celda-secundaria">{fechaHora(c.registradoEn)}</span>
                </>
              ),
            },
          ]}
        />
      )}
    </>
  );
}

function FormularioVigencia({
  detalle,
  onCerrar,
  onRegistrada,
  onSesionTerminada,
}: Readonly<{
  detalle: DetalleMalla;
  onCerrar: () => void;
  onRegistrada: (d: DetalleMalla) => void;
  onSesionTerminada: (error: ErrorApi) => void;
}>) {
  const v = detalle.version;
  const retirar = v.vigente;
  const titulo = retirar ? 'Retirar vigencia' : 'Marcar como vigente';
  const [motivo, setMotivo] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onRegistrada(
        await (retirar ? retirarVigencia(v.id, motivo.trim()) : marcarVigente(v.id, motivo.trim())),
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
        retirar
          ? `El plan ${v.planCodigo ?? ''} quedará sin versión vigente (por ejemplo, al extinguirse). El cambio queda en el historial.`
          : `La versión ${v.numero} pasará a ser la vigente del plan ${v.planCodigo ?? ''}; la anterior deja de serlo. Los demás planes no cambian.`
      }
      sucio={motivo !== ''}
      ocupado={enviando}
      error={error}
      peligro={retirar}
      textoEnviar={titulo}
      onEnviar={() => void enviar()}
      onCerrar={onCerrar}
    >
      <Campo id="vigencia-motivo" etiqueta="Motivo y resolución de respaldo">
        <textarea
          id="vigencia-motivo"
          required
          rows={3}
          maxLength={500}
          value={motivo}
          onChange={(e) => setMotivo(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}
