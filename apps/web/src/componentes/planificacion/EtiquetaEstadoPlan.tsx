import { ETIQUETA_ESTADO_PLAN, type EstadoPlan } from '../../api/planificacion.ts';

const CLASE: Record<EstadoPlan, string> = {
  BORRADOR: 'etiqueta--neutra',
  EN_ESPERA: 'etiqueta--alerta',
  ACEPTADO: 'etiqueta--activa',
  OBSERVADO: 'etiqueta--alerta',
  RECHAZADO: 'etiqueta--anulada',
  EN_CURSO: 'etiqueta--activa',
  CERRADO: 'etiqueta--neutra',
};

export default function EtiquetaEstadoPlan({ estado }: Readonly<{ estado: EstadoPlan }>) {
  return <span className={`etiqueta ${CLASE[estado]}`}>{ETIQUETA_ESTADO_PLAN[estado]}</span>;
}
