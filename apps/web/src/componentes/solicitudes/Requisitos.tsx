import { useCallback, useEffect, useState } from 'react';
import type { ErrorApi } from '../../api/cliente.ts';
import {
  registrarVersionRequisitos,
  tiposTramite,
  versionesRequisitos,
  type OrigenRequisito,
  type TipoTramite,
  type VersionRequisitos,
} from '../../api/solicitudes.ts';
import { fecha, fechaHora } from '../../formato.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, Datos, EstadoVacio, Etiqueta } from '../comunes.tsx';
import EncabezadoPagina from '../EncabezadoPagina.tsx';
import MensajeError from '../MensajeError.tsx';
import { useFiltrosUrl } from '../navegacion.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { useNotificar } from '../useNotificar.ts';
import type { Comun } from './AccionesSolicitud.tsx';
import LimiteMaterias from './LimiteMaterias.tsx';
import { useCampos } from './useCampos.ts';

interface Props {
  puedeAdministrar: boolean;
  puedeConfigurarLimite: boolean;
  onSesionTerminada: (error: ErrorApi) => void;
}

type NuevaLista = Parameters<typeof registrarVersionRequisitos>[1];

const INICIAL = { tramite: '', lista: '' };
const ORIGEN: Record<OrigenRequisito, string> = { BASE: 'Universidad', LOCAL: 'Dirección' };

/** Listas de requisitos por trámite y sus versiones (CU-13). */
export default function Requisitos({
  puedeAdministrar,
  puedeConfigurarLimite,
  onSesionTerminada,
}: Readonly<Props>) {
  const notificar = useNotificar();
  const [filtro, actualizar] = useFiltrosUrl('solicitudes-requisitos', INICIAL);
  const [tipos, setTipos] = useState<TipoTramite[]>([]);
  const [cargado, setCargado] = useState<{ tramite: string; valor: VersionRequisitos[] }>();
  const [registrando, setRegistrando] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const tramite = filtro.tramite || (tipos[0]?.codigo ?? '');
  const versiones = cargado?.tramite === tramite ? cargado.valor : undefined;
  const version = versiones?.find((v) => String(v.id) === filtro.lista) ?? versiones?.[0];

  useEffect(() => {
    let vigente = true;
    tiposTramite()
      .then((t) => vigente && setTipos(t))
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [manejar]);

  const cargar = useCallback(
    async () => ({ tramite, valor: await versionesRequisitos(tramite) }),
    [tramite],
  );

  useEffect(() => {
    if (!tramite) return;
    let vigente = true;
    cargar()
      .then((r) => {
        if (!vigente) return;
        setError(undefined);
        setCargado(r);
      })
      .catch((e: unknown) => vigente && manejar(e));
    return () => {
      vigente = false;
    };
  }, [cargar, manejar, setError, tramite]);

  const abrir = (si: boolean) => {
    setError(undefined);
    setRegistrando(si);
  };

  async function guardar(datos: NuevaLista) {
    setError(undefined);
    setOcupado(true);
    try {
      const nueva = await registrarVersionRequisitos(tramite, datos);
      setCargado(await cargar());
      actualizar({ lista: String(nueva.id) });
      setRegistrando(false);
      notificar('Lista de requisitos registrada.');
    } catch (e) {
      manejar(e);
    } finally {
      setOcupado(false);
    }
  }

  return (
    <div className="seccion">
      <EncabezadoPagina
        titulo="Requisitos"
        descripcion="A cada solicitud se le aplica la lista vigente en su fecha de recepción. Una lista nueva no cambia las ya recibidas."
        acciones={
          puedeAdministrar &&
          versiones && (
            <button type="button" className="boton boton--primario" onClick={() => abrir(true)}>
              Registrar lista nueva
            </button>
          )
        }
      />
      {!registrando && <MensajeError error={error} />}
      <section className="tarjeta" aria-label="Lista de requisitos">
        <div className="rejilla-campos">
          <Campo id="req-tramite" etiqueta="Trámite">
            <select
              id="req-tramite"
              value={tramite}
              onChange={(e) => actualizar({ tramite: e.target.value, lista: '' })}
            >
              {tipos.map((t) => (
                <option key={t.codigo} value={t.codigo}>
                  {t.nombre}
                </option>
              ))}
            </select>
          </Campo>
          {versiones && versiones.length > 1 && (
            <Campo id="req-lista" etiqueta="Lista">
              <select
                id="req-lista"
                value={version?.id}
                onChange={(e) => actualizar({ lista: e.target.value })}
              >
                {versiones.map((v) => (
                  <option key={v.id} value={v.id}>
                    N.º {v.numero}, desde el {fecha(v.vigenteDesde)}
                  </option>
                ))}
              </select>
            </Campo>
          )}
        </div>
        {versiones === undefined && !error && <p className="nota">Cargando…</p>}
        {versiones?.length === 0 && (
          <EstadoVacio titulo="Este trámite no tiene requisitos registrados" />
        )}
        {version && (
          <>
            <ul className="requisitos" aria-label="Requisitos">
              {version.requisitos.map((r) => (
                <li key={r.id}>
                  <span>{r.descripcion}</span>
                  <Etiqueta tono={r.origen === 'BASE' ? 'info' : 'neutra'}>
                    {ORIGEN[r.origen]}
                  </Etiqueta>
                </li>
              ))}
            </ul>
            <h2 className="subtitulo">De dónde sale esta lista</h2>
            <Datos
              columnas
              filas={[
                ['Fuente', version.fuente],
                ['Vigente desde', fecha(version.vigenteDesde)],
                [
                  'Registro',
                  version.registradoPor
                    ? `${fechaHora(version.registradoEn)} · ${version.registradoPor.nombreCompleto}`
                    : 'Lista inicial del sistema',
                ],
                ['Observación', version.observacion],
              ]}
            />
          </>
        )}
      </section>
      {tipos.find((t) => t.codigo === tramite)?.casoEspecial && (
        <LimiteMaterias
          puedeConfigurar={puedeConfigurarLimite}
          onSesionTerminada={onSesionTerminada}
        />
      )}
      {registrando && (
        <FormularioLista
          tramite={tipos.find((t) => t.codigo === tramite)?.nombre ?? ''}
          actual={versiones?.[0]}
          ocupado={ocupado}
          error={error}
          onCerrar={() => abrir(false)}
          onEnviar={(d) => void guardar(d)}
        />
      )}
    </div>
  );
}

function FormularioLista({
  tramite,
  actual,
  onEnviar,
  ...comun
}: Readonly<
  Comun & {
    tramite: string;
    actual?: VersionRequisitos;
    onEnviar: (d: NuevaLista) => void;
  }
>) {
  const [inicial] = useState<NuevaLista['requisitos']>(
    () =>
      actual?.requisitos.map(({ descripcion, origen }) => ({ descripcion, origen })) ?? [
        { descripcion: '', origen: 'BASE' },
      ],
  );
  const [requisitos, setRequisitos] = useState(inicial);
  const { datos, campo, sucio } = useCampos('lista', {
    fuente: '',
    vigenteDesde: '',
    observacion: '',
  });
  const cambiar = (i: number, cambio: Partial<(typeof requisitos)[number]>) =>
    setRequisitos(requisitos.map((r, j) => (j === i ? { ...r, ...cambio } : r)));
  const llenos = requisitos.filter((r) => r.descripcion.trim());
  const escritos = new Set(llenos.map((r) => r.descripcion.trim()));
  const quitados = inicial.filter(
    (r) => r.origen === 'BASE' && r.descripcion && !escritos.has(r.descripcion),
  ).length;
  return (
    <CajonFormulario
      {...comun}
      titulo="Registrar lista nueva"
      subtitulo={`${tramite}. Parte de la lista actual: cambie, agregue o quite lo necesario.`}
      sucio={sucio || JSON.stringify(requisitos) !== JSON.stringify(inicial)}
      textoEnviar="Guardar lista"
      habilitado={llenos.length > 0}
      onEnviar={() => onEnviar({ ...datos, requisitos: llenos })}
    >
      {requisitos.map((r, i) => (
        <fieldset key={i} className="campo campo--grupo">
          <legend>Requisito {i + 1}</legend>
          <textarea
            aria-label={`Descripción del requisito ${i + 1}`}
            rows={2}
            maxLength={1000}
            value={r.descripcion}
            onChange={(e) => cambiar(i, { descripcion: e.target.value })}
          />
          <div className="control-con-accion">
            <select
              aria-label={`Quién pide el requisito ${i + 1}`}
              value={r.origen}
              onChange={(e) => cambiar(i, { origen: e.target.value as OrigenRequisito })}
            >
              <option value="BASE">Lo pide la universidad</option>
              <option value="LOCAL">Lo pide la Dirección</option>
            </select>
            <button
              type="button"
              className="boton boton--secundario boton--pequeno"
              aria-label={`Quitar requisito ${i + 1}`}
              onClick={() => setRequisitos(requisitos.filter((_, j) => j !== i))}
            >
              Quitar
            </button>
          </div>
        </fieldset>
      ))}
      <button
        type="button"
        className="boton boton--secundario boton--pequeno fila-materia__agregar"
        onClick={() => setRequisitos([...requisitos, { descripcion: '', origen: 'LOCAL' }])}
      >
        Agregar requisito
      </button>
      {quitados > 0 && (
        <p role="status" className="mensaje mensaje--aviso">
          {quitados === 1
            ? 'Cambia o quita 1 requisito que pide la universidad.'
            : `Cambia o quita ${quitados} requisitos que pide la universidad.`}{' '}
          La Dirección no puede omitirlos por su cuenta: indique el documento que lo respalda.
        </p>
      )}
      <Campo id="lista-fuente" etiqueta="Documento o fuente">
        <input required maxLength={500} {...campo('fuente')} />
      </Campo>
      <Campo id="lista-vigenteDesde" etiqueta="Vigente desde">
        <input type="date" required {...campo('vigenteDesde')} />
      </Campo>
      <Campo id="lista-observacion" etiqueta="Observación" opcional>
        <textarea rows={2} maxLength={1000} {...campo('observacion')} />
      </Campo>
    </CajonFormulario>
  );
}
