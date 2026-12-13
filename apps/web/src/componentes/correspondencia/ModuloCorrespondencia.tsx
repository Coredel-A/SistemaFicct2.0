import { Route, Routes, useNavigate, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import { EstadoVacio } from '../comunes.tsx';
import { busquedaGuardada, useNavegacionModulo } from '../navegacion.tsx';
import BandejaOcr from '../ocr/BandejaOcr.tsx';
import RevisionTexto from '../ocr/RevisionTexto.tsx';
import DetalleCorrespondencia from './DetalleCorrespondencia.tsx';
import FormularioCorrespondencia from './FormularioCorrespondencia.tsx';
import ListaCorrespondencia from './ListaCorrespondencia.tsx';

interface Props {
  puedeRegistrar: boolean;
  puedeCorregir: boolean;
  puedeAnular: boolean;
  /** Extraer el texto de los documentos y ver su estado (CU-24). */
  puedeExtraerTexto: boolean;
  /** Corregir y validar el texto extraído (CU-25). */
  puedeRevisarTexto: boolean;
  usuarioId: number;
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Correspondencia y seguimiento (Incremento 2). Cada pantalla tiene su dirección:
 * `/correspondencia`, `/nuevo`, `/:id`, `/:id/reiterativa` y, para el texto de los documentos
 * (Incremento 6), `/textos` y `/textos/:id`. La API vuelve a autorizar cada operación.
 */
export default function ModuloCorrespondencia(props: Readonly<Props>) {
  const { puedeRegistrar, puedeExtraerTexto, usuarioId, onSesionTerminada } = props;
  return (
    <Routes>
      <Route
        index
        element={
          <ListaCorrespondencia
            puedeRegistrar={puedeRegistrar}
            puedeExtraerTexto={puedeExtraerTexto}
            usuarioId={usuarioId}
            onSesionTerminada={onSesionTerminada}
          />
        }
      />
      <Route path="nuevo" element={<Nuevo {...props} />} />
      <Route
        path="textos"
        element={
          puedeExtraerTexto ? <BandejaOcr onSesionTerminada={onSesionTerminada} /> : <SinAcceso />
        }
      />
      <Route path="textos/:id" element={puedeExtraerTexto ? <Texto {...props} /> : <SinAcceso />} />
      <Route path=":id" element={<Detalle {...props} />} />
      <Route path=":id/reiterativa" element={<Reiterativa {...props} />} />
    </Routes>
  );
}

function useId() {
  return Number(useParams().id);
}

function SinAcceso() {
  return (
    <div className="tarjeta">
      <EstadoVacio titulo="Esta página no está disponible">
        Su perfil no tiene acceso al texto de los documentos.
      </EstadoVacio>
    </div>
  );
}

function Texto({ puedeRevisarTexto, onSesionTerminada }: Readonly<Props>) {
  const id = useId();
  return (
    <RevisionTexto
      key={id}
      id={id}
      puedeRevisar={puedeRevisarTexto}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

/** Abre el oficio recién registrado; si su documento tuvo un problema, el oficio lo muestra. */
function useAbrirRegistrado() {
  const navegar = useNavigate();
  const { ruta } = useNavegacionModulo();
  return (d: { id: number }, problema?: string) =>
    void navegar(ruta(`/${d.id}`), { replace: true, state: problema ? { problema } : undefined });
}

function useMigas() {
  const { ruta } = useNavegacionModulo();
  return [{ etiqueta: 'Correspondencia', ruta: ruta() + busquedaGuardada('correspondencia') }];
}

function Nuevo({ puedeExtraerTexto, onSesionTerminada }: Readonly<Props>) {
  const abrir = useAbrirRegistrado();
  const { ir } = useNavegacionModulo();
  const migas = useMigas();
  return (
    <FormularioCorrespondencia
      migas={migas}
      puedeExtraerTexto={puedeExtraerTexto}
      onGuardado={abrir}
      onCancelar={() => ir(busquedaGuardada('correspondencia'))}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function Reiterativa({ puedeExtraerTexto, onSesionTerminada }: Readonly<Props>) {
  const abrir = useAbrirRegistrado();
  const id = useId();
  const { ir, ruta } = useNavegacionModulo();
  const migas = [...useMigas(), { etiqueta: `Oficio N.º ${id}`, ruta: ruta(`/${id}`) }];
  return (
    <FormularioCorrespondencia
      key={id}
      reiterativaDe={id}
      migas={migas}
      puedeExtraerTexto={puedeExtraerTexto}
      onGuardado={abrir}
      onCancelar={() => ir(`/${id}`)}
      onSesionTerminada={onSesionTerminada}
    />
  );
}

function Detalle(props: Readonly<Props>) {
  const id = useId();
  return <DetalleCorrespondencia key={id} id={id} {...props} />;
}
