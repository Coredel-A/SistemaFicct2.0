import { useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  ETIQUETA_ESTADO_PLAN,
  type CambioEstadoPlan,
  type EstadoPlan,
  type NuevoEstadoPlan,
} from '../../api/planificacion.ts';
import { fechaHora } from '../../formato.ts';
import MensajeError from '../MensajeError.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import EtiquetaEstadoPlan from './EtiquetaEstadoPlan.tsx';

interface Props {
  estado: EstadoPlan;
  cambios: CambioEstadoPlan[];
  rutaDocumento: (documentoId: number) => string;
  puedeCambiar: boolean;
  /** Solo la oferta sigue después de aceptada: en curso y cerrada. */
  conCiclo?: boolean;
  /** Envía el cambio y actualiza el plan en pantalla. */
  onCambiar: (datos: NuevoEstadoPlan, documento?: File) => Promise<void>;
  onSesionTerminada: (error: ErrorApi) => void;
}

type Respuesta = 'ACEPTADO' | 'OBSERVADO' | 'RECHAZADO';

/**
 * Estado de un plan (mesa, curso de verano u oferta): se envía a aprobación y luego se registra lo
 * que respondieron las autoridades. El sistema no aprueba por sí mismo.
 */
export default function EstadoDelPlan({
  estado,
  cambios,
  rutaDocumento,
  puedeCambiar,
  conCiclo = false,
  onCambiar,
  onSesionTerminada,
}: Readonly<Props>) {
  const [respuesta, setRespuesta] = useState<Respuesta>('ACEPTADO');
  const [observacion, setObservacion] = useState('');
  const [documento, setDocumento] = useState<File>();
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  async function cambiar(datos: NuevoEstadoPlan, archivo?: File) {
    setEnviando(true);
    setError(undefined);
    try {
      await onCambiar(datos, archivo);
      setObservacion('');
      setDocumento(undefined);
    } catch (e) {
      manejar(e);
    } finally {
      setEnviando(false);
    }
  }

  function responder(e: FormEvent) {
    e.preventDefault();
    if (respuesta === 'ACEPTADO' && !documento) {
      setError({ mensaje: 'Adjunte en PDF la respuesta que acepta el plan.', detalles: [] });
      return;
    }
    if (respuesta !== 'ACEPTADO' && !observacion.trim()) {
      setError({ mensaje: 'Indique qué observaron o por qué se rechazó.', detalles: [] });
      return;
    }
    void cambiar({ estado: respuesta, observacion: observacion.trim() || null }, documento);
  }

  return (
    <section className="tarjeta plan-estado" aria-labelledby="titulo-estado-plan">
      <h2 id="titulo-estado-plan">
        Estado: <EtiquetaEstadoPlan estado={estado} />
      </h2>
      {cambios.length > 0 && (
        <ol className="plan-estado__historial" aria-label="Historial de estados">
          {cambios.map((c, i) => (
            <li key={i}>
              <strong>{ETIQUETA_ESTADO_PLAN[c.estado]}</strong> · {fechaHora(c.registradoEn)} ·{' '}
              {c.registradoPor.nombreCompleto}
              {c.observacion && <p>{c.observacion}</p>}
              {c.documento && (
                <p>
                  <a className="enlace" href={rutaDocumento(c.documento.id)} download>
                    {c.documento.nombre}
                  </a>
                </p>
              )}
            </li>
          ))}
        </ol>
      )}

      {puedeCambiar && estado === 'BORRADOR' && (
        <>
          <p className="nota">
            Al enviarlo, esta versión queda fija hasta que se registre la respuesta.
          </p>
          <div>
            <button
              type="button"
              className="boton boton--primario"
              disabled={enviando}
              onClick={() => void cambiar({ estado: 'EN_ESPERA', observacion: null })}
            >
              Enviar a aprobación
            </button>
          </div>
        </>
      )}

      {puedeCambiar && conCiclo && estado === 'ACEPTADO' && (
        <>
          <p className="nota">
            Cuando empiecen las clases, márquela en curso: desde entonces solo el Director registra
            correcciones, con el oficio al CPD.
          </p>
          <div>
            <button
              type="button"
              className="boton boton--primario"
              disabled={enviando}
              onClick={() => void cambiar({ estado: 'EN_CURSO', observacion: null })}
            >
              Marcar el periodo en curso
            </button>
          </div>
        </>
      )}

      {puedeCambiar && conCiclo && estado === 'EN_CURSO' && (
        <>
          <p className="nota">
            Al cerrar el periodo ya no se registran versiones nuevas de esta oferta.
          </p>
          <div>
            <button
              type="button"
              className="boton boton--secundario"
              disabled={enviando}
              onClick={() => void cambiar({ estado: 'CERRADO', observacion: null })}
            >
              Cerrar el periodo
            </button>
          </div>
        </>
      )}

      {puedeCambiar && estado === 'EN_ESPERA' && (
        <form className="formulario" onSubmit={responder} aria-label="Registrar la respuesta">
          <div className="campo">
            <label htmlFor="plan-respuesta">Respuesta recibida</label>
            <select
              id="plan-respuesta"
              value={respuesta}
              onChange={(e) => setRespuesta(e.target.value as Respuesta)}
            >
              <option value="ACEPTADO">Aceptado</option>
              <option value="OBSERVADO">Observado (piden cambios)</option>
              <option value="RECHAZADO">Rechazado</option>
            </select>
          </div>
          <div className="campo">
            <label htmlFor="plan-observacion">
              {respuesta === 'ACEPTADO' ? 'Observación (opcional)' : 'Qué indicaron'}
            </label>
            <textarea
              id="plan-observacion"
              rows={3}
              maxLength={1000}
              value={observacion}
              onChange={(e) => setObservacion(e.target.value)}
            />
          </div>
          <div className="campo">
            <label htmlFor="plan-documento">
              Documento de respuesta en PDF{respuesta === 'ACEPTADO' ? '' : ' (opcional)'}
            </label>
            <input
              id="plan-documento"
              type="file"
              accept=".pdf"
              onChange={(e) => setDocumento(e.target.files?.[0])}
            />
          </div>
          <div className="formulario__acciones">
            <button type="submit" className="boton boton--primario" disabled={enviando}>
              {enviando ? 'Registrando…' : 'Registrar respuesta'}
            </button>
          </div>
        </form>
      )}
      <MensajeError error={error} />
    </section>
  );
}
