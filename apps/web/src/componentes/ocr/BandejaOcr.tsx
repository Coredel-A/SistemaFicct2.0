import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  configuracionOcr,
  enProceso,
  ETIQUETA_ESTADO_OCR,
  listarProcesamientos,
  TONO_ESTADO_OCR,
  type ConfiguracionOcr,
  type EstadoOcr,
  type ResumenOcr,
} from '../../api/ocr.ts';
import type { Pagina } from '../../api/paginacion.ts';
import { fechaHora } from '../../formato.ts';
import { BarraFiltros, Campo, EstadoVacio, Etiqueta, type FiltroAplicado } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { busquedaGuardada, useFiltrosUrl, useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

/** Cada cuánto se actualiza la bandeja mientras hay documentos en proceso (RNF-15). */
const INTERVALO_MS = 5000;

const ESTADOS = Object.keys(ETIQUETA_ESTADO_OCR) as EstadoOcr[];

/** Textos extraídos de los documentos (patrón P1): cuáles esperan revisión o fallaron. */
export default function BandejaOcr({
  onSesionTerminada,
}: Readonly<{ onSesionTerminada: (error: ErrorApi) => void }>) {
  const { ruta } = useNavegacionModulo();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const [filtros, actualizar] = useFiltrosUrl('ocr', { estado: '', pagina: '0' });
  const [estadoElegido, setEstadoElegido] = useState(filtros.estado);
  const [resultado, setResultado] = useState<Pagina<ResumenOcr>>();
  const [configuracion, setConfiguracion] = useState<ConfiguracionOcr>();
  const [recarga, setRecarga] = useState(0);

  const estado = (filtros.estado || undefined) as EstadoOcr | undefined;
  const pagina = Number(filtros.pagina) || 0;

  useEffect(() => {
    let vigente = true;
    configuracionOcr()
      .then((c) => vigente && setConfiguracion(c))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  useEffect(() => {
    let vigente = true;
    setError(undefined);
    listarProcesamientos({ estado }, pagina)
      .then((r) => vigente && setResultado(r))
      .catch((e: unknown) => {
        if (vigente) {
          setResultado({ elementos: [], pagina, tamano: 20, total: 0 });
          manejar(e);
        }
      });
    return () => {
      vigente = false;
    };
  }, [estado, pagina, recarga, manejar, setError]);

  // Mientras haya documentos en proceso, la bandeja se actualiza sola sin bloquear la pantalla.
  const hayEnProceso = resultado?.elementos.some((r) => enProceso(r.estado)) ?? false;
  useEffect(() => {
    if (!hayEnProceso) return;
    const temporizador = window.setTimeout(() => setRecarga((n) => n + 1), INTERVALO_MS);
    return () => window.clearTimeout(temporizador);
  }, [hayEnProceso, resultado]);

  const aplicados: FiltroAplicado[] = estado
    ? [
        {
          clave: 'estado',
          texto: ETIQUETA_ESTADO_OCR[estado],
          quitar: () => {
            setEstadoElegido('');
            actualizar({ estado: '', pagina: '0' });
          },
        },
      ]
    : [];

  const deshabilitado = configuracion !== undefined && !configuracion.habilitado;

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Textos de documentos"
        descripcion="Texto extraído de los documentos escaneados, para revisarlo, corregirlo y validarlo. La extracción se pide desde cada oficio."
        migas={[
          { etiqueta: 'Correspondencia', ruta: ruta() + busquedaGuardada('correspondencia') },
        ]}
      />
      {deshabilitado && (
        <p className="mensaje mensaje--aviso">
          El procesamiento OCR no está habilitado. Los documentos siguen disponibles en
          Correspondencia para la gestión manual.
        </p>
      )}
      <p className="nota">
        El texto extraído es un resultado automático: no es información confirmada ni aparece en la
        búsqueda hasta que una persona lo revisa y lo valida.
      </p>

      <BarraFiltros
        etiqueta="Filtrar documentos procesados"
        onBuscar={() => actualizar({ estado: estadoElegido, pagina: '0' })}
        principales={
          <Campo id="ocr-estado" etiqueta="Estado">
            <select
              id="ocr-estado"
              value={estadoElegido}
              onChange={(e) => setEstadoElegido(e.target.value)}
            >
              <option value="">Todos</option>
              {ESTADOS.map((e) => (
                <option key={e} value={e}>
                  {ETIQUETA_ESTADO_OCR[e]}
                </option>
              ))}
            </select>
          </Campo>
        }
        aplicados={aplicados}
      />
      <MensajeError error={error} />

      <TablaDatos
        titulo="Documentos procesados"
        total={resultado?.total}
        filas={resultado?.elementos}
        clave={(r) => r.id}
        error={error !== undefined}
        columnas={[
          {
            titulo: 'Documento',
            celda: (r) => (
              <span className="celda-principal">
                <Link to={ruta(`/textos/${r.id}`)}>{r.documento}</Link>
              </span>
            ),
          },
          {
            titulo: 'Oficio',
            celda: (r) => (
              <Link to={ruta(`/${r.correspondenciaId}`)}>
                {r.correspondenciaAsunto ??
                  r.correspondenciaReferencia ??
                  `Oficio ${r.correspondenciaId}`}
              </Link>
            ),
          },
          {
            titulo: 'Estado',
            celda: (r) => (
              <Etiqueta tono={TONO_ESTADO_OCR[r.estado]}>{ETIQUETA_ESTADO_OCR[r.estado]}</Etiqueta>
            ),
          },
          {
            titulo: 'Solicitado',
            celda: (r) => (
              <>
                {fechaHora(r.solicitadoEn)}
                <span className="celda-secundaria">{r.solicitadoPor.nombreCompleto}</span>
              </>
            ),
          },
        ]}
        vacio={
          estado ? (
            <EstadoVacio titulo="Ningún documento con ese estado">
              Quite el filtro para ver todos los documentos procesados.
            </EstadoVacio>
          ) : (
            <EstadoVacio titulo="Todavía no se procesó ningún documento">
              Abra un oficio y use «Extraer texto» en uno de sus documentos.
            </EstadoVacio>
          )
        }
        pie={
          <Paginacion resultado={resultado} onCambiar={(p) => actualizar({ pagina: String(p) })} />
        }
      />
    </div>
  );
}
