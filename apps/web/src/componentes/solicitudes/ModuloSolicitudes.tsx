import { useState } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import CasosEspeciales from './CasosEspeciales.tsx';
import DetalleSolicitud from './DetalleSolicitud.tsx';
import FormularioSolicitud from './FormularioSolicitud.tsx';
import ListaSolicitudes from './ListaSolicitudes.tsx';

type Vista =
  { tipo: 'lista' } | { tipo: 'nuevo' } | { tipo: 'detalle'; id: number } | { tipo: 'casos' };

interface Props {
  puedeRegistrar: boolean;
  puedeComparar: boolean;
  puedeConfigurarLimite: boolean;
  puedeRegistrarCupos: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Solicitudes estudiantiles y casos especiales (Incremento 3). El personal registra lo recibido;
 * el sistema no decide. La API vuelve a autorizar cada operación.
 */
export default function ModuloSolicitudes({
  puedeRegistrar,
  puedeComparar,
  puedeConfigurarLimite,
  puedeRegistrarCupos,
  onSesionTerminada,
}: Readonly<Props>) {
  const [vista, setVista] = useState<Vista>({ tipo: 'lista' });
  const abrir = (id: number) => {
    setVista({ tipo: 'detalle', id });
    window.scrollTo?.({ top: 0 });
  };
  const enCasos = vista.tipo === 'casos';

  return (
    <>
      <div className="pestanas" role="tablist" aria-label="Vistas de solicitudes">
        <button
          type="button"
          role="tab"
          aria-selected={!enCasos}
          className={`pestana${enCasos ? '' : ' pestana--activa'}`}
          onClick={() => setVista({ tipo: 'lista' })}
        >
          Solicitudes
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={enCasos}
          className={`pestana${enCasos ? ' pestana--activa' : ''}`}
          onClick={() => setVista({ tipo: 'casos' })}
        >
          Casos especiales
        </button>
      </div>
      {vista.tipo === 'nuevo' && (
        <FormularioSolicitud
          onGuardado={(d) => abrir(d.id)}
          onCancelar={() => setVista({ tipo: 'lista' })}
          onSesionTerminada={onSesionTerminada}
        />
      )}
      {vista.tipo === 'detalle' && (
        <DetalleSolicitud
          key={vista.id}
          id={vista.id}
          puedeRegistrar={puedeRegistrar}
          onVolver={() => setVista({ tipo: 'lista' })}
          onSesionTerminada={onSesionTerminada}
        />
      )}
      {vista.tipo === 'casos' && (
        <CasosEspeciales
          puedeComparar={puedeComparar}
          puedeConfigurarLimite={puedeConfigurarLimite}
          puedeRegistrarCupos={puedeRegistrarCupos}
          onAbrir={abrir}
          onSesionTerminada={onSesionTerminada}
        />
      )}
      {vista.tipo === 'lista' && (
        <ListaSolicitudes
          puedeRegistrar={puedeRegistrar}
          onAbrir={abrir}
          onNuevo={() => setVista({ tipo: 'nuevo' })}
          onSesionTerminada={onSesionTerminada}
        />
      )}
    </>
  );
}
