import type { ReactNode } from 'react';
import type { ConfiguracionAdjuntos } from '../../api/correspondencia.ts';
import { tamano } from '../../formato.ts';
import { Campo } from '../comunes.tsx';
import { problemaDeArchivo } from '../correspondencia/documento.ts';

interface Props {
  id: string;
  configuracion: ConfiguracionAdjuntos;
  archivos: File[];
  onCambiar: (archivos: File[]) => void;
  opcional?: boolean;
  /** Estado de cada documento, junto a su nombre. */
  estado?: (archivo: File) => ReactNode;
  deshabilitado?: boolean;
}

const igual = (a: File, b: File) =>
  a.name === b.name && a.size === b.size && a.lastModified === b.lastModified;

/** Varios documentos de un estudiante: hojas sueltas o un PDF con todas. Se agregan por tandas. */
export default function CampoDocumentos({
  id,
  configuracion,
  archivos,
  onCambiar,
  opcional,
  estado,
  deshabilitado,
}: Readonly<Props>) {
  const total = archivos.reduce((suma, a) => suma + a.size, 0);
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
        etiqueta="Documentos"
        completo
        opcional={opcional}
        ayuda={`Puede elegir varios a la vez y agregar más después. ${configuracion.extensiones
          .join(', ')
          .toUpperCase()}. Máximo ${tamano(configuracion.tamanoMaximoBytes)} por archivo y ${tamano(
          configuracion.totalMaximoPorRegistroBytes,
        )} en total (valores iniciales revisables).`}
      >
        <input
          id={id}
          type="file"
          multiple
          accept={aceptados}
          disabled={deshabilitado}
          aria-describedby={`${id}-ayuda`}
          onChange={(e) => {
            const nuevos = [...(e.target.files ?? [])];
            // Permite volver a elegir un archivo que se quitó.
            e.target.value = '';
            onCambiar([...archivos, ...nuevos.filter((n) => !archivos.some((a) => igual(a, n)))]);
          }}
        />
      </Campo>
      {archivos.length > 0 && (
        <ul className="documentos-elegidos campo--completo" aria-label="Documentos elegidos">
          {archivos.map((a) => {
            const problema = problemaDeArchivo(a, configuracion);
            return (
              <li key={`${a.name}-${a.size}-${a.lastModified}`}>
                <div>
                  <span className="celda-principal">{a.name}</span>
                  <span className="celda-secundaria">{tamano(a.size)}</span>
                  {problema ? <span className="campo__aviso">{problema}</span> : estado?.(a)}
                </div>
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  aria-label={`Quitar ${a.name}`}
                  disabled={deshabilitado}
                  onClick={() => onCambiar(archivos.filter((x) => x !== a))}
                >
                  Quitar
                </button>
              </li>
            );
          })}
        </ul>
      )}
      {total > configuracion.totalMaximoPorRegistroBytes && (
        <p className="campo__aviso campo--completo">
          En total superan el máximo de {tamano(configuracion.totalMaximoPorRegistroBytes)} por
          solicitud.
        </p>
      )}
    </>
  );
}
