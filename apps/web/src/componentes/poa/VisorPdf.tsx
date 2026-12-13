import { useEffect, useState } from 'react';

/**
 * PDF del POA dentro de la página, con el visor del navegador. `fuente` es un archivo recién elegido
 * o la dirección de un documento guardado, que la API entrega solo al Director.
 */
export default function VisorPdf({
  fuente,
  titulo,
}: Readonly<{ fuente: File | string; titulo: string }>) {
  const [vista, setVista] = useState<{ fuente: File | string; url?: string; error?: string }>();

  useEffect(() => {
    let vigente = true;
    let url: string | undefined;
    const mostrar = (contenido: Blob) => {
      if (!vigente) return;
      url = URL.createObjectURL(contenido);
      setVista({ fuente, url });
    };
    const cargar = async () => {
      if (typeof fuente !== 'string') return fuente;
      const r = await fetch(fuente, { credentials: 'same-origin' });
      if (!r.ok) throw new Error(`HTTP ${r.status}`);
      return r.blob();
    };
    cargar()
      .then(mostrar)
      .catch(() => {
        if (vigente) setVista({ fuente, error: 'No se pudo cargar el documento.' });
      });
    return () => {
      vigente = false;
      if (url) URL.revokeObjectURL(url);
    };
  }, [fuente]);

  const actual = vista?.fuente === fuente ? vista : undefined;
  return (
    <div className="visor-pdf">
      {actual?.error && (
        <p role="alert" className="mensaje mensaje--error">
          {actual.error}
        </p>
      )}
      {!actual && (
        <p className="cargando" role="status">
          <span className="indicador-carga" aria-hidden="true" /> Cargando el documento…
        </p>
      )}
      {actual?.url && <iframe src={actual.url} title={titulo} />}
    </div>
  );
}
