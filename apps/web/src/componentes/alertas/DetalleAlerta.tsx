import { useState } from 'react';
import { Link } from 'react-router';
import {
  atenderAlerta,
  ETIQUETA_ESTADO_ALERTA,
  rutaRegistro,
  type Alerta,
} from '../../api/alertas.ts';
import { ErrorApi } from '../../api/cliente.ts';
import { fecha, fechaHora } from '../../formato.ts';
import Cajon from '../Cajon.tsx';
import CajonFormulario from '../CajonFormulario.tsx';
import { Campo, Datos, LineaDeTiempo } from '../comunes.tsx';
import { useManejoErrores } from '../useManejoErrores.ts';
import { EtiquetaAlerta } from './EtiquetaAlerta.tsx';

interface Props {
  alerta: Alerta;
  calculadoEn: string;
  onAtendida: (alerta: Alerta) => void;
  /** La alerta dejó de cumplirse: la lista está desactualizada. */
  onNoVigente: () => void;
  onCerrar: () => void;
  onSesionTerminada: (error: ErrorApi) => void;
}

/** Por qué existe una alerta, con qué datos y límites, y la constancia de su atención. */
export default function DetalleAlerta({
  alerta: a,
  calculadoEn,
  onAtendida,
  onNoVigente,
  onCerrar,
  onSesionTerminada,
}: Readonly<Props>) {
  const [nota, setNota] = useState('');
  const [enviando, setEnviando] = useState(false);
  const { error, setError, manejar } = useManejoErrores(onSesionTerminada);
  const pendiente = a.estado === 'PENDIENTE';

  async function enviar() {
    setEnviando(true);
    setError(undefined);
    try {
      onAtendida(await atenderAlerta(a, pendiente ? 'ATENDIDA' : 'PENDIENTE', nota.trim()));
    } catch (e) {
      if (e instanceof ErrorApi && e.codigo === 'ALERTA_NO_VIGENTE') onNoVigente();
      manejar(e);
    } finally {
      setEnviando(false);
    }
  }

  const contenido = (
    <>
      <p>
        <EtiquetaAlerta estado={a.estado} />
      </p>
      <p>{a.motivo}</p>
      <p>
        <Link to={rutaRegistro(a)}>Abrir el registro</Link>
      </p>
      <h3>Datos usados</h3>
      <ul className="alerta__factores">
        {a.factores.map((f) => (
          <li key={f}>{f}</li>
        ))}
      </ul>
      <Datos
        filas={[
          ['Fuente', a.fuente],
          ['Periodo', a.periodo],
          ['Fecha del hecho', fecha(a.desde)],
          ['Calculada', fechaHora(calculadoEn)],
          ['Límites', a.limitacion],
        ]}
      />
      {a.atenciones.length > 0 && (
        <>
          <h3>Atención registrada</h3>
          <LineaDeTiempo
            hitos={a.atenciones.map((x) => ({
              id: x.registradoEn,
              titulo: ETIQUETA_ESTADO_ALERTA[x.estado],
              meta: `${fechaHora(x.registradoEn)} · ${x.registradoPor.nombreCompleto}`,
              tono: x.estado === 'ATENDIDA' ? 'exito' : 'aviso',
              children: <p>{x.nota}</p>,
            }))}
          />
        </>
      )}
    </>
  );

  if (!a.puedeAtender) {
    return (
      <Cajon titulo={a.titulo} onCerrar={onCerrar}>
        <div className="cajon__cuerpo">
          {contenido}
          <p className="nota">
            Su perfil puede consultar esta alerta, pero no registrar su atención.
          </p>
        </div>
      </Cajon>
    );
  }
  return (
    <CajonFormulario
      titulo={a.titulo}
      etiqueta="Atención de la alerta"
      sucio={nota.trim() !== ''}
      ocupado={enviando}
      textoEnviar={pendiente ? 'Registrar atención' : 'Devolver a pendiente'}
      habilitado={nota.trim() !== ''}
      error={error}
      onEnviar={enviar}
      onCerrar={onCerrar}
    >
      {contenido}
      <Campo
        id="alerta-nota"
        etiqueta={pendiente ? 'Qué se hizo' : 'Por qué vuelve a estar pendiente'}
        ayuda="Queda con su nombre y la fecha, y no cambia el registro de origen. No escriba datos personales."
      >
        <textarea
          id="alerta-nota"
          rows={3}
          maxLength={1000}
          required
          aria-describedby="alerta-nota-ayuda"
          value={nota}
          onChange={(e) => setNota(e.target.value)}
        />
      </Campo>
    </CajonFormulario>
  );
}
