import { useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  registrarCorrespondencia,
  registrarReiterativa,
  type DetalleCorrespondencia,
  type NuevaCorrespondencia,
  type TipoCorrespondencia,
} from '../../api/correspondencia.ts';
import MensajeError from '../MensajeError.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  /** Si se indica, registra una reiterativa relacionada con ese oficio (siempre emitida). */
  reiterativaDe?: number;
  onGuardado: (detalle: DetalleCorrespondencia) => void;
  onCancelar: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

const VACIO: NuevaCorrespondencia = {
  tipo: 'RECIBIDA',
  referenciaExterna: '',
  asunto: '',
  resumen: '',
  remitente: '',
  destinatario: '',
  unidadRelacionada: '',
  fechaDocumento: '',
  fechaRecepcion: '',
  fechaEmision: '',
  fechaSeguimiento: '',
};

/**
 * Alta de un oficio (CU-05) o de una reiterativa (CU-07). Solo el tipo es obligatorio: los campos
 * obligatorios por tipo están pendientes de validación (FEAT-CORR-001).
 */
export default function FormularioCorrespondencia({
  reiterativaDe,
  onGuardado,
  onCancelar,
  onSesionTerminada,
}: Readonly<Props>) {
  const esReiterativa = reiterativaDe !== undefined;
  const [datos, setDatos] = useState<NuevaCorrespondencia>({
    ...VACIO,
    tipo: esReiterativa ? 'EMITIDA' : 'RECIBIDA',
  });
  const [guardando, setGuardando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  const campo = (clave: keyof NuevaCorrespondencia) => ({
    value: datos[clave] ?? '',
    onChange: (e: { target: { value: string } }) => setDatos({ ...datos, [clave]: e.target.value }),
  });

  function cambiarTipo(tipo: TipoCorrespondencia) {
    // Las fechas de recepción/emisión solo corresponden a su tipo.
    setDatos({ ...datos, tipo, fechaRecepcion: '', fechaEmision: '' });
  }

  async function guardar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    setError(undefined);
    setGuardando(true);
    try {
      if (reiterativaDe !== undefined) {
        onGuardado(
          await registrarReiterativa(reiterativaDe, {
            referenciaExterna: datos.referenciaExterna,
            asunto: datos.asunto,
            resumen: datos.resumen,
            destinatario: datos.destinatario,
            unidadRelacionada: datos.unidadRelacionada,
            fechaDocumento: datos.fechaDocumento,
            fechaEmision: datos.fechaEmision,
            fechaSeguimiento: datos.fechaSeguimiento,
          }),
        );
      } else {
        onGuardado(await registrarCorrespondencia(datos));
      }
    } catch (e) {
      manejar(e);
    } finally {
      setGuardando(false);
    }
  }

  const titulo = esReiterativa ? `Reiterativa del oficio N.º ${reiterativaDe}` : 'Registrar oficio';

  return (
    <section aria-labelledby="titulo-formulario" className="seccion">
      <div className="seccion__encabezado">
        <h2 id="titulo-formulario">{titulo}</h2>
        <p className="nota">
          {esReiterativa
            ? 'Se registra como oficio emitido relacionado con el original. El sistema no la envía.'
            : 'Por ahora solo el tipo es obligatorio: los campos obligatorios están pendientes de validación.'}
        </p>
      </div>

      <form className="tarjeta formulario formulario--ancho" onSubmit={guardar} aria-label={titulo}>
        {!esReiterativa && (
          <fieldset className="campo campo--grupo">
            <legend>Tipo</legend>
            <div className="opciones-en-linea">
              {(['RECIBIDA', 'EMITIDA'] as const).map((tipo) => (
                <label key={tipo} className="casilla">
                  <input
                    type="radio"
                    name="tipo"
                    value={tipo}
                    checked={datos.tipo === tipo}
                    onChange={() => cambiarTipo(tipo)}
                  />
                  {tipo === 'RECIBIDA' ? 'Recibida' : 'Emitida'}
                </label>
              ))}
            </div>
          </fieldset>
        )}

        <div className="rejilla-campos">
          <div className="campo">
            <label htmlFor="c-referencia">Referencia o número del documento</label>
            <input id="c-referencia" maxLength={200} {...campo('referenciaExterna')} />
            <p className="campo__ayuda">Tal como figura en el documento. No se genera un número.</p>
          </div>
          <div className="campo">
            <label htmlFor="c-fecha-documento">Fecha del documento</label>
            <input id="c-fecha-documento" type="date" {...campo('fechaDocumento')} />
          </div>
          <div className="campo campo--completo">
            <label htmlFor="c-asunto">Asunto</label>
            <input id="c-asunto" maxLength={500} {...campo('asunto')} />
          </div>
          <div className="campo campo--completo">
            <label htmlFor="c-resumen">Resumen</label>
            <textarea id="c-resumen" rows={3} maxLength={4000} {...campo('resumen')} />
          </div>
          {datos.tipo === 'RECIBIDA' && (
            <div className="campo">
              <label htmlFor="c-remitente">Remitente</label>
              <input id="c-remitente" maxLength={300} {...campo('remitente')} />
            </div>
          )}
          <div className="campo">
            <label htmlFor="c-destinatario">Destinatario</label>
            <input id="c-destinatario" maxLength={300} {...campo('destinatario')} />
          </div>
          <div className="campo">
            <label htmlFor="c-unidad">Unidad relacionada</label>
            <input id="c-unidad" maxLength={300} {...campo('unidadRelacionada')} />
          </div>
          {datos.tipo === 'RECIBIDA' ? (
            <div className="campo">
              <label htmlFor="c-fecha-recepcion">Fecha de recepción</label>
              <input id="c-fecha-recepcion" type="date" {...campo('fechaRecepcion')} />
            </div>
          ) : (
            <div className="campo">
              <label htmlFor="c-fecha-emision">Fecha de emisión</label>
              <input id="c-fecha-emision" type="date" {...campo('fechaEmision')} />
            </div>
          )}
          <div className="campo">
            <label htmlFor="c-seguimiento">Fecha de seguimiento</label>
            <input
              id="c-seguimiento"
              type="date"
              aria-describedby="ayuda-seguimiento"
              {...campo('fechaSeguimiento')}
            />
            <p id="ayuda-seguimiento" className="campo__ayuda">
              Opcional. No hay plazo por defecto; si llega la fecha sin respuesta registrada se
              muestra una alerta interna.
            </p>
          </div>
        </div>

        <MensajeError error={error} />

        <div className="formulario__acciones">
          <button type="button" className="boton boton--secundario" onClick={onCancelar}>
            Cancelar
          </button>
          <button type="submit" className="boton boton--primario" disabled={guardando}>
            {guardando && <span className="indicador-carga" aria-hidden="true" />}
            {esReiterativa ? 'Registrar reiterativa' : 'Registrar oficio'}
          </button>
        </div>
      </form>
    </section>
  );
}
