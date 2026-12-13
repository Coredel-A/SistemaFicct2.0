import { ETIQUETA_ESTADO_ALERTA, type EstadoAlerta } from '../../api/alertas.ts';
import { Etiqueta } from '../comunes.tsx';

export function EtiquetaAlerta({ estado }: Readonly<{ estado: EstadoAlerta }>) {
  return (
    <Etiqueta tono={estado === 'PENDIENTE' ? 'aviso' : 'exito'}>
      {ETIQUETA_ESTADO_ALERTA[estado]}
    </Etiqueta>
  );
}
