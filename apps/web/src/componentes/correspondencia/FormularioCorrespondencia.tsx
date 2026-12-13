import { useEffect, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  CAMPOS_MINIMOS,
  configuracionAdjuntos,
  registrarCorrespondencia,
  registrarReiterativa,
  type ConfiguracionAdjuntos,
  type DetalleCorrespondencia,
  type NuevaCorrespondencia,
  type TipoCorrespondencia,
} from '../../api/correspondencia.ts';
import { configuracionOcr, type ConfiguracionOcr } from '../../api/ocr.ts';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useAvisoCambios } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import CampoDocumento from './CampoDocumento.tsx';
import { adjuntarDocumento, admiteTexto, motivoDe, problemaDeArchivo } from './documento.ts';

interface Props {
  /** Si se indica, registra una reiterativa relacionada con ese oficio (siempre emitida). */
  reiterativaDe?: number;
  puedeExtraerTexto: boolean;
  /** Si el oficio se registró pero algo falló con su documento, `problema` lo explica. */
  onGuardado: (detalle: DetalleCorrespondencia, problema?: string) => void;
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
  puedeExtraerTexto,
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
  const [configuracion, setConfiguracion] = useState<ConfiguracionAdjuntos>();
  const [ocr, setOcr] = useState<ConfiguracionOcr>();
  const [archivo, setArchivo] = useState<File>();
  const [extraer, setExtraer] = useState(false);
  const sucio = archivo !== undefined || JSON.stringify(datos) !== JSON.stringify(inicial);
  const { aviso, liberar } = useAvisoCambios(sucio);
  const [guardando, setGuardando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    configuracionAdjuntos()
      .then((c) => vigente && setConfiguracion(c))
      .catch((e: unknown) => vigente && manejar(e));
    if (puedeExtraerTexto) {
      // Sin esta configuración solo falta la opción de extraer texto: el alta sigue disponible.
      configuracionOcr()
        .then((c) => vigente && setOcr(c))
        .catch(() => {});
    }
    return () => {
      vigente = false;
    };
  }, [manejar, puedeExtraerTexto]);

  const problemaArchivo =
    archivo && configuracion ? problemaDeArchivo(archivo, configuracion) : undefined;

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
      // Desde aquí el oficio ya existe: un fallo con el documento no debe repetir el registro.
      let problema: string | undefined;
      if (archivo) {
        const conTexto = extraer && ocr?.habilitado === true && admiteTexto(archivo, ocr);
        try {
          problema = await adjuntarDocumento(guardado.id, archivo, conTexto);
        } catch (e) {
          problema = `El oficio se registró, pero el documento no se pudo adjuntar: ${motivoDe(e)}`;
        }
      }
      liberar();
      onGuardado(guardado, problema);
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

        {configuracion?.cargaHabilitada && (
          <div className="rejilla-campos">
            <CampoDocumento
              id="c-documento"
              configuracion={configuracion}
              ocr={ocr}
              archivo={archivo}
              onArchivo={setArchivo}
              extraer={extraer}
              onExtraer={setExtraer}
              opcional
            />
          </div>
        )}
        {configuracion && !configuracion.cargaHabilitada && (
          <p className="nota nota--pequena">
            La carga de documentos está deshabilitada hasta aprobar la retención y los respaldos.
          </p>
        )}

        <MensajeError error={error} />

        <div className="formulario__acciones">
          <button
            type="submit"
            className="boton boton--primario"
            disabled={guardando || problemaArchivo !== undefined}
          >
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
