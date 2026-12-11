import { useEffect, useState } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  listarOfertas,
  obtenerOferta,
  type DetalleOferta,
  type ResumenOferta,
} from '../../api/oferta.ts';
import type { Pagina } from '../../api/paginacion.ts';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { Paginacion } from '../Paginacion.tsx';
import EtiquetaEstadoPlan from '../planificacion/EtiquetaEstadoPlan.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  /** Sin oferta: se empieza desde cero. */
  onElegida: (base?: DetalleOferta) => void;
  onCancelar: () => void;
  migas?: Miga[];
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Primer paso al registrar una oferta (RF-17; CU-17): elegir una anterior como referencia o empezar
 * desde cero. La referencia se copia y no se modifica. Si no hay ofertas, este paso se omite.
 */
export default function ElegirReferencia({
  onElegida,
  onCancelar,
  migas,
  onSesionTerminada,
}: Readonly<Props>) {
  const [pagina, setPagina] = useState(0);
  const [resultado, setResultado] = useState<Pagina<ResumenOferta>>();
  const [abriendo, setAbriendo] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    listarOfertas({ pagina })
      .then((r) => {
        if (!vigente) return;
        if (r.total === 0) onElegida();
        else setResultado(r);
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
    // onElegida cambia en cada dibujo del padre; solo interesa la página.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pagina, manejar]);

  async function usar(id: number) {
    setAbriendo(true);
    setError(undefined);
    try {
      onElegida(await obtenerOferta(id));
    } catch (e) {
      manejar(e);
      setAbriendo(false);
    }
  }

  return (
    <section aria-label="Elegir la oferta de referencia" className="seccion">
      <EncabezadoPagina
        migas={migas}
        titulo="¿Desde qué oferta quiere empezar?"
        descripcion="Elija una oferta anterior para copiar sus grupos, docentes y horarios, y cambiar lo que haga falta en el nuevo periodo. La oferta elegida no se modifica."
      />
      <MensajeError error={error} />
      {!resultado && !error && <p className="nota">Cargando…</p>}
      {resultado && (
        <div className="tarjeta tarjeta--tabla">
          <section className="tabla-desplazable" aria-labelledby="titulo-anteriores" tabIndex={0}>
            <table>
              <caption id="titulo-anteriores">Ofertas anteriores</caption>
              <thead>
                <tr>
                  <th scope="col">Periodo</th>
                  <th scope="col">Carrera</th>
                  <th scope="col">Versión</th>
                  <th scope="col">Estado</th>
                  <th scope="col">Contenido</th>
                  <th scope="col">
                    <span className="solo-lector">Usar</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {resultado.elementos.map((o) => (
                  <tr key={o.id}>
                    <td>{o.periodo}</td>
                    <td>
                      <span className="celda-principal">{o.carreraNombre}</span>
                      <span className="celda-secundaria">
                        {o.carreraCodigo} · malla v{o.mallaNumero}
                      </span>
                    </td>
                    <td>{o.numero}</td>
                    <td>
                      <EtiquetaEstadoPlan estado={o.estado} />
                    </td>
                    <td>
                      {o.grupos} grupos · {o.sesiones} sesiones
                    </td>
                    <td className="tabla__acciones">
                      <button
                        type="button"
                        className="boton boton--primario boton--pequeno"
                        disabled={abriendo}
                        onClick={() => void usar(o.id)}
                      >
                        Usar como referencia{' '}
                        <span className="solo-lector">
                          la oferta {o.periodo} versión {o.numero}
                        </span>
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
          <Paginacion resultado={resultado} cargando={abriendo} onCambiar={setPagina} />
        </div>
      )}
      <div className="formulario__acciones">
        <button
          type="button"
          className="boton boton--secundario"
          disabled={abriendo}
          onClick={() => onElegida()}
        >
          Empezar desde cero
        </button>
        <button type="button" className="boton boton--secundario" onClick={onCancelar}>
          Cancelar
        </button>
      </div>
    </section>
  );
}
