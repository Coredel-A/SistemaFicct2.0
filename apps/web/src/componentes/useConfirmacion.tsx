import { useCallback, useState, type ReactNode } from 'react';
import Confirmacion from './Confirmacion.tsx';

interface Pedido {
  titulo: string;
  texto: ReactNode;
  confirmar: string;
  peligro?: boolean;
}

/** `const { confirmar, elemento } = useConfirmacion()`; `if (await confirmar({...})) …`. */
export default function useConfirmacion() {
  const [pedido, setPedido] = useState<Pedido & { resolver: (si: boolean) => void }>();
  const confirmar = useCallback(
    (p: Pedido) => new Promise<boolean>((resolver) => setPedido({ ...p, resolver })),
    [],
  );
  const responder = (si: boolean) => {
    pedido?.resolver(si);
    setPedido(undefined);
  };
  const elemento = pedido ? (
    <Confirmacion
      titulo={pedido.titulo}
      confirmar={pedido.confirmar}
      peligro={pedido.peligro}
      onConfirmar={() => responder(true)}
      onCancelar={() => responder(false)}
    >
      {pedido.texto}
    </Confirmacion>
  ) : null;
  return { confirmar, elemento };
}
