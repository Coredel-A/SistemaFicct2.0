import { useState } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import DetalleCorrespondencia from './DetalleCorrespondencia.tsx';
import FormularioCorrespondencia from './FormularioCorrespondencia.tsx';
import ListaCorrespondencia from './ListaCorrespondencia.tsx';

type Vista =
  | { tipo: 'lista' }
  | { tipo: 'nuevo' }
  | { tipo: 'detalle'; id: number }
  | { tipo: 'reiterativa'; originalId: number };

interface Props {
  puedeRegistrar: boolean;
  puedeCorregir: boolean;
  puedeAnular: boolean;
  usuarioId: number;
  /** Registro a abrir al entrar (por ejemplo, desde una alerta del inicio). */
  abrirId?: number;
  onSesionTerminada: (error: ErrorApi) => void;
}

/** Correspondencia y seguimiento (Incremento 2). La API vuelve a autorizar cada operación. */
export default function ModuloCorrespondencia({
  puedeRegistrar,
  puedeCorregir,
  puedeAnular,
  usuarioId,
  abrirId,
  onSesionTerminada,
}: Readonly<Props>) {
  const [vista, setVista] = useState<Vista>(
    abrirId === undefined ? { tipo: 'lista' } : { tipo: 'detalle', id: abrirId },
  );
  const abrir = (id: number) => {
    setVista({ tipo: 'detalle', id });
    window.scrollTo?.({ top: 0 });
  };

  switch (vista.tipo) {
    case 'nuevo':
      return (
        <FormularioCorrespondencia
          onGuardado={(d) => abrir(d.id)}
          onCancelar={() => setVista({ tipo: 'lista' })}
          onSesionTerminada={onSesionTerminada}
        />
      );
    case 'reiterativa':
      return (
        <FormularioCorrespondencia
          reiterativaDe={vista.originalId}
          onGuardado={(d) => abrir(d.id)}
          onCancelar={() => abrir(vista.originalId)}
          onSesionTerminada={onSesionTerminada}
        />
      );
    case 'detalle':
      return (
        <DetalleCorrespondencia
          key={vista.id}
          id={vista.id}
          puedeRegistrar={puedeRegistrar}
          puedeCorregir={puedeCorregir}
          puedeAnular={puedeAnular}
          usuarioId={usuarioId}
          onVolver={() => setVista({ tipo: 'lista' })}
          onAbrir={abrir}
          onReiterativa={(originalId) => setVista({ tipo: 'reiterativa', originalId })}
          onSesionTerminada={onSesionTerminada}
        />
      );
    default:
      return (
        <ListaCorrespondencia
          puedeRegistrar={puedeRegistrar}
          usuarioId={usuarioId}
          onAbrir={abrir}
          onNuevo={() => setVista({ tipo: 'nuevo' })}
          onSesionTerminada={onSesionTerminada}
        />
      );
  }
}
