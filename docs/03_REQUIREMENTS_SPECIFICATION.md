# Especificación de Requisitos de Software (SRS)

## 1. Propósito y vigencia

Este documento define cómo se organiza y verifica la especificación formal, pero **no mantiene un segundo catálogo de requisitos**. La fuente normativa y única para los textos, alcance e identificadores es [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md).

La versión anterior de este archivo contenía 26 RF y 12 RNF con contenido que no coincidía con el catálogo consolidado. Ese catálogo se retira como fuente de verdad. No conservar ni reutilizar sus identificadores, permisos, plazos, métricas o propuestas técnicas si difieren de la especificación canónica.

## 2. Catálogo canónico y trazabilidad

| Tipo | Identificadores vigentes | Fuente normativa |
|---|---|---|
| Requisitos funcionales (RF) | RF-01 a RF-33 | [Especificación consolidada, sección de requisitos funcionales](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md) |
| Requisitos no funcionales (RNF) | RNF-01 a RNF-18 | [Especificación consolidada, sección de requisitos no funcionales](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md) |
| Casos de uso (CU) | CU-01 a CU-34 | [Casos de uso y flujos](./06_USE_CASES_AND_WORKFLOWS.md), con nombres e IDs alineados a la especificación consolidada |

Cada ficha de implementación debe identificar los RF/CU que cubre. No crear IDs locales, renumerar requisitos ni modificar su significado en esta SRS o en una ficha de módulo. Si un requisito cambia, actualizar primero la especificación consolidada y después revisar referencias y pruebas afectadas.

## 3. Estado de aprobación

Los requisitos pueden contener aspectos confirmados, provisionales y pendientes. El estado de una regla funcional se consulta en [DECISION_REGISTER.md](./decisions/DECISION_REGISTER.md). Un requisito que dependa de una decisión `Pendiente` no está listo para implementarse como comportamiento definitivo.

OCR e importación asistida permanecen en el alcance objetivo del Incremento 6. La analítica y alertas predictivas y el dashboard se planifican en el Incremento 7, condicionados a datos, permisos y evaluación suficientes. RPA, asistente de consulta y voz están fuera del alcance por DEC-F-025; RF/CU asociados se conservan solo para trazabilidad histórica. Las salidas analíticas siguen siendo consultivas y no sustituyen decisiones administrativas.

## 4. Criterios de calidad y verificación

Antes de declarar un RF o RNF listo para desarrollo, su ficha de trabajo debe incluir:

- Actor autorizado y precondiciones.
- Resultado observable y reglas aplicables.
- Manejo de errores y efectos secundarios.
- Criterios verificables, preferentemente Given/When/Then.
- Pruebas que cubran el flujo correcto y sus límites relevantes.
- Referencias a las decisiones confirmadas y, cuando corresponda, a las pendientes.

Los RNF cuantitativos no son medibles hasta que tengan un umbral, entorno y método de prueba acordados. No inferirlos de ejemplos, defaults, borradores de infraestructura ni propuestas de arquitectura. En particular, el rendimiento, disponibilidad, recuperación, retención, accesibilidad y evaluación de modelos necesitan criterios explícitos antes de usarse como aceptación de producción.

## 5. Control de cambios

1. Registrar aclaraciones de negocio en el registro de decisiones, preservando la fuente y el responsable de validación.
2. Actualizar el requisito canónico y sus criterios en la especificación consolidada.
3. Revisar la ficha funcional, los CU, el modelo de dominio/API y las pruebas relacionadas.
4. Mantener el ID si la identidad del requisito no cambia; asignar un nuevo ID solo si la trazabilidad histórica lo requiere.
5. No declarar aprobada una modificación por el mero hecho de aparecer en un borrador técnico.
