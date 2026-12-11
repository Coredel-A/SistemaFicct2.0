-- Incremento 5, MOD-10: por instrucción del usuario (2026-12-09), el registro de una convocatoria
-- ya no pide la fuente de la publicación.
--
-- Migración no destructiva: la columna se conserva (las convocatorias ya registradas mantienen su
-- valor) y solo deja de ser obligatoria. Las convocatorias nuevas se registran sin fuente.

ALTER TABLE convocatoria_docente ALTER COLUMN fuente DROP NOT NULL;
