import { useEffect, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  buscarSolicitudes,
  tiposTramite,
  type Pagina,
  type ResumenSolicitud,
  type TipoTramite,
} from '../../api/solicitudes.ts';
import { fecha } from '../../formato.ts';
import MensajeError from '../MensajeError.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  puedeRegistrar: boolean;
  onAbrir: (id: number) => void;
  onNuevo: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

const FILTRO_VACIO = { tipoTramite: '', periodo: '', texto: '' };

/** Consulta de solicitudes registradas (CU-12) con búsqueda básica. */
export default function ListaSolicitudes({
  puedeRegistrar,
  onAbrir,
  onNuevo,
  onSesionTerminada,
}: Readonly<Props>) {
  const [tipos, setTipos] = useState<TipoTramite[]>([]);
  const [filtro, setFiltro] = useState(FILTRO_VACIO);
  const [consulta, setConsulta] = useState({ ...FILTRO_VACIO, pagina: 0 });
  const [resultado, setResultado] = useState<Pagina<ResumenSolicitud>>();
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    tiposTramite().then(setTipos).catch(manejar);
  }, [manejar]);

  useEffect(() => {
    let vigente = true;
    buscarSolicitudes(consulta)
      .then((r) => {
        if (vigente) setResultado(r);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [consulta, manejar]);

  function buscar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    setError(undefined);
    setResultado(undefined);
    setConsulta({ ...filtro, pagina: 0 });
  }

  const cargando = resultado === undefined && !error;

  return (
    <section aria-labelledby="titulo-solicitudes" className="seccion">
      <div className="seccion__encabezado seccion__encabezado--acciones">
        <h2 id="titulo-solicitudes">Solicitudes estudiantiles</h2>
        {puedeRegistrar && (
          <button type="button" className="boton boton--primario" onClick={onNuevo}>
            Registrar solicitud
          </button>
        )}
      </div>
      <p className="nota">
        El personal registra las solicitudes recibidas; los estudiantes no tienen acceso al sistema.
        Registrar no equivale a aprobar.
      </p>

      <form className="tarjeta filtros" onSubmit={buscar} aria-label="Buscar solicitudes">
        <div className="campo filtros__texto">
          <label htmlFor="filtro-sol-texto">Texto</label>
          <input
            id="filtro-sol-texto"
            type="search"
            placeholder="Nombre, registro o descripción…"
            value={filtro.texto}
            onChange={(e) => setFiltro({ ...filtro, texto: e.target.value })}
          />
        </div>
        <div className="campo">
          <label htmlFor="filtro-sol-tipo">Tipo de trámite</label>
          <select
            id="filtro-sol-tipo"
            value={filtro.tipoTramite}
            onChange={(e) => setFiltro({ ...filtro, tipoTramite: e.target.value })}
          >
            <option value="">Todos</option>
            {tipos.map((t) => (
              <option key={t.codigo} value={t.codigo}>
                {t.nombre}
              </option>
            ))}
          </select>
        </div>
        <div className="campo">
          <label htmlFor="filtro-sol-periodo">Periodo</label>
          <input
            id="filtro-sol-periodo"
            value={filtro.periodo}
            maxLength={20}
            onChange={(e) => setFiltro({ ...filtro, periodo: e.target.value })}
          />
        </div>
        <div className="filtros__acciones">
          <button type="submit" className="boton boton--primario">
            Buscar
          </button>
        </div>
      </form>

      <MensajeError error={error} />

      <div className="tarjeta tarjeta--tabla">
        <section className="tabla-desplazable" aria-labelledby="titulo-res-sol" tabIndex={0}>
          <table>
            <caption id="titulo-res-sol">
              Resultados{resultado ? ` (${resultado.total})` : ''}
            </caption>
            <thead>
              <tr>
                <th scope="col">N.º</th>
                <th scope="col">Trámite</th>
                <th scope="col">Estudiante</th>
                <th scope="col">Periodo</th>
                <th scope="col">Recepción</th>
                <th scope="col">Seguimiento externo</th>
                <th scope="col">
                  <span className="solo-lector">Abrir</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {(cargando || resultado?.elementos.length === 0) && (
                <tr>
                  <td colSpan={7} className="tabla__vacia">
                    {cargando ? 'Cargando…' : 'No hay solicitudes que coincidan.'}
                  </td>
                </tr>
              )}
              {resultado?.elementos.map((s) => (
                <tr key={s.id}>
                  <td data-etiqueta="N.º">{s.id}</td>
                  <td data-etiqueta="Trámite">{s.tipoTramiteNombre}</td>
                  <td data-etiqueta="Estudiante">
                    <span className="celda-principal">{s.estudianteNombre}</span>
                    {s.estudianteRegistro && (
                      <span className="celda-secundaria">{s.estudianteRegistro}</span>
                    )}
                  </td>
                  <td data-etiqueta="Periodo">{s.periodo}</td>
                  <td data-etiqueta="Recepción">{fecha(s.fechaRecepcion)}</td>
                  <td data-etiqueta="Seguimiento externo">
                    {s.indicadores.derivacionesSinRespuesta > 0 && (
                      <span className="etiqueta etiqueta--alerta">
                        Derivada sin respuesta externa
                      </span>
                    )}
                    {s.indicadores.respuestasExternas > 0 && (
                      <span className="etiqueta etiqueta--activa">
                        Respuesta externa registrada
                      </span>
                    )}
                    {s.indicadores.derivaciones === 0 &&
                      s.indicadores.respuestasExternas === 0 &&
                      '—'}
                  </td>
                  <td className="tabla__acciones">
                    <button
                      type="button"
                      className="boton boton--secundario boton--pequeno"
                      onClick={() => onAbrir(s.id)}
                    >
                      Ver <span className="solo-lector">solicitud {s.id}</span>
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      </div>
    </section>
  );
}
