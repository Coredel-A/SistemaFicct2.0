# Migraciones de base de datos

Convención de Flyway: `V<n>__<descripcion_en_snake_case>.sql` (por ejemplo `V1__crear_tabla_usuarios.sql`).

- Incremento 0 no creaba tablas de negocio; V1 (cuentas y auditoría), V2 (correspondencia y adjuntos) y V3 (corrección, anulación y responsable; no destructiva) se añadieron en los Incrementos 1 y 2.
- Las migraciones no deben ser destructivas: los registros existentes deben seguir consultables.
- Una migración publicada no se edita; los cambios se hacen con una migración nueva.
- No incluir datos personales reales ni credenciales en migraciones.
