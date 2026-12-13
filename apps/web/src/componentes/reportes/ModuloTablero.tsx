import type { ErrorApi } from '../../api/cliente.ts';
import { FILTROS_INICIALES, type Opciones } from '../../api/reportes.ts';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import { useFiltrosUrl } from '../navegacion.tsx';
import { useConsulta } from '../useConsulta.ts';
import { CamposFiltro, ErrorConReintento } from './comun.tsx';
import TarjetaArea from './TarjetaArea.tsx';

/**
 * Tablero interno (Incremento 7, MOD-16; RF-33, CU-30; patrón P5). Solo muestra las áreas y cifras
 * que la API entrega a la sesión; cada una con su periodo, fuente y fecha.
 */
export default function ModuloTablero({
  onSesionTerminada,
}: Readonly<{ onSesionTerminada: (error: ErrorApi) => void }>) {
  const [filtros, actualizar] = useFiltrosUrl('tablero', FILTROS_INICIALES);
  const {
    datos: opciones,
    error,
    cargando,
    reintentar,
  } = useConsulta<Opciones>('/api/reportes/opciones', onSesionTerminada);
  // Lo pendiente de atención va primero.
  const areas = [...(opciones?.areas ?? [])].sort(
    (a, b) => Number(b.area === 'ALERTAS') - Number(a.area === 'ALERTAS'),
  );

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Tablero"
        descripcion="Cifras de lo registrado en el sistema, sin datos personales. «Sin datos» significa que la información no está registrada, no que sea cero."
      />
      {cargando && <p className="nota">Cargando…</p>}
      {error && <ErrorConReintento mensaje={error} onReintentar={reintentar} />}
      {opciones && (
        <>
          <CamposFiltro
            areas={areas.map((a) => a.area)}
            opciones={opciones}
            filtros={filtros}
            onCambiar={actualizar}
          />
          <div className="tablero">
            {areas.map((a) => (
              <TarjetaArea
                key={a.area}
                area={a.area}
                titulo={a.titulo}
                filtros={filtros}
                onSesionTerminada={onSesionTerminada}
              />
            ))}
          </div>
        </>
      )}
    </div>
  );
}
