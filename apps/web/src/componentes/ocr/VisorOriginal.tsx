import { useEffect, useState } from 'react';
import { urlContenidoAdjunto } from '../../api/correspondencia.ts';

interface Props {
  correspondenciaId: number;
  adjuntoId: number;
  nombre: string;
  formato: string;
}

const ZOOM_MINIMO = 50;
const ZOOM_MAXIMO = 300;

/**
 * Original del documento, solo para consultarlo (patrón P6). Imágenes con acercar, alejar y girar;
 * PDF con el visor del navegador (sus propios controles); TIFF, que los navegadores no muestran,
 * solo se descarga. El original se lee de la API de correspondencia y nunca se modifica.
 */
export default function VisorOriginal({
  correspondenciaId,
  adjuntoId,
  nombre,
  formato,
}: Readonly<Props>) {
  const url = urlContenidoAdjunto(correspondenciaId, adjuntoId);
  const visible = formato === 'PDF' || formato === 'PNG' || formato === 'JPEG';
  const [objeto, setObjeto] = useState<string>();
  const [error, setError] = useState<string>();
  const [zoom, setZoom] = useState(100);
  const [giro, setGiro] = useState(0);

  useEffect(() => {
    if (!visible) return;
    let vigente = true;
    let creado: string | undefined;
    fetch(url, { credentials: 'same-origin' })
      .then(async (r) => {
        if (!r.ok) throw new Error(`No se pudo cargar el original (HTTP ${r.status}).`);
        const blob = await r.blob();
        if (!vigente) return;
        creado = URL.createObjectURL(blob);
        setObjeto(creado);
      })
      .catch((e: unknown) => {
        if (vigente) setError(e instanceof Error ? e.message : 'No se pudo cargar el original.');
      });
    return () => {
      vigente = false;
      if (creado) URL.revokeObjectURL(creado);
    };
  }, [url, visible]);

  const esImagen = formato === 'PNG' || formato === 'JPEG';

  return (
    <section className="tarjeta visor-original" aria-labelledby="titulo-original">
      <div className="tarjeta__cabecera">
        <h2 id="titulo-original">Documento original</h2>
        <a className="enlace" href={url}>
          Descargar original
        </a>
      </div>
      {esImagen && objeto && (
        <div className="visor-original__controles" role="group" aria-label="Vista de la imagen">
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            disabled={zoom <= ZOOM_MINIMO}
            onClick={() => setZoom((z) => Math.max(ZOOM_MINIMO, z - 25))}
          >
            Alejar
          </button>
          <span aria-live="polite">{zoom} %</span>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            disabled={zoom >= ZOOM_MAXIMO}
            onClick={() => setZoom((z) => Math.min(ZOOM_MAXIMO, z + 25))}
          >
            Acercar
          </button>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            onClick={() => setGiro((g) => (g + 90) % 360)}
          >
            Girar
          </button>
        </div>
      )}
      <div className="visor-original__lienzo" tabIndex={0} aria-label={`Original: ${nombre}`}>
        {!visible && (
          <p className="nota">
            Los archivos {formato} no se pueden mostrar en el navegador. Descargue el original para
            compararlo.
          </p>
        )}
        {visible && error && (
          <p role="alert" className="mensaje mensaje--error">
            {error}
          </p>
        )}
        {visible && !objeto && !error && (
          <p className="cargando" role="status">
            <span className="indicador-carga" aria-hidden="true" /> Cargando el original…
          </p>
        )}
        {objeto && esImagen && (
          <img
            src={objeto}
            alt={`Original: ${nombre}`}
            style={{ width: `${zoom}%`, transform: `rotate(${giro}deg)` }}
          />
        )}
        {objeto && formato === 'PDF' && <iframe src={objeto} title={`Original: ${nombre}`} />}
      </div>
    </section>
  );
}
