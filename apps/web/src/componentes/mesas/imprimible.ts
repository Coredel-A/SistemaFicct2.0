import { datosTipo, type AplicaA, type DetalleMesaCurso } from '../../api/mesas.ts';
import type { EstadoPlan } from '../../api/planificacion.ts';

/** Datos que muestra la vista previa: de una versión registrada o del formulario sin registrar. */
export interface DatosImprimibles {
  tipoNombre: string;
  carreraNombre: string;
  periodo: string;
  /** Número de versión; `null` si aún no se registró. */
  version: number | null;
  estado: EstadoPlan;
  /** Nombre del documento de autorización, si el flujo lo lleva. */
  documento: string | null;
  sesiones: {
    clave: string;
    materiaSigla: string;
    materiaNombre: string;
    fecha: string | null;
    horaInicio: string | null;
    horaFin: string | null;
    aula: string | null;
    aplicaA: AplicaA;
    docentes: string[];
  }[];
}

/** Datos de una versión registrada para la vista previa imprimible. */
export function imprimiblesDe(d: DetalleMesaCurso): DatosImprimibles {
  const v = d.seleccionada.version;
  return {
    tipoNombre: datosTipo(d.registro.tipo).nombre,
    carreraNombre: d.registro.carreraNombre,
    periodo: d.registro.periodo,
    version: v.numero,
    estado: v.estado,
    documento: v.documento?.nombre ?? null,
    sesiones: d.seleccionada.sesiones.map((s) => ({
      clave: String(s.id),
      materiaSigla: s.materiaSigla,
      materiaNombre: s.materiaNombre,
      fecha: s.fecha,
      horaInicio: s.horaInicio,
      horaFin: s.horaFin,
      aula: s.aula,
      aplicaA: s.aplicaA,
      docentes: s.docentes.map((x) => x.nombreCompleto),
    })),
  };
}
