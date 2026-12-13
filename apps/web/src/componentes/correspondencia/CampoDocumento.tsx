import type { ConfiguracionAdjuntos } from '../../api/correspondencia.ts';
import type { ConfiguracionOcr } from '../../api/ocr.ts';
import { tamano } from '../../formato.ts';
import { Campo } from '../comunes.tsx';
import { admiteTexto, problemaDeArchivo } from './documento.ts';

interface Props {
  id: string;
  configuracion: ConfiguracionAdjuntos;
  /** Sin valor si la persona no puede extraer texto. */
  ocr?: ConfiguracionOcr;
  archivo?: File;
  onArchivo: (archivo: File | undefined) => void;
  extraer: boolean;
  onExtraer: (extraer: boolean) => void;
  opcional?: boolean;
}

/** Elegir un documento y, si es un escaneo o PDF, pedir que se extraiga su texto (CU-24). */
export default function CampoDocumento({
  id,
  configuracion,
  ocr,
  archivo,
  onArchivo,
  extraer,
  onExtraer,
  opcional,
}: Readonly<Props>) {
  const problema = archivo && problemaDeArchivo(archivo, configuracion);
  const conTexto = archivo !== undefined && ocr !== undefined && admiteTexto(archivo, ocr);
  // Los tipos de imagen permiten que el celular ofrezca tomar una foto.
  const aceptados = [
    ...configuracion.extensiones.map((e) => `.${e}`),
    'image/jpeg',
    'image/png',
  ].join(',');
  return (
    <>
      <Campo
        id={id}
        etiqueta="Documento"
        completo
        opcional={opcional}
        ayuda={`${configuracion.extensiones.join(', ').toUpperCase()}. Máximo ${tamano(
          configuracion.tamanoMaximoBytes,
        )} por archivo y ${tamano(
          configuracion.totalMaximoPorRegistroBytes,
        )} por registro (valores iniciales revisables).`}
      >
        <input
          id={id}
          type="file"
          accept={aceptados}
          aria-describedby={`${id}-ayuda`}
          onChange={(e) => onArchivo(e.target.files?.[0])}
        />
      </Campo>
      {problema && <p className="campo__aviso campo--completo">{problema}</p>}
      {conTexto && !problema && (
        <div className="campo campo--completo">
          {ocr.habilitado ? (
            <>
              <label className="casilla">
                <input
                  type="checkbox"
                  checked={extraer}
                  aria-describedby={`${id}-texto-ayuda`}
                  onChange={(e) => onExtraer(e.target.checked)}
                />
                Extraer el texto para poder buscarlo
              </label>
              <p id={`${id}-texto-ayuda`} className="campo__ayuda">
                Alguien debe revisar el texto y validarlo antes de que aparezca en la búsqueda.
              </p>
            </>
          ) : (
            <p className="campo__ayuda">
              La extracción de texto no está habilitada. El documento se guarda igual.
            </p>
          )}
        </div>
      )}
    </>
  );
}
