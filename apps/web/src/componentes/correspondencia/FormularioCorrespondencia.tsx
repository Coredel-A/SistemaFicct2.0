import { useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  CAMPOS_MINIMOS,
  registrarCorrespondencia,
  registrarReiterativa,
  type DetalleCorrespondencia,
  type NuevaCorrespondencia,
  type TipoCorrespondencia,
} from '../../api/correspondencia.ts';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useAvisoCambios } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';

interface Props {
  /** Si se indica, registra una reiterativa relacionada con ese oficio (siempre emitida). */
  reiterativaDe?: number;
  onGuardado: (detalle: DetalleCorrespondencia) => void;
  onCancelar: () => void;
  /** Ruta de navegación hasta la pantalla anterior. */
  migas?: Miga[];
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
 * Alta de un oficio (CU-05) o de una reiterativa (CU-07). Marca los campos mínimos provisionales
 * por dirección (DEC-F-015); la API los vuelve a exigir. La fecha de registro la asigna el sistema.
 */
export default function FormularioCorrespondencia({
  reiterativaDe,
  onGuardado,
  onCancelar,
  migas,
  onSesionTerminada,
}: Readonly<Props>) {
  const esReiterativa = reiterativaDe !== undefined;
  const [inicial] = useState<NuevaCorrespondencia>({
    ...VACIO,
    tipo: esReiterativa ? 'EMITIDA' : 'RECIBIDA',
  });
  const [datos, setDatos] = useState(inicial);
  const sucio = JSON.stringify(datos) !== JSON.stringify(inicial);
  const { aviso, liberar } = useAvisoCambios(sucio);
  const [guardando, setGuardando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  const campo = (clave: keyof NuevaCorrespondencia) => ({
    value: datos[clave] ?? '',
    onChange: (e: { target: { value: string } }) => setDatos({ ...datos, [clave]: e.target.value }),
  });

  const minimos = CAMPOS_MINIMOS[datos.tipo];
  /** Propiedades de un campo mínimo: obligatorio y marcado en la etiqueta. */
  const requerido = (clave: (typeof minimos)[number]) => ({ required: minimos.includes(clave) });
  const marca = (clave: (typeof minimos)[number]) =>
    minimos.includes(clave) ? (
      <span className="campo__requerido" aria-hidden="true">
        {' '}
        (obligatorio)
      </span>
    ) : null;

  function cambiarTipo(tipo: TipoCorrespondencia) {
    // Las fechas de recepción/emisión solo corresponden a su tipo.
    setDatos({ ...datos, tipo, fechaRecepcion: '', fechaEmision: '' });
  }

  async function guardar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    setError(undefined);
    setGuardando(true);
    try {
      const guardado =
        reiterativaDe === undefined
          ? await registrarCorrespondencia(datos)
          : await registrarReiterativa(reiterativaDe, {
              referenciaExterna: datos.referenciaExterna,
              asunto: datos.asunto,
              resumen: datos.resumen,
              destinatario: datos.destinatario,
              unidadRelacionada: datos.unidadRelacionada,
              fechaDocumento: datos.fechaDocumento,
              fechaEmision: datos.fechaEmision,
              fechaSeguimiento: datos.fechaSeguimiento,
            });
      liberar();
      onGuardado(guardado);
    } catch (e) {
      manejar(e);
    } finally {
      setGuardando(false);
    }
  }

  const titulo = esReiterativa ? `Reiterativa del oficio N.º ${reiterativaDe}` : 'Registrar oficio';

  return (
    <div className="seccion">
      {aviso}
      <EncabezadoPagina
        titulo={titulo}
        migas={migas}
        descripcion={
          esReiterativa
            ? 'Se registra como oficio emitido relacionado con el original. El sistema no la envía.'
            : 'Los campos marcados como obligatorios son un criterio provisional, sujeto a validación de Secretaría y Dirección. La fecha de registro la asigna el sistema.'
        }
      />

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
            <p className="campo__ayuda">
              Opcional. Tal como figura en el documento; no se genera un número.
            </p>
          </div>
          <div className="campo">
            <label htmlFor="c-fecha-documento">Fecha del documento</label>
            <input
              id="c-fecha-documento"
              type="date"
              aria-describedby="ayuda-fecha-documento"
              {...campo('fechaDocumento')}
            />
            <p id="ayuda-fecha-documento" className="campo__ayuda">
              La que figura en el documento; es distinta de la fecha de registro.
            </p>
          </div>
          <div className="campo campo--completo">
            <label htmlFor="c-asunto">Asunto{marca('asunto')}</label>
            <input id="c-asunto" maxLength={500} {...requerido('asunto')} {...campo('asunto')} />
          </div>
          <div className="campo campo--completo">
            <label htmlFor="c-resumen">Resumen</label>
            <textarea id="c-resumen" rows={3} maxLength={4000} {...campo('resumen')} />
          </div>
          {datos.tipo === 'RECIBIDA' && (
            <div className="campo">
              <label htmlFor="c-remitente">Origen o remitente{marca('remitente')}</label>
              <input
                id="c-remitente"
                maxLength={300}
                {...requerido('remitente')}
                {...campo('remitente')}
              />
            </div>
          )}
          <div className="campo">
            <label htmlFor="c-destinatario">Destino o destinatario{marca('destinatario')}</label>
            <input
              id="c-destinatario"
              maxLength={300}
              {...requerido('destinatario')}
              {...campo('destinatario')}
            />
          </div>
          <div className="campo">
            <label htmlFor="c-unidad">Unidad relacionada</label>
            <input id="c-unidad" maxLength={300} {...campo('unidadRelacionada')} />
          </div>
          {datos.tipo === 'RECIBIDA' ? (
            <div className="campo">
              <label htmlFor="c-fecha-recepcion">Fecha de recepción{marca('fechaRecepcion')}</label>
              <input
                id="c-fecha-recepcion"
                type="date"
                {...requerido('fechaRecepcion')}
                {...campo('fechaRecepcion')}
              />
            </div>
          ) : (
            <div className="campo">
              <label htmlFor="c-fecha-emision">Fecha de emisión{marca('fechaEmision')}</label>
              <input
                id="c-fecha-emision"
                type="date"
                {...requerido('fechaEmision')}
                {...campo('fechaEmision')}
              />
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
          <button type="submit" className="boton boton--primario" disabled={guardando}>
            {guardando && <span className="indicador-carga" aria-hidden="true" />}
            {esReiterativa ? 'Registrar reiterativa' : 'Registrar oficio'}
          </button>
          <button type="button" className="boton boton--secundario" onClick={onCancelar}>
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}
