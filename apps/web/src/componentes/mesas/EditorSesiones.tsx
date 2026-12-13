import { useEffect, useRef } from 'react';
import type { MateriaMalla } from '../../api/malla.ts';
import { fecha } from '../../formato.ts';
import { Etiqueta } from '../comunes.tsx';
import Icono from '../Icono.tsx';
import { DIAS_CORTOS } from '../oferta/horario.ts';
import useConfirmacion from '../useConfirmacion.tsx';
import CamposSesion from './CamposSesion.tsx';
import { diaSemanaDe } from './fechas.ts';
import {
  ESTADOS,
  nuevaSesion,
  ordenar,
  tieneDatos,
  type Revision,
  type SesionEditable,
} from './sesiones.ts';

const MAXIMO_SESIONES = 300;

interface Props {
  sesiones: SesionEditable[];
  onCambiar: (cambio: (ss: SesionEditable[]) => SesionEditable[]) => void;
  revisiones: Map<string, Revision>;
  /** Sesión abierta: solo se edita una a la vez. */
  abierta?: string;
  onAbrir: (clave: string | undefined) => void;
  /** Sesión a la que debe ir el foco, a su primer campo con error o al primero. */
  enfocar?: { clave: string };
  onEnfocar: (clave: string) => void;
  intento: boolean;
  exigeHorario: boolean;
  mallaElegida: boolean;
  materias?: MateriaMalla[];
  previaVisible: boolean;
  onAlternarPrevia: () => void;
}

function cuando(s: SesionEditable): string {
  const dia = diaSemanaDe(s.fecha);
  const partes = [dia === null ? 'Fecha por definir' : `${DIAS_CORTOS[dia - 1]} ${fecha(s.fecha)}`];
  if (s.horaInicio) partes.push(`${s.horaInicio}${s.horaFin ? `–${s.horaFin}` : ''}`);
  return partes.join(' · ');
}

function cuantosDocentes(n: number): string {
  if (n === 0) return 'sin docentes';
  return n === 1 ? '1 docente' : `${n} docentes`;
}

/** Lista compacta de sesiones: cada fila resume la sesión y se abre para editarla. */
export default function EditorSesiones({
  sesiones,
  onCambiar,
  revisiones,
  abierta,
  onAbrir,
  enfocar,
  onEnfocar,
  intento,
  exigeHorario,
  mallaElegida,
  materias,
  previaVisible,
  onAlternarPrevia,
}: Readonly<Props>) {
  const { confirmar, elemento } = useConfirmacion();
  const lista = useRef<HTMLOListElement>(null);
  const agregar = useRef<HTMLButtonElement>(null);
  const nombres = new Map(materias?.map((m) => [m.sigla, m.nombre]));

  useEffect(() => {
    if (!enfocar) return;
    const fila = lista.current?.querySelector(`[data-sesion="${enfocar.clave}"]`);
    const campos = fila?.querySelector('.sesion-fila__campos');
    const destino =
      campos?.querySelector<HTMLElement>('[aria-invalid="true"]:not(:disabled)') ??
      campos?.querySelector<HTMLElement>('select:not(:disabled), input:not(:disabled)');
    // Al centro: la barra de registro, fija abajo, no debe tapar el campo.
    destino?.focus({ preventScroll: true });
    destino?.scrollIntoView?.({ block: 'center' });
  }, [enfocar]);

  async function quitar(s: SesionEditable, numero: number) {
    const seguir =
      !tieneDatos(s) ||
      (await confirmar({
        titulo: `Quitar la sesión ${numero}`,
        texto: 'Se pierde lo escrito en esta sesión. Las demás no cambian.',
        confirmar: 'Quitar sesión',
        peligro: true,
      }));
    if (!seguir) return;
    onCambiar((ss) => ss.filter((x) => x.clave !== s.clave));
    if (abierta === s.clave) onAbrir(undefined);
    agregar.current?.focus();
  }

  return (
    <section className="tarjeta sesiones" aria-labelledby="titulo-editor-sesiones">
      {elemento}
      <div className="sesiones__cabecera">
        <h2 id="titulo-editor-sesiones">Sesiones ({sesiones.length})</h2>
        <div className="sesiones__acciones">
          <button
            type="button"
            className="boton boton--claro-fondo boton--pequeno"
            aria-expanded={previaVisible}
            onClick={onAlternarPrevia}
          >
            {previaVisible ? 'Ocultar vista previa' : 'Ver vista previa'}
          </button>
          <button
            type="button"
            className="boton boton--secundario boton--pequeno"
            disabled={sesiones.length < 2}
            onClick={() => onCambiar(ordenar)}
          >
            Ordenar por fecha y hora
          </button>
        </div>
      </div>

      {sesiones.length === 0 && (
        <p className="nota sesiones__vacia">Agregue al menos una sesión.</p>
      )}
      <ol className="sesiones__lista" ref={lista}>
        {sesiones.map((s, i) => {
          const numero = i + 1;
          const esta = abierta === s.clave;
          const revision = revisiones.get(s.clave);
          if (!revision) return null;
          const estado = ESTADOS[revision.estado];
          const materia = nombres.get(s.materiaSigla);
          const aula = s.aula.trim();
          return (
            <li
              key={s.clave}
              data-sesion={s.clave}
              className={`sesion-fila${esta ? ' sesion-fila--abierta' : ''}`}
            >
              <div className="sesion-fila__cabecera">
                <h3>
                  <button
                    type="button"
                    className="sesion-fila__boton"
                    aria-expanded={esta}
                    aria-controls={esta ? `${s.clave}-campos` : undefined}
                    onClick={() => onAbrir(esta ? undefined : s.clave)}
                  >
                    <span className="solo-lector">{`Sesión ${numero}.`}</span>
                    <span className="sesion-fila__numero" aria-hidden="true">
                      {numero}
                    </span>
                    <span className="sesion-fila__textos">
                      <span className="sesion-fila__materia">
                        {s.materiaSigla
                          ? `${s.materiaSigla}${materia ? ` · ${materia}` : ''}`
                          : 'Sin materia'}
                      </span>
                      <span className="sesion-fila__meta">
                        {cuando(s)} · {cuantosDocentes(s.docentes.length)}
                        {aula && ` · ${aula}`}
                      </span>
                    </span>
                    <Etiqueta tono={estado.tono}>{estado.etiqueta}</Etiqueta>
                    <span className="sesion-fila__flecha" aria-hidden="true" />
                  </button>
                </h3>
                <button
                  type="button"
                  className="sesion-fila__quitar"
                  aria-label={`Quitar sesión ${numero}`}
                  title="Quitar sesión"
                  onClick={() => void quitar(s, numero)}
                >
                  <Icono nombre="quitar" />
                </button>
              </div>
              {revision.avisos.length > 0 && (
                <ul className="sesion-fila__avisos" aria-label={`Avisos de la sesión ${numero}`}>
                  {revision.avisos.map((a) => (
                    <li key={a}>{a}</li>
                  ))}
                </ul>
              )}
              {esta && (
                <div id={`${s.clave}-campos`} className="sesion-fila__campos">
                  <CamposSesion
                    sesion={s}
                    numero={numero}
                    revision={revision}
                    intento={intento}
                    exigeHorario={exigeHorario}
                    mallaElegida={mallaElegida}
                    materias={materias}
                    onCambiar={(cambio) =>
                      onCambiar((ss) =>
                        ss.map((x) => (x.clave === s.clave ? { ...x, ...cambio } : x)),
                      )
                    }
                  />
                </div>
              )}
            </li>
          );
        })}
      </ol>
      <button
        ref={agregar}
        type="button"
        className="boton boton--secundario sesiones__agregar"
        disabled={sesiones.length >= MAXIMO_SESIONES}
        onClick={() => {
          const nueva = nuevaSesion();
          onCambiar((ss) => [...ss, nueva]);
          onEnfocar(nueva.clave);
        }}
      >
        <Icono nombre="mas" />
        Agregar sesión
      </button>
    </section>
  );
}
