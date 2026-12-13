import { useState } from 'react';
import type { CorreccionSolicitud, DetalleSolicitud } from '../../api/solicitudes.ts';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo } from '../comunes.tsx';
import type { Comun } from './AccionesSolicitud.tsx';
import CampoPeriodo from './CampoPeriodo.tsx';
import EditorMaterias from './EditorMaterias.tsx';
import { hoy, materiasLlenas } from './textos.ts';
import { useCampos } from './useCampos.ts';

/** Corrección de los datos de una solicitud, con motivo. */
export default function FormularioCorreccion({
  detalle,
  onEnviar,
  ...comun
}: Readonly<Comun & { detalle: DetalleSolicitud; onEnviar: (d: CorreccionSolicitud) => void }>) {
  const { tipoTramite } = detalle;
  const { datos, cambiar, campo, sucio } = useCampos('cor', {
    estudianteNombre: detalle.estudianteNombre,
    estudianteRegistro: detalle.estudianteRegistro ?? '',
    periodo: detalle.periodo,
    fechaRecepcion: detalle.fechaRecepcion,
    ppa: detalle.ppa === null ? '' : String(detalle.ppa),
    procedencia: detalle.procedencia ?? '',
    descripcion: detalle.descripcion ?? '',
  });
  const [originales] = useState(() =>
    detalle.materias.length > 0
      ? detalle.materias.map((m) => ({ materia: m.materia, grupo: m.grupo ?? '' }))
      : [{ materia: '', grupo: '' }],
  );
  const [materias, setMaterias] = useState(originales);
  const motivo = useCampos('cor', { motivo: '' });
  const hayCambios =
    sucio ||
    JSON.stringify(materiasLlenas(materias)) !== JSON.stringify(materiasLlenas(originales));

  function enviar() {
    const { ppa, procedencia, ...resto } = datos;
    onEnviar({
      ...resto,
      version: detalle.version,
      motivo: motivo.datos.motivo,
      ...(ppa !== '' ? { ppa: Number(ppa) } : {}),
      ...(tipoTramite.pideProcedencia ? { procedencia } : {}),
      ...(tipoTramite.casoEspecial ? { materias: materiasLlenas(materias) } : {}),
    });
  }

  return (
    <CajonFormulario
      {...comun}
      titulo="Corregir datos"
      subtitulo="El valor anterior queda en el historial. El trámite no se corrige: si es otro, hay que anular esta solicitud y registrar una nueva."
      sucio={hayCambios || motivo.sucio}
      textoEnviar="Guardar corrección"
      habilitado={hayCambios && motivo.datos.motivo.trim() !== ''}
      onEnviar={enviar}
    >
      <Campo id="cor-estudianteNombre" etiqueta="Nombre del estudiante">
        <input required maxLength={300} {...campo('estudianteNombre')} />
      </Campo>
      <Campo id="cor-estudianteRegistro" etiqueta="Registro universitario" opcional>
        <input maxLength={30} {...campo('estudianteRegistro')} />
      </Campo>
      <CampoPeriodo
        id="cor-periodo"
        requerido
        valor={datos.periodo}
        onCambiar={(periodo) => cambiar({ periodo })}
      />
      <Campo id="cor-fechaRecepcion" etiqueta="Fecha de recepción">
        <input type="date" required max={hoy()} {...campo('fechaRecepcion')} />
      </Campo>
      <Campo id="cor-ppa" etiqueta="PPA" opcional>
        <input type="number" min={0} max={100} step="0.01" {...campo('ppa')} />
      </Campo>
      {tipoTramite.pideProcedencia && (
        <Campo id="cor-procedencia" etiqueta="Lugar de procedencia" opcional>
          <input maxLength={200} {...campo('procedencia')} />
        </Campo>
      )}
      <Campo id="cor-descripcion" etiqueta="Lo solicitado" opcional>
        <textarea rows={3} maxLength={4000} {...campo('descripcion')} />
      </Campo>
      {tipoTramite.casoEspecial && (
        <EditorMaterias
          prefijo="cor"
          materias={materias}
          onCambiar={setMaterias}
          limite={detalle.limiteMaterias?.valor}
        />
      )}
      <Campo id="cor-motivo" etiqueta="Motivo de la corrección">
        <textarea required rows={2} maxLength={1000} {...motivo.campo('motivo')} />
      </Campo>
    </CajonFormulario>
  );
}
