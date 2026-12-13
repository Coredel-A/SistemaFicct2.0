import { FIN_COINCIDENCIA, INICIO_COINCIDENCIA } from '../../api/correspondencia.ts';

/** Fragmento con las coincidencias resaltadas; el texto se muestra tal cual, sin HTML. */
export default function Fragmento({ texto }: Readonly<{ texto: string }>) {
  const partes: { texto: string; coincide: boolean }[] = [];
  let resto = texto;
  while (resto.length > 0) {
    const inicio = resto.indexOf(INICIO_COINCIDENCIA);
    const fin = inicio < 0 ? -1 : resto.indexOf(FIN_COINCIDENCIA, inicio);
    if (inicio < 0 || fin < 0) {
      partes.push({ texto: resto, coincide: false });
      break;
    }
    if (inicio > 0) partes.push({ texto: resto.slice(0, inicio), coincide: false });
    partes.push({ texto: resto.slice(inicio + 1, fin), coincide: true });
    resto = resto.slice(fin + 1);
  }
  return (
    <span className="fragmento">
      {partes.map((p, i) => (p.coincide ? <mark key={i}>{p.texto}</mark> : p.texto))}
    </span>
  );
}
