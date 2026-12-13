import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import type { Pagina } from '../../api/paginacion.ts';
import {
  buscarSolicitudes,
  tiposTramite,
  type ResumenSolicitud,
  type SituacionSolicitud,
  type TipoTramite,
} from '../../api/solicitudes.ts';
import { fecha } from '../../formato.ts';
import { BarraFiltros, Campo, EstadoVacio, Etiqueta, type FiltroAplicado } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useFiltrosUrl, useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import CampoPeriodo from './CampoPeriodo.tsx';
import { LISTA_SOLICITUDES, SITUACION, textoFaltantes } from './textos.ts';

interface Props {
  onSesionTerminada: (error: ErrorApi) => void;
}

const FILTRO_INICIAL = { texto: '', tipoTramite: '', periodo: '', situacion: '', pagina: '0' };
type Filtro = typeof FILTRO_INICIAL;

/** Solicitudes de todas las temporadas (CU-12, patrón P1). Los filtros y la página viven en la dirección. */
export default function ListaSolicitudes({ onSesionTerminada }: Readonly<Props>) {
  const { ruta } = useNavegacionModulo();
  const [filtro, actualizar] = useFiltrosUrl(LISTA_SOLICITUDES, FILTRO_INICIAL);
  const [escrito, setEscrito] = useState<{ clave: string; valores: Filtro }>();
  const [cargado, setCargado] = useState<{ clave: string; valor: Pagina<ResumenSolicitud> }>();
  const [tipos, setTipos] = useState<TipoTramite[]>([]);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const clave = JSON.stringify(filtro);
  const resultado = cargado?.clave === clave ? cargado.valor : undefined;
  const borrador = escrito?.clave === clave ? escrito.valores : filtro;
  const escribir = (cambio: Partial<Filtro>) =>
    setEscrito({ clave, valores: { ...borrador, ...cambio } });
  const aplicar = (cambios: Partial<Filtro>) => actualizar({ ...cambios, pagina: '0' });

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
    buscarSolicitudes({ ...f, pagina: Number(f.pagina) || 0 })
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

  const nombres: [Exclude<keyof Filtro, 'pagina'>, string][] = [
    ['texto', `«${filtro.texto}»`],
    [
      'tipoTramite',
      tipos.find((t) => t.codigo === filtro.tipoTramite)?.nombre ?? filtro.tipoTramite,
    ],
    ['periodo', `Periodo ${filtro.periodo}`],
    ['situacion', SITUACION[filtro.situacion as SituacionSolicitud]?.texto ?? filtro.situacion],
  ];
  const aplicados: FiltroAplicado[] = nombres
    .filter(([k]) => filtro[k])
    .map(([k, texto]) => ({ clave: k, texto, quitar: () => aplicar({ [k]: '' }) }));

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Todas las solicitudes"
        descripcion="Para buscar a un estudiante sin saber en qué temporada entregó sus documentos."
      />

      <BarraFiltros
        etiqueta="Buscar solicitudes"
        onBuscar={() => aplicar(borrador)}
        aplicados={aplicados}
        onLimpiar={() => actualizar(FILTRO_INICIAL)}
        principales={
          <>
            <Campo id="sol-filtro-texto" etiqueta="Texto" completo>
              <input
                id="sol-filtro-texto"
                type="search"
                maxLength={200}
                placeholder="Estudiante, registro o descripción…"
                value={borrador.texto}
                onChange={(e) => escribir({ texto: e.target.value })}
              />
            </Campo>
            <Campo id="sol-filtro-tipo" etiqueta="Trámite">
              <select
                id="sol-filtro-tipo"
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
          </>
        }
        adicionales={
          <>
            <CampoPeriodo
              id="sol-filtro-periodo"
              valor={borrador.periodo}
              onCambiar={(periodo) => escribir({ periodo })}
            />
            <Campo id="sol-filtro-situacion" etiqueta="Situación">
              <select
                id="sol-filtro-situacion"
                value={borrador.situacion}
                onChange={(e) => escribir({ situacion: e.target.value })}
              >
                <option value="">Todas</option>
                {Object.entries(SITUACION).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v.texto}
                  </option>
                ))}
              </select>
            </Campo>
          </>
        }
      />

      <MensajeError error={error} />

      <TablaDatos
        titulo="Solicitudes registradas"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(s) => s.id}
        vacio={
          aplicados.length > 0 ? (
            <EstadoVacio titulo="Sin resultados" icono="buscar">
              Ninguna solicitud coincide con los filtros aplicados.
            </EstadoVacio>
          ) : (
            <EstadoVacio titulo="Todavía no hay solicitudes">
              Se registran desde una temporada abierta, con «Recibir documentos».
            </EstadoVacio>
          )
        }
        columnas={[
          { titulo: 'N.º', clase: 'tabla__numero', celda: (s) => s.id },
          {
            titulo: 'Estudiante',
            celda: (s) => (
              <>
                <Link className="celda-principal" to={ruta(`/${s.id}`)}>
                  {s.estudianteNombre}
                  <span className="solo-lector"> (solicitud {s.id})</span>
                </Link>
                {s.estudianteRegistro && (
                  <span className="celda-secundaria">{s.estudianteRegistro}</span>
                )}
              </>
            ),
          },
          {
            titulo: 'Trámite',
            celda: (s) => (
              <>
                <span className="celda-principal">{s.tipoTramiteNombre}</span>
                <span className="celda-secundaria">Periodo {s.periodo}</span>
              </>
            ),
          },
          { titulo: 'Recepción', celda: (s) => fecha(s.fechaRecepcion) },
          {
            titulo: 'Situación',
            celda: (s) => (
              <>
                <Etiqueta tono={SITUACION[s.situacion].tono}>
                  {SITUACION[s.situacion].texto}
                </Etiqueta>
                {s.requisitosFaltantes > 0 && s.situacion !== 'ANULADA' && (
                  <Etiqueta tono="aviso">{textoFaltantes(s.requisitosFaltantes)}</Etiqueta>
                )}
              </>
            ),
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
    </div>
  );
}
