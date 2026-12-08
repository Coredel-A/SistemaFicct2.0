import { useEffect, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  alertasCorrespondencia,
  buscarCorrespondencia,
  type FiltroCorrespondencia,
  type Pagina,
  type ResumenCorrespondencia,
  type TipoCorrespondencia,
} from '../../api/correspondencia.ts';
import { ETIQUETA_TIPO, fecha } from '../../formato.ts';
import MensajeError from '../MensajeError.tsx';
import EtiquetaResponsable from './EtiquetaResponsable.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  puedeRegistrar: boolean;
  usuarioId: number;
  onAbrir: (id: number) => void;
  onNuevo: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

const TAMANO_PAGINA = 20;
const FILTRO_INICIAL: FiltroCorrespondencia = {
  tipo: '',
  texto: '',
  registradoDesde: '',
  registradoHasta: '',
  soloAlertas: false,
  soloSinRespuesta: false,
};

/** Consulta y búsqueda estructurada básica de correspondencia (CU-08) con alertas internas. */
export default function ListaCorrespondencia({
  puedeRegistrar,
  usuarioId,
  onAbrir,
  onNuevo,
  onSesionTerminada,
}: Readonly<Props>) {
  const [filtro, setFiltro] = useState<FiltroCorrespondencia>(FILTRO_INICIAL);
  const [consulta, setConsulta] = useState<FiltroCorrespondencia>({ ...FILTRO_INICIAL, pagina: 0 });
  const [resultado, setResultado] = useState<Pagina<ResumenCorrespondencia>>();
  const [alertas, setAlertas] = useState<ResumenCorrespondencia[]>([]);
  // Consulta cuya carga terminó; mientras difiera de la actual, la búsqueda está en curso.
  const [cargadoPara, setCargadoPara] = useState<FiltroCorrespondencia>();
  const cargando = cargadoPara !== consulta;
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    alertasCorrespondencia()
      .then((lista) => {
        if (vigente) setAlertas(lista);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [manejar]);

  useEffect(() => {
    let vigente = true;
    buscarCorrespondencia({ ...consulta, tamano: TAMANO_PAGINA })
      .then((pagina) => {
        if (vigente) {
          setError(undefined);
          setResultado(pagina);
        }
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      })
      .finally(() => {
        if (vigente) setCargadoPara(consulta);
      });
    return () => {
      vigente = false;
    };
  }, [consulta, manejar, setError]);

  function buscar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    setConsulta({ ...filtro, pagina: 0 });
  }

  function limpiar() {
    setFiltro(FILTRO_INICIAL);
    setConsulta({ ...FILTRO_INICIAL, pagina: 0 });
  }

  const pagina = consulta.pagina ?? 0;
  const totalPaginas = resultado ? Math.max(1, Math.ceil(resultado.total / TAMANO_PAGINA)) : 1;

  return (
    <section aria-labelledby="titulo-correspondencia" className="seccion">
      <div className="seccion__encabezado seccion__encabezado--acciones">
        <div>
          <h2 id="titulo-correspondencia">Correspondencia</h2>
          <p className="nota">
            Oficios recibidos y emitidos. El sistema no genera correlativos oficiales ni envía
            comunicaciones.
          </p>
        </div>
        {puedeRegistrar && (
          <button type="button" className="boton boton--primario" onClick={onNuevo}>
            Registrar oficio
          </button>
        )}
      </div>

      {alertas.length > 0 && (
        <section className="mensaje mensaje--aviso" aria-labelledby="titulo-alertas">
          <h3 id="titulo-alertas" className="mensaje__titulo">
            {alertas.length === 1
              ? '1 oficio con seguimiento alcanzado sin respuesta registrada'
              : `${alertas.length} oficios con seguimiento alcanzado sin respuesta registrada`}
          </h3>
          <ul className="lista-alertas">
            {alertas.slice(0, 5).map((a) => (
              <li key={a.id}>
                <button type="button" className="enlace" onClick={() => onAbrir(a.id)}>
                  N.º {a.id} · {a.asunto ?? a.referenciaExterna ?? 'Sin asunto'}
                </button>{' '}
                — seguimiento: {fecha(a.fechaSeguimiento)}{' '}
                <EtiquetaResponsable responsable={a.responsable} usuarioId={usuarioId} />
              </li>
            ))}
          </ul>
          {alertas.length > 5 && (
            <button
              type="button"
              className="enlace"
              onClick={() => {
                const conAlertas = { ...FILTRO_INICIAL, soloAlertas: true };
                setFiltro(conAlertas);
                setConsulta({ ...conAlertas, pagina: 0 });
              }}
            >
              Ver todas
            </button>
          )}
        </section>
      )}

      <form className="tarjeta filtros" onSubmit={buscar} aria-label="Buscar correspondencia">
        <div className="campo filtros__texto">
          <label htmlFor="filtro-texto">Texto</label>
          <input
            id="filtro-texto"
            type="search"
            placeholder="Asunto, referencia, remitente, destinatario…"
            value={filtro.texto}
            onChange={(e) => setFiltro({ ...filtro, texto: e.target.value })}
          />
        </div>
        <div className="campo">
          <label htmlFor="filtro-tipo">Tipo</label>
          <select
            id="filtro-tipo"
            value={filtro.tipo}
            onChange={(e) =>
              setFiltro({ ...filtro, tipo: e.target.value as TipoCorrespondencia | '' })
            }
          >
            <option value="">Todos</option>
            <option value="RECIBIDA">Recibida</option>
            <option value="EMITIDA">Emitida</option>
          </select>
        </div>
        <div className="campo">
          <label htmlFor="filtro-desde">Registrado desde</label>
          <input
            id="filtro-desde"
            type="date"
            value={filtro.registradoDesde}
            onChange={(e) => setFiltro({ ...filtro, registradoDesde: e.target.value })}
          />
        </div>
        <div className="campo">
          <label htmlFor="filtro-hasta">Registrado hasta</label>
          <input
            id="filtro-hasta"
            type="date"
            value={filtro.registradoHasta}
            onChange={(e) => setFiltro({ ...filtro, registradoHasta: e.target.value })}
          />
        </div>
        <div className="filtros__opciones">
          <label className="casilla">
            <input
              type="checkbox"
              checked={filtro.soloAlertas}
              onChange={(e) => setFiltro({ ...filtro, soloAlertas: e.target.checked })}
            />
            Solo con seguimiento vencido
          </label>
          <label className="casilla">
            <input
              type="checkbox"
              checked={filtro.soloSinRespuesta}
              onChange={(e) => setFiltro({ ...filtro, soloSinRespuesta: e.target.checked })}
            />
            Solo sin respuesta registrada
          </label>
        </div>
        <div className="filtros__acciones">
          <button type="submit" className="boton boton--primario">
            Buscar
          </button>
          <button type="button" className="boton boton--secundario" onClick={limpiar}>
            Limpiar
          </button>
        </div>
      </form>

      <MensajeError error={error} />

      <div className="tarjeta tarjeta--tabla">
        <section className="tabla-desplazable" aria-labelledby="titulo-resultados" tabIndex={0}>
          <table role="table">
            <caption id="titulo-resultados">
              Resultados{resultado ? ` (${resultado.total})` : ''}
            </caption>
            <thead role="rowgroup">
              <tr role="row">
                <th scope="col" role="columnheader">
                  N.º interno
                </th>
                <th scope="col" role="columnheader">
                  Tipo
                </th>
                <th scope="col" role="columnheader">
                  Asunto / referencia
                </th>
                <th scope="col" role="columnheader">
                  Remitente o destinatario
                </th>
                <th scope="col" role="columnheader">
                  Seguimiento
                </th>
                <th scope="col" role="columnheader">
                  <span className="solo-lector">Abrir</span>
                </th>
              </tr>
            </thead>
            <tbody role="rowgroup">
              {(cargando || resultado?.elementos.length === 0) && (
                <tr role="row">
                  <td role="cell" colSpan={6} className="tabla__vacia">
                    {cargando ? 'Cargando…' : 'No hay registros que coincidan.'}
                  </td>
                </tr>
              )}
              {!cargando &&
                resultado?.elementos.map((c) => (
                  <tr key={c.id} role="row">
                    <td role="cell" className="tabla__usuario" data-etiqueta="N.º interno">
                      {c.id}
                    </td>
                    <td role="cell">
                      <span className={`etiqueta etiqueta--${c.tipo.toLowerCase()}`}>
                        {ETIQUETA_TIPO[c.tipo]}
                      </span>
                    </td>
                    <td role="cell" data-etiqueta="Asunto / referencia">
                      <span className="celda-principal">{c.asunto ?? 'Sin asunto'}</span>
                      {c.referenciaExterna && (
                        <span className="celda-secundaria">{c.referenciaExterna}</span>
                      )}
                      {c.anulada && <span className="etiqueta etiqueta--anulada">Anulado</span>}
                      {c.camposMinimosFaltantes.length > 0 && (
                        <span className="etiqueta etiqueta--neutra">Datos incompletos</span>
                      )}
                    </td>
                    <td role="cell" data-etiqueta="Remitente o destinatario">
                      {(c.tipo === 'RECIBIDA' ? c.remitente : c.destinatario) ?? '—'}
                    </td>
                    <td role="cell" data-etiqueta="Seguimiento">
                      <span className="celda-principal">{fecha(c.fechaSeguimiento)}</span>
                      {c.alertaSeguimiento && (
                        <span className="etiqueta etiqueta--alerta">Vencido sin respuesta</span>
                      )}
                      {c.respuestaRegistrada && (
                        <span className="etiqueta etiqueta--activa">Respuesta registrada</span>
                      )}
                      <EtiquetaResponsable responsable={c.responsable} usuarioId={usuarioId} />
                    </td>
                    <td role="cell" className="tabla__acciones">
                      <button
                        type="button"
                        className="boton boton--secundario boton--pequeno"
                        onClick={() => onAbrir(c.id)}
                      >
                        Ver <span className="solo-lector">oficio {c.id}</span>
                      </button>
                    </td>
                  </tr>
                ))}
            </tbody>
          </table>
        </section>
      </div>

      {resultado && resultado.total > TAMANO_PAGINA && (
        <nav className="paginacion" aria-label="Paginación">
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            disabled={pagina === 0 || cargando}
            onClick={() => setConsulta({ ...consulta, pagina: pagina - 1 })}
          >
            Anterior
          </button>
          <span>
            Página {pagina + 1} de {totalPaginas}
          </span>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            disabled={pagina + 1 >= totalPaginas || cargando}
            onClick={() => setConsulta({ ...consulta, pagina: pagina + 1 })}
          >
            Siguiente
          </button>
        </nav>
      )}
    </section>
  );
}
