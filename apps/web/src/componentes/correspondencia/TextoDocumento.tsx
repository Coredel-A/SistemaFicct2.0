import { Link } from 'react-router';
import { ETIQUETA_ESTADO_OCR, TONO_ESTADO_OCR, type AdjuntoProcesable } from '../../api/ocr.ts';
import { Etiqueta } from '../comunes.tsx';
import { useNavegacionModulo } from '../navegacion.tsx';

const ENLACE = {
  PENDIENTE: 'Ver avance',
  EN_PROCESO: 'Ver avance',
  EXTRAIDO: 'Revisar texto',
  VALIDADO: 'Ver texto',
  FALLIDO: 'Ver el motivo',
} as const;

/** Estado del texto de un documento, con el paso que sigue (CU-24, CU-25). */
export default function TextoDocumento({
  adjunto,
  puedeExtraer,
  ocupado,
  onExtraer,
}: Readonly<{
  adjunto: AdjuntoProcesable;
  puedeExtraer: boolean;
  ocupado: boolean;
  onExtraer: () => void;
}>) {
  const { ruta } = useNavegacionModulo();
  if (!adjunto.admitido) return null;
  const nombre = <span className="solo-lector">de {adjunto.nombre}</span>;
  if (adjunto.estado !== null && adjunto.procesamientoId !== null) {
    return (
      <span className="adjuntos__texto">
        <Etiqueta tono={TONO_ESTADO_OCR[adjunto.estado]}>
          Texto: {ETIQUETA_ESTADO_OCR[adjunto.estado].toLowerCase()}
        </Etiqueta>
        <Link to={ruta(`/textos/${adjunto.procesamientoId}`)}>
          {ENLACE[adjunto.estado]} {nombre}
        </Link>
      </span>
    );
  }
  if (!puedeExtraer) return null;
  return (
    <span className="adjuntos__texto">
      <button type="button" className="enlace" disabled={ocupado} onClick={onExtraer}>
        Extraer texto {nombre}
      </button>
    </span>
  );
}
