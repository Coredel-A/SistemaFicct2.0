# Migraciones de base de datos

Convención de Flyway: `V<n>__<descripcion_en_snake_case>.sql` (por ejemplo `V1__crear_tabla_usuarios.sql`).

- Incremento 0 no crea tablas de negocio: este directorio está vacío a propósito.
- Una migración publicada no se edita; los cambios se hacen con una migración nueva.
- No incluir datos personales reales ni credenciales en migraciones.
