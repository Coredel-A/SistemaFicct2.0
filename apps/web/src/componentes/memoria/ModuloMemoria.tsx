import { Navigate, Route, Routes, useParams } from 'react-router';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import { useNavegacionModulo } from '../navegacion.tsx';
import Pestanas, { type Pestana } from '../Pestanas.tsx';
import type { PropsArea } from './useListado.ts';
import Eventos, { DetalleEventoVista } from './Eventos.tsx';
import Pasantias, { DetallePasantiaVista } from './Pasantias.tsx';
import Titulados from './Titulados.tsx';
import Trabajos from './Trabajos.tsx';

type Area = 'titulados' | 'trabajos' | 'pasantias' | 'eventos';

const AREAS: (Pestana & { id: Area })[] = [
  { id: 'titulados', titulo: 'Titulados', icono: 'docente' },
  { id: 'trabajos', titulo: 'Trabajos de grado', icono: 'documento' },
  { id: 'pasantias', titulo: 'Pasantías', icono: 'grupo' },
  { id: 'eventos', titulo: 'Eventos', icono: 'horario' },
];

/**
 * Memoria institucional (Incremento 5, MOD-12; RF-23, CU-23; validación del 2026-12-11). Los tres
 * perfiles registran titulados, trabajos de grado, pasantías y eventos; el visto bueno de una
 * pasantía es del Director. Direcciones: `/memoria/{area}`, `/memoria/pasantias/:id` y
 * `/memoria/eventos/:id`.
 */
export default function ModuloMemoria(props: Readonly<PropsArea>) {
  return (
    <Routes>
      <Route index element={<Navigate to="titulados" replace />} />
      {AREAS.map((a) => (
        <Route key={a.id} path={a.id} element={<Areas activa={a.id} {...props} />} />
      ))}
      <Route path="pasantias/:id" element={<PasantiaRuta {...props} />} />
      <Route path="eventos/:id" element={<EventoRuta {...props} />} />
    </Routes>
  );
}

function PasantiaRuta(props: Readonly<PropsArea>) {
  const id = Number(useParams().id);
  return <DetallePasantiaVista key={id} id={id} {...props} />;
}

function EventoRuta(props: Readonly<PropsArea>) {
  const id = Number(useParams().id);
  return <DetalleEventoVista key={id} id={id} {...props} />;
}

function Areas({ activa, ...props }: Readonly<PropsArea & { activa: Area }>) {
  const { ir } = useNavegacionModulo();
  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Memoria institucional"
        descripcion="Registro de titulados, trabajos de grado, pasantías y eventos para la memoria anual y la acreditación. Los estudiantes se registran por nombre y registro universitario."
      />
      <Pestanas
        etiqueta="Áreas de la memoria"
        pestanas={AREAS}
        activa={activa}
        onCambiar={(id) => ir(`/${id}`)}
      >
        <div className="area-memoria">
          {activa === 'titulados' && <Titulados {...props} />}
          {activa === 'trabajos' && <Trabajos {...props} />}
          {activa === 'pasantias' && <Pasantias {...props} />}
          {activa === 'eventos' && <Eventos {...props} />}
        </div>
      </Pestanas>
    </div>
  );
}
