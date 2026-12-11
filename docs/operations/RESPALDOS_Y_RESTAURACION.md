# Respaldos y restauración

**Estado:** procedimiento definido el 2026-12-11 por delegación del usuario ([registro de decisiones](../decisions/DECISION_REGISTER.md), §Definiciones delegadas por el usuario para cerrar el Incremento 4, punto 6). Es la referencia operativa de DEC-T-002. No se ha ejecutado todavía en un servidor real.

## Qué se respalda

| Elemento | Contenido | Ubicación de origen |
|---|---|---|
| Base de datos | Todo el esquema `public` de PostgreSQL: registros, historiales, auditoría y metadatos de los documentos. | Servidor de base de datos configurado en `DB_URL`. |
| Documentos | Archivos cargados: adjuntos de correspondencia, documentos fuente de malla, respuestas y documentos de planes, cartas y CV. | Directorio configurado en `ficct.almacenamiento.directorio`. |

Los dos se respaldan **juntos, en la misma ventana**. Si no, los metadatos de la base no coinciden con los archivos.

## Frecuencia y conservación

- **Frecuencia:** un respaldo completo por día, fuera del horario de atención.
- **Conservación:** los últimos 30 respaldos diarios y uno por mes durante los últimos 12 meses.
- **Ubicación:** una copia en el servidor y otra **fuera del servidor**, en otro equipo o en almacenamiento externo designado por la Dirección. La copia externa no puede depender del mismo disco ni de la misma máquina.
- **Cifrado:** cada respaldo se cifra antes de salir del servidor (p. ej., `gpg --symmetric` o `age`). La clave no se guarda junto a los respaldos ni en el repositorio. Se custodia en un lugar que la Dirección conozca.

## Responsable

Lo ejecuta y vigila la persona de soporte técnico que designe la Dirección. La Dirección conoce dónde están las copias y quién tiene la clave.

## Procedimiento de respaldo (referencia)

Use los valores reales del servidor. Nunca escriba contraseñas en scripts versionados.

```sh
FECHA=$(date +%Y-%m-%d)
pg_dump --format=custom --file="ficct-bd-$FECHA.dump" "$DB_URL_PG"
tar -czf "ficct-documentos-$FECHA.tar.gz" -C "$DIRECTORIO_ADJUNTOS" .
sha256sum ficct-bd-$FECHA.dump ficct-documentos-$FECHA.tar.gz > "ficct-$FECHA.sha256"
gpg --symmetric --cipher-algo AES256 "ficct-bd-$FECHA.dump"
gpg --symmetric --cipher-algo AES256 "ficct-documentos-$FECHA.tar.gz"
# Copiar los .gpg y el .sha256 a la ubicación externa; borrar los archivos sin cifrar.
```

Después de cada respaldo, compruebe que los archivos cifrados existen en las dos ubicaciones y que su tamaño no es cero. Si falla, avise a la Dirección el mismo día.

## Prueba de restauración

- **Cuándo:**
  - **una vez antes de habilitar la carga de documentos en producción** (`FICCT_ADJUNTOS_CARGA_HABILITADA=true`);
  - después, **cada trimestre**.
- **Dónde:** en un entorno aparte, nunca sobre la base de producción.
- **Pasos:**
  1. Descifrar el respaldo y verificar el `sha256`.
  2. Restaurar la base con `pg_restore --clean --if-exists --dbname=<base de prueba> ficct-bd-<fecha>.dump`.
  3. Extraer los documentos en un directorio vacío y apuntar `ficct.almacenamiento.directorio` a él.
  4. Arrancar la API contra esa base. Flyway no debe aplicar migraciones nuevas si la versión del código es la misma.
  5. Con una cuenta autorizada, abrir un registro con adjunto de cada módulo y descargar el documento.
  6. Revisar que la bitácora de auditoría está y que los conteos de registros coinciden con producción a la fecha del respaldo.
- **Constancia:** anotar la fecha, el respaldo usado, quién la hizo, el resultado y los problemas encontrados. Una prueba fallida se corrige y se repite antes de habilitar cargas.

## Conservación de documentos

Hasta que exista una tabla de disposición documental aprobada:

- No se borra ningún documento ni registro. Las tablas son de solo inserción y las correcciones se agregan.
- Los CV de postulantes siguen su propia regla (DEC-F-014 y §Validación del Incremento 4).
- Este procedimiento no autoriza purgas.
