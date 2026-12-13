import { useEffect, useState } from 'react';
import { periodosUsados } from '../../api/solicitudes.ts';
import { Campo } from '../comunes.tsx';

interface Props {
  id: string;
  valor: string;
  onCambiar: (valor: string) => void;
  opcional?: boolean;
  requerido?: boolean;
}

/** Periodo con los ya usados como sugerencia: escrito distinto, no agruparía las solicitudes. */
export default function CampoPeriodo({
  id,
  valor,
  onCambiar,
  opcional,
  requerido,
}: Readonly<Props>) {
  const [usados, setUsados] = useState<string[]>([]);
  useEffect(() => {
    let vigente = true;
    // Solo son sugerencias: si fallan, se escribe igual.
    periodosUsados()
      .then((p) => vigente && setUsados(p))
      .catch(() => {});
    return () => {
      vigente = false;
    };
  }, []);
  return (
    <Campo id={id} etiqueta="Periodo" opcional={opcional}>
      <input
        id={id}
        list={`${id}-usados`}
        autoComplete="off"
        maxLength={20}
        required={requerido}
        placeholder="Ej.: 1-2027"
        value={valor}
        onChange={(e) => onCambiar(e.target.value)}
      />
      <datalist id={`${id}-usados`}>
        {usados.map((p) => (
          <option key={p} value={p} />
        ))}
      </datalist>
    </Campo>
  );
}
