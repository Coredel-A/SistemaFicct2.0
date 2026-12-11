import { useCallback, useEffect, useState } from 'react';
import type { Perfil, Sesion } from '../api/autenticacion.ts';
import type { ErrorApi } from '../api/cliente.ts';
import {
  crearCuenta,
  desactivarCuenta,
  listarCuentas,
  PERFILES_ASIGNABLES,
  type Cuenta,
} from '../api/cuentas.ts';
import type { Pagina } from '../api/paginacion.ts';
import CajonFormulario from './CajonFormulario.tsx';
import { Campo, Etiqueta } from './comunes.tsx';
import useConfirmacion from './useConfirmacion.tsx';
import EncabezadoPagina from './EncabezadoPagina.tsx';
import MensajeError from './MensajeError.tsx';
import { useNotificar } from './useNotificar.ts';
import { Paginacion } from './Paginacion.tsx';
import TablaDatos from './TablaDatos.tsx';
import { useManejoErrores } from './useManejoErrores.ts';

interface Props {
  sesion: Sesion;
  onSesionTerminada: (error: ErrorApi) => void;
}

const FORMULARIO_VACIO = {
  nombreUsuario: '',
  nombreCompleto: '',
  perfil: 'SECRETARIA' as Perfil,
  contrasenaInicial: '',
};

/**
 * Alta y desactivación de cuentas por el Director (CU-02; patrón P1). Solo se muestra con el
 * permiso ADMINISTRAR_CUENTAS; el backend rechaza igualmente a cualquier otro perfil.
 */
export default function AdministracionCuentas({ sesion, onSesionTerminada }: Readonly<Props>) {
  const notificar = useNotificar();
  const { confirmar, elemento: confirmacion } = useConfirmacion();
  const [pagina, setPagina] = useState(0);
  const [resultado, setResultado] = useState<Pagina<Cuenta>>();
  const [creando, setCreando] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  const recargar = useCallback(async () => {
    try {
      setResultado(await listarCuentas(pagina));
    } catch (e) {
      manejar(e);
    }
  }, [manejar, pagina]);

  useEffect(() => {
    let vigente = true;
    listarCuentas(pagina)
      .then((lista) => vigente && setResultado(lista))
      .catch((e: unknown) => {
        if (!vigente) return;
        setResultado({ elementos: [], pagina, tamano: 0, total: 0 });
        manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [manejar, pagina]);

  async function desactivar(cuenta: Cuenta) {
    const si = await confirmar({
      titulo: `¿Desactivar la cuenta «${cuenta.nombreUsuario}»?`,
      texto:
        'La persona ya no podrá iniciar sesión. La cuenta no se elimina: se conserva su historial.',
      confirmar: 'Desactivar cuenta',
      peligro: true,
    });
    if (!si) return;
    setError(undefined);
    setOcupado(true);
    try {
      await desactivarCuenta(cuenta.id);
      notificar(`Cuenta "${cuenta.nombreUsuario}" desactivada.`);
      await recargar();
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(false);
    }
  }

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Administración de cuentas"
        descripcion="Alta y desactivación de las cuentas de Coordinación Académica y Secretaría/Auxiliar. Las cuentas no se eliminan: al desactivarlas se conserva su historial."
        acciones={
          <button
            type="button"
            className="boton boton--primario"
            onClick={() => {
              setError(undefined);
              setCreando(true);
            }}
          >
            Nueva cuenta
          </button>
        }
      />

      {!creando && <MensajeError error={error} />}

      <TablaDatos
        titulo="Cuentas internas"
        filas={resultado?.elementos}
        clave={(c) => c.id}
        vacio="No hay cuentas para mostrar."
        columnas={[
          { titulo: 'Usuario', clase: 'tabla__usuario', celda: (c) => c.nombreUsuario },
          { titulo: 'Nombre', celda: (c) => c.nombreCompleto },
          { titulo: 'Perfil', celda: (c) => c.perfilDescripcion },
          {
            titulo: 'Estado',
            celda: (c) => (
              <Etiqueta tono={c.activo ? 'exito' : 'neutra'}>
                {c.activo ? 'Activa' : 'Desactivada'}
              </Etiqueta>
            ),
          },
          {
            titulo: <span className="solo-lector">Acciones</span>,
            clase: 'tabla__acciones',
            celda: (c) =>
              c.activo &&
              c.perfil !== 'DIRECTOR' &&
              c.id !== sesion.id && (
                <button
                  type="button"
                  className="boton boton--secundario boton--pequeno"
                  disabled={ocupado}
                  onClick={() => void desactivar(c)}
                >
                  Desactivar <span className="solo-lector">{c.nombreUsuario}</span>
                </button>
              ),
          },
        ]}
        pie={<Paginacion resultado={resultado} cargando={ocupado} onCambiar={setPagina} />}
      />

      {creando && (
        <NuevaCuenta
          error={error}
          ocupado={ocupado}
          onCerrar={() => {
            setError(undefined);
            setCreando(false);
          }}
          onCrear={async (datos) => {
            setError(undefined);
            setOcupado(true);
            try {
              const cuenta = await crearCuenta(datos);
              setCreando(false);
              notificar(
                `Cuenta "${cuenta.nombreUsuario}" creada. Comunique la contraseña inicial por un medio seguro.`,
              );
              await recargar();
            } catch (e) {
              manejar(e);
            } finally {
              setOcupado(false);
            }
          }}
        />
      )}
      {confirmacion}
    </div>
  );
}

function NuevaCuenta({
  error,
  ocupado,
  onCerrar,
  onCrear,
}: Readonly<{
  error?: { mensaje: string; detalles: string[] };
  ocupado: boolean;
  onCerrar: () => void;
  onCrear: (datos: typeof FORMULARIO_VACIO) => Promise<void>;
}>) {
  const [formulario, setFormulario] = useState(FORMULARIO_VACIO);
  return (
    <CajonFormulario
      titulo="Nueva cuenta"
      sucio={JSON.stringify(formulario) !== JSON.stringify(FORMULARIO_VACIO)}
      ocupado={ocupado}
      error={error}
      textoEnviar="Crear cuenta"
      onEnviar={() => void onCrear(formulario)}
      onCerrar={onCerrar}
    >
      <Campo
        id="nueva-usuario"
        etiqueta="Nombre de usuario"
        ayuda="De 3 a 64 caracteres: letras sin acentos, números, punto, guion o guion bajo. Se guarda en minúsculas."
      >
        <input
          id="nueva-usuario"
          required
          autoComplete="off"
          autoCapitalize="none"
          spellCheck={false}
          aria-describedby="nueva-usuario-ayuda"
          value={formulario.nombreUsuario}
          onChange={(e) => setFormulario({ ...formulario, nombreUsuario: e.target.value })}
        />
      </Campo>
      <Campo id="nueva-nombre" etiqueta="Nombre completo">
        <input
          id="nueva-nombre"
          required
          value={formulario.nombreCompleto}
          onChange={(e) => setFormulario({ ...formulario, nombreCompleto: e.target.value })}
        />
      </Campo>
      <Campo id="nueva-perfil" etiqueta="Perfil">
        <select
          id="nueva-perfil"
          value={formulario.perfil}
          onChange={(e) => setFormulario({ ...formulario, perfil: e.target.value as Perfil })}
        >
          {PERFILES_ASIGNABLES.map((p) => (
            <option key={p.valor} value={p.valor}>
              {p.etiqueta}
            </option>
          ))}
        </select>
      </Campo>
      <Campo
        id="nueva-contrasena"
        etiqueta="Contraseña inicial"
        ayuda="La valida el servidor (valor inicial: mínimo 12 caracteres y sin incluir el nombre de usuario). Comuníquela a la persona por un medio seguro."
      >
        <input
          id="nueva-contrasena"
          type="password"
          autoComplete="new-password"
          required
          aria-describedby="nueva-contrasena-ayuda"
          value={formulario.contrasenaInicial}
          onChange={(e) => setFormulario({ ...formulario, contrasenaInicial: e.target.value })}
        />
      </Campo>
    </CajonFormulario>
  );
}
