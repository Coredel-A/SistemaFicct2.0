import { useEffect, useState } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  cambiarLimiteMaterias,
  limiteMaterias,
  type LimiteMaterias as Limite,
} from '../../api/solicitudes.ts';
import { fecha, fechaHora } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo } from '../comunes.tsx';
import MensajeError from '../MensajeError.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import type { Comun } from './AccionesSolicitud.tsx';
import { hoy } from './textos.ts';
import { useCampos } from './useCampos.ts';

interface Props {
  puedeConfigurar: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

/** Límite provisional de materias de un caso especial (DEC-F-003): superarlo solo avisa. */
export default function LimiteMaterias({ puedeConfigurar, onSesionTerminada }: Readonly<Props>) {
  const notificar = useNotificar();
  const [limite, setLimite] = useState<Limite>();
  const [cambiando, setCambiando] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);

  useEffect(() => {
    let vigente = true;
    limiteMaterias()
      .then((l) => vigente && setLimite(l))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  const abrir = (si: boolean) => {
    setError(undefined);
    setCambiando(si);
  };

  async function guardar(datos: Parameters<typeof cambiarLimiteMaterias>[0]) {
    setError(undefined);
    setOcupado(true);
    try {
      setLimite(await cambiarLimiteMaterias(datos));
      setCambiando(false);
      notificar('Límite de materias registrado.');
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(false);
    }
  }

  return (
    <section className="tarjeta" aria-labelledby="titulo-limite">
      <div className="tarjeta__cabecera">
        <h2 id="titulo-limite">Límite de materias</h2>
        {puedeConfigurar && limite && (
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            onClick={() => abrir(true)}
          >
            Cambiar límite
          </button>
        )}
      </div>
      {!cambiando && <MensajeError error={error} />}
      {limite && (
        <p className="nota">
          {limite.vigente
            ? `${limite.vigente.valor} materias por solicitud, desde el ${fecha(limite.vigente.vigenteDesde)}. Es provisional: si un estudiante pide más, se recibe igual y se muestra un aviso.`
            : 'Sin un límite registrado.'}
        </p>
      )}
      {cambiando && limite && (
        <FormularioLimite
          limite={limite}
          ocupado={ocupado}
          error={error}
          onCerrar={() => abrir(false)}
          onEnviar={(d) => void guardar(d)}
        />
      )}
    </section>
  );
}

function FormularioLimite({
  limite,
  onEnviar,
  ...comun
}: Readonly<
  Comun & {
    limite: Limite;
    onEnviar: (d: Parameters<typeof cambiarLimiteMaterias>[0]) => void;
  }
>) {
  const { datos, campo, sucio } = useCampos('limite', {
    valor: '',
    vigenteDesde: '',
    motivo: '',
    fuente: '',
  });
  return (
    <CajonFormulario
      {...comun}
      titulo="Cambiar límite de materias"
      subtitulo="Vale para las solicitudes que se registren desde su vigencia. Las anteriores conservan el suyo."
      sucio={sucio}
      textoEnviar="Guardar límite"
      onEnviar={() => onEnviar({ ...datos, valor: Number(datos.valor) })}
    >
      <Campo id="limite-valor" etiqueta="Máximo de materias">
        <input type="number" min={1} max={100} step={1} required {...campo('valor')} />
      </Campo>
      <Campo id="limite-vigenteDesde" etiqueta="Vigente desde">
        <input type="date" required min={hoy()} {...campo('vigenteDesde')} />
      </Campo>
      <Campo id="limite-motivo" etiqueta="Motivo">
        <textarea required rows={2} maxLength={1000} {...campo('motivo')} />
      </Campo>
      <Campo id="limite-fuente" etiqueta="Documento o fuente" opcional>
        <input maxLength={500} {...campo('fuente')} />
      </Campo>
      <div>
        <h3 className="subtitulo">Valores registrados</h3>
        <ul>
          {limite.historial.map((h) => (
            <li key={h.id}>
              <strong>{h.valor}</strong> desde el {fecha(h.vigenteDesde)}{' '}
              <span className="nota nota--pequena">
                ({h.registradoPor?.nombreCompleto ?? 'valor inicial'}, {fechaHora(h.registradoEn)})
              </span>
            </li>
          ))}
        </ul>
      </div>
    </CajonFormulario>
  );
}
