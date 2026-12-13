import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  alertasCorrespondencia,
  buscarCorrespondencia,
  type Pagina,
  type ResumenCorrespondencia,
  type TipoCorrespondencia,
} from '../../api/correspondencia.ts';
import { listarProcesamientos } from '../../api/ocr.ts';
import { ETIQUETA_TIPO, fecha } from '../../formato.ts';
import { BarraFiltros, Campo, EstadoVacio, Etiqueta, type FiltroAplicado } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useFiltrosUrl, useNavegacionModulo } from '../navegacion.tsx';
import { Paginacion } from '../Paginacion.tsx';
import TablaDatos from '../TablaDatos.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import EtiquetaResponsable from './EtiquetaResponsable.tsx';
import Fragmento from './Fragmento.tsx';

interface Props {
  puedeRegistrar: boolean;
  puedeExtraerTexto: boolean;
  usuarioId: number;
  onSesionTerminada: (error: ErrorApi) => void;
}

const TAMANO_PAGINA = 20;
const LISTA_CORRESPONDENCIA = 'correspondencia';
const FILTRO_INICIAL = {
  texto: '',
  tipo: '',
  registradoDesde: '',
  registradoHasta: '',
  soloAlertas: '',
  soloSinRespuesta: '',
  pagina: '0',
};
type Filtro = typeof FILTRO_INICIAL;

/**
 * Bandeja de correspondencia (CU-08, patrón P1). Los filtros y la página viven en la dirección web,
 * así «volver» desde un oficio devuelve la lista como estaba.
 */
export default function ListaCorrespondencia({
  puedeRegistrar,
  puedeExtraerTexto,
  usuarioId,
  onSesionTerminada,
}: Readonly<Props>) {
  const { ir, ruta } = useNavegacionModulo();
  const [filtro, actualizar] = useFiltrosUrl(LISTA_CORRESPONDENCIA, FILTRO_INICIAL);
  // Lo escrito en los filtros, hasta buscar; si la dirección cambia («atrás», un enlace), se descarta.
  const [escrito, setEscrito] = useState<{ clave: string; valores: Filtro }>();
  // Resultado con la consulta que lo produjo: si la consulta cambió, se está cargando.
  const [cargado, setCargado] = useState<{
    clave: string;
    valor: Pagina<ResumenCorrespondencia>;
  }>();
  const [vencidos, setVencidos] = useState(0);
  const [porRevisar, setPorRevisar] = useState<number>();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const clave = JSON.stringify(filtro);
  const resultado = cargado?.clave === clave ? cargado.valor : undefined;
  const borrador = escrito?.clave === clave ? escrito.valores : filtro;
  const setBorrador = (valores: Filtro) => setEscrito({ clave, valores });

  useEffect(() => {
    let vigente = true;
    alertasCorrespondencia()
      .then((lista) => vigente && setVencidos(lista.length))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  useEffect(() => {
    if (!puedeExtraerTexto) return;
    let vigente = true;
    // Solo es el número del botón: si falla, el botón queda sin número.
    listarProcesamientos({ estado: 'EXTRAIDO' })
      .then((p) => vigente && setPorRevisar(p.total))
      .catch(() => {});
    return () => {
      vigente = false;
    };
  }, [puedeExtraerTexto]);

  useEffect(() => {
    let vigente = true;
    const f = JSON.parse(clave) as Filtro;
    buscarCorrespondencia({
      texto: f.texto,
      tipo: f.tipo as TipoCorrespondencia | '',
      registradoDesde: f.registradoDesde,
      registradoHasta: f.registradoHasta,
      soloAlertas: f.soloAlertas === 'si',
      soloSinRespuesta: f.soloSinRespuesta === 'si',
      pagina: Number(f.pagina) || 0,
      tamano: TAMANO_PAGINA,
    })
      .then((p) => {
        if (!vigente) return;
        setError(undefined);
        setCargado({ clave: clave, valor: p });
      })
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [clave, manejar, setError]);

  const aplicar = (cambios: Partial<Filtro>) => actualizar({ ...cambios, pagina: '0' });

  const aplicados = useMemo<FiltroAplicado[]>(() => {
    const lista: FiltroAplicado[] = [];
    const quitar = (k: keyof Filtro) => () => aplicar({ [k]: '' });
    if (filtro.texto)
      lista.push({ clave: 'texto', texto: `«${filtro.texto}»`, quitar: quitar('texto') });
    if (filtro.tipo)
      lista.push({
        clave: 'tipo',
        texto: ETIQUETA_TIPO[filtro.tipo as TipoCorrespondencia] ?? filtro.tipo,
        quitar: quitar('tipo'),
      });
    if (filtro.registradoDesde)
      lista.push({
        clave: 'desde',
        texto: `Desde ${fecha(filtro.registradoDesde)}`,
        quitar: quitar('registradoDesde'),
      });
    if (filtro.registradoHasta)
      lista.push({
        clave: 'hasta',
        texto: `Hasta ${fecha(filtro.registradoHasta)}`,
        quitar: quitar('registradoHasta'),
      });
    if (filtro.soloAlertas)
      lista.push({ clave: 'alertas', texto: 'Seguimiento vencido', quitar: quitar('soloAlertas') });
    if (filtro.soloSinRespuesta)
      lista.push({
        clave: 'sinRespuesta',
        texto: 'Sin respuesta registrada',
        quitar: quitar('soloSinRespuesta'),
      });
    return lista;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [clave]);

  const casilla = (k: 'soloAlertas' | 'soloSinRespuesta', texto: string) => (
    <label className="casilla">
      <input
        type="checkbox"
        checked={borrador[k] === 'si'}
        onChange={(e) => setBorrador({ ...borrador, [k]: e.target.checked ? 'si' : '' })}
      />
      {texto}
    </label>
  );

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Correspondencia"
        descripcion="Oficios recibidos y emitidos. El sistema no genera correlativos oficiales ni envía comunicaciones. La búsqueda incluye el texto validado de los documentos."
        acciones={
          <>
            {puedeExtraerTexto && (
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => ir('/textos?estado=EXTRAIDO')}
              >
                Textos por revisar{porRevisar === undefined ? '' : ` (${porRevisar})`}
              </button>
            )}
            {puedeRegistrar && (
              <button type="button" className="boton boton--primario" onClick={() => ir('/nuevo')}>
                Registrar oficio
              </button>
            )}
          </>
        }
      />

      {vencidos > 0 && !filtro.soloAlertas && (
        <p className="mensaje mensaje--aviso">
          {vencidos === 1
            ? '1 oficio con seguimiento alcanzado sin respuesta registrada.'
            : `${vencidos} oficios con seguimiento alcanzado sin respuesta registrada.`}{' '}
          <button type="button" className="enlace" onClick={() => aplicar({ soloAlertas: 'si' })}>
            Ver solo esos
          </button>
        </p>
      )}

      <BarraFiltros
        etiqueta="Buscar correspondencia"
        onBuscar={() => aplicar(borrador)}
        aplicados={aplicados}
        onLimpiar={() => actualizar(FILTRO_INICIAL)}
        principales={
          <>
            <Campo id="filtro-texto" etiqueta="Texto" completo>
              <input
                id="filtro-texto"
                type="search"
                maxLength={200}
                placeholder="Asunto, referencia, remitente, destinatario…"
                value={borrador.texto}
                onChange={(e) => setBorrador({ ...borrador, texto: e.target.value })}
              />
            </Campo>
            <Campo id="filtro-tipo" etiqueta="Tipo">
              <select
                id="filtro-tipo"
                value={borrador.tipo}
                onChange={(e) => setBorrador({ ...borrador, tipo: e.target.value })}
              >
                <option value="">Todos</option>
                <option value="RECIBIDA">Recibida</option>
                <option value="EMITIDA">Emitida</option>
              </select>
            </Campo>
          </>
        }
        adicionales={
          <>
            <Campo id="filtro-desde" etiqueta="Registrado desde">
              <input
                id="filtro-desde"
                type="date"
                value={borrador.registradoDesde}
                onChange={(e) => setBorrador({ ...borrador, registradoDesde: e.target.value })}
              />
            </Campo>
            <Campo id="filtro-hasta" etiqueta="Registrado hasta">
              <input
                id="filtro-hasta"
                type="date"
                value={borrador.registradoHasta}
                onChange={(e) => setBorrador({ ...borrador, registradoHasta: e.target.value })}
              />
            </Campo>
            <div className="barra-filtros__casillas">
              {casilla('soloAlertas', 'Solo con seguimiento vencido')}
              {casilla('soloSinRespuesta', 'Solo sin respuesta registrada')}
            </div>
          </>
        }
      />

      <MensajeError error={error} />

      <TablaDatos
        titulo="Resultados"
        total={resultado?.total}
        filas={resultado?.elementos}
        error={Boolean(error)}
        clave={(c) => c.id}
        vacio={
          aplicados.length > 0 ? (
            <EstadoVacio titulo="Sin resultados" icono="buscar">
              Ningún oficio coincide con los filtros aplicados.
            </EstadoVacio>
          ) : (
            <EstadoVacio titulo="Todavía no hay oficios registrados">
              {puedeRegistrar
                ? 'Use «Registrar oficio» para cargar el primero.'
                : 'Cuando se registren oficios, aparecerán aquí.'}
            </EstadoVacio>
          )
        }
        columnas={[
          { titulo: 'N.º interno', clase: 'tabla__numero', celda: (c) => c.id },
          {
            titulo: 'Asunto / referencia',
            celda: (c) => (
              <>
                <Link className="celda-principal" to={ruta(`/${c.id}`)}>
                  {c.asunto ?? 'Sin asunto'}
                  <span className="solo-lector"> (oficio {c.id})</span>
                </Link>
                {c.referenciaExterna && (
                  <span className="celda-secundaria">{c.referenciaExterna}</span>
                )}
                {c.anulada && <Etiqueta tono="apagada">Anulado</Etiqueta>}
                {c.camposMinimosFaltantes.length > 0 && (
                  <Etiqueta tono="neutra">Datos incompletos</Etiqueta>
                )}
                {c.coincidencia && (
                  <span className="celda-secundaria coincidencia">
                    En{' '}
                    {puedeExtraerTexto ? (
                      <Link to={ruta(`/textos/${c.coincidencia.procesamientoId}`)}>
                        {c.coincidencia.documento}
                      </Link>
                    ) : (
                      c.coincidencia.documento
                    )}
                    : <Fragmento texto={c.coincidencia.fragmento} />
                  </span>
                )}
              </>
            ),
          },
          {
            titulo: 'Tipo',
            celda: (c) => <Etiqueta tono="info">{ETIQUETA_TIPO[c.tipo]}</Etiqueta>,
          },
          {
            titulo: 'Remitente o destinatario',
            celda: (c) => (c.tipo === 'RECIBIDA' ? c.remitente : c.destinatario) ?? '—',
          },
          {
            titulo: 'Seguimiento',
            celda: (c) => (
              <>
                <span className="celda-principal">{fecha(c.fechaSeguimiento)}</span>
                {c.alertaSeguimiento && <Etiqueta tono="aviso">Vencido sin respuesta</Etiqueta>}
                {c.respuestaRegistrada && <Etiqueta tono="exito">Respuesta registrada</Etiqueta>}
                <EtiquetaResponsable responsable={c.responsable} usuarioId={usuarioId} />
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
