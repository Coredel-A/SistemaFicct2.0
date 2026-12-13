import { Link, Route, Routes, useLocation, useParams } from 'react-router';
import type { ErrorApi } from '../../api/cliente.ts';
import { useNavegacionModulo } from '../navegacion.tsx';
import DetalleSolicitud from './DetalleSolicitud.tsx';
import DetalleTemporada from './DetalleTemporada.tsx';
import ListaSolicitudes from './ListaSolicitudes.tsx';
import ListaTemporadas from './ListaTemporadas.tsx';
import RecibirDocumentos from './RecibirDocumentos.tsx';
import Requisitos from './Requisitos.tsx';

interface Props {
  puedeRegistrar: boolean;
  puedeCorregir: boolean;
  puedeAnular: boolean;
  puedeDeterminar: boolean;
  puedeRevisar: boolean;
  puedeAdministrarTemporadas: boolean;
  puedeLeerDocumentos: boolean;
  puedeAdministrarRequisitos: boolean;
  puedeConfigurarLimite: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

/**
 * Solicitudes estudiantiles (Incremento 3). Direcciones: `/solicitudes` (temporadas),
 * `/temporadas/:id`, `/temporadas/:id/recibir`, `/todas`, `/requisitos` y `/:id`. El sistema
 * muestra y registra; resuelven las autoridades. La API vuelve a autorizar cada operación.
 */
export default function ModuloSolicitudes(props: Readonly<Props>) {
  const { ruta } = useNavegacionModulo();
  const { pathname } = useLocation();
  const { onSesionTerminada } = props;
  const pagina = (tramo: string) => (pathname === ruta(tramo) ? ('page' as const) : undefined);
  // Una temporada y una solicitud son parte de «Temporadas», aunque tengan otra dirección.
  const enTemporadas = !pagina('/todas') && !pagina('/requisitos');
  return (
    <>
      <nav className="pestanas" aria-label="Vistas de solicitudes">
        <Link
          to={ruta()}
          className="pestanas__boton"
          aria-current={enTemporadas ? 'page' : undefined}
        >
          Temporadas
        </Link>
        <Link to={ruta('/todas')} className="pestanas__boton" aria-current={pagina('/todas')}>
          Todas las solicitudes
        </Link>
        <Link
          to={ruta('/requisitos')}
          className="pestanas__boton"
          aria-current={pagina('/requisitos')}
        >
          Requisitos
        </Link>
      </nav>
      <Routes>
        <Route
          index
          element={
            <ListaTemporadas
              puedeAdministrar={props.puedeAdministrarTemporadas}
              onSesionTerminada={onSesionTerminada}
            />
          }
        />
        <Route path="temporadas/:id" element={<Temporada {...props} />} />
        {props.puedeRegistrar && (
          <Route path="temporadas/:id/recibir" element={<Recibir {...props} />} />
        )}
        <Route path="todas" element={<ListaSolicitudes onSesionTerminada={onSesionTerminada} />} />
        <Route
          path="requisitos"
          element={
            <Requisitos
              puedeAdministrar={props.puedeAdministrarRequisitos}
              puedeConfigurarLimite={props.puedeConfigurarLimite}
              onSesionTerminada={onSesionTerminada}
            />
          }
        />
        <Route path=":id" element={<Solicitud {...props} />} />
      </Routes>
    </>
  );
}

function Temporada({ puedeAdministrarTemporadas, ...props }: Readonly<Props>) {
  const id = Number(useParams().id);
  return (
    <DetalleTemporada key={id} id={id} puedeAdministrar={puedeAdministrarTemporadas} {...props} />
  );
}

function Recibir(props: Readonly<Props>) {
  const id = Number(useParams().id);
  return (
    <RecibirDocumentos
      key={id}
      temporadaId={id}
      puedeLeer={props.puedeLeerDocumentos}
      onSesionTerminada={props.onSesionTerminada}
    />
  );
}

function Solicitud(props: Readonly<Props>) {
  const id = Number(useParams().id);
  return <DetalleSolicitud key={id} id={id} {...props} />;
}
