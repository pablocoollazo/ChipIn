-- Cambios de esquema que ddl-auto=update no hace: Hibernate añade columnas, pero no quita un NOT NULL.
-- El objetivo del grupo es opcional: sin él, la meta es el precio del regalo.
ALTER TABLE grupo ALTER COLUMN importe_objetivo DROP NOT NULL;
