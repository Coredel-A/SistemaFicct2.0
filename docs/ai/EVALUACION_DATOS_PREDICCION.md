# Evaluación de datos para estimar demanda y capacidad (RF-30, CU-29)

**Fecha:** 2026-12-13. **Conclusión:** no hay condiciones para emitir predicciones. DEC-T-006 sigue pendiente.

Se revisó la estructura de la base (migraciones V1 a V22) y, solo con conteos y fechas, la base local de desarrollo. No se usaron datos personales ni se entrenó ningún modelo. La base de desarrollo no es un conjunto autorizado para analítica: sirve para saber qué se registra, no para sacar conclusiones sobre la carrera.

## Inventario

| Dato necesario | Qué hay | Resultado |
|---|---|---|
| Inscritos o demanda por materia y periodo (lo que se quiere estimar) | No existe ninguna tabla ni fuente | **Ausente** |
| Oferta por periodo | 1 periodo y 1 versión, con 177 grupos de 48 materias | Insuficiente: no hay sucesión de periodos |
| Capacidad planificada por grupo | 0 de los 177 grupos la tienen registrada | **Ausente** en la práctica |
| Reprobación o aprobación por materia | No se registra | Ausente |
| Estudiantes habilitados por prerrequisito | Hay malla con prerrequisitos, pero no avance de estudiantes | Ausente |
| Solicitudes | 2, en 2 periodos académicos | Insuficiente; además, miden pedidos excepcionales, no la demanda de una materia |
| Importación de informes del CPD | Bloqueada: sin muestras autorizadas (RF-28) | Ausente |

## Calidad

- El periodo académico es texto libre y hay dos formas de escribirlo (`1-2026` y `2026-2`). Antes de comparar periodos haría falta una forma única.
- Las versiones de la oferta se conservan, pero ninguna indica cuánta gente se inscribió.

## Evaluación temporal

Una evaluación temporal entrena con periodos anteriores y comprueba con los siguientes. Aquí no se puede hacer:

1. **No hay valor real con qué comparar.** Sin inscritos no se puede medir el error de ningún método, ni siquiera el de repetir el periodo anterior.
2. **No hay periodos anteriores y posteriores.** Con un solo periodo de oferta no existe una partición en el tiempo.
3. **No hay métrica ni margen de error aceptados.** Dependen de DEC-T-006.

Usar la capacidad, las solicitudes o las cartas de mesa como sustituto de la demanda daría cifras con apariencia de certeza. Se descartó.

## Qué hace el sistema mientras tanto

- No calcula ni muestra estimaciones. Dirección y Coordinación ven este inventario, actualizado, y las razones.
- Las alertas operativas, los reportes y el tablero no dependen de esta parte.

## Qué falta para volver a evaluar

1. Una fuente autorizada de inscritos por materia, grupo y periodo, en datos agregados.
2. Varios periodos consecutivos. La cantidad mínima se define con la Dirección y el responsable técnico; aquí no se propone ninguna.
3. Capacidad registrada en los grupos de esos periodos.
4. Una forma única de escribir el periodo.
5. Resolver DEC-T-006: qué se estima, con qué método de referencia se compara, qué error es aceptable y desde cuándo se suprime un resultado.

Con eso se repite esta evaluación, en orden temporal y por materia, antes de mostrar cualquier resultado.
