import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import { docentesActivosPorId } from '../../api/docentes.ts';
import {
  obtenerMalla,
  todasLasMallas,
  type MateriaMalla,
  type ResumenMalla,
} from '../../api/malla.ts';
import {
  listarModalidades,
  registrarOferta,
  type DetalleOferta,
  type Modalidad,
  type NuevaOferta,
} from '../../api/oferta.ts';
import EncabezadoPagina, { type Miga } from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useAvisoCambios } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import CambiosOferta from './CambiosOferta.tsx';
import CentroOferta from './CentroOferta.tsx';
import { advertencias, type GrupoHorario } from './horario.ts';
import {
  claveSemestre,
  copiaDe,
  huella,
  mismaSigla,
  nuevaClave,
  nuevaSesion,
  problemasDeGrupo,
  sesionesDe,
  type Edicion,
  type GrupoEditable,
  type GrupoVista,
  type MateriaVista,
} from './modelo.ts';

interface Props {
  base?: DetalleOferta;
  /** Director: puede indicar el oficio al CPD que autoriza corregir una oferta en curso. */
  puedeCorregirEnCurso?: boolean;
  onRegistrada: (d: DetalleOferta) => void;
  onCancelar: () => void;
  migas?: Miga[];
  onSesionTerminada: (error: ErrorApi) => void;
}

/** Al copiar una oferta completa se empieza por su primer semestre, no por todos sus grupos. */
function semestreInicial(base: DetalleOferta | undefined): string {
  const numeros = (base?.grupos ?? []).flatMap((g) => (g.semestre === null ? [] : [g.semestre]));
  return numeros.length > 0 ? claveSemestre(Math.min(...numeros)) : '';
}

const paraHorario = (g: GrupoEditable): GrupoHorario => ({
  clave: g.clave,
  materiaSigla: g.materiaSigla,
  codigo: g.codigo || '(sin código)',
  docente: g.docente,
  sesiones: sesionesDe(g),
});

/**
 * Registro de una versión de oferta de un periodo (MOD-06; CU-17, CU-18; RF-17, RF-18). Puede
 * partir de otra oferta, que no se modifica. El periodo se escribe y confirma: no se deduce de la
 * fecha. Los grupos se preparan en memoria y se registran todos juntos.
 */
export default function FormularioOferta({
  base,
  puedeCorregirEnCurso = false,
  onRegistrada,
  onCancelar,
  migas,
  onSesionTerminada,
}: Readonly<Props>) {
  const [periodo, setPeriodo] = useState('');
  const [fuente, setFuente] = useState('');
  const [oficio, setOficio] = useState('');
  const enCurso = base?.oferta.estado === 'EN_CURSO';
  const [mallaId, setMallaId] = useState(base ? String(base.oferta.mallaVersionId) : '');
  const [mallas, setMallas] = useState<ResumenMalla[]>();
  // Materias de la malla elegida; mientras carga otra versión, no hay materias.
  const [cargadas, setCargadas] = useState<{ mallaId: string; materias: MateriaMalla[] }>();
  const deMalla = cargadas?.mallaId === mallaId ? cargadas.materias : undefined;
  const [modalidades, setModalidades] = useState<Modalidad[]>([]);
  const [grupos, setGrupos] = useState<GrupoEditable[]>([]);
  const [docentesQuitados, setDocentesQuitados] = useState(0);
  const [activosBase, setActivosBase] = useState<ReadonlySet<number>>(new Set());
  const [enviando, setEnviando] = useState(false);
  const copiado = useRef(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  // Grupos agregados, cambiados o quitados por la persona (no la copia inicial).
  const [tocado, setTocado] = useState(false);
  const { aviso, liberar } = useAvisoCambios(
    tocado ||
      periodo !== '' ||
      fuente !== '' ||
      mallaId !== (base ? String(base.oferta.mallaVersionId) : ''),
  );

  useEffect(() => {
    let vigente = true;
    const copiados = (base?.grupos ?? []).flatMap((g) => (g.docente ? [g.docente.id] : []));
    Promise.all([
      todasLasMallas(),
      listarModalidades(),
      copiados.length > 0 ? docentesActivosPorId(copiados) : Promise.resolve([]),
    ])
      .then(([m, mod, doc]) => {
        if (!vigente) return;
        setMallas(m);
        setModalidades(mod);
        if (base && !copiado.current) {
          copiado.current = true;
          const activos = new Set(doc.map((d) => d.id));
          setActivosBase(activos);
          setGrupos(base.grupos.map((g) => copiaDe(g, activos)));
          setDocentesQuitados(
            base.grupos.filter((g) => g.docente && !activos.has(g.docente.id)).length,
          );
        }
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [base, manejar]);

  useEffect(() => {
    if (!mallaId) return;
    let vigente = true;
    obtenerMalla(Number(mallaId))
      .then((d) => {
        if (vigente) setCargadas({ mallaId, materias: d.materias });
      })
      .catch((e: unknown) => {
        if (vigente) manejar(e);
      });
    return () => {
      vigente = false;
    };
  }, [mallaId, manejar]);

  /** Materias de la malla y las que ya tienen grupos aunque no estén en ella. */
  const materias = useMemo<MateriaVista[]>(() => {
    const lista: MateriaVista[] = (deMalla ?? []).map((m) => ({
      sigla: m.sigla,
      nombre: m.nombre,
      semestre: m.semestre,
      electiva: m.electiva,
      enMalla: true,
    }));
    for (const g of grupos) {
      if (lista.some((m) => mismaSigla(m.sigla, g.materiaSigla))) continue;
      const enBase = base?.grupos.find((b) => mismaSigla(b.materiaSigla, g.materiaSigla));
      lista.push({
        sigla: g.materiaSigla,
        nombre: enBase?.materiaNombre ?? '',
        semestre: enBase?.semestre ?? null,
        electiva: enBase?.electiva ?? false,
        // Mientras carga la malla aún no se sabe: no se señala.
        enMalla: deMalla === undefined,
      });
    }
    const orden = (m: MateriaVista) => m.semestre ?? Number.MAX_SAFE_INTEGER;
    return lista.sort((a, b) => orden(a) - orden(b) || a.sigla.localeCompare(b.sigla));
  }, [deMalla, grupos, base]);

  const originales = useMemo(
    () => new Map((base?.grupos ?? []).map((g) => [g.id, huella(copiaDe(g))])),
    [base],
  );

  const vistas = useMemo<GrupoVista[]>(() => {
    const posicion = new Map(materias.map((m, i) => [m.sigla.toUpperCase(), i]));
    const lugar = (g: GrupoEditable) => posicion.get(g.materiaSigla.toUpperCase()) ?? 0;
    return [...grupos]
      .sort((a, b) => lugar(a) - lugar(b) || a.codigo.localeCompare(b.codigo))
      .map((g) => {
        const m = materias[lugar(g)];
        let cambio: GrupoVista['cambio'] = null;
        if (base && g.origenId === null) cambio = 'Nuevo';
        else if (base && originales.get(g.origenId ?? 0) !== huella(g)) cambio = 'Modificado';
        return {
          clave: g.clave,
          materiaSigla: g.materiaSigla,
          materiaNombre: m?.nombre ?? '',
          semestre: m?.semestre ?? null,
          codigo: g.codigo,
          modalidad: g.modalidad,
          capacidad: g.capacidad,
          capacidadOrigen: g.capacidadOrigen,
          docente: g.docente,
          compartido: g.compartido ? { unidad: g.unidad, dicta: g.dicta } : null,
          sesiones: sesionesDe(g),
          cambio,
        };
      });
  }, [grupos, materias, base, originales]);

  const avisos = useMemo(
    () => advertencias(vistas.map((g) => ({ ...g, codigo: g.codigo || '(sin código)' }))),
    [vistas],
  );

  const listos = !base || mallas !== undefined;
  const presentes = new Set(grupos.map((g) => g.origenId));
  const quitados = listos ? (base?.grupos ?? []).filter((g) => !presentes.has(g.id)) : [];

  const edicion: Edicion = {
    borrador: (clave) => grupos.find((g) => g.clave === clave),
    nuevo: (materiaSigla) => ({
      clave: nuevaClave(),
      origenId: null,
      materiaSigla,
      codigo: '',
      modalidad: modalidades.find((m) => m.habilitada)?.codigo ?? 'PRESENCIAL',
      capacidad: '',
      capacidadOrigen: '',
      docente: null,
      compartido: false,
      unidad: '',
      dicta: 'ESTA_CARRERA',
      sesiones: grupos.some((g) => mismaSigla(g.materiaSigla, materiaSigla)) ? [] : [nuevaSesion()],
    }),
    aplicar: (g) => {
      setTocado(true);
      setGrupos((gs) =>
        gs.some((x) => x.clave === g.clave)
          ? gs.map((x) => (x.clave === g.clave ? g : x))
          : [...gs, g],
      );
    },
    quitar: (clave) => {
      setTocado(true);
      setGrupos((gs) => gs.filter((g) => g.clave !== clave));
    },
    quitados,
    restaurar: (g) => {
      setTocado(true);
      setGrupos((gs) => [...gs, copiaDe(g, activosBase)]);
    },
    problemasDe: (g) => problemasDeGrupo(g, grupos),
    avisosDe: (g) =>
      advertencias([...grupos.filter((x) => x.clave !== g.clave), g].map(paraHorario)).filter((a) =>
        a.grupos.includes(g.clave),
      ),
  };

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (grupos.length === 0) {
      setError({ mensaje: 'Agregue al menos un grupo.', detalles: [] });
      return;
    }
    const detalles = [
      ...materias
        .filter((m) => !m.enMalla)
        .map((m) => `${m.sigla}: no pertenece a la versión de malla elegida.`),
      ...grupos.flatMap((g) => problemasDeGrupo(g, grupos)),
    ];
    if (detalles.length > 0) {
      setError({
        mensaje: 'Revise los grupos antes de registrar.',
        detalles: [...new Set(detalles)],
      });
      return;
    }
    const porClave = new Map(grupos.map((g) => [g.clave, g]));
    const datos: NuevaOferta = {
      periodo: periodo.trim(),
      mallaVersionId: Number(mallaId),
      basadaEnId: base?.oferta.id ?? null,
      fuente: fuente.trim(),
      oficioCorreccion: oficio.trim() || null,
      grupos: vistas
        .flatMap((v) => porClave.get(v.clave) ?? [])
        .map((g) => ({
          materiaSigla: g.materiaSigla,
          codigo: g.codigo.trim(),
          modalidad: g.modalidad,
          capacidad: g.capacidad.trim() ? Number(g.capacidad) : null,
          capacidadOrigen: g.capacidadOrigen.trim() || null,
          docenteId: g.docente?.id ?? null,
          compartido: g.compartido ? { unidad: g.unidad.trim(), dicta: g.dicta } : null,
          sesiones: sesionesDe(g),
        })),
    };
    setEnviando(true);
    setError(undefined);
    try {
      const registrada = await registrarOferta(datos);
      liberar();
      onRegistrada(registrada);
    } catch (err) {
      manejar(err);
      setEnviando(false);
    }
  }

  const referencia = base && `${base.oferta.periodo} · versión ${base.oferta.numero}`;
  return (
    <section aria-labelledby="titulo-nueva-oferta" className="seccion">
      {aviso}
      <EncabezadoPagina
        migas={migas}
        titulo={referencia ? `Registrar oferta a partir de ${referencia}` : 'Registrar oferta'}
        descripcion={`${
          base
            ? `Se copiaron ${base.grupos.length} grupos de la oferta de referencia, que no se modificará. `
            : ''
        }La oferta se registra completa y no se modifica después.`}
      />
      {docentesQuitados > 0 && (
        <p className="mensaje mensaje--info">
          Se quitó el docente de {docentesQuitados} {docentesQuitados === 1 ? 'grupo' : 'grupos'}{' '}
          porque ya no figura como activo.
        </p>
      )}

      <form id="form-oferta" className="tarjeta oferta-datos" onSubmit={enviar}>
        <div className="campo">
          <label htmlFor="oferta-periodo">Periodo</label>
          <input
            id="oferta-periodo"
            required
            maxLength={20}
            placeholder="p. ej. 1-2026"
            value={periodo}
            onChange={(e) => setPeriodo(e.target.value)}
          />
        </div>
        <div className="campo">
          <label htmlFor="oferta-malla">Versión de malla</label>
          <select
            id="oferta-malla"
            required
            value={mallaId}
            onChange={(e) => setMallaId(e.target.value)}
          >
            <option value="">{mallas ? 'Elija una versión' : 'Cargando…'}</option>
            {mallas?.map((m) => (
              <option key={m.id} value={m.id}>
                {m.carreraCodigo} · versión {m.numero} ({m.materias} materias)
              </option>
            ))}
          </select>
        </div>
        <div className="campo">
          <label htmlFor="oferta-fuente">Fuente</label>
          <input
            id="oferta-fuente"
            required
            maxLength={500}
            placeholder="Documento o comunicación de la que provienen los datos"
            value={fuente}
            onChange={(e) => setFuente(e.target.value)}
          />
        </div>
        {(enCurso || puedeCorregirEnCurso) && (
          <div className="campo">
            <label htmlFor="oferta-oficio">
              Oficio al CPD{enCurso ? '' : ' (solo si corrige una oferta en curso)'}
            </label>
            <input
              id="oferta-oficio"
              required={enCurso}
              maxLength={60}
              placeholder="Código del oficio que autoriza la corrección"
              value={oficio}
              onChange={(e) => setOficio(e.target.value)}
            />
          </div>
        )}
      </form>

      {listos && (!mallaId || deMalla) ? (
        <CentroOferta
          materias={materias}
          grupos={vistas}
          avisos={avisos}
          semestreInicial={semestreInicial(base)}
          edicion={edicion}
          modalidades={modalidades}
          conReferencia={Boolean(base)}
          extra={
            referencia
              ? [
                  {
                    id: 'cambios',
                    titulo: 'Cambios',
                    icono: 'cambios',
                    cantidad: vistas.filter((g) => g.cambio).length + quitados.length,
                    contenido: (abrirGrupo) => (
                      <CambiosOferta
                        referencia={referencia}
                        grupos={vistas}
                        edicion={edicion}
                        onAbrirGrupo={abrirGrupo}
                      />
                    ),
                  },
                ]
              : []
          }
        />
      ) : (
        !error && (
          <p className="nota oferta-cargando" role="status">
            <span className="indicador-carga" aria-hidden="true" /> Cargando materias…
          </p>
        )
      )}

      <div className="barra-registro">
        <MensajeError error={error} />
        <span className="nota" aria-live="polite">
          {grupos.length} {grupos.length === 1 ? 'grupo' : 'grupos'} por registrar
        </span>
        <div className="formulario__acciones">
          <button type="button" className="boton boton--secundario" onClick={onCancelar}>
            Cancelar
          </button>
          <button
            type="submit"
            form="form-oferta"
            className="boton boton--primario"
            disabled={enviando}
          >
            {enviando ? 'Registrando…' : 'Registrar oferta'}
          </button>
        </div>
      </div>
    </section>
  );
}
