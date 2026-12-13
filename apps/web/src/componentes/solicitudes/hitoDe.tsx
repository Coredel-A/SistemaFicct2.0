import {
  urlAdjuntoSolicitud,
  type ActuacionSolicitud,
  type DetalleSolicitud,
} from '../../api/solicitudes.ts';
import { fecha, fechaHora } from '../../formato.ts';
import type { Hito } from '../comunes.tsx';
import { AUTORIDAD, SITUACION } from './textos.ts';

const TONO: Partial<Record<string, Hito['tono']>> = {
  OBSERVACION: 'aviso',
  CORRECCION: 'aviso',
  ANULACION: 'error',
  APROBADA: 'exito',
  RECHAZADA: 'error',
  OBSERVADA: 'aviso',
  FINALIZACION: 'neutra',
};

/** Valor de un cambio: fechas ISO en formato local; vacío como "(vacío)". */
function valorCambio(valor: string | null): string {
  if (!valor) return '(vacío)';
  return /^\d{4}-\d{2}-\d{2}$/.test(valor) ? fecha(valor) : valor;
}

/** Entrada del historial de una solicitud para la línea de tiempo. */
export function hitoDe(h: ActuacionSolicitud, detalle: DetalleSolicitud): Hito {
  const adjunto = detalle.adjuntos.find((a) => a.id === h.adjuntoId);
  const resolucion = detalle.determinaciones.find((d) => d.actuacionId === h.id);
  const conMotivo = ['CORRECCION', 'ANULACION', 'DETERMINACION'].includes(h.tipo);
  return {
    id: h.id,
    titulo: resolucion
      ? `${h.tipoEtiqueta}: ${SITUACION[resolucion.resultado].texto.toLowerCase()}`
      : h.tipoEtiqueta,
    meta: `${fechaHora(h.registradoEn)} · ${h.registradoPor.nombreCompleto}`,
    tono: TONO[resolucion?.resultado ?? h.tipo],
    children: (
      <>
        {h.fechaEvento && h.tipo !== 'REGISTRO' && (
          <p className="nota nota--pequena">Fecha: {fecha(h.fechaEvento)}</p>
        )}
        {resolucion && (
          <p>Resolvieron: {resolucion.autoridades.map((a) => AUTORIDAD[a]).join(', ')}</p>
        )}
        {h.unidadExterna && (
          <p>
            {h.tipo === 'DERIVACION_EXTERNA' ? 'Enviada a' : 'Respondió'}: {h.unidadExterna}
          </p>
        )}
        {h.resultadoComunicado && (
          <p>
            Resultado que comunicó esa unidad: <strong>{h.resultadoComunicado}</strong>. No es una
            decisión de la Dirección.
          </p>
        )}
        {h.descripcion && (
          <p className="texto-largo">
            {conMotivo ? 'Motivo: ' : ''}
            {h.descripcion}
          </p>
        )}
        {h.cambios.length > 0 && (
          <ul className="cambios">
            {h.cambios.map((c) => (
              <li key={c.etiqueta}>
                {c.etiqueta}:{' '}
                {(h.tipo === 'CORRECCION' || c.valorAnterior) && (
                  <>
                    <del>{valorCambio(c.valorAnterior)}</del> →{' '}
                  </>
                )}
                {h.tipo === 'CORRECCION' ? (
                  <ins>{valorCambio(c.valorNuevo)}</ins>
                ) : (
                  <strong>{valorCambio(c.valorNuevo)}</strong>
                )}
              </li>
            ))}
          </ul>
        )}
        {adjunto && (
          <p>
            Documento:{' '}
            <a href={urlAdjuntoSolicitud(detalle.id, adjunto.id)}>{adjunto.nombreOriginal}</a>
          </p>
        )}
      </>
    ),
  };
}
