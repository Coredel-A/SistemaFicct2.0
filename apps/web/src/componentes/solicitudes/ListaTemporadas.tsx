import { useEffect, useState } from 'react';
import { Link, Navigate } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import type { Pagina } from '../../api/paginacion.ts';
import {
  crearTemporada,
  type DatosTemporada,
  listarTemporadas,
  tiposTramite,
  type EstadoTemporada,
  type Temporada,
  type TipoTramite,
} from '../../api/solicitudes.ts';
import { fecha } from '../../formato.ts';
import { BarraFiltros, Campo, EstadoVacio, Etiqueta } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useFiltrosUrl, useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import { FormularioTemporada } from './FormulariosTemporada.tsx';
import { ESTADO_TEMPORADA, LISTA_TEMPORADAS } from './textos.ts';

interface Props {
  puedeAdministrar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

const INICIAL = { tipoTramite: '', estado: '', pagina: '0' };
type Filtro = typeof INICIAL;

/** Temporadas de recepción (CU-13, patrón P1): la entrada al módulo. */
export default function ListaTemporadas({ puedeAdministrar, onSesionTerminada }: Readonly<Props>) {
  const { ruta } = useNavegacionModulo();
  const notificar = useNotificar();
  const [filtro, actualizar] = useFiltrosUrl(LISTA_TEMPORADAS, INICIAL);
  const [escrito, setEscrito] = useState<{ clave: string; valores: Filtro }>();
  const [tipos, setTipos] = useState<TipoTramite[]>([]);
  const [cargado, setCargado] = useState<{ clave: string; valor: Pagina<Temporada> }>();
  const [creando, setCreando] = useState(false);
  const [creada, setCreada] = useState<number>();
  const [ocupado, setOcupado] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const clave = JSON.stringify(filtro);
  const resultado = cargado?.clave === clave ? cargado.valor : undefined;
  const borrador = escrito?.clave === clave ? escrito.valores : filtro;
  const escribir = (cambio: Partial<Filtro>) =>
    setEscrito({ clave, valores: { ...borrador, ...cambio } });

  useEffect(() => {
    let vigente = true;
    tiposTramite()
      .then((t) => vigente && setTipos(t))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  useEffect(() => {
    let vigente = true;
    const f = JSON.parse(clave) as Filtro;
    listarTemporadas({ ...f, pagina: Number(f.pagina) || 0 })
      .then((valor) => {
        if (!vigente) return;
        setError(undefined);
        setCargado({ clave, valor });
      })
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [clave, manejar, setError]);

  const abrir = (si: boolean) => {
    setError(undefined);
    setCreando(si);
  };

  async function crear(datos: DatosTemporada, documento?: File) {
    setError(undefined);
    setOcupado(true);
    try {
      const { temporada } = await crearTemporada(datos, documento);
      notificar('Temporada creada.');
      setCreada(temporada.id);
    } catch (e) {
      manejar(e);
      setOcupado(false);
    }
  }

  // Al dibujar la redirección, el panel ya se quitó y no avisa de cambios sin registrar.
  if (creada !== undefined) return <Navigate to={ruta(`/temporadas/${creada}`)} />;

  const aplicados = [
    filtro.tipoTramite && {
      clave: 'tipoTramite',
      texto: tipos.find((t) => t.codigo === filtro.tipoTramite)?.nombre ?? filtro.tipoTramite,
      quitar: () => actualizar({ tipoTramite: '', pagina: '0' }),
    },
    filtro.estado && {
      clave: 'estado',
      texto: ESTADO_TEMPORADA[filtro.estado as EstadoTemporada]?.texto ?? filtro.estado,
      quitar: () => actualizar({ estado: '', pagina: '0' }),
    },
  ].filter((f) => typeof f !== 'string');

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Temporadas de recepción"
        descripcion="Cada temporada recibe los documentos de un trámite entre dos fechas. Ábrala para recibirlos y ver la lista de estudiantes."
        acciones={
          puedeAdministrar && (
            <button type="button" className="boton boton--primario" onClick={() => abrir(true)}>
              Nueva temporada
            </button>
          )
        }
      />
      <BarraFiltros
        etiqueta="Buscar temporadas"
        onBuscar={() => actualizar({ ...borrador, pagina: '0' })}
        aplicados={aplicados}
        onLimpiar={() => actualizar(INICIAL)}
        principales={
          <>
            <Campo id="temps-tipo" etiqueta="Trámite">
              <select
                id="temps-tipo"
                value={borrador.tipoTramite}
                onChange={(e) => escribir({ tipoTramite: e.target.value })}
              >
                <option value="">Todos</option>
                {tipos.map((t) => (
                  <option key={t.codigo} value={t.codigo}>
                    {t.nombre}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo id="temps-estado" etiqueta="Estado">
              <select
                id="temps-estado"
                value={borrador.estado}
                onChange={(e) => escribir({ estado: e.target.value })}
              >
                <option value="">Todos</option>
                {Object.entries(ESTADO_TEMPORADA).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v.texto}
                  </option>
                ))}
              </select>
            </Campo>
          </>
        }
      />
      {!creando && <MensajeError error={error} />}
      <TablaDatos
        titulo="Temporadas"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error) && !creando}
        clave={(t) => t.id}
        vacio={
          aplicados.length > 0 ? (
            <EstadoVacio titulo="Sin resultados" icono="buscar">
              Ninguna temporada coincide con los filtros aplicados.
            </EstadoVacio>
          ) : (
            <EstadoVacio titulo="Todavía no hay temporadas" icono="horario">
              {puedeAdministrar
                ? 'Cree la primera con «Nueva temporada» para empezar a recibir documentos.'
                : 'Dirección o Coordinación las crean. Sin una abierta no se reciben documentos.'}
            </EstadoVacio>
          )
        }
        columnas={[
          {
            titulo: 'Trámite',
            celda: (t) => (
              <>
                <Link className="celda-principal" to={ruta(`/temporadas/${t.id}`)}>
                  {t.tipoTramite.nombre}
                  <span className="solo-lector">, periodo {t.periodo}</span>
                </Link>
                <span className="celda-secundaria">Periodo {t.periodo}</span>
              </>
            ),
          },
          { titulo: 'Recepción', celda: (t) => `${fecha(t.desde)} al ${fecha(t.hasta)}` },
          {
            titulo: 'Estado',
            celda: (t) => (
              <Etiqueta tono={ESTADO_TEMPORADA[t.estado].tono}>
                {ESTADO_TEMPORADA[t.estado].texto}
              </Etiqueta>
            ),
          },
          {
            titulo: 'Solicitudes',
            clase: 'tabla__numero',
            celda: (t) => t.solicitudes.total,
          },
          {
            titulo: 'Por resolver',
            clase: 'tabla__numero',
            celda: ({ solicitudes: s }) => s.recibidas + s.enRevision + s.observadas,
          },
        ]}
        pie={
          <Paginacion
            resultado={resultado}
            cargando={resultado === undefined}
            onCambiar={(p) => actualizar({ pagina: String(p) })}
          />
        }
      />
      {creando && (
        <FormularioTemporada
          tipos={tipos}
          ocupado={ocupado}
          error={error}
          onCerrar={() => abrir(false)}
          onEnviar={(d, documento) => void crear(d, documento)}
        />
      )}
    </div>
  );
}
