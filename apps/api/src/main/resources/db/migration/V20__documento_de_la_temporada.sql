-- Incremento 3 (FEAT-SOL-001 v0.4): el documento que autoriza las fechas se adjunta y es opcional.
-- CU-13; DEC-F-020. Pedido del usuario del 2026-12-12.
--
-- Conserva todos los registros: el documento, la autoridad y la observación escritos a mano dejan
-- de pedirse, pero lo ya registrado se sigue mostrando.

ALTER TABLE ventana_recepcion
    ALTER COLUMN documento DROP NOT NULL,
    ALTER COLUMN autoridad DROP NOT NULL,
    ADD COLUMN documento_id BIGINT UNIQUE REFERENCES planificacion_documento (id);
