import type { Persona } from '../../api/correspondencia.ts';

/**
 * Identifica el aviso del responsable asignado, si lo hay. La bandeja sigue siendo compartida:
 * esto no limita quién la ve.
 */
export default function EtiquetaResponsable({
  responsable,
  usuarioId,
}: Readonly<{ responsable: Persona | null; usuarioId: number }>) {
  if (!responsable) return null;
  return responsable.id === usuarioId ? (
    <span className="etiqueta etiqueta--propia">Asignado a usted</span>
  ) : (
    <span className="etiqueta etiqueta--neutra">Responsable: {responsable.nombreCompleto}</span>
  );
}
