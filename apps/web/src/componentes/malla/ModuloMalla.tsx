import { useEffect, useState, type ReactNode } from 'react';
import { Link, Route, Routes, useParams, useSearchParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  listarMallas,
  marcarVigente,
  obtenerMalla,
  retirarVigencia,
  rutaDocumentoMalla,
  type DetalleMalla,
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
import EquivalenciasMalla from './EquivalenciasMalla.tsx';
import FormularioMalla from './FormularioMalla.tsx';
import VistaMalla from './VistaMalla.tsx';

interface Props {
  puedeAdministrar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const LISTA = 'malla';

/**
 * Malla curricular versionada (Incremento 4, MOD-08; RF-20, CU-18 y CU-20). Lista de versiones,
 * detalle con vista por semestre, versión vigente de cada plan y equivalencias entre planes. El
 * registro, la vigencia y las equivalencias son solo de Dirección (validado el 2026-12-11).
 * Direcciones: `/malla`, `/malla/nueva?base=` y `/malla/:id`.
 */
export default function ModuloMalla({ puedeAdministrar, onSesionTerminada }: Readonly<Props>) {
  const props = { puedeAdministrar, onSesionTerminada };
  return (
    <Routes>
      <Route index element={<ListaVersiones {...props} />} />
      {puedeAdministrar && <Route path="nueva" element={<NuevaVersion {...props} />} />}
      <Route path=":id" element={<DetalleRuta {...props} />} />
    </Routes>
  );
}

function useMigas(): Miga[] {
  const { ruta } = useNavegacionModulo();
  return [{ etiqueta: 'Malla curricular', ruta: ruta() + busquedaGuardada(LISTA) }];
}

function useMalla(id: number | undefined, onSesionTerminada: (e: ErrorApi) => void) {
  const [detalle, setDetalle] = useState<DetalleMalla>();
  const { error, manejar } = useManejoErrores(onSesionTerminada);
  useEffect(() => {
    if (id === undefined) return;
    let vigente = true;
    obtenerMalla(id)
      .then((d) => vigente && setDetalle(d))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [id, manejar]);
  return { detalle, error, setDetalle };
}

function NuevaVersion({ onSesionTerminada }: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const migas = useMigas();
  const [parametros] = useSearchParams();
  const baseId = Number(parametros.get('base')) || undefined;
  const { detalle: base, error } = useMalla(baseId, onSesionTerminada);

  if (baseId !== undefined && !base) {
    return (
      <div className="seccion">
        <EncabezadoPagina titulo="Registrar versión de malla" migas={migas} />
        {error ? <MensajeError error={error} /> : <p className="nota">Cargando…</p>}
      </div>
    );
  }
  const volver = base ? `/${base.version.id}` : busquedaGuardada(LISTA);
  return (
    <FormularioMalla
      key={baseId ?? 'nueva'}
      base={base}
      migas={
        base
          ? [
              ...migas,
              {
                etiqueta: `${base.version.carreraCodigo} · versión ${base.version.numero}`,
                ruta: ruta(`/${base.version.id}`),
              },
            ]
          : migas
      }
      onRegistrada={(d) => ir(`/${d.version.id}`, { reemplazar: true })}
      onCancelar={() => ir(volver)}
      onSesionTerminada={onSesionTerminada}
    />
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
        descripcion="Versiones de la malla de cada plan. Ninguna versión se modifica: los cambios se registran como versión nueva. La versión vigente de cada plan la marca el Director."
        acciones={
          puedeAdministrar && (
            <button type="button" className="boton boton--primario" onClick={() => ir('/nueva')}>
              Registrar versión
            </button>
          )
        }
      />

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
            {puedeAdministrar && 'Use «Registrar versión» para cargar la primera.'}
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

function DetalleVersion({
  id,
  puedeAdministrar,
  onSesionTerminada,
}: Readonly<Props & { id: number }>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  const notificar = useNotificar();
  const { detalle, error, setDetalle } = useMalla(id, onSesionTerminada);
  const [vigencia, setVigencia] = useState(false);
  const v = detalle?.version;

  return (
    <div className="seccion">
      <EncabezadoPagina
        migas={migas}
        titulo={v ? `${v.carreraNombre} · versión ${v.numero}` : 'Versión de malla'}
        sobretitulo={
          v?.vigente && <Etiqueta tono="exito">Vigente del plan {v.planCodigo}</Etiqueta>
        }
        acciones={
          detalle &&
          v &&
          puedeAdministrar && (
            <>
              <button
                type="button"
                className="boton boton--primario"
                onClick={() => ir(`/nueva?base=${id}`)}
              >
                Registrar versión nueva a partir de esta
              </button>
              {v.planCodigo !== null && (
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
      {detalle && v && (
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
                ...(v.duracionAnios !== null || v.cantidadSemestres !== null
                  ? [
                      [
                        'Duración',
                        [
                          v.duracionAnios !== null &&
                            `${v.duracionAnios} ${v.duracionAnios === 1 ? 'año' : 'años'}`,
                          v.cantidadSemestres !== null && `${v.cantidadSemestres} semestres`,
                        ]
                          .filter(Boolean)
                          .join(' · '),
                      ] as [string, string],
                    ]
                  : []),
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
                [
                  'Registrada por',
                  `${v.registradoPor.nombreCompleto} · ${fechaHora(v.registradoEn)}`,
                ],
                [
                  'Contenido',
                  `${v.materias} materias (${v.electivas} electivas) · ${v.relaciones} prerrequisitos`,
                ],
              ]}
            />
          </div>
          <VistaMalla detalle={detalle} semestres={v.cantidadSemestres} />
          <EquivalenciasMalla
            detalle={detalle}
            puedeAdministrar={puedeAdministrar}
            onSesionTerminada={onSesionTerminada}
          />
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
