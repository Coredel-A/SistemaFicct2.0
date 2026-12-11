import { Route, Routes, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import { busquedaGuardada, useNavegacionModulo } from '../navegacion.tsx';
import DetalleCorrespondencia from './DetalleCorrespondencia.tsx';
import FormularioCorrespondencia from './FormularioCorrespondencia.tsx';
import ListaCorrespondencia from './ListaCorrespondencia.tsx';

interface Props {
  puedeRegistrar: boolean;
  puedeCorregir: boolean;
  puedeAnular: boolean;
  usuarioId: number;
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Correspondencia y seguimiento (Incremento 2). Cada pantalla tiene su dirección:
 * `/correspondencia`, `/nuevo`, `/:id` y `/:id/reiterativa`. La API vuelve a autorizar cada operación.
 */
export default function ModuloCorrespondencia(props: Readonly<Props>) {
  const { puedeRegistrar, usuarioId, onSesionTerminada } = props;
  return (
    <Routes>
      <Route
        index
        element={
          <ListaCorrespondencia
            puedeRegistrar={puedeRegistrar}
            usuarioId={usuarioId}
            onSesionTerminada={onSesionTerminada}
          />
        }
      />
      <Route path="nuevo" element={<Nuevo {...props} />} />
      <Route path=":id" element={<Detalle {...props} />} />
      <Route path=":id/reiterativa" element={<Reiterativa {...props} />} />
    </Routes>
  );
}

function useId() {
  return Number(useParams().id);
}

function useMigas() {
  const { ruta } = useNavegacionModulo();
  return [{ etiqueta: 'Correspondencia', ruta: ruta() + busquedaGuardada('correspondencia') }];
}

function Nuevo({ onSesionTerminada }: Readonly<Props>) {
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  return (
    <FormularioCorrespondencia
      migas={migas}
      onGuardado={(d) => ir(`/${d.id}`, { reemplazar: true })}
      onCancelar={() => ir(busquedaGuardada('correspondencia'))}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function Reiterativa({ onSesionTerminada }: Readonly<Props>) {
  const id = useId();
  const { ir, ruta } = useNavegacionModulo();
  const migas = [...useMigas(), { etiqueta: `Oficio N.º ${id}`, ruta: ruta(`/${id}`) }];
  return (
    <FormularioCorrespondencia
      key={id}
      reiterativaDe={id}
      migas={migas}
      onGuardado={(d) => ir(`/${d.id}`, { reemplazar: true })}
      onCancelar={() => ir(`/${id}`)}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function Detalle(props: Readonly<Props>) {
  const id = useId();
  return <DetalleCorrespondencia key={id} id={id} {...props} />;
}
