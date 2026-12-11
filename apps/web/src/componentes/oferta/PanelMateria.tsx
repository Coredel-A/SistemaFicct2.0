import type { ReactNode } from 'react';
import { ETIQUETA_DICTA } from '../../api/oferta.ts';
import Icono from '../Icono.tsx';
import { DIAS_CORTOS, ETIQUETA_ADVERTENCIA, hora, type AvisoHorario } from './horario.ts';
import { esCruce, mismaSigla, type Edicion, type GrupoVista } from './modelo.ts';

/** Datos de un grupo en lectura, con sus advertencias. */
export function FichaGrupo({
  grupo: g,
  avisos,
  conMateria = false,
  destacado = false,
  children,
}: Readonly<{
  grupo: GrupoVista;
  avisos: AvisoHorario[];
  conMateria?: boolean;
  destacado?: boolean;
  children?: ReactNode;
}>) {
  const suyos = avisos.filter((a) => a.grupos.includes(g.clave));
  return (
    <li className={`ficha-grupo${destacado ? ' ficha-grupo--destacada' : ''}`}>
      <div className="ficha-grupo__cabeza">
        <strong>
          {conMateria ? `${g.materiaSigla} · ${g.codigo}` : `Grupo ${g.codigo || '(sin código)'}`}
        </strong>
        <span className="etiqueta etiqueta--neutra">{g.modalidad}</span>
        {g.cambio && <span className="etiqueta etiqueta--recibida">{g.cambio}</span>}
        {children && <span className="ficha-grupo__acciones">{children}</span>}
      </div>
      {conMateria && <p className="nota">{g.materiaNombre}</p>}
      <p className="ficha-grupo__docente">
        <Icono nombre="docente" /> {g.docente?.nombreCompleto ?? 'Sin docente'}
      </p>
      <ul className="ficha-grupo__sesiones" aria-label={`Horario de ${g.materiaSigla} ${g.codigo}`}>
        {g.sesiones.length === 0 && <li>Sin horario</li>}
        {g.sesiones.map((s, i) => (
          <li key={i}>
            {DIAS_CORTOS[s.dia - 1]} {hora(s.horaInicio)}–{hora(s.horaFin)}
          </li>
        ))}
      </ul>
      {g.capacidad && (
        <p className="nota">
          Capacidad {g.capacidad} ({g.capacidadOrigen})
        </p>
      )}
      {g.compartido && (
        <p className="nota">
          Compartido con {g.compartido.unidad}; {ETIQUETA_DICTA[g.compartido.dicta]}
        </p>
      )}
      {suyos.map((a, i) => (
        <p key={i} className={`aviso-linea${esCruce(a) ? ' aviso-linea--critico' : ''}`}>
          <Icono nombre="alerta" />
          <span>{esCruce(a) ? a.mensaje : ETIQUETA_ADVERTENCIA[a.tipo]}</span>
        </p>
      ))}
    </li>
  );
}

interface Props {
  sigla: string;
  grupos: GrupoVista[];
  avisos: AvisoHorario[];
  edicion?: Edicion;
  /** Grupo al que se llegó desde una advertencia o el horario. */
  destacado?: string;
  onEditar: (clave: string) => void;
  onNuevo: () => void;
}

/** Grupos de una materia, en el panel lateral. */
export default function PanelMateria({
  sigla,
  grupos,
  avisos,
  edicion,
  destacado,
  onEditar,
  onNuevo,
}: Readonly<Props>) {
  const suyos = grupos.filter((g) => mismaSigla(g.materiaSigla, sigla));
  const quitados = edicion?.quitados.filter((g) => mismaSigla(g.materiaSigla, sigla)) ?? [];
  return (
    <>
      <div className="cajon__cuerpo">
        {suyos.length === 0 && <p className="nota">Esta materia no tiene grupos.</p>}
        <ul className="fichas" aria-label={`Grupos de ${sigla}`}>
          {suyos.map((g) => {
            const nombre = `${g.materiaSigla} grupo ${g.codigo}`;
            return (
              <FichaGrupo key={g.clave} grupo={g} avisos={avisos} destacado={g.clave === destacado}>
                {edicion && (
                  <>
                    <button
                      type="button"
                      className="boton boton--secundario boton--pequeno"
                      onClick={() => onEditar(g.clave)}
                    >
                      <Icono nombre="editar" /> Editar <span className="solo-lector">{nombre}</span>
                    </button>
                    <button
                      type="button"
                      className="boton boton--peligro boton--pequeno"
                      onClick={() => edicion.quitar(g.clave)}
                    >
                      <Icono nombre="quitar" /> Quitar <span className="solo-lector">{nombre}</span>
                    </button>
                  </>
                )}
              </FichaGrupo>
            );
          })}
        </ul>
        {edicion && quitados.length > 0 && (
          <section aria-label="Grupos quitados">
            <h3 className="cajon__subtitulo">Quitados respecto de la referencia</h3>
            <ul className="fichas">
              {quitados.map((g) => (
                <li key={g.id} className="ficha-grupo ficha-grupo--quitada">
                  <div className="ficha-grupo__cabeza">
                    <span>Grupo {g.codigo}</span>
                    <span className="ficha-grupo__acciones">
                      <button
                        type="button"
                        className="boton boton--secundario boton--pequeno"
                        onClick={() => edicion.restaurar(g)}
                      >
                        Restaurar{' '}
                        <span className="solo-lector">
                          {g.materiaSigla} grupo {g.codigo}
                        </span>
                      </button>
                    </span>
                  </div>
                </li>
              ))}
            </ul>
          </section>
        )}
      </div>
      {edicion && (
        <footer className="cajon__pie">
          <button type="button" className="boton boton--primario" onClick={onNuevo}>
            <Icono nombre="mas" /> Agregar grupo
          </button>
        </footer>
      )}
    </>
  );
}
