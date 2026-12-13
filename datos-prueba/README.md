# Datos de demostración y copias de seguridad

Solo para desarrollo. Los comandos se ejecutan desde la raíz del proyecto, con PostgreSQL en marcha (`docker compose up -d`) y **la API detenida**.

## Volver a poblar el sistema

```bash
node datos-prueba/datos.mjs restaurar
```

Deja el sistema con los datos de `datos-prueba/demo`, muestra las cuentas y les asigna una contraseña nueva. Para elegirla, defina antes `DEMO_CONTRASENA` (12 caracteres o más).

**No borra nada:** la base que había queda guardada con otro nombre, y sus documentos siguen en el almacén.

| Comando | Qué hace |
|---|---|
| `restaurar` | Carga la demostración |
| `respaldar` | Guarda el estado actual en `respaldos/FECHA` (base y documentos) |
| `restaurar respaldos/FECHA` | Vuelve a ese estado, con sus contraseñas |
| `bases` | Muestra las bases guardadas |
| `usar BASE` | Vuelve a una base guardada |

`respaldos/` no se sube a Git porque puede contener datos reales.

## Qué contiene la demostración

Un año de trabajo de la carrera, de febrero al 13 de diciembre de 2026. Está en `demo/base.sql` y `demo/documentos`.

| Módulo | Contenido |
|---|---|
| Cuentas | 5: `director`, `coordinacion`, `secretaria`, `auxiliar` y `pasante.2026` (desactivada) |
| Correspondencia | 85 registros con su seguimiento; 16 adjuntos leídos por OCR (13 validados, 3 por revisar) |
| Solicitudes | 84 en 11 temporadas, con los 7 tipos de trámite |
| Malla curricular | Planes 187-3 y 187-4, 6 equivalencias y 1 borrador |
| Docentes y oferta | 56 docentes; 4 versiones de oferta de 3 periodos, con 492 grupos; 6 coberturas |
| Mesas y cursos | 4 registros de mesas y cursos de verano; 14 cartas de mesa extraordinaria |
| Postulantes | 5 convocatorias y 31 postulaciones con su currículum |
| POA | Gestiones 2022 a 2026, con 35 actividades y sus avances |
| Memoria institucional | 68 titulados, 15 trabajos de grado, 14 pasantías y 24 eventos con 339 participantes |
| Alertas, reportes y tablero | Se calculan con todo lo anterior; 2 alertas ya atendidas |

**Las personas, empresas, oficios, resoluciones y montos son inventados.** Los correos usan el dominio reservado `.example` y cada documento creado para la demostración lo indica al pie. Los nombres de las materias son los de la malla de referencia del proyecto. El plan 187-4 y sus equivalencias son inventados.

Los datos se crearon usando la API, así que cumplen sus validaciones. Las fechas son fijas: con el tiempo, las temporadas abiertas se cerrarán y aparecerán más alertas.

Si cambia la base de datos con una migración nueva, la copia sigue sirviendo: la API la actualiza al arrancar.

## Solo el POA

`poa/` tiene un programa anterior que carga únicamente el POA (`node datos-prueba/poa/datos.mjs cargar`). No hace falta si se restaura la demostración, que ya lo incluye. `poa/documentos/poa-2027-digital.pdf` y `poa-2027-firmado.pdf` sirven para probar el registro de un POA nuevo.
