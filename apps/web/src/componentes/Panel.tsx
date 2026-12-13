import { useEffect, useRef, useState, type ReactNode } from 'react';
import { NavLink, Route, Routes, useLocation } from 'react-router';
import { cerrarSesion, tienePermiso, type Sesion } from '../api/autenticacion.ts';
import type { ErrorApi } from '../api/cliente.ts';
import AdministracionCuentas from './AdministracionCuentas.tsx';
import ModuloAlertas from './alertas/ModuloAlertas.tsx';
import ModuloCobertura from './cobertura/ModuloCobertura.tsx';
import { EstadoVacio } from './comunes.tsx';
import ModuloCorrespondencia from './correspondencia/ModuloCorrespondencia.tsx';
import ModuloDocentes from './docentes/ModuloDocentes.tsx';
import Inicio from './Inicio.tsx';
import ModuloMalla from './malla/ModuloMalla.tsx';
import ModuloMemoria from './memoria/ModuloMemoria.tsx';
import ModuloMesas from './mesas/ModuloMesas.tsx';
import RutaModulo from './RutaModulo.tsx';
import { Notificaciones } from './Notificaciones.tsx';
import ModuloOferta from './oferta/ModuloOferta.tsx';
import ModuloPoa from './poa/ModuloPoa.tsx';
import ModuloPostulantes from './postulantes/ModuloPostulantes.tsx';
import ModuloReportes from './reportes/ModuloReportes.tsx';
import ModuloTablero from './reportes/ModuloTablero.tsx';
import ModuloSolicitudes from './solicitudes/ModuloSolicitudes.tsx';

interface Props {
  sesion: Sesion;
  /** Indicador del estado de la API central. */
  estadoApi: ReactNode;
  onSesionCerrada: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

interface Seccion {
  ruta: string;
  etiqueta: string;
  visible: boolean;
  elemento: ReactNode;
}

/**
 * Vista de la sesión iniciada: barra superior, barra lateral y la sección de la dirección actual
 * (NAVIGATION_AND_LAYOUT.md). Las secciones dependen de los permisos de la sesión; la API vuelve a
 * autorizar cada operación.
 */
export default function Panel({
  sesion,
  estadoApi,
  onSesionCerrada,
  onSesionTerminada,
}: Readonly<Props>) {
  const [cerrando, setCerrando] = useState(false);
  // Solo en pantallas angostas: en las demás, la barra lateral está siempre a la vista.
  const [menuAbierto, setMenuAbierto] = useState(false);
  const { pathname } = useLocation();
  const contenido = useRef<HTMLElement>(null);
  const puede = (p: Parameters<typeof tienePermiso>[1]) => tienePermiso(sesion, p);
  const terminada = onSesionTerminada;

  // Al cambiar de pantalla: arriba, menú cerrado y foco en el título (estándares §6).
  const anterior = useRef(pathname);
  useEffect(() => {
    if (anterior.current === pathname) return;
    anterior.current = pathname;
    setMenuAbierto(false);
    window.scrollTo?.(0, 0);
    const titulo = contenido.current?.querySelector<HTMLElement>('h1');
    (titulo ?? contenido.current)?.focus({ preventScroll: true });
  }, [pathname]);

  async function salir() {
    setCerrando(true);
    try {
      await cerrarSesion();
    } catch {
      // Aunque falle la llamada, la interfaz vuelve al inicio; el servidor vence la sesión.
    } finally {
      onSesionCerrada();
    }
  }

  const grupos: { titulo?: string; secciones: Seccion[] }[] = [
    {
      secciones: [
        {
          ruta: '/',
          etiqueta: 'Inicio',
          visible: true,
          elemento: <Inicio sesion={sesion} onSesionTerminada={terminada} />,
        },
      ],
    },
    {
      titulo: 'Seguimiento',
      secciones: [
        {
          ruta: '/tablero',
          etiqueta: 'Tablero',
          visible: puede('CONSULTAR_REPORTES'),
          elemento: <ModuloTablero onSesionTerminada={terminada} />,
        },
        {
          ruta: '/alertas',
          etiqueta: 'Alertas',
          visible: puede('CONSULTAR_ALERTAS'),
          elemento: (
            <ModuloAlertas
              consultaEstimaciones={puede('CONSULTAR_ESTIMACIONES')}
              onSesionTerminada={terminada}
            />
          ),
        },
        {
          ruta: '/reportes',
          etiqueta: 'Reportes',
          visible: puede('CONSULTAR_REPORTES'),
          elemento: (
            <ModuloReportes
              puedeExportar={puede('EXPORTAR_REPORTES')}
              onSesionTerminada={terminada}
            />
          ),
        },
      ],
    },
    {
      titulo: 'Gestión administrativa',
      secciones: [
        {
          ruta: '/correspondencia',
          etiqueta: 'Correspondencia',
          visible: puede('CONSULTAR_CORRESPONDENCIA'),
          elemento: (
            <ModuloCorrespondencia
              puedeRegistrar={puede('REGISTRAR_CORRESPONDENCIA')}
              puedeCorregir={puede('CORREGIR_CORRESPONDENCIA')}
              puedeAnular={puede('ANULAR_CORRESPONDENCIA')}
              puedeExtraerTexto={puede('PROCESAR_OCR')}
              puedeRevisarTexto={puede('REVISAR_OCR')}
              usuarioId={sesion.id}
              onSesionTerminada={terminada}
            />
          ),
        },
        {
          ruta: '/solicitudes',
          etiqueta: 'Solicitudes',
          visible: puede('CONSULTAR_SOLICITUDES'),
          elemento: (
            <ModuloSolicitudes
              puedeRegistrar={puede('REGISTRAR_SOLICITUDES')}
              puedeCorregir={puede('CORREGIR_SOLICITUDES')}
              puedeAnular={puede('ANULAR_SOLICITUDES')}
              puedeDeterminar={puede('REGISTRAR_DETERMINACIONES')}
              puedeRevisar={puede('REVISAR_SOLICITUDES')}
              puedeAdministrarTemporadas={puede('ADMINISTRAR_TEMPORADAS')}
              puedeLeerDocumentos={puede('PROCESAR_OCR')}
              puedeAdministrarRequisitos={puede('ADMINISTRAR_CATALOGO_REQUISITOS')}
              puedeConfigurarLimite={puede('CONFIGURAR_LIMITE_MATERIAS')}
              onSesionTerminada={terminada}
            />
          ),
        },
      ],
    },
    {
      titulo: 'Planificación académica',
      secciones: [
        {
          ruta: '/malla',
          etiqueta: 'Malla curricular',
          visible: puede('CONSULTAR_MALLA'),
          elemento: (
            <ModuloMalla
              puedeAdministrar={puede('ADMINISTRAR_MALLA')}
              onSesionTerminada={terminada}
            />
          ),
        },
        {
          ruta: '/oferta',
          etiqueta: 'Oferta académica',
          visible: puede('CONSULTAR_OFERTA'),
          elemento: (
            <ModuloOferta
              puedeRegistrar={puede('REGISTRAR_OFERTA')}
              puedeCorregirEnCurso={puede('CORREGIR_OFERTA_EN_CURSO')}
              onSesionTerminada={terminada}
            />
          ),
        },
        {
          ruta: '/mesas',
          etiqueta: 'Mesas y cursos',
          visible: puede('CONSULTAR_MESAS_Y_CURSOS'),
          elemento: (
            <ModuloMesas
              puedeRegistrar={puede('REGISTRAR_MESAS_Y_CURSOS')}
              consultaCartas={puede('CONSULTAR_CARTAS_MESA')}
              registraCartas={puede('REGISTRAR_CARTAS_MESA')}
              onSesionTerminada={terminada}
            />
          ),
        },
      ],
    },
    {
      titulo: 'Personal docente',
      secciones: [
        {
          ruta: '/docentes',
          etiqueta: 'Docentes',
          visible: puede('CONSULTAR_DOCENTES'),
          elemento: (
            <ModuloDocentes
              puedeAdministrar={puede('ADMINISTRAR_DOCENTES')}
              onSesionTerminada={terminada}
            />
          ),
        },
        {
          ruta: '/cobertura',
          etiqueta: 'Cobertura docente',
          visible: puede('CONSULTAR_COBERTURA'),
          elemento: (
            <ModuloCobertura
              puedeRegistrar={puede('REGISTRAR_COBERTURA')}
              onSesionTerminada={terminada}
            />
          ),
        },
        {
          ruta: '/postulantes',
          etiqueta: 'Postulantes',
          visible: puede('CONSULTAR_POSTULANTES') || puede('RECIBIR_POSTULACIONES'),
          elemento: (
            <ModuloPostulantes
              puedeRegistrar={puede('REGISTRAR_POSTULANTES')}
              puedeGestionarCv={puede('GESTIONAR_CV_POSTULANTES')}
              puedeRecibir={puede('RECIBIR_POSTULACIONES')}
              onSesionTerminada={terminada}
            />
          ),
        },
      ],
    },
    {
      titulo: 'Gestión institucional',
      secciones: [
        {
          ruta: '/poa',
          etiqueta: 'POA',
          visible: puede('CONSULTAR_POA'),
          elemento: (
            <ModuloPoa
              puedeRegistrar={puede('REGISTRAR_POA')}
              puedeVerMontos={puede('VER_MONTOS_POA')}
              onSesionTerminada={terminada}
            />
          ),
        },
        {
          ruta: '/memoria',
          etiqueta: 'Memoria institucional',
          visible: puede('CONSULTAR_MEMORIA'),
          elemento: (
            <ModuloMemoria
              puedeRegistrar={puede('REGISTRAR_MEMORIA')}
              puedeDarVistoBueno={puede('DAR_VISTO_BUENO_PASANTIAS')}
              onSesionTerminada={terminada}
            />
          ),
        },
      ],
    },
    {
      titulo: 'Administración',
      secciones: [
        {
          ruta: '/cuentas',
          etiqueta: 'Cuentas',
          visible: puede('ADMINISTRAR_CUENTAS'),
          elemento: <AdministracionCuentas sesion={sesion} onSesionTerminada={terminada} />,
        },
      ],
    },
  ];
  // Un grupo sin secciones permitidas no se muestra.
  const gruposVisibles = grupos
    .map((g) => ({ ...g, secciones: g.secciones.filter((s) => s.visible) }))
    .filter((g) => g.secciones.length > 0);

  return (
    <Notificaciones>
      <div className="pagina">
        <a className="saltar-contenido" href="#contenido">
          Saltar al contenido
        </a>
        <header className="barra">
          <div className="barra__interior">
            <button
              type="button"
              className="boton boton--claro barra__menu"
              aria-expanded={menuAbierto}
              aria-controls="menu-lateral"
              onClick={() => setMenuAbierto((v) => !v)}
            >
              {menuAbierto ? 'Cerrar menú' : 'Menú'}
            </button>
            <div className="marca">
              <span className="marca__sigla">FICCT · UAGRM</span>
              <span className="marca__nombre">Dirección de Carrera de Ingeniería en Sistemas</span>
            </div>
            <div className="barra__acciones">
              {estadoApi}
              <section aria-label="Sesión" className="usuario">
                <p className="usuario__datos">
                  <span className="usuario__nombre">{sesion.nombreCompleto}</span>
                  <span className="usuario__perfil">{sesion.perfilDescripcion}</span>
                </p>
                <button
                  type="button"
                  className="boton boton--claro"
                  onClick={salir}
                  disabled={cerrando}
                >
                  {cerrando ? 'Cerrando…' : 'Cerrar sesión'}
                </button>
              </section>
            </div>
          </div>
        </header>

        <div className="cuerpo">
          <nav
            id="menu-lateral"
            className={`lateral${menuAbierto ? ' lateral--abierto' : ''}`}
            aria-label="Secciones"
          >
            {gruposVisibles.map((g) => (
              <div key={g.titulo ?? 'inicio'} className="lateral__grupo">
                {g.titulo && <p className="lateral__titulo">{g.titulo}</p>}
                <ul className="lateral__lista" aria-label={g.titulo}>
                  {g.secciones.map((s) => (
                    <li key={s.ruta}>
                      <NavLink to={s.ruta} end={s.ruta === '/'} className="lateral__enlace">
                        {s.etiqueta}
                      </NavLink>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </nav>

          <main ref={contenido} id="contenido" className="contenido" tabIndex={-1}>
            <Routes>
              {gruposVisibles.flatMap((g) =>
                g.secciones.map((s) => (
                  <Route
                    key={s.ruta}
                    path={s.ruta === '/' ? '/' : `${s.ruta}/*`}
                    element={
                      <RutaModulo base={s.ruta === '/' ? '' : s.ruta}>{s.elemento}</RutaModulo>
                    }
                  />
                )),
              )}
              <Route path="*" element={<NoDisponible />} />
            </Routes>
          </main>
        </div>
      </div>
    </Notificaciones>
  );
}

/** Dirección inexistente o sección no permitida para la sesión (estándares §4.6). */
export function NoDisponible() {
  return (
    <EstadoVacio
      titulo="Esta página no está disponible"
      icono="alerta"
      accion={
        <NavLink to="/" className="boton boton--secundario">
          Ir al inicio
        </NavLink>
      }
    >
      La dirección no existe o su perfil no tiene acceso a esta sección.
    </EstadoVacio>
  );
}
