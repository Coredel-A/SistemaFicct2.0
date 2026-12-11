import { useState, type FormEvent } from 'react';
import type { Modalidad, QuienDicta } from '../../api/oferta.ts';
import BuscadorDocentes from '../BuscadorDocentes.tsx';
import Icono from '../Icono.tsx';
import MensajeError from '../MensajeError.tsx';
import { DIAS } from './horario.ts';
import { nuevaSesion, type Edicion, type GrupoEditable, type SesionEditable } from './modelo.ts';

interface Props {
  grupo: GrupoEditable;
  modalidades: Modalidad[];
  edicion: Edicion;
  onCambiar: (grupo: GrupoEditable) => void;
  onAplicar: () => void;
  onCancelar: () => void;
}

/**
 * Edición de un solo grupo. Trabaja sobre una copia: nada cambia en la oferta hasta «Aplicar», y
 * la oferta no se guarda hasta registrarla.
 */
export default function EditorGrupo({
  grupo: g,
  modalidades,
  edicion,
  onCambiar,
  onAplicar,
  onCancelar,
}: Readonly<Props>) {
  const [problemas, setProblemas] = useState<string[]>([]);
  const nombre = `${g.materiaSigla} grupo ${g.codigo || 'nuevo'}`;
  const avisos = edicion.avisosDe(g);
  const cambiar = (cambio: Partial<GrupoEditable>) => onCambiar({ ...g, ...cambio });
  const cambiarSesion = (clave: string, cambio: Partial<SesionEditable>) =>
    cambiar({ sesiones: g.sesiones.map((s) => (s.clave === clave ? { ...s, ...cambio } : s)) });

  function aplicar(e: FormEvent) {
    e.preventDefault();
    const lista = edicion.problemasDe(g);
    setProblemas(lista);
    if (lista.length === 0) onAplicar();
  }

  return (
    <form className="cajon__formulario" onSubmit={aplicar} aria-label="Editar grupo">
      <div className="cajon__cuerpo">
        <section className="editor-grupo__seccion">
          <h3 className="cajon__subtitulo">Datos del grupo</h3>
          <div className="editor-grupo__campos">
            <div className="campo">
              <label htmlFor="grupo-codigo">Código de grupo</label>
              <input
                id="grupo-codigo"
                maxLength={20}
                value={g.codigo}
                onChange={(e) => cambiar({ codigo: e.target.value })}
              />
            </div>
            <div className="campo">
              <label htmlFor="grupo-modalidad">Modalidad</label>
              <select
                id="grupo-modalidad"
                value={g.modalidad}
                onChange={(e) => cambiar({ modalidad: e.target.value })}
              >
                {modalidades.map((m) => (
                  <option key={m.codigo} value={m.codigo} disabled={!m.habilitada}>
                    {m.nombre}
                    {m.habilitada ? '' : ' (no habilitada)'}
                  </option>
                ))}
              </select>
            </div>
            <div className="campo campo--completo">
              <span className="mesa-sesion__etiqueta">Docente</span>
              <BuscadorDocentes
                elegidos={g.docente ? [g.docente] : []}
                maximo={1}
                onCambiar={(elegidos) => cambiar({ docente: elegidos[0] ?? null })}
                etiqueta={`Docente de ${nombre}`}
              />
            </div>
          </div>
        </section>

        <section className="editor-grupo__seccion">
          <h3 className="cajon__subtitulo">Sesiones</h3>
          {g.sesiones.length === 0 && <p className="nota">Este grupo no tiene horario.</p>}
          <ul className="editor-grupo__sesiones" aria-label={`Sesiones de ${nombre}`}>
            {g.sesiones.map((s, i) => (
              <li key={s.clave} className="editor-grupo__sesion">
                <select
                  aria-label={`Día de la sesión ${i + 1}`}
                  value={s.dia}
                  onChange={(e) => cambiarSesion(s.clave, { dia: e.target.value })}
                >
                  {DIAS.map((d, n) => (
                    <option key={d} value={n + 1}>
                      {d}
                    </option>
                  ))}
                </select>
                <input
                  type="time"
                  step={300}
                  aria-label={`Inicio de la sesión ${i + 1}`}
                  value={s.horaInicio}
                  onChange={(e) => cambiarSesion(s.clave, { horaInicio: e.target.value })}
                />
                <span aria-hidden="true">a</span>
                <input
                  type="time"
                  step={300}
                  aria-label={`Fin de la sesión ${i + 1}`}
                  value={s.horaFin}
                  onChange={(e) => cambiarSesion(s.clave, { horaFin: e.target.value })}
                />
                <button
                  type="button"
                  className="boton-icono"
                  aria-label={`Quitar sesión ${i + 1}`}
                  onClick={() =>
                    cambiar({ sesiones: g.sesiones.filter((x) => x.clave !== s.clave) })
                  }
                >
                  <Icono nombre="quitar" />
                </button>
              </li>
            ))}
          </ul>
          <div>
            <button
              type="button"
              className="boton boton--secundario boton--pequeno"
              onClick={() => cambiar({ sesiones: [...g.sesiones, nuevaSesion()] })}
            >
              <Icono nombre="mas" /> Agregar sesión
            </button>
          </div>
        </section>

        <section className="editor-grupo__seccion">
          <h3 className="cajon__subtitulo">Capacidad y grupo compartido</h3>
          <div className="editor-grupo__campos">
            <div className="campo">
              <label htmlFor="grupo-capacidad">Capacidad (opcional)</label>
              <input
                id="grupo-capacidad"
                type="number"
                min={1}
                value={g.capacidad}
                onChange={(e) => cambiar({ capacidad: e.target.value })}
              />
            </div>
            {g.capacidad.trim() && (
              <div className="campo">
                <label htmlFor="grupo-origen">Origen de la capacidad</label>
                <input
                  id="grupo-origen"
                  maxLength={200}
                  value={g.capacidadOrigen}
                  onChange={(e) => cambiar({ capacidadOrigen: e.target.value })}
                />
              </div>
            )}
            <label className="casilla campo--completo">
              <input
                type="checkbox"
                checked={g.compartido}
                onChange={(e) => cambiar({ compartido: e.target.checked })}
              />
              Grupo compartido
            </label>
            {g.compartido && (
              <>
                <div className="campo">
                  <label htmlFor="grupo-unidad">Con qué carrera o facultad</label>
                  <input
                    id="grupo-unidad"
                    maxLength={200}
                    value={g.unidad}
                    onChange={(e) => cambiar({ unidad: e.target.value })}
                  />
                </div>
                <div className="campo">
                  <label htmlFor="grupo-dicta">Quién lo dicta</label>
                  <select
                    id="grupo-dicta"
                    value={g.dicta}
                    onChange={(e) => cambiar({ dicta: e.target.value as QuienDicta })}
                  >
                    <option value="ESTA_CARRERA">Esta carrera</option>
                    <option value="OTRA_UNIDAD">La otra unidad</option>
                  </select>
                </div>
              </>
            )}
          </div>
        </section>

        {avisos.length > 0 && (
          <section className="mensaje mensaje--aviso" aria-label="Advertencias de este grupo">
            <p>Puede aplicar el grupo igualmente:</p>
            <ul>
              {avisos.map((a, i) => (
                <li key={i}>{a.mensaje}</li>
              ))}
            </ul>
          </section>
        )}
      </div>
      <footer className="cajon__pie">
        <MensajeError
          error={
            problemas.length > 0
              ? { mensaje: 'Revise el grupo antes de aplicarlo.', detalles: problemas }
              : undefined
          }
        />
        <button type="submit" className="boton boton--primario">
          Aplicar
        </button>
        <button type="button" className="boton boton--secundario" onClick={onCancelar}>
          Cancelar edición
        </button>
      </footer>
    </form>
  );
}
