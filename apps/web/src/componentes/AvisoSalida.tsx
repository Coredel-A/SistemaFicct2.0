import Confirmacion from './Confirmacion.tsx';

/** Confirmación antes de descartar un formulario con cambios sin registrar (estándares §4.3). */
export default function AvisoSalida({
  onSalir,
  onQuedarse,
}: Readonly<{ onSalir: () => void; onQuedarse: () => void }>) {
  return (
    <Confirmacion
      titulo="Hay cambios sin registrar"
      confirmar="Salir sin registrar"
      cancelar="Seguir editando"
      peligro
      onConfirmar={onSalir}
      onCancelar={onQuedarse}
    >
      Si sale ahora, se pierde lo que escribió en este formulario.
    </Confirmacion>
  );
}
