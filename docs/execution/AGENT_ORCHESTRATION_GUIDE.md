# Guía de trabajo con agentes de implementación

## Vigencia

Las instrucciones vigentes para Claude Code están en el archivo raíz [CLAUDE.md](../../CLAUDE.md). Este documento complementa esas instrucciones y reemplaza los prompts de sprint heredados. No copies prompts antiguos ni uses instrucciones que prescriban versiones, permisos, estados, infraestructura o comandos que no estén aprobados.

## Lectura antes de implementar

Para cada tarea, el agente debe:

1. Leer `CLAUDE.md` y [SDD_INDEX.md](../SDD_INDEX.md).
2. Leer los RF/CU canónicos afectados en la especificación consolidada.
3. Consultar el registro de decisiones y la ficha funcional aplicable.
4. Si la tarea toca la interfaz, leer [FRONTEND_UI_UX_STANDARDS.md](../design/FRONTEND_UI_UX_STANDARDS.md) y seguir su flujo obligatorio (§1).
5. Inspeccionar código, manifiestos y pruebas existentes; si no existen, no inventar comandos de build o test.

## Plantilla para asignar una tarea

```text
Implementa únicamente: [resultado funcional concreto].
Requisitos/casos canónicos: [RF y CU].
Ficha funcional: [ruta o “no existe”].
Interfaz: [patrón P1 a P7 o “sin interfaz”].
Criterios de aceptación: [lista observable].

Antes de editar:
- Lee CLAUDE.md, docs/SDD_INDEX.md y las fuentes aplicables.
- Identifica decisiones pendientes que bloquean el comportamiento.
- Si una decisión pendiente es necesaria, no la inventes ni la codifiques:
  reporta el bloqueo y las opciones que requieren validación.

Al terminar:
- Resume los archivos y el comportamiento cambiado.
- Ejecuta las pruebas/validaciones disponibles y reporta el resultado exacto.
- Si hay interfaz, revísala en un navegador y reporta CA-16 (V1 a V14).
- Indica decisiones pendientes y cualquier límite que impida considerar la tarea completa.
```

## Límites

- No crear directorios, servicios, Dockerfiles, migraciones ni contratos API finales solo porque aparecen como ejemplos en documentos de arquitectura.
- No afirmar que una tarea está completa si el criterio de aceptación o el permiso que la gobierna está pendiente.
- No usar datos personales reales como fixtures, ejemplos o logs.
- Mantener la trazabilidad RF/CU; no introducir identificadores propios de un módulo.
